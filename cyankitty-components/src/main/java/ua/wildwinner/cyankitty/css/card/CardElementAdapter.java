package ua.wildwinner.cyankitty.css.card;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.CompositeElement;
import ua.wildwinner.cyankitty.card.Card;

public class CardElementAdapter extends CompositeElement {

    public CardElementAdapter(Card<?> card, CSSEngine engine) {
        super(card, engine);
    }

    /** Cards are subclasses, their names mean nothing to the sheet of the library. */
    @Override
    protected String computeLocalName() {
        return "Card";
    }

    @Override
    public boolean isPseudoInstanceOf(String state) {
        Card<?> card = (Card<?>) getNativeWidget();
        switch (state) {
            case "checked":
                return card.selected.getValue();
            case "active":
                return card.isPressed();
            case "disabled":
                return !card.isEnabled();
            default:
                return super.isPseudoInstanceOf(state);
        }
    }
}
