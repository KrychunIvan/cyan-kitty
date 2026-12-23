package ua.wildwinner.cyankitty.notification.internal;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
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
        setShellStyle(SWT.NO_TRIM | SWT.ON_TOP | SWT.NO_FOCUS | SWT.TOOL);
        this.display = display;
    }

    public long getDelayClose() { return delayClose; }
    public void setDelayClose(long ms) { this.delayClose = ms; }

    @Override
    protected void configureShell(Shell shell) {
        super.configureShell(shell);
        shell.setBackgroundMode(SWT.INHERIT_FORCE);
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
        return super.close();
    }

    @Override
    protected void initializeBounds() {
        Point p = getShell().computeSize(Styles.pixels("notification.width"), SWT.DEFAULT);
        getShell().setSize(p.x, p.y);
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
        Point size = shell.getSize();
        shell.setLocation(
            area.x + area.width  - size.x - edge,
            area.y + area.height - size.y - edge - stackOffset
        );
    }
}
