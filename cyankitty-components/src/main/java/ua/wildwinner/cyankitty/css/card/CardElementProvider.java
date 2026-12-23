package ua.wildwinner.cyankitty.css.card;

import org.eclipse.e4.ui.css.core.dom.IElementProvider;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.w3c.dom.Element;
import ua.wildwinner.cyankitty.card.Card;

public class CardElementProvider implements IElementProvider {

    @Override
    public Element getElement(Object element, CSSEngine engine) {
        return element instanceof Card ? new CardElementAdapter((Card<?>) element, engine) : null;
    }
}
