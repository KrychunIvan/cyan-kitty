package ua.wildwinner.cyankitty.css.card;

import org.eclipse.e4.ui.css.core.dom.properties.ICSSPropertyHandler;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import ua.wildwinner.cyankitty.card.Card;

/** The frame of a card; fill, padding and fonts are those of any container. */
public class CardCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (!(control instanceof Card)) {
            return;
        }
        Card<?> card = (Card<?>) control;
        switch (property.toLowerCase()) {
            case "border-color":
                card.setBorder(CSSSWTColorHelper.getSWTColor(value, card.getDisplay()), card.getBorderWidth(), card.getBorderRadius());
                break;
            case "border-width":
                card.setBorder(card.getBorderColor(), pixels(value), card.getBorderRadius());
                break;
            case "border-radius":
                card.setBorder(card.getBorderColor(), card.getBorderWidth(), pixels(value));
                break;
            case "min-width":
                card.setMinSize(pixels(value), card.getMinSize().y);
                break;
            case "min-height":
                card.setMinSize(card.getMinSize().x, pixels(value));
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
