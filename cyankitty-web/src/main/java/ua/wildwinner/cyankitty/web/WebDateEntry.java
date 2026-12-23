package ua.wildwinner.cyankitty.web;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.input.DateEntry;

import java.time.LocalDate;

/** A date chosen in {@link WebViewPopup#openDatePicker}, with the calendar of the system where there is no webview. */
@Slf4j
public class WebDateEntry extends DateEntry {

    /** A cold WebView2 takes seconds to show up. */
    private static final int START_TIMEOUT_MS = 8000;

    /** An engine that did not start once has nothing to start with on this machine. */
    private static boolean unavailable;

    /** While the picker is open. */
    private WebViewPopup popup;

    public WebDateEntry(Composite parent) {
        super(parent);
    }

    @Override
    protected void toggle() {
        if (popup != null) {
            popup.close();
        } else if (unavailable) {
            super.toggle();
        } else if (isEnabled()) {
            openWebPicker();
        }
    }

    private void openWebPicker() {
        WebViewPopup opened;
        try {
            opened = WebViewPopup.openDatePicker(getShell(), this, getDate() == null ? null : getDate().toString(),
                    iso -> pick(LocalDate.parse(iso)));
        } catch (RuntimeException | LinkageError e) {
            log.warn("could not open the web date picker, using the calendar of the system this time", e);
            super.toggle();
            return;
        }
        popup = opened;
        opened.setOnClose(() -> popup = null);
        getDisplay().timerExec(START_TIMEOUT_MS, () -> {
            // one that has run is rebuilding its engine and paints again by itself
            if (isDisposed() || popup != opened || opened.getBrowser().isReady() || opened.getBrowser().hasStarted()) {
                return;
            }
            log.warn("the web date picker did not start in {} ms, using the calendar of the system from now on", START_TIMEOUT_MS);
            unavailable = true;
            opened.close();
            super.toggle();
        });
    }
}
