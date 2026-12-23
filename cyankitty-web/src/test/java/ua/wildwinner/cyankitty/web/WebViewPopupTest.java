package ua.wildwinner.cyankitty.web;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebViewPopupTest {

    /** Logout disposes the pane while its date picker is open; a date picked after that crashed the app. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void pickerClosesWithItsAnchorAndDeliversNothingToIt() {
        Display display = Display.getDefault();
        Styles.use(Theme.builder(display).build());
        Shell shell = new Shell(display);
        shell.setLocation(-20_000, -20_000);
        shell.setSize(600, 600);
        shell.open();
        try {
            Button anchor = new Button(shell, SWT.PUSH);
            AtomicReference<String> picked = new AtomicReference<>();
            WebViewPopup popup = WebViewPopup.openDatePicker(shell, anchor, "2026-12-15", picked::set);
            popup.setOnClose(() -> picked.set("closed"));
            assertTrue(popup.getShell().isVisible());

            anchor.dispose();

            assertFalse(popup.getShell().isVisible(), "the picker must not outlive its anchor");
            popup.dateSelected("2026-12-24");
            assertNull(picked.get(), "a disposed owner must hear nothing");

            // the same popup serves the next owner
            Button next = new Button(shell, SWT.PUSH);
            WebViewPopup.openDatePicker(shell, next, "2026-12-15", picked::set);
            popup.dateSelected("2026-12-25");
            assertEquals("2026-12-25", picked.get());
            assertFalse(popup.getShell().isVisible());
        } finally {
            shell.dispose();
        }
    }

    /** Panes are cached: leaving one hides it, and its picker must not stay on top of the next pane. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void pickerClosesWhenItsPaneIsHidden() {
        Display display = Display.getDefault();
        Styles.use(Theme.builder(display).build());
        Shell shell = new Shell(display);
        shell.setLocation(-20_000, -20_000);
        shell.setSize(600, 600);
        shell.open();
        try {
            Composite pane = new Composite(shell, SWT.NONE);
            Button anchor = new Button(new Composite(pane, SWT.NONE), SWT.PUSH);
            AtomicInteger closed = new AtomicInteger();
            for (int opened = 1; opened <= 2; opened++) {
                WebViewPopup popup = WebViewPopup.openDatePicker(shell, anchor, "2026-12-15", iso -> { });
                popup.setOnClose(closed::incrementAndGet);
                assertTrue(popup.getShell().isVisible());

                pane.setVisible(false);

                assertFalse(popup.getShell().isVisible(), "the picker must not outlive its pane on screen");
                assertEquals(opened, closed.get(), "the owner is told, so its next click opens the picker again");
                pane.setVisible(true);
            }
        } finally {
            shell.dispose();
        }
    }
}
