package ua.wildwinner.cyankitty.support;

import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.RGB;

public final class ColorsHelper {
    private ColorsHelper() {
    }

    public static RGB getRgbFromInt(int value) {
        return new RGB((value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF);
    }

    public static int getColorIntValue(Color color) {
        return getRgbIntValue(color.getRGB());
    }

    public static int getRgbIntValue(RGB rgb) {
        return ((255 & 0xFF) << 24) |
                ((rgb.red & 0xFF) << 16) |
                ((rgb.green & 0xFF) << 8) |
                ((rgb.blue & 0xFF) << 0);
    }
}
