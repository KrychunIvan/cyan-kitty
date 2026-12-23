package ua.wildwinner.cyankitty.input;

import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.swt.widgets.Composite;

/** Chooses one object of many. Labels, order, filters and listeners are those of any viewer of JFace. */
public class DropDownViewer<T> extends TableViewer {

    private final DropDown dropDown;

    public DropDownViewer(Composite parent) {
        this(new DropDown(parent));
    }

    private DropDownViewer(DropDown dropDown) {
        super(dropDown.getTable());
        this.dropDown = dropDown;
        addSelectionChangedListener(e -> dropDown.redraw());
    }

    public DropDown getDropDown() {
        return dropDown;
    }

    /** Null when nothing is chosen. */
    @SuppressWarnings("unchecked")
    public T getValue() {
        return (T) getStructuredSelection().getFirstElement();
    }

    public void setValue(T value) {
        setSelection(value == null ? StructuredSelection.EMPTY : new StructuredSelection(value));
    }

    public void select(int index) {
        setValue(elementAt(index));
    }

    @SuppressWarnings("unchecked")
    private T elementAt(int index) {
        return (T) getElementAt(index);
    }

    @Override
    protected void internalRefresh(Object element, boolean updateLabels) {
        super.internalRefresh(element, updateLabels);
        dropDown.redraw();
    }
}
