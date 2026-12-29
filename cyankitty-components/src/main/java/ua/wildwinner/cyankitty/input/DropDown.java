package ua.wildwinner.cyankitty.input;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.theme.Styles;

/** A list to choose one from, with rows as high as a finger; the native one is too low. See {@link DropDownViewer}. */
public class DropDown extends Picker {

    private static final int MAX_ROWS = 8;

    private final Shell list;
    private final Table table;

    public DropDown(Composite parent) {
        super(parent);
        list = super.newPopup();
        list.setLayout(new FillLayout());
        table = new Table(list, SWT.SINGLE | SWT.FULL_SELECTION | SWT.V_SCROLL | SWT.BORDER);
        new TableColumn(table, SWT.NONE);
        table.addListener(SWT.Resize, e -> table.getColumn(0).setWidth(table.getClientArea().width));
        table.addListener(SWT.MeasureItem, e -> e.height = Styles.pixels("row"));
        table.addListener(SWT.EraseItem, e -> {
            if ((e.detail & SWT.SELECTED) != 0) {
                e.gc.setBackground(Styles.color("color.selected"));
                e.gc.fillRectangle(0, e.y, table.getClientArea().width, e.height);
                e.gc.setForeground(Styles.color("color.on-selected"));
                e.detail &= ~(SWT.SELECTED | SWT.HOT | SWT.FOCUSED);
            }
        });
        table.addListener(SWT.Selection, e -> selected());
        table.addListener(SWT.DefaultSelection, e -> close());
        table.addListener(SWT.MouseUp, e -> close());
    }

    Table getTable() {
        return table;
    }

    @Override
    public String getText() {
        return table == null || table.getSelectionCount() == 0 ? "" : table.getSelection()[0].getText();
    }

    /** The choice of the user is an event of the field, not of the window of the list. */
    private void selected() {
        redraw();
        notifyListeners(SWT.Selection, new Event());
    }

    @Override
    Shell newPopup() {
        return list;
    }

    @Override
    void fill(Shell popup) {
        Styles.apply(popup);
        int rows = Math.max(1, Math.min(MAX_ROWS, table.getItemCount()));
        popup.setSize(getParent().getSize().x, rows * table.getItemHeight() + 2 * table.getBorderWidth());
        popup.layout();
        table.showSelection();
    }

    /** Whole rows. */
    @Override
    void shrink(Shell popup, int height) {
        int border = 2 * table.getBorderWidth();
        popup.setSize(popup.getSize().x, Math.max(1, (height - border) / table.getItemHeight()) * table.getItemHeight() + border);
        popup.layout();
        table.showSelection();
    }
}
