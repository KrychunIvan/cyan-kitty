package ua.wildwinner.cyankitty.gallery;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import ua.wildwinner.cyankitty.card.Card;

/** An order as a title, a state and an address. */
class OrderCard extends Card<String[]> {

    private final Label title;
    private final Label state;
    private final Label address;

    OrderCard(Composite parent, String... order) {
        super(parent);
        setLayout(new GridLayout(2, false));
        title = new Label(this, SWT.NONE);
        title.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
        state = new Label(this, SWT.NONE);
        address = new Label(this, SWT.NONE);
        address.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false, 2, 1));
        props.setValue(order);
    }

    @Override
    protected void render(String[] order) {
        setText(title, order[0]);
        setText(state, order[1]);
        setText(address, order[2]);
    }
}
