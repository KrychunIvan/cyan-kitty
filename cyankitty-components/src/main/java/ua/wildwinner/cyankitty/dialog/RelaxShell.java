package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.progress.BusySpinner;
import ua.wildwinner.cyankitty.support.WindowShadow;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/**
 * "Please wait" over everything else: one for the program, hidden until it is needed.
 * <pre>
 * relaxShell.during("Printing the Z report", registerThread, () -> register.printZ());
 * </pre>
 */
@Slf4j
public class RelaxShell {

    @FunctionalInterface
    public interface Call<E extends Exception> {
        void run() throws E;
    }

    @Getter
    private final Shell shell;
    private final Label message;

    /** @param brand small, over the message: the name of the program and its version */
    public RelaxShell(Display display, String brand) {
        shell = new Shell(display, SWT.MODELESS | SWT.TOOL | SWT.ON_TOP);
        shell.setLayout(new GridLayout(2, false));
        WidgetElement.setCSSClass(shell, "relax");

        Composite band = new Composite(shell, SWT.NONE);
        WidgetElement.setCSSClass(band, "band");
        band.setLayout(new GridLayout());
        band.setLayoutData(new GridData(SWT.FILL, SWT.FILL, false, true));
        new BusySpinner(band).setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, true));

        Composite body = new Composite(shell, SWT.NONE);
        WidgetElement.setCSSClass(body, "body");
        body.setLayout(new GridLayout());
        body.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        createLabel(body, "brand").setText(brand.replace("&", "&&"));
        message = createLabel(body, "message");
        message.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        Styles.apply(shell);
        WindowShadow.add(shell);
        fit();
    }

    private Label createLabel(Composite body, String cssClass) {
        Label label = new Label(body, SWT.WRAP);
        WidgetElement.setCSSClass(label, cssClass);

        return label;
    }

    /** A long message makes it higher. */
    private void fit() {
        Rectangle screen = shell.getDisplay().getPrimaryMonitor().getClientArea();
        int width = Styles.pixels("relax-width");
        int height = Math.max(Styles.pixels("relax-height"), shell.computeSize(width, SWT.DEFAULT, true).y);
        shell.setBounds(screen.x + (screen.width - width) / 2, screen.y + (screen.height - height) / 2, width, height);
        layoutNow();
    }

    /** Styling leaves the layout to the next turn of the event loop, and before a long call there is none. */
    private void layoutNow() {
        int deferred = 0;
        while (shell.isLayoutDeferred()) {
            shell.setLayoutDeferred(false);
            deferred++;
        }
        shell.layout(true, true);
        for (int i = 0; i < deferred; i++) {
            shell.setLayoutDeferred(true); // SWT itself takes back what it has put
        }
    }

    public void dispose() {
        shell.dispose();
    }

    public String getMessage() {
        return message.getText().replace("&&", "&");
    }

    public void setMessage(String text) {
        message.setText(text.replace("&", "&&"));
        fit();
    }

    public boolean isVisible() {
        return shell.isVisible();
    }

    public void setVisible(boolean visible) {
        shell.setVisible(visible);
        shell.update(); // the program often goes straight into a long call
    }

    public void show(String text) {
        setMessage(text);
        setVisible(true);
    }

    public void hide() {
        setVisible(false);
    }

    /**
     * A long call under this message. It runs on {@code background} while the UI thread keeps dispatching, or Windows
     * paints the waiting windows black. All other windows are disabled meanwhile: nothing may be started in the middle.
     * Returns when the call has finished; what it throws comes out as if it was called directly.
     */
    public <E extends Exception> void during(String text, Executor background, Call<E> call) throws E {
        Display display = shell.getDisplay();
        List<Shell> locked = new ArrayList<>();
        for (Shell other : display.getShells()) {
            if (other != shell && other.isEnabled()) {
                other.setEnabled(false);
                locked.add(other);
            }
        }
        String outer = isVisible() ? getMessage() : null; // of a call in the middle of which this one was started
        show(text);
        try {
            CompletableFuture<Void> finished = new CompletableFuture<>();
            background.execute(() -> {
                try {
                    call.run();
                    finished.complete(null);
                } catch (Throwable e) {
                    finished.completeExceptionally(e);
                } finally {
                    wake(display);
                }
            });
            dispatchUntil(finished, display);
            finished.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof Error) {
                throw (Error) e.getCause();
            }
            throw (E) e.getCause(); // or an unchecked one
        } finally {
            locked.stream().filter(other -> !other.isDisposed()).forEach(other -> other.setEnabled(true));
            if (!shell.isDisposed()) {
                if (outer == null) {
                    hide();
                } else {
                    show(outer);
                }
            }
        }
    }

    private void wake(Display display) {
        if (!display.isDisposed()) {
            display.wake();
        }
    }

    private void dispatchUntil(CompletableFuture<Void> finished, Display display) {
        while (!finished.isDone() && !display.isDisposed()) {
            try {
                if (!display.readAndDispatch()) {
                    display.sleep();
                }
            } catch (RuntimeException e) {
                // a stray timer must not unlock the windows while the call is still going on
                log.warn("An event failed while waiting", e);
            }
        }
    }
}
