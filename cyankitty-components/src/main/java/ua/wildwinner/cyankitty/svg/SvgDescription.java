package ua.wildwinner.cyankitty.svg;

import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.nebula.cwt.svg.SvgFragment;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Point;
import ua.wildwinner.cyankitty.squarebutton.BaseSquareButton;

import java.util.function.Function;


public class SvgDescription {
    private SvgDocument svgDocument;
    private Point iconSize;
    private Function<BaseSquareButton, Color> colorSupplier;

    public static SvgDescriptionBuilder builder() {
        return new SvgDescriptionBuilder();
    }

    public Point getSize() {
        SvgFragment fragment = svgDocument.getFragment();
        if (fragment == null) {
            return iconSize;
        }
        float width = fragment.getWidth();
        float height = fragment.getHeight();
        float[] viewBox = fragment.getViewBox();
        width = Math.max(width, viewBox != null ? viewBox[2] : 0f);
        height = Math.max(height, viewBox != null ? viewBox[3] : 0f);

        return new Point(Math.round(width), Math.round(height));
    }

    public SvgDocument getSvgDocument() {
        return svgDocument;
    }

    public Point getIconSize() {
        return iconSize;
    }

    public Function<BaseSquareButton, Color> getColorSupplier() {
        return colorSupplier;
    }

    public static class SvgDescriptionBuilder {
        private SvgDocument svgDocument;
        private Point iconSize;
        private Function<BaseSquareButton, Color> colorSupplier;

        public SvgDescriptionBuilder svgDocument(SvgDocument svg) {
            this.svgDocument = svg;
            return this;
        }

        public SvgDescriptionBuilder iconSize(Point iconSize) {
            this.iconSize = iconSize;
            return this;
        }

        public SvgDescriptionBuilder colorSupplier(Function<BaseSquareButton, Color> colorSupplier) {
            this.colorSupplier = colorSupplier;
            return this;
        }

        public SvgDescription build() {
            SvgDescription description = new SvgDescription();
            description.svgDocument = svgDocument;
            description.iconSize = iconSize;
            description.colorSupplier = colorSupplier;

            return description;
        }
    }

}
