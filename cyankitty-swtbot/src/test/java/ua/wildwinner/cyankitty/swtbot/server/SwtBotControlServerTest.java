package ua.wildwinner.cyankitty.swtbot.server;

import org.eclipse.swt.widgets.Display;
import org.junit.jupiter.api.Test;

import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SwtBotControlServerTest {

    /** The window was closed, and the program stayed in the memory. */
    @Test
    void aStoppedBridgeLetsTheProgramEnd() throws Exception {
        int port;
        try (ServerSocket free = new ServerSocket(0)) {
            port = free.getLocalPort();
        }
        System.setProperty("swtbot.control.port", String.valueOf(port));
        Display display = new Display();
        try {
            Set<Thread> before = holding();
            SwtBotControlServer bridge = new SwtBotControlServer(display);
            bridge.start();
            HttpURLConnection request = (HttpURLConnection) new URL("http://127.0.0.1:" + port + "/lag").openConnection();
            assertEquals(200, request.getResponseCode());
            request.disconnect();
            bridge.stop();
            long end = System.currentTimeMillis() + 3_000;
            while (!before.containsAll(holding()) && System.currentTimeMillis() < end) {
                Thread.sleep(20);
            }
            Set<Thread> left = holding();
            left.removeAll(before);
            assertTrue(left.isEmpty(), left.toString());
        } finally {
            System.clearProperty("swtbot.control.port");
            display.dispose();
        }
    }

    private Set<Thread> holding() {
        return Thread.getAllStackTraces().keySet().stream().filter(t -> !t.isDaemon()).collect(Collectors.toSet());
    }
}
