package ua.wildwinner.cyankitty.web;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.DisposeListener;
import org.eclipse.swt.events.ShellAdapter;
import org.eclipse.swt.events.ShellEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.support.WindowShadow;
import ua.wildwinner.cyankitty.theme.Styles;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.Consumer;

/**
 * A floating Shell-based webview popup — useful for date pickers, context
 * menus and other transient modern-UI overlays.
 *
 * <p>The shell has no title bar ({@code SWT.NO_TRIM}), stays on top
 * ({@code SWT.ON_TOP}) and acts as a tool window ({@code SWT.TOOL}) so it
 * does not appear in the Windows taskbar. It hides itself when it loses focus
 * and is meant to be reused — see {@link #close()}.</p>
 *
 * <h3>Basic usage</h3>
 * <pre>
 *   WebViewPopup popup = new WebViewPopup(parentShell, 320, 380);
 *   popup.getBrowser().addBrowserFunction("onResult", req -&gt; { ... return "null"; });
 *   popup.getBrowser().onReady(() -&gt; popup.getBrowser().setText(html));
 *   popup.openNear(anchorButton);
 * </pre>
 */
@Slf4j
public class WebViewPopup {

    private final Shell shell;
    private final WebViewComposite browser;

    /** Notified when this popup closes. Replaced on every open, so a reused popup tells only its current owner. */
    private Runnable onClose;
    /** The control the popup was last opened next to. */
    private Control anchor;

    /**
     * The popup belongs to the shell and outlives the pane it was opened from (logout disposes the
     * pane): close with the anchor and forget its callbacks, they would run on disposed widgets.
     */
    private final DisposeListener anchorDisposed = e -> {
        if (e.widget == anchor) {
            onClose = null;
            onDateSelected = null;
            close();
        }
    };

    /** Panes are cached and hidden, not disposed, when the user moves on: close with the anchor's pane. */
    private final Listener paneHidden = e -> {
        if (anchor != null && !anchor.isDisposed() && !anchor.isVisible()) {
            close();
        }
    };

    /** Where the picked date goes. Replaced on every open, same reason. */
    private Consumer<String> onDateSelected;

    /** The day the picker currently shows, re-sent to the page whenever it (re)loads. */
    private String date;

    public WebViewPopup(Shell parentShell, int width, int height) {
        shell = new Shell(parentShell, SWT.NO_TRIM | SWT.ON_TOP);
        WindowShadow.add(shell);
        shell.setSize(width, height);
        shell.setLayout(new FillLayout());

        browser = new WebViewComposite(shell, SWT.NONE);

        // Auto-close when the shell loses focus (user clicked elsewhere).
        shell.addShellListener(new ShellAdapter() {
            @Override
            public void shellDeactivated(ShellEvent e) {
                // While the engine starts it creates windows of its own and briefly takes
                // activation with them, which is indistinguishable from the user clicking
                // away — acting on it would make the popup vanish before it ever painted.
                if (!browser.isReady()) {
                    log.debug("deactivated while the webview was still starting — staying open");
                    return;
                }
                // A tap on the control that opened us is that control's to handle (a toggle closes
                // us); closing here as well would let the same tap reopen the popup.
                if (anchor != null && !anchor.isDisposed() && shell.getDisplay().getCursorControl() == anchor) {
                    return;
                }
                close();
            }
        });

        // SWT closes a child shell on Esc, and closing disposes it: the owner never hears of it
        // (no onClose) and stays stuck "open". Esc hides it like every other close does.
        shell.addListener(SWT.Traverse, e -> {
            if (e.detail == SWT.TRAVERSE_ESCAPE) {
                e.doit = false;
                close();
            }
        });

        // That same dance can leave the popup unfocused, so take focus back once the engine
        // is up: the first click then lands in the popup, and a later click elsewhere still
        // arrives as a deactivation.
        browser.onReady(() -> {
            if (!shell.isDisposed() && shell.isVisible()) {
                shell.setActive();
            }
        });
    }

    /**
     * Positions the popup just below {@code anchor} and makes it visible.
     */
    public void openNear(Control anchor) {
        if (this.anchor != null && !this.anchor.isDisposed()) {
            this.anchor.removeDisposeListener(anchorDisposed);
        }
        this.anchor = anchor;
        anchor.addDisposeListener(anchorDisposed);
        // SWT sends Hide only to the control that was hidden, so listen on every parent up to the shell
        for (Control c = anchor; !(c instanceof Shell); c = c.getParent()) {
            c.removeListener(SWT.Hide, paneHidden);
            c.addListener(SWT.Hide, paneHidden);
        }
        // Kept inside the application window, not just the screen: on a POS the app may not
        // cover the whole monitor. Below the anchor if it fits, otherwise above it.
        Shell app = anchor.getShell();
        while (app.getParent() != null) {
            app = app.getParent().getShell();
        }
        // the client area: on Windows 10 getBounds() includes the invisible resize border (~8 px)
        Rectangle client = app.getClientArea();
        Point origin = app.toDisplay(client.x, client.y);
        Rectangle bounds = new Rectangle(origin.x, origin.y, client.width, client.height);
        Point size = shell.getSize();
        Point below = anchor.toDisplay(0, anchor.getBounds().height + 2);
        int y = below.y + size.y <= bounds.y + bounds.height
                ? below.y
                : anchor.toDisplay(0, 0).y - size.y - 2;
        int x = Math.max(bounds.x, Math.min(below.x, bounds.x + bounds.width - size.x));
        y = Math.max(bounds.y, Math.min(y, bounds.y + bounds.height - size.y));
        log.debug("popup at {},{} size {} — anchor {}, app window {}", x, y, size, below, bounds);
        shell.setLocation(x, y);
        shell.open();
    }

    /**
     * Hides the popup and notifies {@link #setOnClose(Runnable)} (no-op if already hidden).
     *
     * <p>Hiding, not disposing: starting the engine costs ~1.4&nbsp;s cold and ~0.35&nbsp;s
     * warm, while re-loading a page into a live webview takes ~25&nbsp;ms, so a popup is worth
     * keeping for the life of its parent shell.</p>
     */
    public void close() {
        if (shell.isDisposed() || !shell.isVisible()) {
            return;
        }
        shell.setVisible(false);
        Runnable closed = onClose;
        onClose = null;
        if (closed != null) {
            closed.run();
        }
    }

    /** Registers a one-shot close callback, fired on the SWT thread by {@link #close()}. */
    public void setOnClose(Runnable onClose) {
        this.onClose = onClose;
    }

    /** Returns the embedded {@link WebViewComposite}. */
    public WebViewComposite getBrowser() {
        return browser;
    }

    /** Returns the underlying {@link Shell}. */
    public Shell getShell() {
        return shell;
    }

    /**
     * The popup identified by {@code id} under {@code parent}, created on first call and reused
     * afterwards — this is how a web popup should be held: starting an engine costs ~1.4 s cold
     * and ~0.35 s warm, while re-loading a page into a live one takes ~30 ms.
     *
     * <p>{@code onCreate} runs once, on creation, and is where the page's bindings go: they
     * survive every reopen and every engine restart. The popup is stored on the parent shell,
     * so it goes away with it. Load the page on open, not on close: the open has to navigate
     * anyway to carry the caller's state, a second navigation while hidden only doubles the
     * work, and {@link WebViewComposite} checks the engine on whatever navigation happens.</p>
     */
    public static WebViewPopup shared(final Shell parent, String id, int width, int height,
            Consumer<WebViewPopup> onCreate) {
        final String key = "cyankitty.popup." + id;
        WebViewPopup cached = (WebViewPopup) parent.getData(key);
        if (cached != null && !cached.shell.isDisposed()) {
            return cached;
        }

        final WebViewPopup popup = new WebViewPopup(parent, width, height);

        // An engine that could not be rebuilt takes its popup with it: retire this one so the
        // next call builds a new popup — new composite, new window, new engine — rather than
        // reopening something that will never paint again. The retired shell is left hidden
        // until its parent goes: an abandoned engine may not answer.
        final String retireKey = key;
        popup.browser.addEngineFailedListener(() -> {
            log.warn("popup '{}': its engine is gone — retiring it, the next open builds a new one",
                    retireKey);
            if (!parent.isDisposed()) {
                parent.setData(retireKey, null);
            }
            popup.close();
        });
        if (onCreate != null) {
            onCreate.accept(popup);
        }
        parent.setData(key, popup);
        return popup;
    }

    /**
     * Opens the Windows-style calendar date picker near {@code anchor}.
     *
     * <p>When the user selects a date the string {@code "YYYY-MM-DD"} is passed
     * to {@code onDateSelected} on the SWT thread, and the popup closes
     * automatically.</p>
     *
     * @param parent         parent shell
     * @param anchor         widget near which the popup should appear
     * @param initialDate    {@code "YYYY-MM-DD"} to open on and preselect, or {@code null} for today
     * @param onDateSelected callback receiving the selected date string
     * @return the opened popup (already visible)
     */
    public static WebViewPopup openDatePicker(
            final Shell parent,
            Control anchor,
            final String initialDate,
            final Consumer<String> onDateSelected) {

        WebViewPopup popup = datePicker(parent);
        popup.onDateSelected = onDateSelected;
        popup.showDate(initialDate);
        popup.openNear(anchor);
        return popup;
    }

    /**
     * Builds the picker for {@code parent} up front so the first click is as fast as the rest
     * — a cold engine takes ~1.4 s to come up. Safe to call more than once.
     */
    public static void prewarmDatePicker(Shell parent) {
        datePicker(parent);   // creating it loads the page; that is the whole warm-up
    }

    /**
     * Tells the page which day to show. This is the whole of reopening: the page is loaded once,
     * when the popup is created, and every later open just pushes a date into the live document
     * — no navigation, so the engine keeps one renderer and the picker appears instantly.
     */
    private void showDate(String isoDate) {
        date = isoDate;
        browser.pushData("date", isoDate == null || isoDate.isEmpty()
                ? "null" : "\"" + isoDate + "\"");
    }

    /** Hands the date the page sent to the current owner and closes. */
    void dateSelected(String date) {
        Consumer<String> callback = onDateSelected;
        log.debug("date picker: delivering {} to {}, visible={}", date,
                callback == null ? "nobody" : "the owner", shell.isVisible());
        if (callback != null) {
            callback.accept(date);
        }
        close();
    }

    /** The reusable picker for {@code parent}, with its page and its one binding set up once. */
    private static WebViewPopup datePicker(final Shell parent) {
        return shared(parent, "date-picker", Styles.pixels("date-picker.width"), Styles.pixels("date-picker.height"), popup -> {
            popup.getBrowser().setText(datePickerHtml());

            // The engine reloads this page after a restart, and a fresh page opens on today:
            // put the picker's own date back whenever that happens.
            popup.getBrowser().addPageLoadedListener(() -> {
                if (popup.date != null) {
                    popup.showDate(popup.date);
                }
            });

            popup.getBrowser().onEvent("onDateSelected", args -> {
                log.debug("date picker: page sent {}", args[0]);
                parent.getDisplay().asyncExec(() -> popup.dateSelected(args[0]));
            });
        });
    }

    /** The picker page, read once — it cannot change while the app runs. */
    private static String datePickerPage;

    static String datePickerHtml() {
        if (datePickerPage == null) {
            ResourceBundle texts = ResourceBundle.getBundle("ua.wildwinner.cyankitty.web.messages");
            datePickerPage = readResource("date_picker.html")
                    .replace("${language}", Locale.getDefault().toLanguageTag())
                    .replace("${previous}", texts.getString("previous"))
                    .replace("${next}", texts.getString("next"))
                    .replace("${today}", texts.getString("today"));
        }
        return datePickerPage;
    }

    /**
     * Reads a UTF-8 classpath resource whole.
     *
     * <p>An empty read is reported as such: rebuilding while the app runs leaves the resource
     * momentarily zero-length, and the previous {@code Scanner.next()} turned that into a bare
     * {@code NoSuchElementException: null} that said nothing about what had failed.</p>
     */
    static String readResource(String path) {
        try (InputStream is = WebViewPopup.class.getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException(path + " not found on classpath");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = is.read(buf)) > 0; ) {
                out.write(buf, 0, n);
            }
            if (out.size() == 0) {
                throw new IllegalStateException(path + " is empty on the classpath"
                        + " — a build writing over it while the app runs reads like this");
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + path, e);
        }
    }
}
