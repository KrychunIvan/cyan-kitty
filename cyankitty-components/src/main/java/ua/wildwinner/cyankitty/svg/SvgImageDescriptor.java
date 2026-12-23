package ua.wildwinner.cyankitty.svg;

import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;

/**
 * ImageDescriptor that renders an SVG from SvgDescription into a raster image
 * with true alpha transparency. Uses dual-pass rendering (white + black background)
 * to compute per-pixel alpha, correctly handling anti-aliased edges.
 */
public class SvgImageDescriptor extends ImageDescriptor {

    private final SvgDescription svgDescription;

    public SvgImageDescriptor(SvgDescription svgDescription) {
        this.svgDescription = svgDescription;
    }

    @Override
    public ImageData getImageData() {
        Point iconSize = svgDescription.getIconSize();
        if (iconSize == null) {
            iconSize = svgDescription.getSize();
        }

        Point svgSize = svgDescription.getSize();
        double scale = Math.min((double) iconSize.x / svgSize.x,
                (double) iconSize.y / svgSize.y);
        int scaledWidth = (int) (svgSize.x * scale);
        int scaledHeight = (int) (svgSize.y * scale);
        int shiftX = (iconSize.x - scaledWidth) / 2;
        int shiftY = (iconSize.y - scaledHeight) / 2;
        Rectangle svgBounds = new Rectangle(shiftX, shiftY, scaledWidth, scaledHeight);

        ImageData onWhite = renderOnBackground(iconSize, svgBounds, SWT.COLOR_WHITE);
        ImageData onBlack = renderOnBackground(iconSize, svgBounds, SWT.COLOR_BLACK);

        return computeAlpha(onWhite, onBlack);
    }

    /** All of one colour. */
    public ImageData getImageData(RGB color) {
        ImageData data = getImageData();
        int pixel = data.palette.getPixel(color);
        for (int y = 0; y < data.height; y++) {
            for (int x = 0; x < data.width; x++) {
                data.setPixel(x, y, pixel); // how much of it is in the alpha
            }
        }

        return data;
    }

    private ImageData renderOnBackground(Point size, Rectangle svgBounds, int bgColor) {
        Image image = new Image(null, size.x, size.y);
        GC gc = new GC(image);
        try {
            gc.setAntialias(SWT.ON);
            gc.setBackground(gc.getDevice().getSystemColor(bgColor));
            gc.fillRectangle(0, 0, size.x, size.y);
            svgDescription.getSvgDocument().apply(gc, svgBounds);
            return image.getImageData();
        } finally {
            gc.dispose();
            image.dispose();
        }
    }

    /**
     * Computes true alpha from two renders:
     * - On white bg: Rw = R*a + 255*(1-a)
     * - On black bg: Rb = R*a
     * Therefore: a = 255 - (Rw - Rb), and R = Rb / a (when a > 0)
     */
    private ImageData computeAlpha(ImageData white, ImageData black) {
        byte[] alphaData = new byte[white.width * white.height];

        for (int y = 0; y < white.height; y++) {
            for (int x = 0; x < white.width; x++) {
                RGB rgbW = white.palette.getRGB(white.getPixel(x, y));
                RGB rgbB = black.palette.getRGB(black.getPixel(x, y));

                int aR = 255 - (rgbW.red - rgbB.red);
                int aG = 255 - (rgbW.green - rgbB.green);
                int aB = 255 - (rgbW.blue - rgbB.blue);
                int alpha = Math.max(aR, Math.max(aG, aB));
                alpha = Math.max(0, Math.min(255, alpha));

                alphaData[y * white.width + x] = (byte) alpha;

                if (alpha > 0) {
                    // recover original color from premultiplied value
                    int r = Math.min(255, rgbB.red * 255 / alpha);
                    int g = Math.min(255, rgbB.green * 255 / alpha);
                    int b = Math.min(255, rgbB.blue * 255 / alpha);
                    black.setPixel(x, y, black.palette.getPixel(new RGB(r, g, b)));
                }
            }
        }
        black.alphaData = alphaData;
        return black;
    }

    public SvgDescription getSvgDescription() {
        return svgDescription;
    }

    public static SvgImageDescriptor of(SvgDescription svgDescription) {
        return new SvgImageDescriptor(svgDescription);
    }
}
