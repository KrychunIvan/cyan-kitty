package ua.wildwinner.cyankitty.svg;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

import java.util.HashMap;
import java.util.Map;

/** The icon has its own colours, or the one of {@link SvgDescription#getColorSupplier}, or of the text when disabled. */
public class SvgSquareButton extends SquareButton {

    private SvgDescription svgDescription;
    /** In its own colours. */
    private Image icon;
    /** Drawn in one colour. */
    private final Map<RGB, Image> colored = new HashMap<>();

    public SvgSquareButton(Composite parent, int style) {
        super(parent, style);
        addListener(SWT.Dispose, e -> disposeIcons());
    }

    public void setSvgDocument(SvgDescription svgDescription) {
        disposeIcons();
        this.svgDescription = svgDescription;
        icon = svgDescription == null ? null : new Image(getDisplay(), new SvgImageDescriptor(svgDescription).getImageData());
        setImage(icon);
    }

    private void disposeIcons() {
        if (icon != null) {
            icon.dispose();
        }
        colored.values().forEach(Image::dispose);
        colored.clear();
    }

    @Override
    protected Image getPaintedImage() {
        Color color = image == icon ? getIconColor() : null; // the program may set an image of its own

        return color == null || icon == null ? image : colored.computeIfAbsent(color.getRGB(), this::paintIcon);
    }

    private Color getIconColor() {
        if (!isEnabled()) {
            return inactiveFontColor;
        }

        return svgDescription == null || svgDescription.getColorSupplier() == null ? null : svgDescription.getColorSupplier().apply(this);
    }

    private Image paintIcon(RGB color) {
        return new Image(getDisplay(), new SvgImageDescriptor(svgDescription).getImageData(color));
    }
}
