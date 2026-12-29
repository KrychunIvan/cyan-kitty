package ua.wildwinner.cyankitty.css.squarebutton;

import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import org.eclipse.e4.ui.css.core.dom.properties.ICSSPropertyHandler2;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.e4.ui.css.swt.helpers.SWTElementHelpers;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Colours of a state are written in either way:
 * <pre>
 * SquareButton { background-color: #top #bottom #border #font; clicked-color: #top #bottom #border #font; }
 * SquareButton:active { background-color: #fill; color: #font; }
 * </pre>
 * While a sheet says nothing about states in the second way, the button darkens itself, as it always did.
 * <pre>
 * badge: fill, font colour, font family, font size, space at the sides, border
 * </pre>
 */
public class SquareButtonCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler2 {

    private static final String COLORS = SquareButtonCSSHandler.class.getName();
    private static final String REST = "";
    private static final String HOVER = "hover";
    private static final String FOCUS = "focus";
    private static final String ACTIVE = "active";
    private static final String CHECKED = "checked";
    private static final String DISABLED = "disabled";
    static final String[] STATES = {HOVER, FOCUS, ACTIVE, CHECKED, DISABLED};
    /** Written with a property of its own, so meant even when it equals the rest. */
    private static final String EXPLICIT = "!";

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine)
            throws Exception {

        if (!(control instanceof SquareButton)) {
            return;
        }

        SquareButton button = (SquareButton) control;
        String state = pseudo == null ? REST : pseudo;

        switch (property.toLowerCase()) {
            case "background":
            case "background-color":
                Color[] colors = parseColors(value, button.getDisplay());
                put(button, state, colors[0], value instanceof CSSValueList ? colors[1] : colors[0], colors[2], colors[3]);
                break;
            case "color":
                put(button, state, null, null, null, parseColors(value, button.getDisplay())[0]);
                break;
            case "border-color":
                put(button, state, null, null, parseColors(value, button.getDisplay())[0], null);
                break;
            default:
                if (pseudo == null) {
                    applyForAllStates(button, property.toLowerCase(), value);
                } else if (state.equals(DISABLED) && property.equalsIgnoreCase("border-width")) {
                    button.setDisabledBorderWidth(pixels(value));
                }
        }
    }

    private void applyForAllStates(SquareButton button, String property, CSSValue value) {
        switch (property) {
            case "selection-color":
                put(button, EXPLICIT + FOCUS, parseColors(value, button.getDisplay()));
                break;
            case "clicked-color":
                put(button, EXPLICIT + ACTIVE, parseColors(value, button.getDisplay()));
                break;
            case "hover-color":
                put(button, EXPLICIT + HOVER, parseColors(value, button.getDisplay()));
                break;
            case "inactive-color":
                put(button, EXPLICIT + DISABLED, parseColors(value, button.getDisplay()));
                break;
            case "border-radius":
                button.setBorderRadius(pixels(value));
                break;
            case "border-width":
                button.setBorderWidth(pixels(value));
                break;
            case "outline-width":
                button.setOutline(pixels(value), button.getOutlineOffset());
                break;
            case "outline-offset":
                button.setOutline(button.getOutlineWidth(), pixels(value));
                break;
            case "padding":
                boolean list = value instanceof CSSValueList;
                button.setInnerMarginHeight(pixels(list ? ((CSSValueList) value).item(0) : value));
                button.setInnerMarginWidth(pixels(list ? ((CSSValueList) value).item(1) : value));
                break;
            case "gap":
                button.setImagePadding(pixels(value));
                break;
            case "min-width":
                button.setMinSize(pixels(value), button.getMinSize().y);
                break;
            case "min-height":
                button.setMinSize(button.getMinSize().x, pixels(value));
                break;
            case "badge":
                CSSValueList badge = (CSSValueList) value;
                button.setBadgeStyle(CSSSWTColorHelper.getSWTColor(badge.item(0), button.getDisplay()),
                        CSSSWTColorHelper.getSWTColor(badge.item(1), button.getDisplay()), ((CSSPrimitiveValue) badge.item(2)).getStringValue(),
                        pixels(badge.item(3)), pixels(badge.item(4)), pixels(badge.item(5)));
                break;
        }
    }

    /** The order of properties in a sheet must not matter, so the colours are set together at the end. */
    @Override
    public void onAllCSSPropertiesApplyed(Object element, CSSEngine engine, String pseudo) {
        Control control = SWTElementHelpers.getControl(element);
        if (pseudo != null || !(control instanceof SquareButton) || control.getData(COLORS) == null) {
            return;
        }
        SquareButton button = (SquareButton) control;
        Map<String, Color[]> states = getColors(button);
        button.setData(COLORS, null);

        Color[] rest = states.getOrDefault(REST, new Color[4]);
        button.setDefaultColors(rest[0], rest[1], rest[2], rest[3]);
        boolean statesAreWritten = Arrays.stream(STATES)
                .anyMatch(state -> states.containsKey(state) && !Arrays.equals(states.get(state), rest));
        for (String state : STATES) {
            if (statesAreWritten) {
                setColors(button, state, states.getOrDefault(state, rest));
            }
            if (states.containsKey(EXPLICIT + state)) {
                setColors(button, state, states.get(EXPLICIT + state));
            }
        }
        button.refreshColors();
    }

    private void setColors(SquareButton button, String state, Color[] colors) {
        switch (state) {
            case HOVER:
                button.setHoverColors(colors[0], colors[1], colors[2], colors[3]);
                break;
            case FOCUS:
                button.setSelectedColors(colors[0], colors[1], colors[2], colors[3]);
                break;
            case ACTIVE:
                button.setClickedColors(colors[0], colors[1], colors[2], colors[3]);
                break;
            case CHECKED:
                button.setCheckedColors(colors[0], colors[1], colors[2], colors[3]);
                break;
            case DISABLED:
                button.setInactiveColors(colors[0], colors[1], colors[2], colors[3]);
                break;
        }
    }

    private void put(SquareButton button, String state, Color... colors) {
        Color[] known = getColors(button).computeIfAbsent(state, key -> new Color[4]);
        for (int i = 0; i < known.length; i++) {
            known[i] = colors[i] == null ? known[i] : colors[i];
        }
    }

    private Map<String, Color[]> getColors(SquareButton button) {
        Map<String, Color[]> colors = (Map<String, Color[]>) button.getData(COLORS);
        if (colors == null) {
            colors = new HashMap<>();
            button.setData(COLORS, colors);
        }

        return colors;
    }

    private Color[] parseColors(CSSValue value, Display display) {
        Color[] colors = new Color[4];
        if (value.getCssValueType() != CSSValue.CSS_VALUE_LIST) {
            colors[0] = CSSSWTColorHelper.getSWTColor(value, display);
            return colors;
        }
        CSSValueList list = (CSSValueList) value;
        for (int i = 0; i < list.getLength() && i < 4; i++) {
            colors[i] = CSSSWTColorHelper.getSWTColor(list.item(i), display);
        }

        return colors;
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
