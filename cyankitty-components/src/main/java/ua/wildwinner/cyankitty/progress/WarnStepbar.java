package ua.wildwinner.cyankitty.progress;

import org.eclipse.nebula.widgets.stepbar.Stepbar;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A {@link Stepbar} that can mark a step as "passed, but something was found there". Nebula ticks every step before the
 * current one, so a step walked past without resolving what it reported would read as done. Its own error state is for
 * the current step only and is lost as soon as the flow moves on.
 * <p>
 * The last step is never ticked, so a flow ends with one like "Done".
 * <p>
 * The mark is a triangle painted over the circle of the step, so the places are counted here once more.
 * <p>
 * In CSS: "color" of what is done, "unselected-color", "text-color", "warning-color", the font.
 */
public class WarnStepbar extends Stepbar {

    // the private constants of Nebula, the circles cannot be made larger
    private static final int CIRCLE_DIAMETER = 24;
    private static final int VERTICAL_SPACE = 14;
    private static final int SPACING = 4;

    private final Set<Integer> warned = new LinkedHashSet<>();
    private Color warningColor;

    /** @param style {@link SWT#NONE} or {@link SWT#BOTTOM} for the names under the circles */
    public WarnStepbar(Composite parent, int style) {
        super(parent, style);
        addListener(SWT.Paint, e -> paintWarnings(e.gc)); // after the one of Nebula
        Styles.apply(this);
    }

    public void setWarningColor(Color warningColor) {
        checkWidget();
        this.warningColor = warningColor;
        redraw();
    }

    /** @param index of the step, from 0; stays until {@link #clearWarnings()} */
    public void warnStep(int index) {
        checkWidget();
        if (warned.add(index)) {
            redraw();
        }
    }

    public Set<Integer> getWarnedSteps() {
        return new LinkedHashSet<>(warned);
    }

    public void clearWarnings() {
        checkWidget();
        if (!warned.isEmpty()) {
            warned.clear();
            redraw();
        }
    }

    private void paintWarnings(GC gc) {
        List<String> steps = getSteps();
        if (warned.isEmpty() || steps.size() < 2) {
            return;
        }
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON); // measured as Nebula does
        gc.setFont(getFont());
        List<Integer> widths = new ArrayList<>();
        for (String step : steps) {
            widths.add(gc.textExtent(step, SWT.DRAW_TRANSPARENT).x);
        }
        int count = steps.size();
        int left = Math.max(SPACING, widths.get(0) / 2);
        int right = Math.max(SPACING, widths.get(count - 1) / 2);
        int line = (getSize().x - left - right - count * CIRCLE_DIAMETER) / (count - 1);
        int y = (getStyle() & SWT.BOTTOM) != 0 ? SPACING : SPACING + CIRCLE_DIAMETER / 2 + VERTICAL_SPACE;
        for (int index : warned) {
            if (index >= 0 && index < count) {
                paintWarning(gc, new Point(left + index * (CIRCLE_DIAMETER + line), y));
            }
        }
    }

    private void paintWarning(GC gc, Point circle) {
        int x = circle.x;
        int y = circle.y;
        gc.setBackground(getBackground());
        gc.fillOval(x - 1, y - 1, CIRCLE_DIAMETER + 2, CIRCLE_DIAMETER + 2);
        gc.setBackground(warningColor);
        gc.fillPolygon(new int[]{x + CIRCLE_DIAMETER / 2, y + 1, x + CIRCLE_DIAMETER - 1, y + CIRCLE_DIAMETER - 2,
                x + 1, y + CIRCLE_DIAMETER - 2});
        // an exclamation mark, a bar and a dot, as in the error circle of Nebula
        gc.setBackground(getTextColor());
        gc.fillRectangle(x + CIRCLE_DIAMETER / 2 - 1, y + 9, 2, 7);
        gc.fillRectangle(x + CIRCLE_DIAMETER / 2 - 1, y + 18, 2, 2);
    }
}
