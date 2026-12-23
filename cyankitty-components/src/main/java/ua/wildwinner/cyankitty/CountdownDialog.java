package ua.wildwinner.cyankitty;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.*;

public class CountdownDialog extends Dialog {
    private final int totalSeconds;
    private final Runnable onTimeout;
    private volatile boolean cancelled = false;
    private volatile int remaining;
    private Label dymamic;

    // Customizable texts (defaults preserve original behavior)
    private String shellTitle = "Автовыполнение через таймер";
    private String messageText = "Через указанное время будет выполнено действие.\nНажмите «Отменить», чтобы прервать.";
    private String cancelText = "Отменить";

    private final Runnable tickTask = this::tick;

    public CountdownDialog(Shell parentShell, int seconds, Runnable onTimeout) {
        super(parentShell);
        this.totalSeconds = Math.max(1, seconds);
        this.onTimeout = onTimeout != null ? onTimeout : () -> {
        };
        setShellStyle(SWT.CLOSE | SWT.TITLE | SWT.APPLICATION_MODAL);
    }

    public CountdownDialog setShellTitle(String shellTitle) {
        this.shellTitle = shellTitle;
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
    protected Control createDialogArea(Composite parent) {
        Composite area = (Composite) super.createDialogArea(parent);
        Composite root = new Composite(area, SWT.NONE);
        root.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        root.setLayout(new GridLayout(1, false));

        Label title = new Label(root, SWT.WRAP);
        title.setText(messageText);
        title.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));

        dymamic = new Label(root, SWT.BOLD);
        dymamic.setText("Осталось: —");
        dymamic.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, true, true));

        getShell().addListener(SWT.Dispose, ev -> cancelTimer());

        return area;
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent) {
        Button cancelBtn = createButton(parent, IDialogConstants.CANCEL_ID, cancelText, true);
        cancelBtn.addListener(SWT.Selection, e -> {
            cancelled = true;
            cancelTimer();
            close();
        });
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        newShell.setText(shellTitle);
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

        dymamic.setText("Осталось: " + remaining + " сек.");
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
        } catch (Throwable ignore) {
        }
    }

}
