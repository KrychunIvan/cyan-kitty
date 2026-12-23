package ua.wildwinner.cyankitty.css.progress;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTColorHelper;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import ua.wildwinner.cyankitty.progress.BusySpinner;
import ua.wildwinner.cyankitty.progress.WarnStepbar;

/** What the spinner and the steps have over a plain control. */
public class ProgressCSSHandler extends AbstractCSSPropertySWTHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (pseudo != null) {
            return;
        }
        if (control instanceof BusySpinner) {
            applyToSpinner((BusySpinner) control, property.toLowerCase(), value);
        } else if (control instanceof WarnStepbar) {
            applyToSteps((WarnStepbar) control, property.toLowerCase(), value);
        }
    }

    private void applyToSpinner(BusySpinner spinner, String property, CSSValue value) {
        switch (property) {
            case "track-color":
                spinner.setTrackColor(color(value, spinner));
                break;
            case "diameter":
                CSSPrimitiveValue primitive = (CSSPrimitiveValue) value;
                spinner.setDiameter(Math.round(primitive.getFloatValue(primitive.getPrimitiveType())));
                break;
        }
    }

    private void applyToSteps(WarnStepbar steps, String property, CSSValue value) {
        switch (property) {
            case "unselected-color":
                steps.setUnselectedColor(color(value, steps));
                break;
            case "text-color":
                steps.setTextColor(color(value, steps));
                break;
            case "warning-color":
                steps.setWarningColor(color(value, steps));
                break;
        }
    }

    private Color color(CSSValue value, Control control) {
        return CSSSWTColorHelper.getSWTColor(value, control.getDisplay());
    }

    @Override
    protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine) {
        return null;
    }
}
