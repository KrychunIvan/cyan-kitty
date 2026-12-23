package ua.wildwinner.cyankitty;

import org.eclipse.jface.viewers.ColumnLayoutData;
import org.eclipse.jface.viewers.ColumnPixelData;
import org.eclipse.jface.viewers.ColumnWeightData;
import org.eclipse.jface.viewers.TableLayout;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.ControlListener;
import org.eclipse.swt.widgets.*;

import java.util.ArrayList;
import java.util.List;

public class AutoResizeTableLayout extends TableLayout implements ControlListener {

    private Composite table;
    private List<ColumnLayoutData> columns = new ArrayList<>();
    private boolean autosizing = false;

    public AutoResizeTableLayout(Composite table) {
        assert table instanceof Table || table instanceof Tree;
        this.table = table;
        table.addControlListener(this);
    }

    public void resetAutosizing() {
        this.autosizing = false;
    }

    public void addColumnData(ColumnLayoutData data) {
        columns.add(data);
        super.addColumnData(data);
    }

    public void controlMoved(ControlEvent e) {
    }

    public void controlResized(ControlEvent e) {
        if (autosizing) {
            return;
        }
        autosizing = true;
        try {
            autoSizeColumns();
        } finally {
            autosizing = false;
        }
    }

    private Item[] getColumns() {
        if (table instanceof Table) {
            return ((Table) table).getColumns();
        } else {
            return ((Tree) table).getColumns();
        }
    }

    private void autoSizeColumns() {
        int width = table.getClientArea().width;
        if (width <= 1) {
            return;
        }

        Item[] tableColumns = getColumns();
        int size = Math.min(columns.size(), tableColumns.length);
        int[] widths = new int[size];
        int fixedWidth = 0;
        int numberOfWeightColumns = 0;
        int totalWeight = 0;

        // First calc space occupied by fixed columns.
        for (int i = 0; i < size; i++) {
            ColumnLayoutData col = columns.get(i);
            if (col instanceof ColumnPixelData) {
                int pixels = ((ColumnPixelData) col).width;
                widths[i] = pixels;
                fixedWidth += pixels;
            } else if (col instanceof ColumnWeightData) {
                ColumnWeightData cw = (ColumnWeightData) col;
                numberOfWeightColumns++;
                totalWeight += cw.weight;
            } else {
                throw new IllegalStateException("Unknown column layout data");
            }
        }

        // Do we have columns that have a weight?
        if (numberOfWeightColumns > 0) {
            // Now, distribute the rest
            // to the columns with weight.
            int rest = width - fixedWidth;
            int totalDistributed = 0;
            for (int i = 0; i < size; i++) {
                ColumnLayoutData col = columns.get(i);
                if (col instanceof ColumnWeightData) {
                    ColumnWeightData cw = (ColumnWeightData) col;
                    int weight = cw.weight;
                    int pixels = Math.max(totalWeight == 0 ? 0 : weight * rest / totalWeight, cw.minimumWidth);
                    totalDistributed += pixels;
                    widths[i] = pixels;
                }
            }

            // Distribute any remaining pixels
            // to columns with weight.
            int diff = rest - totalDistributed;
            for (int i = 0; diff > 0; i++) {
                if (i == size) {
                    i = 0;
                }
                ColumnLayoutData col = columns.get(i);
                if (col instanceof ColumnWeightData) {
                    ++widths[i];
                    --diff;
                }
            }
        }

        for (int i = 0; i < size; i++) {
            if (getWidth(tableColumns[i]) != widths[i]) {
                setWidth(tableColumns[i], widths[i]);
            }
        }
    }

    private int getWidth(Item item) {
        if (item instanceof TreeColumn) {
            return ((TreeColumn)item).getWidth();
        } else {
            return ((TableColumn)item).getWidth();
        }
    }

    private void setWidth(Item item, int width) {
        if (item instanceof TreeColumn) {
            ((TreeColumn)item).setWidth(width);
        } else {
            ((TableColumn)item).setWidth(width);
        }
    }
}