package ua.wildwinner.cyankitty.web;

import org.eclipse.jface.viewers.*;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.dnd.DragSourceListener;
import org.eclipse.swt.dnd.DropTargetListener;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Widget;

import java.util.*;

/**
 * A {@link TableViewer} and a {@link TreeViewer} whose rows are drawn by a {@link WebTable}: the same content providers,
 * label providers, filters, comparators and listeners. It is a tree when its content provider is an
 * {@link ITreeContentProvider}. What concerns the table itself is asked of {@link #getTable}.
 */
public class WebTableViewer extends StructuredViewer {

    private final WebTable<Object> table;
    private int autoExpandLevel;

    public WebTableViewer(Composite parent) {
        table = new WebTable<>(parent);
        table.setChildren(element -> Arrays.asList(getSortedChildren(element)));
        table.setOpens(this::opens);
        table.addSelectionListener(element -> {
            ISelection selection = getSelection();
            updateSelection(selection);
            firePostSelectionChanged(new SelectionChangedEvent(this, selection));
        });
        table.addDoubleTapListener(element -> fireDoubleClick(new DoubleClickEvent(this, getSelection())));
        table.addOpenListener(element -> fireOpen(new OpenEvent(this, getSelection())));
        hookControl(table);
    }

    /** Shows what the label provider of the viewer gives for a column of this number. */
    public WebTableColumn<Object> addColumn(String title) {
        int index = table.getColumnCount();
        return table.addColumn(title, element -> cell(getLabelProvider(), element, index));
    }

    /** A column with a label provider of its own. */
    public WebTableColumn<Object> addColumn(String title, CellLabelProvider labels) {
        int index = table.getColumnCount();
        table.addDisposeListener(e -> labels.dispose());
        return table.addColumn(title, element -> cell(labels, element, index));
    }

    /** For every new input. @param level 0 opens nothing, 2 what lies in the first rows, -1 everything */
    public void setAutoExpandLevel(int level) {
        autoExpandLevel = level;
    }

    public void expandAll() {
        table.expandAll();
    }

    public WebTable<Object> getTable() {
        return table;
    }

    @Override
    public Control getControl() {
        return table;
    }

    /** Without the listener of the base class for clicks on native rows. */
    @Override
    protected void hookControl(Control control) {
        control.addDisposeListener(this::handleDispose);
    }

    /** Not there: the mouse and the finger are heard by the page, SWT does not know of a drag. */
    @Override
    public void addDragSupport(int operations, Transfer[] transferTypes, DragSourceListener listener) {
        throw new UnsupportedOperationException("The rows are in a web page, SWT cannot drag them");
    }

    /** Not there, as {@link #addDragSupport}. */
    @Override
    public void addDropSupport(int operations, Transfer[] transferTypes, DropTargetListener listener) {
        throw new UnsupportedOperationException("The rows are in a web page, SWT cannot drop on them");
    }

    @Override
    protected void assertContentProviderType(IContentProvider provider) {
        if (!(provider instanceof IStructuredContentProvider)) {
            throw new IllegalArgumentException(String.valueOf(provider));
        }
    }

    // ---- rows ----

    @Override
    protected void inputChanged(Object input, Object oldInput) {
        preservingSelection(() -> {
            load();
            List<Object> open = new ArrayList<>();
            if (autoExpandLevel != 0) {
                collect(getSortedChildren(getRoot()), autoExpandLevel - 1, open);
            }
            table.setOpen(open);
        });
    }

    private void collect(Object[] elements, int levels, List<Object> to) {
        if (levels == 0) {
            return;
        }
        for (Object element : elements) {
            if (opens(element)) {
                to.add(element);
                collect(getSortedChildren(element), levels - 1, to);
            }
        }
    }

    private void load() {
        table.setInput(Arrays.asList(getSortedChildren(getRoot())));
    }

    private boolean opens(Object element) {
        return getContentProvider() instanceof ITreeContentProvider
                && ((ITreeContentProvider) getContentProvider()).hasChildren(element)
                && (!hasFilters() || getFilteredChildren(element).length > 0);
    }

    @Override
    protected Object[] getRawChildren(Object parent) {
        if (parent == null || equals(parent, getRoot())) {
            return super.getRawChildren(parent);
        }
        Object[] children = getContentProvider() instanceof ITreeContentProvider
                ? ((ITreeContentProvider) getContentProvider()).getChildren(parent) : null;
        return children == null ? new Object[0] : children;
    }

    @Override
    protected void internalRefresh(Object element) {
        if (getContentProvider() instanceof ITreeContentProvider || element == null || equals(element, getRoot())) {
            load();
        } else {
            table.update(element);
        }
    }

    @Override
    public void update(Object element, String[] properties) {
        if (properties != null && Arrays.stream(properties).anyMatch(property -> needsRefilter(element, property))) {
            refresh();
        } else {
            table.update(element);
        }
    }

    @Override
    public void reveal(Object element) {
        openTo(element);
        table.reveal(element);
    }

    @Override
    protected List<?> getSelectionFromWidget() {
        return table.getSelected();
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    protected void setSelectionToWidget(List elements, boolean reveal) {
        List<Object> chosen = elements == null ? Collections.emptyList() : elements;
        chosen.forEach(this::openTo);
        table.setSelected(chosen, reveal);
    }

    /** What lies in a closed row is brought to light, if the content provider knows the parents. */
    private void openTo(Object element) {
        if (!(getContentProvider() instanceof ITreeContentProvider) || table.indexOf(element) >= 0) {
            return;
        }
        Object parent = ((ITreeContentProvider) getContentProvider()).getParent(element);
        if (parent != null && !equals(parent, getRoot())) {
            openTo(parent);
            table.setExpanded(parent, true);
        }
    }

    // ---- there are no widgets of rows ----

    @Override
    protected Widget doFindInputItem(Object element) {
        return null;
    }

    @Override
    protected Widget doFindItem(Object element) {
        return null;
    }

    @Override
    protected void doUpdateItem(Widget item, Object element, boolean fullMap) {
    }

    // ---- cells ----

    private WebTableCell cell(IBaseLabelProvider labels, Object element, int column) {
        WebTableCell cell = new WebTableCell();
        if (labels instanceof CellLabelProvider) {
            ((CellLabelProvider) labels).update(new Row(element, cell).getCell(column));
        } else {
            if (labels instanceof ITableLabelProvider) {
                cell.text = ((ITableLabelProvider) labels).getColumnText(element, column);
                cell.image = ((ITableLabelProvider) labels).getColumnImage(element, column);
            } else {
                cell.text = ((ILabelProvider) labels).getText(element);
                cell.image = ((ILabelProvider) labels).getImage(element);
            }
            if (labels instanceof ITableColorProvider) {
                cell.background = ((ITableColorProvider) labels).getBackground(element, column);
                cell.foreground = ((ITableColorProvider) labels).getForeground(element, column);
            } else if (labels instanceof IColorProvider) {
                cell.background = ((IColorProvider) labels).getBackground(element);
                cell.foreground = ((IColorProvider) labels).getForeground(element);
            }
            if (labels instanceof ITableFontProvider) {
                cell.font = ((ITableFontProvider) labels).getFont(element, column);
            } else if (labels instanceof IFontProvider) {
                cell.font = ((IFontProvider) labels).getFont(element);
            }
        }
        cell.text = cell.text == null ? "" : cell.text;
        return cell;
    }

    /** What a {@link CellLabelProvider} writes to, one cell of it. */
    private final class Row extends ViewerRow {
        private final Object element;
        private final WebTableCell cell;

        Row(Object element, WebTableCell cell) {
            this.element = element;
            this.cell = cell;
        }

        @Override public Object getElement() { return element; }
        @Override public Control getControl() { return table; }
        @Override public int getColumnCount() { return table.getColumnCount(); }
        @Override public String getText(int column) { return cell.text; }
        @Override public void setText(int column, String text) { cell.text = text; }
        @Override public Image getImage(int column) { return cell.image; }
        @Override public void setImage(int column, Image image) { cell.image = image; }
        @Override public Color getBackground(int column) { return cell.background; }
        @Override public void setBackground(int column, Color color) { cell.background = color; }
        @Override public Color getForeground(int column) { return cell.foreground; }
        @Override public void setForeground(int column, Color color) { cell.foreground = color; }
        @Override public Font getFont(int column) { return cell.font; }
        @Override public void setFont(int column, Font font) { cell.font = font; }
        @Override public StyleRange[] getStyleRanges(int column) { return cell.ranges; }
        @Override public void setStyleRanges(int column, StyleRange[] ranges) { cell.ranges = ranges; }

        /** Asked for by a cell, which is to write to the same place. */
        @Override public Object clone() { return this; }

        // where it stands only the page knows
        @Override public Rectangle getBounds() { return new Rectangle(0, 0, 0, 0); }
        @Override public Rectangle getBounds(int column) { return getBounds(); }
        @Override public Widget getItem() { return null; }
        @Override public ViewerRow getNeighbor(int direction, boolean sameLevel) { return null; }
        @Override public TreePath getTreePath() { return new TreePath(new Object[]{element}); }
    }
}
