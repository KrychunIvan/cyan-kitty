package ua.wildwinner.cyankitty.web;

import com.sun.jna.platform.win32.Kernel32;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** On the real engine, off the desktop. */
class WebViewDisposeTest {

    private final Display display = Display.getDefault();

    /** A dialog closed while its picker was still starting left every later page of the program waiting. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aWindowClosedWhileItsEngineStartsDoesNotStopTheNext() {
        Kernel32.INSTANCE.SetEnvironmentVariable("WEBVIEW2_USER_DATA_FOLDER", System.getenv("WEBVIEW2_USER_DATA_FOLDER") + "/dispose");
        Styles.use(Theme.builder(display).build());
        closeAfter(100); // the very first engine
        Shell main = new Shell(display);
        WebViewComposite next = open(main);
        until("the next engine", 30_000, next::isReady);
        for (int delay : new int[]{0, 20, 50, 80, 120, 200, 400}) {
            closeAfter(delay);
        }
        Shell shell = new Shell(display);
        WebViewComposite last = open(shell);
        until("the last engine", 10_000, last::isReady);
        shell.dispose();
        main.dispose();
        until("the engines to end", 10_000, () -> Thread.getAllStackTraces().keySet().stream()
                .noneMatch(thread -> thread.getName().equals("WebViewComposite-event-loop")));
    }

    private void closeAfter(int delay) {
        Shell shell = new Shell(display);
        open(shell);
        long end = System.currentTimeMillis() + delay;
        until("the moment to close", delay + 5_000, () -> System.currentTimeMillis() >= end);
        shell.dispose();
    }

    private WebViewComposite open(Shell shell) {
        shell.setBounds(-20_000, -20_000, 400, 400);
        WebViewComposite web = new WebViewComposite(shell, SWT.NONE);
        web.setSize(300, 300);
        shell.setVisible(true);

        return web;
    }

    private void until(String what, int timeout, BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + timeout;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "waited in vain for " + what);
            if (!display.readAndDispatch()) {
                LockSupport.parkNanos(5_000_000);
            }
        }
    }
}
