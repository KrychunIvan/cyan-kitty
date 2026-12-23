package ua.wildwinner.cyankitty.css;

import org.eclipse.e4.ui.css.core.dom.properties.css2.CSS2FontProperties;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.helpers.CSSSWTFontHelper;
import org.eclipse.e4.ui.css.swt.helpers.SWTElementHelpers;
import org.eclipse.e4.ui.css.swt.properties.css2.CSSPropertyFontSWTHandler;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSValue;

/**
 * The Eclipse one sets the font once for every state and stops the painting of the control each time, that took
 * most of the time of styling. A control has one font, so fonts of states are left out.
 */
public class FontCSSHandler extends CSSPropertyFontSWTHandler {

    @Override
    public boolean applyCSSProperty(Object element, String property, CSSValue value, String pseudo, CSSEngine engine)
            throws Exception {

        return pseudo != null || super.applyCSSProperty(element, property, value, null, engine);
    }

    @Override
    public void onAllCSSPropertiesApplyed(Object element, CSSEngine engine, String pseudo) throws Exception {
        if (pseudo != null) {
            return;
        }
        Control control = SWTElementHelpers.getControl(element);
        if (control == null || control instanceof CTabFolder) {
            super.onAllCSSPropertiesApplyed(element, engine);
            return;
        }
        CSS2FontProperties properties = CSSSWTFontHelper.getCSS2FontProperties(control, engine.getCSSElementContext(control));
        if (properties != null) {
            CSSSWTFontHelper.setFont(control, (Font) engine.convert(properties, Font.class, control));
        }
    }
}
