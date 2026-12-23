package ua.wildwinner.cyankitty.input;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.jface.viewers.ILabelProvider;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

import java.util.List;
import java.util.Objects;

/** One of a few, all in sight. In CSS a button is of the class "choice", the chosen one is :checked. */
public class RadioButtons<T> extends Composite {

    private T selection;

    public RadioButtons(Composite parent, int columns, List<T> items, ILabelProvider labels) {
        super(parent, SWT.NONE);
        WidgetElement.setCSSClass(this, "row");
        setLayout(new GridLayout(Math.min(columns, Math.max(1, items.size())), true));
        for (T item : items) {
            SquareButton button = new SquareButton(this, SWT.TOGGLE);
            WidgetElement.setCSSClass(button, "choice");
            button.setText(labels.getText(item));
            button.setData(item);
            button.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false));
            button.addListener(SWT.Selection, e -> {
                setSelection(item);
                notifyListeners(SWT.Selection, new Event());
            });
        }
    }

    /** Null when nothing is chosen. */
    public T getSelection() {
        return selection;
    }

    public void setSelection(T item) {
        selection = item;
        for (Control button : getChildren()) {
            ((SquareButton) button).setSelection(Objects.equals(button.getData(), item));
        }
    }
}
