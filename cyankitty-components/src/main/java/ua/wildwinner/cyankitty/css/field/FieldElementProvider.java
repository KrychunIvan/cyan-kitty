package ua.wildwinner.cyankitty.css.field;

import org.eclipse.e4.ui.css.core.dom.IElementProvider;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.w3c.dom.Element;
import ua.wildwinner.cyankitty.input.Field;

public class FieldElementProvider implements IElementProvider {

    @Override
    public Element getElement(Object element, CSSEngine engine) {
        return element instanceof Field ? new FieldElementAdapter((Field) element, engine) : null;
    }
}
