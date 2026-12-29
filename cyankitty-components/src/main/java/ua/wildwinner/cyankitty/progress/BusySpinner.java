package ua.wildwinner.cyankitty.progress;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.theme.Styles;

/**
 * A turning arc. It keeps its frames itself while it is on the screen and repaints nothing around it; show and hide it
 * with {@code setVisible}.
 * <p>
 * In CSS: "color" of the arc, "track-color" of the ring under it, "diameter". It has no background of its own, that of the
 * parent goes on under it, a picture too.
 */
public class BusySpinner extends Canvas {

    private static final int FRAME_MS = 40;
    private static final int STEP_DEGREES = 12;
    private static final int ARC_DEGREES = 90;
    /** Of the diameter. */
    private static final int THICKNESS_SHARE = 9;

    private final Runnable frame = this::advance;
    private Color trackColor;
    private int diameter;
    private int angle;
    private boolean turning;

    public BusySpinner(Composite parent) {
        super(parent, SWT.DOUBLE_BUFFERED);
        addListener(SWT.Paint, e -> {
            Point place = getLocation();
            parent.drawBackground(e.gc, 0, 0, getSize().x, getSize().y, place.x, place.y);
            drawFrame(e.gc, 0, 0);
            turn();
        });
        Styles.apply(this);
    }

    public int getDiameter() {
        return diameter;
    }

    public void setDiameter(int diameter) {
        this.diameter = diameter;
        redraw();
    }

    public void setTrackColor(Color trackColor) {
        this.trackColor = trackColor;
        redraw();
    }

    /** The first paint starts it, a hidden one stops by itself. */
    private void turn() {
        if (!turning) {
            turning = true;
            getDisplay().timerExec(FRAME_MS, frame);
        }
    }

    private void advance() {
        turning = false;
        if (isDisposed() || !isVisible()) {
            return;
        }
        angle = (angle + STEP_DEGREES) % 360;
        redraw();
        turn();
    }

    /** The current frame at a place of another picture: a snapshot under the spinner shows it where it was. */
    public void drawFrame(GC gc, int x, int y) {
        prepare(gc);
        gc.setForeground(trackColor);
        drawArc(gc, x, y, 0, 360);
        gc.setForeground(getForeground());
        drawArc(gc, x, y, angle, ARC_DEGREES);
    }

    /** Finished, in place of the arc: a whole ring and a tick inside. */
    public void drawDone(GC gc, int x, int y, Color color) {
        prepare(gc);
        gc.setLineJoin(SWT.JOIN_ROUND);
        gc.setForeground(color);
        drawArc(gc, x, y, 0, 360);
        int d = diameter;
        gc.drawPolyline(new int[]{x + d * 3 / 10, y + d / 2, x + d * 9 / 20, y + d * 13 / 20, x + d * 7 / 10, y + d * 7 / 20});
    }

    private void prepare(GC gc) {
        gc.setAntialias(SWT.ON);
        gc.setLineWidth(getThickness());
        gc.setLineCap(SWT.CAP_ROUND);
    }

    private void drawArc(GC gc, int x, int y, int start, int degrees) {
        int inset = getThickness() / 2;
        int size = diameter - getThickness();
        gc.drawArc(x + inset, y + inset, size, size, start, degrees);
    }

    private int getThickness() {
        return Math.max(2, diameter / THICKNESS_SHARE);
    }

    @Override
    public Point computeSize(int widthHint, int heightHint, boolean changed) {
        return new Point(diameter, diameter);
    }
}
