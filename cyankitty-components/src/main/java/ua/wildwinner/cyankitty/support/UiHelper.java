package ua.wildwinner.cyankitty.support;

import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontMetrics;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Control;

public final class UiHelper {
    private UiHelper() {
    }

    public static Point getTextSize(Control parent, Font font, String text) {
        GC gc = new GC(parent);
        gc.setFont(font);
        Point size = gc.textExtent(text);
        gc.dispose();

        return size;
    }

    public static int predictTextWidth(Control parent, Font font, String text) {
        GC gc = new GC(parent);
        gc.setFont(font);
        FontMetrics fontMetrics = gc.getFontMetrics();
        gc.dispose();

        return text.length() * fontMetrics.getAverageCharWidth();
    }
}
