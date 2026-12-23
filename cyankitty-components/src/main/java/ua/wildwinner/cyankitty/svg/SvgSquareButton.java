package ua.wildwinner.cyankitty.svg;

import org.eclipse.nebula.cwt.svg.SvgGraphic;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.PaintEvent;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

import java.lang.reflect.Field;


public class SvgSquareButton extends SquareButton {

    private SvgDescription svgDescription;
    private int defaultFill = -1;

    public SvgSquareButton(Composite parent, int style) {
        super(parent, style);
        addPaintListener(SvgSquareButton.this::paintControl);
    }

    public void setSvgDocument(SvgDescription svgDescription) {
        this.svgDescription = svgDescription;
        initImage();
    }

    private void initImage() {
        if (svgDescription == null) {
            return;
        }
        Image src = new Image(null, svgDescription.getIconSize().x, svgDescription.getIconSize().y);
        ImageData imageData = src.getImageData();
        imageData.transparentPixel = imageData.getPixel(0, 0);
        src.dispose();
        setImage(new Image(null, imageData));
    }

    private int getRgbIntValue(RGB rgb) {
        return ((rgb.red & 0xFF) << 16) |
                ((rgb.green & 0xFF) << 8) |
                ((rgb.blue & 0xFF));
    }

    private void setImageColor(Color color) {
        if (color == null && svgDescription.getColorSupplier() != null) {
            color = svgDescription.getColorSupplier().apply(this);
        }
        Object fill = getPrivateFiledValue(svgDescription.getSvgDocument(), SvgGraphic.class, "fill");
        if (defaultFill == -1) {
            Integer intColor = getPrivateFiledValue(fill, fill.getClass(), Object.class, "color");
            defaultFill = intColor == null ? 0 : intColor;
        }
        setPrivateFiledValue(fill, fill.getClass(), Object.class,
                "color", color != null ? getRgbIntValue(color.getRGB()) : defaultFill);
    }

    @Deprecated
    private static <T> T getPrivateFiledValue(Object parent, Class<?> parentClass, String name) {
        try {
            return (T) getPrivateFiled(parentClass, name).get(parent);
        } catch (IllegalAccessException | NoSuchFieldException e) {
            return null;
        }
    }

    @Deprecated
    private static Field getPrivateFiled(Class<?> parentClass, String name) throws NoSuchFieldException {
        Field field = parentClass.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @Deprecated
    private static <T> void setPrivateFiledValue(Object parent, Class<?> parentClass, Class<?> baseClass, String name, T value) {
        while (parentClass != baseClass) {
            try {
                Field field = getPrivateFiled(parentClass, name);
                field.setAccessible(true);
                field.set(parent, value);
                field.setAccessible(false);
                return;
            } catch (IllegalAccessException | NoSuchFieldException | IllegalArgumentException e) {
                parentClass = parentClass.getSuperclass();
            }
        }
    }

    @Deprecated
    private static <T> T getPrivateFiledValue(Object parent, Class<?> parentClass, Class<?> baseClass, String name) {
        while (parentClass != baseClass) {
            try {
                T t = (T) getPrivateFiled(parentClass, name).get(parent);
                return t;
            } catch (IllegalAccessException | NoSuchFieldException | IllegalArgumentException e) {
                parentClass = parentClass.getSuperclass();
            }
        }
        return null;
    }

    private void paintControl(PaintEvent e) {
        if (image == null || svgDescription.getSvgDocument() == null) {
            return;
        }
        e.gc.setAntialias(SWT.ON);
        setImageColor(!isEnabled() ? inactiveFontColor : null);
        Point svgSize = svgDescription.getSize();

        double scale = Math.min((double) svgDescription.getIconSize().x / svgSize.x,
                (double) svgDescription.getIconSize().y / svgSize.y);
        int scaledWidth = (int) (svgDescription.getSize().x * scale);
        int scaledHeight = (int) (svgDescription.getSize().y * scale);

        int shiftX = (svgDescription.getIconSize().x - scaledWidth) / 2;
        int shiftY = (svgDescription.getIconSize().y - scaledHeight) / 2;

        Point imagePosition = imagePosition(e.gc);

        svgDescription.getSvgDocument().apply(e.gc, new Rectangle(
                imagePosition.x + shiftX, imagePosition.y + shiftY, scaledWidth, scaledHeight));
    }
}
