package ua.wildwinner.cyankitty.css.roundedswitch;

import org.eclipse.e4.ui.css.core.dom.IElementProvider;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.nebula.widgets.roundedswitch.RoundedSwitch;
import org.w3c.dom.Element;

public class RoundedSwitchElementProvider implements IElementProvider {
    @Override
    public Element getElement(Object element, CSSEngine engine) {
        if (element instanceof RoundedSwitch) {
            return new RoundedSwitchElementAdapter((RoundedSwitch) element, engine);
        }

        return null;
    }
}
