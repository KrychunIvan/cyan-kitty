package ua.wildwinner.cyankitty.toast;

import ua.wildwinner.cyankitty.support.LayeredWindow;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgImageDescriptor;
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Toast shell UI component: white box with icon, text, shadow, rounded corners. One picture, the labels
 * under it hold the places and the text.
 */
public class ToastShell {
    private static final Logger log = LoggerFactory.getLogger(ToastShell.class);
    private static final int FADE_OUT_STEP = 8;
    private static final int FADE_TIMER = 50;

    private final int blur = Styles.pixels("toast.shadow");
    private final int offset = Styles.pixels("toast.shadow.offset");
    /** Around the box, for the shadow. */
    private final int edge = blur + offset;
    private final int iconSize = Styles.pixels("toast.icon");
    private final int gap = Styles.pixels("gap");
    private final Toast toast;
    private final Runnable onClosedCallback;
    private final Shell shell;
    private final AtomicBoolean isDisposed = new AtomicBoolean(false);
    private final Label text;
    private final LayeredWindow window;
    private int alpha = 255;

    private static final List<Shell> shown = new ArrayList<>();

    public ToastShell(Toast toast, Runnable onClosedCallback, Font font) {
        this.toast = toast;
        this.onClosedCallback = onClosedCallback;

        Display display = Display.getDefault();
        if (display == null) {
            throw new IllegalStateException("Display is not available");
        }

        // SWT.NO_FOCUS + setVisible(true) (never open()/forceFocus below): a notification must not
        // steal keyboard focus. A focusless ON_TOP shell that grabs focus leaves the host with no
        // focused control, so global KeyDown filters (e.g. arm's keybinding dispatcher) receive
        // nothing and every shortcut goes dead for the toast's whole lifetime.
        shell = new Shell(display, SWT.NO_TRIM | SWT.DOUBLE_BUFFERED | SWT.ON_TOP | SWT.NO_FOCUS);
        shell.setBackground(Styles.color("color.card"));

        GridLayout gl = new GridLayout(2, false);
        gl.marginWidth = edge + Styles.pixels("toast.side");
        gl.marginHeight = edge + gap;
        gl.horizontalSpacing = Styles.pixels("toast.icon.gap");
        shell.setLayout(gl);

        Label sign = label();
        Image image = toast.getIcon() == null ? sign(toast.getType()) : new Image(display, toast.getIcon().getImageData().scaledTo(iconSize, iconSize));
        sign.setImage(image);
        sign.addDisposeListener(e -> image.dispose());
        sign.setLayoutData(new GridData(iconSize, iconSize));

        text = label();
        text.setText(toast.getMessage());
        text.setFont(font != null ? font : Styles.font("font", "text.body"));
        text.setForeground(Styles.color("color.text"));
        int room = getMaxWidth() - 2 * Styles.pixels("toast.side") - iconSize - gl.horizontalSpacing;

        TextLayout lines = lines(Math.max(1, room));
        Rectangle size = lines.getBounds();
        lines.dispose();
        GridData place = new GridData(SWT.FILL, SWT.CENTER, true, true);
        place.widthHint = size.width;
        place.heightHint = size.height;
        text.setLayoutData(place);

        shell.pack();
        shell.setSize(shell.getSize().x, Math.max(shell.getSize().y, Styles.pixels("toast.height") + 2 * edge));
        shell.setLocation(calculatePosition(shell.getSize()));
        shown.add(shell);
        shell.addDisposeListener(e -> shown.remove(shell));

        // not when it is pressed: the finger would be lifted over what is under the toast, and press that
        shell.addListener(SWT.MouseUp, ev -> hideAndDispose());
        for (Control child : shell.getChildren()) {
            child.addListener(SWT.MouseUp, ev -> hideAndDispose());
        }

        window = new LayeredWindow(shell, picture(), shell.getSize().x);
        window.show(alpha);
        shell.setVisible(true);
    }

    private Label label() {
        Label label = new Label(shell, SWT.WRAP);
        label.setBackground(Styles.color("color.card"));

        return label;
    }

    /** Between the notifications in the corner and as much on the other side. */
    private int getMaxWidth() {
        int aside = 2 * (Styles.pixels("notification.width") + 2 * Styles.pixels("margin"));

        return Math.min(Styles.pixels("toast.width"), shell.getDisplay().getPrimaryMonitor().getClientArea().width - aside);
    }

    /** The message, broken where it is too long for one line. */
    private TextLayout lines(int width) {
        TextLayout lines = new TextLayout(shell.getDisplay());
        lines.setFont(text.getFont());
        lines.setText(toast.getMessage());
        if (lines.getBounds().width > width) {
            lines.setWidth(width);
        }

        return lines;
    }

    /** That of a notification. */
    private Image sign(ToastType type) {
        String name = type.name().toLowerCase(Locale.ROOT);
        ImageData data = new SvgImageDescriptor(SvgDescription.builder()
                .svgDocument(SvgDocument.load(getClass().getResourceAsStream("/ua/wildwinner/cyankitty/notification/" + name + ".svg")))
                .iconSize(new Point(iconSize, iconSize))
                .build()).getImageData(Styles.color("color.toast." + name).getRGB());

        return new Image(shell.getDisplay(), data);
    }

    /** The box over its shadow. Nothing of the screen is in it: that shows through, as it is at the moment. */
    int[] picture() {
        Point size = shell.getSize();
        Image box = new Image(shell.getDisplay(), size.x, size.y);
        GC gc = new GC(box);
        gc.setAntialias(SWT.ON);
        gc.setBackground(Styles.color("color.card"));
        gc.fillRectangle(0, 0, size.x, size.y);
        for (Control child : shell.getChildren()) {
            Label label = (Label) child;
            Rectangle at = label.getBounds();
            if (label.getImage() != null) {
                gc.drawImage(label.getImage(), at.x, at.y);
            } else {
                TextLayout lines = lines(at.width);
                gc.setForeground(label.getForeground());
                lines.draw(gc, at.x, at.y);
                lines.dispose();
            }
        }
        gc.dispose();
        ImageData data = box.getImageData();
        box.dispose();

        double[] across = blurred(size.x);
        double[] down = blurred(size.y);
        double dark = Styles.pixels("toast.shadow.alpha") / 255.0;
        int radius = Styles.pixels("radius");
        int[] pixels = new int[size.x * size.y];
        for (int y = 0; y < size.y; y++) {
            for (int x = 0; x < size.x; x++) {
                double cover = cover(x + 0.5 - edge, y + 0.5 - edge, size.x - 2 * edge, size.y - 2 * edge, radius);
                double shadow = dark * across[x] * (y < offset ? 0 : down[y - offset]);
                RGB color = data.palette.getRGB(data.getPixel(x, y));
                pixels[y * size.x + x] = (int) Math.round(255 * (cover + shadow * (1 - cover))) << 24
                        | (int) Math.round(color.red * cover) << 16
                        | (int) Math.round(color.green * cover) << 8
                        | (int) Math.round(color.blue * cover);
            }
        }
        return pixels;
    }

    /** How dark the shadow is along one side; a rectangle is blurred in both directions apart. */
    private double[] blurred(int size) {
        double[] result = new double[size];
        for (int i = 0; i < size; i++) {
            result[i] = normal(i + 0.5 - edge) - normal(i + 0.5 - (size - edge));
        }
        return result;
    }

    /** The share of the normal distribution before this place, as near as an eye can tell. */
    private double normal(double place) {
        return 1 / (1 + Math.exp(-1.702 * place / (blur / 2.0)));
    }

    /** How much of a pixel lies in a box with round corners, by the place of its middle. */
    private static double cover(double x, double y, int width, int height, int radius) {
        double aside = Math.max(Math.max(radius - x, x - (width - radius)), 0);
        double above = Math.max(Math.max(radius - y, y - (height - radius)), 0);
        return Math.max(0, Math.min(1, radius - Math.hypot(aside, above) + 0.5));
    }

    /** In the middle on top, the first place that is free. */
    private Point calculatePosition(Point size) {
        Rectangle area = shell.getDisplay().getPrimaryMonitor().getClientArea();
        Rectangle place = new Rectangle(area.x + (area.width - size.x) / 2, area.y + Styles.pixels("toast.top") - edge, size.x, size.y);
        List<Shell> byHeight = new ArrayList<>(shown);
        byHeight.sort(Comparator.comparingInt(other -> other.getLocation().y));
        for (Shell other : byHeight) {
            Rectangle taken = other.getBounds();
            int below = taken.y + taken.height - 2 * edge + gap; // the shadows may meet, the boxes do not
            if (place.y < below && taken.y < place.y + place.height - 2 * edge + gap) {
                place.y = below;
            }
        }
        return new Point(place.x, place.y);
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

                        alpha -= FADE_OUT_STEP;

                        if (alpha <= 0) {
                            disposeShellAndNotify();
                            return;
                        }

                        window.show(alpha);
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
                            log.trace("Toast shell disposed (remaining: {})", shown.size());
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
                    log.trace("Toast shell disposed (remaining: {})", shown.size());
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
                log.trace("Toast shell disposed after fade-out (remaining: {})", shown.size());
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
