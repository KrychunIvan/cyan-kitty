package ua.wildwinner.cyankitty.photobutton;

import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.graphics.RGB;

/**
 * A photo made ready for one place: scaled to cover it, corners rounded, faded or darkened. Done once,
 * so that painting is a plain copy. Touches no SWT handles, any thread will do.
 */
final class Photo {

    private final ImageData source;
    private final int[] argb;

    Photo(ImageData source) {
        this.source = source;
        argb = read();
    }

    /**
     * @param radii of the corners: top left, top right, bottom right, bottom left
     * @param opacity from 0 to 1
     * @param shade how dark the top becomes, from 0 to 1; fades to nothing at the bottom
     */
    ImageData fit(int width, int height, int[] radii, double opacity, double shade, boolean grayscale) {
        ImageData result = new ImageData(width, height, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        result.alphaData = new byte[width * height];
        double step = Math.min((double) source.width / width, (double) source.height / height);
        double left = (source.width - step * width) / 2;
        double top = (source.height - step * height) / 2;
        int[] line = new int[width];
        for (int y = 0; y < height; y++) {
            double light = 1 - shade * (1 - (double) y / height);
            for (int x = 0; x < width; x++) {
                int color = average(left + (x + 0.5) * step, top + (y + 0.5) * step, Math.max(1, step));
                int red = color >> 16 & 0xFF;
                int green = color >> 8 & 0xFF;
                int blue = color & 0xFF;
                if (grayscale) {
                    red = green = blue = (int) (0.2126 * red + 0.7152 * green + 0.0722 * blue);
                }
                line[x] = (int) (red * light) << 16 | (int) (green * light) << 8 | (int) (blue * light);
                result.alphaData[y * width + x] = (byte) Math.round(
                        (color >>> 24) * opacity * corner(x, y, width, height, radii));
            }
            result.setPixels(0, y, width, line, 0);
        }
        return result;
    }

    /** The mean colour of a square of the source, its edge pixels taken in part. */
    private int average(double x, double y, double size) {
        double fromX = Math.max(0, x - size / 2);
        double toX = Math.min(source.width, x + size / 2);
        double fromY = Math.max(0, y - size / 2);
        double toY = Math.min(source.height, y + size / 2);
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        for (int row = (int) fromY; row < toY; row++) {
            double rowWeight = Math.min(row + 1, toY) - Math.max(row, fromY);
            for (int column = (int) fromX; column < toX; column++) {
                int color = argb[row * source.width + column];
                double weight = rowWeight * (Math.min(column + 1, toX) - Math.max(column, fromX)) * (color >>> 24);
                alpha += weight;
                red += weight * (color >> 16 & 0xFF);
                green += weight * (color >> 8 & 0xFF);
                blue += weight * (color & 0xFF);
            }
        }
        if (alpha == 0) {
            return 0;
        }
        return (int) Math.round(alpha / ((toX - fromX) * (toY - fromY))) << 24
                | (int) Math.round(red / alpha) << 16 | (int) Math.round(green / alpha) << 8 | (int) Math.round(blue / alpha);
    }

    /** How much of the pixel is inside the rounded shape, 0 to 1. */
    private double corner(int x, int y, int width, int height, int[] radii) {
        boolean right = x >= width / 2;
        boolean bottom = y >= height / 2;
        int radius = radii[bottom ? right ? 2 : 3 : right ? 1 : 0];
        double dx = radius - (right ? width - x - 0.5 : x + 0.5);
        double dy = radius - (bottom ? height - y - 0.5 : y + 0.5);
        return dx <= 0 || dy <= 0 ? 1 : Math.max(0, Math.min(1, radius - Math.hypot(dx, dy) + 0.5));
    }

    private int[] read() {
        int[] pixels = new int[source.width * source.height];
        PaletteData palette = source.palette;
        for (int y = 0; y < source.height; y++) {
            source.getPixels(0, y, source.width, pixels, y * source.width);
        }
        ImageData mask = source.maskData == null ? null : source.getTransparencyMask();
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int alpha = source.alphaData != null ? source.alphaData[i] & 0xFF
                    : source.alpha != -1 ? source.alpha
                    : source.transparentPixel != -1 ? pixel == source.transparentPixel ? 0 : 255
                    : mask != null && mask.getPixel(i % source.width, i / source.width) == 0 ? 0 : 255;
            int rgb;
            if (palette.isDirect) {
                rgb = channel(pixel & palette.redMask, palette.redShift) << 16
                        | channel(pixel & palette.greenMask, palette.greenShift) << 8
                        | channel(pixel & palette.blueMask, palette.blueShift);
            } else {
                RGB color = palette.colors[pixel];
                rgb = color.red << 16 | color.green << 8 | color.blue;
            }
            pixels[i] = alpha << 24 | rgb;
        }
        return pixels;
    }

    private int channel(int masked, int shift) {
        return shift < 0 ? masked >>> -shift : masked << shift;
    }
}
