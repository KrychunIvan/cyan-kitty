package ua.wildwinner.cyankitty.css.squarebutton;

import org.eclipse.e4.ui.css.core.dom.IElementProvider;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.w3c.dom.Element;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

public class SquareButtonElementProvider implements IElementProvider {

    @Override
    public Element getElement(Object element, CSSEngine engine) {
        if (element instanceof SquareButton) {
            return new SquareButtonElementAdapter((SquareButton) element, engine);
        }

        return null;
    }

}
