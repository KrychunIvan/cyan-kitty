package ua.wildwinner.cyankitty.css.squarebutton;

import ua.wildwinner.cyankitty.tiles.Tile;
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
 * What a tile has over a button.
 * <pre>
 * photo: share of the width, share of the height, shade behind a name, opacity when disabled, colour of a name over it
 * note: fill and font colour of the label on a photo, colour of a warning, font family
 * badge: fill, font colour, font family, font size, space at the sides, border
 * </pre>
 */
public class TileCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (!(control instanceof Tile) || pseudo != null) {
            return;
        }
        Tile tile = (Tile) control;
        switch (property.toLowerCase()) {
            case "min-font-size":
                tile.setMinFontSize((int) number(value));
                break;
            case "photo":
                tile.setPhotoStyle(number(item(value, 0)) / 100, number(item(value, 1)) / 100,
                        number(item(value, 2)), number(item(value, 3)), color(value, 4, tile));
                break;
            case "note":
                tile.setNoteStyle(color(value, 0, tile), color(value, 1, tile), color(value, 2, tile), text(item(value, 3)));
                break;
            case "badge":
                tile.setBadgeStyle(color(value, 0, tile), color(value, 1, tile), text(item(value, 2)),
                        (int) number(item(value, 3)), (int) number(item(value, 4)), (int) number(item(value, 5)));
                break;
        }
    }

    private CSSPrimitiveValue item(CSSValue list, int index) {
        return (CSSPrimitiveValue) ((CSSValueList) list).item(index);
    }

    private Color color(CSSValue list, int index, Tile tile) {
        return CSSSWTColorHelper.getSWTColor(item(list, index), tile.getDisplay());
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
