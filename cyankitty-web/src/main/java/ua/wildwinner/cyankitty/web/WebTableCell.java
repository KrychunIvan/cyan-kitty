package ua.wildwinner.cyankitty.web;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.widgets.Display;

import java.io.ByteArrayOutputStream;
import java.util.*;
import java.util.function.ToIntFunction;

/** A cell with a look of its own, as label providers of JFace give it. */
class WebTableCell {

    String text;
    Image image;
    Color background;
    Color foreground;
    Font font;
    StyleRange[] ranges;

    /** @param numbers what the page knows an image by */
    Object toPage(ToIntFunction<Image> numbers) {
        if (image == null && background == null && foreground == null && font == null && ranges == null) {
            return text;
        }
        Map<String, Object> cell = new HashMap<>();
        cell.put("text", text);
        cell.put("back", css(background));
        cell.put("color", css(foreground));
        cell.put("font", font == null ? null : css(font));
        cell.put("image", image == null ? null : numbers.applyAsInt(image));
        cell.put("marks", ranges == null ? null : marks());
        return cell;
    }

    private List<Object> marks() {
        List<Object> marks = new ArrayList<>();
        for (StyleRange range : ranges) {
            Map<String, Object> mark = new HashMap<>();
            mark.put("at", range.start);
            mark.put("length", range.length);
            mark.put("back", css(range.background));
            mark.put("color", css(range.foreground));
            mark.put("line", range.strikeout ? "line-through" : range.underline ? "underline" : null);
            mark.put("bold", (range.fontStyle & SWT.BOLD) != 0);
            mark.put("italic", (range.fontStyle & SWT.ITALIC) != 0);
            marks.add(mark);
        }
        return marks;
    }

    private static String css(Color color) {
        return color == null ? null : String.format(Locale.ROOT, "rgba(%d,%d,%d,%.3f)",
                color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha() / 255.0);
    }

    private static String css(Font font) {
        Map<String, Object> parts = font(font.getFontData()[0], (Display) font.getDevice());
        return parts.get("slant") + " " + parts.get("weight") + " " + parts.get("size") + "px " + parts.get("family");
    }

    static Map<String, Object> font(FontData font, Display display) {
        Map<String, Object> parts = new HashMap<>();
        parts.put("family", "'" + font.getName() + "'");
        parts.put("size", font.getHeight() * display.getDPI().y / 72.0);
        parts.put("weight", (font.getStyle() & SWT.BOLD) != 0 ? "bold" : "normal");
        parts.put("slant", (font.getStyle() & SWT.ITALIC) != 0 ? "italic" : "normal");
        return parts;
    }

    static String url(Image image) {
        ImageLoader loader = new ImageLoader();
        loader.data = new ImageData[]{image.getImageData()};
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        loader.save(png, SWT.IMAGE_PNG);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(png.toByteArray());
    }
}
