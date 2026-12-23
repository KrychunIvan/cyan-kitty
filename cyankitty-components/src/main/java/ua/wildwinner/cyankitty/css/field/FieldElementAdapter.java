package ua.wildwinner.cyankitty.css.field;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.CompositeElement;
import ua.wildwinner.cyankitty.input.Field;

/** The looks of both states are given to the field at once, so it is not styled again on every tap. */
public class FieldElementAdapter extends CompositeElement {

    public FieldElementAdapter(Field field, CSSEngine engine) {
        super(field, engine);
        addStaticPseudoInstance(Field.FOCUS);
        addStaticPseudoInstance(Field.INVALID);
    }

    /** Subclasses of a program too. */
    @Override
    protected String computeLocalName() {
        return "Field";
    }

    @Override
    public boolean isPseudoInstanceOf(String state) {
        return isStaticPseudoInstance(state) || super.isPseudoInstanceOf(state);
    }
}
