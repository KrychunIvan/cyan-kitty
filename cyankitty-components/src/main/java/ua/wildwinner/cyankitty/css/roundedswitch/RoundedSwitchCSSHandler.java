package ua.wildwinner.cyankitty.css.roundedswitch;

import org.eclipse.e4.ui.css.core.dom.properties.ICSSPropertyHandler;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.nebula.widgets.roundedswitch.RoundedSwitch;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;

import java.util.HashSet;
import java.util.Set;

public class RoundedSwitchCSSHandler extends AbstractCSSPropertySWTHandler implements ICSSPropertyHandler {
    private static final String CHECKED_ENABLED = "checked-enabled";
    private static final String UNCHECKED_ENABLED = "unchecked-enabled";
    private static final String CHECKED_DISABLED = "checked-disabled";
    private static final String UNCHECKED_DISABLED = "unchecked-disabled";

    private static Set<String> availableNames = new HashSet<String>() {{
        add(CHECKED_ENABLED);
        add(UNCHECKED_ENABLED);
        add(CHECKED_DISABLED);
        add(UNCHECKED_DISABLED);
    }};

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) throws Exception {
        if (!(control instanceof RoundedSwitch || availableNames.contains(property))) {
            return;
        }

        RoundedSwitch roundedSwitch = (RoundedSwitch) control;
        if (value.getCssValueType() == CSSValue.CSS_PRIMITIVE_VALUE) {
            singleColorInput(engine, value, property, roundedSwitch);
        } else if (value.getCssValueType() == CSSValue.CSS_VALUE_LIST) {
            Color[] colors = parseColorList((CSSValueList) value, control.getDisplay());
            setColors(roundedSwitch, property, colors[0], colors[1], colors[2]);
        }
    }

    private Color[] parseColorList(CSSValueList list, Display display) {
        Color[] colors = new Color[3];
        for (int i = 0; i < list.getLength() && i < 3; i++) {
            CSSValue item = list.item(i);
            if (item.getCssValueType() == CSSValue.CSS_PRIMITIVE_VALUE) {
                short primType = ((CSSPrimitiveValue) item).getPrimitiveType();
                switch (primType) {
                    case CSSPrimitiveValue.CSS_IDENT:
                    case CSSPrimitiveValue.CSS_STRING:
                    case CSSPrimitiveValue.CSS_RGBCOLOR:
                        colors[i] = CSSSWTColorHelper.getSWTColor(item, display);
                        break;
                }
            }
        }
        return colors;
    }

    private void singleColorInput(CSSEngine engine, CSSValue value, String property, RoundedSwitch button) throws Exception {
        Color newColor = (Color) engine.convert(value, Color.class, button.getDisplay());
        setColors(button, property, null, newColor, newColor);
    }

    private void setColors(RoundedSwitch button, String property, Color backgroundColor, Color borderColor, Color circleColor) {
        switch (property) {
            case CHECKED_ENABLED:
                button.setBackgroundColorCheckedEnabled(backgroundColor);
                button.setBorderColorCheckedEnabled(borderColor);
                button.setCircleColorCheckedEnabled(circleColor);
                break;
            case UNCHECKED_ENABLED:
                button.setBackgroundColorUncheckedEnabled(backgroundColor);
                button.setBorderColorUncheckedEnabled(borderColor);
                button.setCircleColorUncheckedEnabled(circleColor);
                break;
            case CHECKED_DISABLED:
                button.setBackgroundColorCheckedDisabled(backgroundColor);
                button.setBorderColorCheckedDisabled(borderColor);
                button.setCircleColorCheckedDisabled(circleColor);
                break;
            case UNCHECKED_DISABLED:
                button.setBackgroundColorUncheckedDisabled(backgroundColor);
                button.setBorderColorUncheckedDisabled(borderColor);
                button.setCircleColorUncheckedDisabled(circleColor);
                break;
        }
    }

    @Override
    protected String retrieveCSSProperty(Control control, String s, String s1, CSSEngine cssEngine) throws Exception {
        return null;
    }
}
