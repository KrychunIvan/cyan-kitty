package ua.wildwinner.cyankitty.css.photobutton;

import ua.wildwinner.cyankitty.photobutton.PhotoButton;
import org.eclipse.e4.ui.css.core.dom.properties.ICSSPropertyHandler;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;

/**
 * What a photo button has over a plain one.
 * <pre>
 * photo: share of the width, share of the height, shade behind a name, opacity when disabled, colour of a name over it
 * note: fill and font colour of the label on a photo, colour of a warning, font family
 * badge: fill, font colour, font family, font size, space at the sides, border
 * </pre>
 */
public class PhotoButtonCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (!(control instanceof PhotoButton) || pseudo != null) {
            return;
        }
        PhotoButton button = (PhotoButton) control;
        switch (property.toLowerCase()) {
            case "min-font-size":
                button.setMinFontSize((int) number(value));
                break;
            case "photo":
                button.setPhotoStyle(number(item(value, 0)) / 100, number(item(value, 1)) / 100,
                        number(item(value, 2)), number(item(value, 3)), color(value, 4, button));
                break;
            case "note":
                button.setNoteStyle(color(value, 0, button), color(value, 1, button), color(value, 2, button), text(item(value, 3)));
                break;
            case "badge":
                button.setBadgeStyle(color(value, 0, button), color(value, 1, button), text(item(value, 2)),
                        (int) number(item(value, 3)), (int) number(item(value, 4)), (int) number(item(value, 5)));
                break;
        }
    }

    private CSSPrimitiveValue item(CSSValue list, int index) {
        return (CSSPrimitiveValue) ((CSSValueList) list).item(index);
    }

    private Color color(CSSValue list, int index, PhotoButton button) {
        return CSSSWTColorHelper.getSWTColor(item(list, index), button.getDisplay());
    }

    private double number(CSSValue value) {
        CSSPrimitiveValue primitive = (CSSPrimitiveValue) value;

        return primitive.getFloatValue(primitive.getPrimitiveType());
    }

    private String text(CSSPrimitiveValue value) {
        return value.getStringValue();
    }

    @Override
    protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine) {
        return null;
    }
}
