package ua.wildwinner.cyankitty.css.squarebutton;

import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.CompositeElement;
import org.eclipse.swt.widgets.Composite;

public class SquareButtonElementAdapter extends CompositeElement {
    public SquareButtonElementAdapter(Composite composite, CSSEngine engine) {
        super(composite, engine);
        for (String state : SquareButtonCSSHandler.STATES) {
            addStaticPseudoInstance(state);
        }
    }

    /** :empty, without a text. */
    @Override
    public boolean isPseudoInstanceOf(String state) {
        if ("empty".equals(state)) {
            String text = ((SquareButton) getNativeWidget()).getText();
            return text == null || text.isEmpty();
        }

        // the parent answers for "disabled" itself, by the present state
        return isStaticPseudoInstance(state) || super.isPseudoInstanceOf(state);
    }
}
