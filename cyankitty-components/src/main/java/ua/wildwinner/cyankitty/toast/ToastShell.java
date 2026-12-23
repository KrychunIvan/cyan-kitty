package ua.wildwinner.cyankitty.toast;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Toast shell UI component: white box with icon, text, shadow, rounded corners.
 */
public class ToastShell {
    private static final Logger log = LoggerFactory.getLogger(ToastShell.class);
    private static final int FADE_OUT_STEP = 8;
    private static final int FADE_TIMER = 50;

    private final int shadowBlur = Styles.pixels("toast.shadow");
    private final int shadowOffset = Styles.pixels("toast.shadow.offset");
    private final int cornerRadius = Styles.pixels("radius");
    private final int iconSize = Styles.pixels("toast.icon");
    private final int gap = Styles.pixels("gap");
    private final Toast toast;
    private final Runnable onClosedCallback;
    private final Shell shell;
    private final AtomicBoolean isDisposed = new AtomicBoolean(false);
    private final Font font;

    private static int toastCount = 0;

    public ToastShell(Toast toast, Runnable onClosedCallback, Font font) {
        this.toast = toast;
        this.onClosedCallback = onClosedCallback;
        this.font = font;

        Display display = Display.getDefault();
        if (display == null) {
            throw new IllegalStateException("Display is not available");
        }

        // SWT.NO_FOCUS + setVisible(true) (never open()/forceFocus below): a notification must not
        // steal keyboard focus. A focusless ON_TOP shell that grabs focus leaves the host with no
        // focused control, so global KeyDown filters (e.g. arm's keybinding dispatcher) receive
        // nothing and every shortcut goes dead for the toast's whole lifetime.
        shell = new Shell(display, SWT.NO_TRIM | SWT.DOUBLE_BUFFERED | SWT.ON_TOP | SWT.NO_FOCUS);
        shell.setBackgroundMode(SWT.INHERIT_FORCE);

        GridLayout gl = new GridLayout(2, false);
        gl.marginWidth = shadowBlur + gap;
        gl.marginHeight = shadowBlur + gap;
        gl.horizontalSpacing = gap;
        shell.setLayout(gl);

        Image icon = loadSystemIcon(toast.getType(), display);
        if (icon != null) {
            Label iconLabel = new Label(shell, SWT.NONE);
            Image scaledIcon = scaleImage(icon, iconSize, iconSize, display);
            iconLabel.setImage(scaledIcon);
            iconLabel.addDisposeListener(e -> {
                if (!scaledIcon.isDisposed()) scaledIcon.dispose();
            });

            GridData gd = new GridData(SWT.CENTER, SWT.CENTER, false, false);
            gd.widthHint = iconSize;
            gd.heightHint = iconSize;
            iconLabel.setLayoutData(gd);
            iconLabel.setBackground(Styles.color("color.card"));
        }

        Label textLabel = new Label(shell, SWT.WRAP);
        textLabel.setText(toast.getMessage());
        if (font != null) {
            textLabel.setFont(font);
        } else {
            textLabel.setFont(Styles.font("font", "text.body"));
        }

        GridData gdText = new GridData(SWT.FILL, SWT.CENTER, true, true);
        textLabel.setLayoutData(gdText);
        textLabel.setBackground(Styles.color("color.card"));
        textLabel.setForeground(Styles.color("color.text"));

        shell.pack();
        Point location = calculatePosition(shell.getSize());
        shell.setLocation(location);

        Point shellSize = shell.getSize();
        final Image backgroundCapture = new Image(display, shellSize.x, shellSize.y);
        GC screenGC = new GC(display);
        screenGC.copyArea(backgroundCapture, location.x, location.y);
        screenGC.dispose();

        shell.addListener(SWT.Paint, e -> {
            GC gc = e.gc;
            gc.setAntialias(SWT.ON);

            int w = shell.getClientArea().width;
            int h = shell.getClientArea().height;

            gc.drawImage(backgroundCapture, 0, 0);
            gc.setBackground(Styles.color("color.text"));

            for (int i = 0; i < shadowBlur; i++) {
                int alpha = (int) ((double) Styles.pixels("toast.shadow.alpha") * (shadowBlur - i) / shadowBlur);
                gc.setAlpha(alpha);
                gc.fillRoundRectangle(
                        i,
                        i + shadowOffset,
                        w - i * 2,
                        h - i * 2 - shadowOffset,
                        cornerRadius + (shadowBlur - i) / 2,
                        cornerRadius + (shadowBlur - i) / 2
                );
            }

            gc.setAlpha(255);
            gc.setBackground(Styles.color("color.card"));
            gc.fillRoundRectangle(
                    shadowBlur,
                    shadowBlur,
                    w - shadowBlur * 2,
                    h - shadowBlur * 2,
                    cornerRadius,
                    cornerRadius
            );
        });

        shell.addDisposeListener(e -> {
            if (!backgroundCapture.isDisposed()) {
                backgroundCapture.dispose();
            }
        });

        shell.addListener(SWT.MouseDown, ev -> hideAndDispose());

        shell.setVisible(true);

        toastCount++;
    }

    private Point calculatePosition(Point shellSize) {
        Rectangle area = shell.getDisplay().getPrimaryMonitor().getClientArea();
        int x = (area.width - shellSize.x) / 2;
        int y = Styles.pixels("toast.top") + toastCount * (shellSize.y + gap);
        return new Point(x, y);
    }

    private Image loadSystemIcon(ToastType type, Display display) {
        try {
            switch (type) {
                case INFO:
                    return display.getSystemImage(SWT.ICON_INFORMATION);
                case WARNING:
                    return display.getSystemImage(SWT.ICON_WARNING);
                case ERROR:
                    return display.getSystemImage(SWT.ICON_ERROR);
                default:
                    return null;
            }
        } catch (Exception e) {
            log.warn("Error loading system icon for toast type {}: {}", type, e.getMessage());
            return null;
        }
    }

    private Image scaleImage(Image source, int width, int height, Display display) {
        ImageData data = source.getImageData();
        ImageData scaled = data.scaledTo(width, height);
        return new Image(display, scaled);
    }

    public synchronized void fadeOut() {
        if (isDisposed.get() || shell == null || shell.isDisposed()) {
            return;
        }

        Display display = Display.getDefault();
        if (display == null || display.isDisposed()) {
            hideAndDispose();
            return;
        }

        display.asyncExec(() -> {
            if (isDisposed.get() || shell == null || shell.isDisposed()) {
                return;
            }

            Runnable fadeRunnable = new Runnable() {
                @Override
                public void run() {
                    try {
                        if (shell == null || shell.isDisposed()) {
                            return;
                        }

                        int currentAlpha = shell.getAlpha();
                        currentAlpha -= FADE_OUT_STEP;

                        if (currentAlpha <= 0) {
                            shell.setAlpha(0);
                            disposeShellAndNotify();
                            return;
                        }

                        shell.setAlpha(currentAlpha);
                        Display currentDisplay = Display.getDefault();
                        if (currentDisplay != null && !currentDisplay.isDisposed()) {
                            currentDisplay.timerExec(FADE_TIMER, this);
                        } else {
                            disposeShellAndNotify();
                        }
                    } catch (Exception e) {
                        log.error("Error during fade-out animation", e);
                        try {
                            disposeShellAndNotify();
                        } catch (Exception e2) {
                            log.error("Error disposing shell after fade animation exception", e2);
                        }
                    }
                }
            };

            Display currentDisplay = Display.getDefault();
            if (currentDisplay != null && !currentDisplay.isDisposed()) {
                currentDisplay.timerExec(FADE_TIMER, fadeRunnable);
            }
        });
    }

    public synchronized void hideAndDispose() {
        if (isDisposed.getAndSet(true)) {
            return;
        }

        try {
            Display display = Display.getDefault();
            if (display != null && !display.isDisposed() && Thread.currentThread() != display.getThread()) {
                display.asyncExec(() -> {
                    try {
                        if (shell != null && !shell.isDisposed()) {
                            shell.setVisible(false);
                            shell.dispose();
                            toastCount--;
                            log.trace("Toast shell disposed (remaining: {})", toastCount);
                        }
                    } catch (Exception e) {
                        log.error("Error disposing toast shell", e);
                    } finally {
                        invokeClosedCallback();
                    }
                });
            } else {
                if (shell != null && !shell.isDisposed()) {
                    shell.setVisible(false);
                    shell.dispose();
                    toastCount--;
                    log.trace("Toast shell disposed (remaining: {})", toastCount);
                }
                invokeClosedCallback();
            }
        } catch (Exception e) {
            log.error("Error disposing toast shell", e);
            invokeClosedCallback();
        }
    }

    private void invokeClosedCallback() {
        try {
            if (onClosedCallback != null) {
                onClosedCallback.run();
            }
        } catch (Exception e) {
            log.error("Error invoking toast closed callback", e);
        }
    }

    private void disposeShellAndNotify() {
        try {
            if (shell != null && !shell.isDisposed()) {
                shell.dispose();
                toastCount--;
                log.trace("Toast shell disposed after fade-out (remaining: {})", toastCount);
            }
        } catch (Exception e) {
            log.error("Error disposing toast shell after fade-out", e);
        } finally {
            invokeClosedCallback();
        }
    }

    public boolean isDisposed() {
        return isDisposed.get() || (shell != null && shell.isDisposed());
    }
}
