package ua.wildwinner.cyankitty.web;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import ua.wildwinner.cyankitty.web.bridge.Webview;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebViewCompositeTest {

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void failedCreationIsRetriedThenReportedAsEngineFailure() {
        Display display = Display.getDefault();
        Styles.use(Theme.builder(display).build());
        Shell shell = new Shell(display);
        shell.setLocation(-20_000, -20_000);
        try {
            final AtomicInteger attempts = new AtomicInteger();
            WebViewComposite composite = new WebViewComposite(shell, SWT.NONE) {
                @Override
                Webview createWebview(long hwnd) {
                    attempts.incrementAndGet();
                    throw new RuntimeException("webview_create() returned NULL");
                }
            };
            final AtomicBoolean failed = new AtomicBoolean();
            composite.addEngineFailedListener(() -> failed.set(true));

            long deadline = System.currentTimeMillis() + 10_000;
            while (!failed.get() && System.currentTimeMillis() < deadline) {
                if (!display.readAndDispatch()) {
                    display.timerExec(20, () -> { });
                    display.sleep();
                }
            }

            assertTrue(failed.get(), "engine-failed listener must fire after the creation retries");
            assertEquals(4, attempts.get(), "first attempt plus three restarts");
        } finally {
            shell.dispose();
        }
    }
}
