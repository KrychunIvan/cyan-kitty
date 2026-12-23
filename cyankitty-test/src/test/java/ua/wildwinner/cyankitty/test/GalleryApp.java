package ua.wildwinner.cyankitty.test;

import ua.wildwinner.cyankitty.swtbot.client.SwtBridgeException;
import ua.wildwinner.cyankitty.swtbot.client.SwtPage;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

/** The gallery as a separate program, off the desktop, on its own port. */
final class GalleryApp implements AutoCloseable {

    final SwtPage page;
    private final Process process;

    GalleryApp(String screen, int finger) throws IOException, InterruptedException {
        int port;
        try (ServerSocket free = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            port = free.getLocalPort();
        }
        Path log = Files.createDirectories(Paths.get("build", "gallery")).resolve(screen + "-" + finger + ".log");
        ProcessBuilder builder = new ProcessBuilder(
                Paths.get(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dgallery.offscreen=true", "-Dgallery.screen=" + screen, "-Dgallery.finger=" + finger,
                "-Dswtbot.control=true", "-Dswtbot.control.port=" + port, "ua.wildwinner.cyankitty.gallery.Gallery");
        // through the environment: a class path this long may not fit the Windows command line
        builder.environment().put("CLASSPATH", System.getenv("GALLERY_CLASSPATH"));
        // a web engine outlives its program for a minute and does not share the folder in that time
        builder.environment().merge("WEBVIEW2_USER_DATA_FOLDER", "/" + port, String::concat);
        process = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
        page = SwtPage.connect("http://127.0.0.1:" + port);
        try {
            page.waitUntil("the gallery to start, see " + log.toAbsolutePath(), this::answers, 20_000);
        } catch (RuntimeException e) {
            close();
            throw e;
        }
    }

    private boolean answers() {
        if (!process.isAlive()) {
            throw new IllegalStateException("the gallery died with exit code " + process.exitValue());
        }
        try {
            return page.locator("SquareButton").count() > 0;
        } catch (SwtBridgeException notYet) {
            return false;
        }
    }

    /** Next to the test reports, for a person to look at. */
    void screenshot(String name) {
        File file = new File("build/gallery/" + name + ".png");
        page.screenshot(file.toPath());
    }

    @Override
    public void close() throws InterruptedException {
        process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
    }
}
