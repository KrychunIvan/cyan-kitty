package ua.wildwinner.cyankitty.dialog;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;

import java.text.MessageFormat;

/** Does something by itself when the time is out, unless it is cancelled. */
public class CountdownDialog extends FormDialog {
    private final int totalSeconds;
    private final Runnable onTimeout;
    private volatile boolean cancelled = false;
    private volatile int remaining;
    private Label dymamic;

    private String messageText = text("countdown-message");
    private String cancelText = text("cancel");

    private final Runnable tickTask = this::tick;

    public CountdownDialog(Shell parentShell, int seconds, Runnable onTimeout) {
        super(parentShell);
        this.totalSeconds = Math.max(1, seconds);
        this.onTimeout = onTimeout != null ? onTimeout : () -> {
        };
        setTitle(text("countdown"));
    }

    public CountdownDialog setShellTitle(String shellTitle) {
        setTitle(shellTitle);
        return this;
    }

    public CountdownDialog setMessageText(String messageText) {
        this.messageText = messageText;
        return this;
    }

    public CountdownDialog setCancelText(String cancelText) {
        this.cancelText = cancelText;
        return this;
    }

    @Override
    protected void createInputs(Composite area) {
        createText(area, messageText);
        dymamic = createHeading(area, remainingText(totalSeconds));
        getShell().addListener(SWT.Dispose, ev -> cancelTimer());
    }

    @Override
    protected void createFooterButtons(Composite footer) {
        createFooterButton(footer, IDialogConstants.CANCEL_ID, cancelText, true);
    }

    @Override
    protected void cancelPressed() {
        cancelled = true;
        cancelTimer();
        super.cancelPressed();
    }

    private String remainingText(int seconds) {
        return MessageFormat.format(text("countdown-left"), seconds);
    }

    @Override
    protected void okPressed() {
    }

    @Override
    protected void initializeBounds() {
        super.initializeBounds();
        remaining = totalSeconds;
        Shell shell = getShell();
        if (shell != null && !shell.isDisposed()) {
            shell.getDisplay().timerExec(0, tickTask);
        }
    }

    private void tick() {
        Shell shell = getShell();
        if (shell == null || shell.isDisposed() || cancelled) {
            cancelTimer();
            return;
        }

        if (dymamic == null || dymamic.isDisposed()) {
            cancelTimer();
            return;
        }

        dymamic.setText(remainingText(remaining));
        dymamic.getParent().layout();

        if (remaining-- <= 0) {
            safeRun(onTimeout);
            setReturnCode(Window.OK);
            close();
            return;
        }
        shell.getDisplay().timerExec(1000, tickTask);
    }

    private void cancelTimer() {
        Display d = getShell() != null ? getShell().getDisplay() : Display.getCurrent();
        if (d != null) {
            d.timerExec(-1, tickTask);
        }
    }

    private void safeRun(Runnable r) {
        try {
            r.run();
        } catch (Throwable e) {
            Messages.handleException(messageText, e);
        }
    }

}
