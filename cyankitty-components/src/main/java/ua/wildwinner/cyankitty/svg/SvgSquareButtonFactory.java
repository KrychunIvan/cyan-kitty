package ua.wildwinner.cyankitty.svg;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.swt.graphics.Point;

import java.util.function.Consumer;
import java.util.function.Supplier;

public interface SvgSquareButtonFactory {

    Supplier<SvgSquareButton> construct();

    default SvgSquareButtonFactory modify(Consumer<SvgSquareButton> modify) {
        return () -> () -> {
            SvgSquareButton button = construct().get();
            modify.accept(button);

            return button;
        };
    }

    default SvgSquareButton create(String text) {
        SvgSquareButton button = construct().get();
        button.setText(text);

        return button;
    }

    default SvgSquareButton create(String text, SvgDescription svgDescription) {
        SvgSquareButton button = construct().get();
        button.setText(text);
        button.setSvgDocument(svgDescription);

        return button;
    }

    default SvgSquareButton create(String text, String icon, Point iconSize) {
        SvgDocument svg = SvgDocument.load(getClass().getResourceAsStream("/icons/" + icon + ".svg"));
        SvgDescription svgDescription = SvgDescription.builder()
                .svgDocument(svg)
                .iconSize(iconSize)
                .build();

        return create(text, svgDescription);
    }

    default SvgSquareButton create(String text, String icon) {
        int size = Styles.pixels("icon");

        return create(text, icon, new Point(size, size));
    }

    default SvgSquareButton create(String icon, Point iconSize) {
        return create(null, icon, iconSize);
    }
}
