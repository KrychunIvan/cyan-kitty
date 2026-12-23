package ua.wildwinner.cyankitty.css.field;

import org.eclipse.e4.ui.css.core.dom.properties.ICSSPropertyHandler;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;
import ua.wildwinner.cyankitty.input.Field;

/** The frame of a field. Only its border differs by state. */
public class FieldCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (!(control instanceof Field)) {
            return;
        }
        Field field = (Field) control;
        String state = pseudo == null ? "" : pseudo;
        switch (property.toLowerCase()) {
            case "caption-width":
                field.setCaptionWidth(pixels(value),
                        ((CSSPrimitiveValue) value).getPrimitiveType() == CSSPrimitiveValue.CSS_PERCENTAGE);
                break;
            case "border-color":
                field.setBorderColor(state, CSSSWTColorHelper.getSWTColor(value, field.getDisplay()));
                break;
            case "border-width":
                field.setBorderWidth(state, pixels(value));
                break;
            case "border-radius":
                field.setBorderRadius(pixels(value));
                break;
            case "min-height":
                field.setMinHeight(pixels(value));
                break;
            case "gap":
                field.setGap(pixels(value));
                break;
            case "padding":
                CSSValueList list = value instanceof CSSValueList ? (CSSValueList) value : null;
                field.setPadding(pixels(list == null ? value : list.item(1)), pixels(list == null ? value : list.item(0)));
                break;
        }
    }

    /** A zero comes without a unit. */
    private int pixels(CSSValue value) {
        CSSPrimitiveValue primitive = (CSSPrimitiveValue) value;

        return Math.round(primitive.getFloatValue(primitive.getPrimitiveType()));
    }

    @Override
    protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine) {
        return null;
    }
}
