package ua.wildwinner.cyankitty.notification.internal;

import ua.wildwinner.cyankitty.support.WindowShadow;
import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Base notification popup using SWT components with auto-close scheduling.
 */
public abstract class AbstractNotificationPopup extends Window {

    private static final Logger log = LoggerFactory.getLogger(AbstractNotificationPopup.class);

    protected final int edge = Styles.pixels("margin");

    protected final Display display;

    private long delayClose = 0L;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "NotifPopup-Closer");
        t.setDaemon(true);
        return t;
    });
    private ScheduledFuture<?> closeFuture;

    protected AbstractNotificationPopup(Display display) {
        super(new Shell(display));
        setShellStyle(SWT.NO_TRIM | SWT.ON_TOP | SWT.NO_FOCUS);
        this.display = display;
    }

    public long getDelayClose() { return delayClose; }
    public void setDelayClose(long ms) { this.delayClose = ms; }

    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);
        shell.setBackground(Styles.color("color.card"));
        shell.setBackgroundMode(SWT.INHERIT_FORCE);
        WindowShadow.add(shell, SWT.RIGHT); // the stripe on the left is coloured
    }

    @Override
    public int open() {
        Shell shell = getShell();
        if (shell == null || shell.isDisposed()) { create(); shell = getShell(); }
        constrainShellSize();
        shell.setVisible(true);
        scheduleAutoClose();
        return OK;
    }

    @Override
    public boolean close() {
        cancelClose();
        scheduler.shutdownNow();
        boolean closed = super.close();
        getParentShell().dispose(); // made for this popup alone
        return closed;
    }

    @Override
    protected void initializeBounds() {
        getShell().pack(); // the texts hold the width; asked for one, FormLayout forgets the margins and cuts the last line
    }

    protected void scheduleAutoClose() {
        if (delayClose <= 0) return;
        cancelClose();
        closeFuture = scheduler.schedule(() -> display.asyncExec(this::closeFade), delayClose, TimeUnit.MILLISECONDS);
    }

    private void cancelClose() {
        if (closeFuture != null) { closeFuture.cancel(false); closeFuture = null; }
    }

    public void closeFade() {
        display.asyncExec(() -> {
            Shell s = getShell();
            if (s != null && !s.isDisposed()) s.close();
        });
    }

    protected void placeShell(Shell shell, int stackOffset) {
        Rectangle area = display.getPrimaryMonitor().getClientArea();
        shell.setLocation(area.x + area.width - shell.getSize().x - edge, area.y + Styles.pixels("notification.top") + stackOffset);
    }
}
