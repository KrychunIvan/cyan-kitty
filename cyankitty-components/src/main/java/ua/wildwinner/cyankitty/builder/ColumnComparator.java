package ua.wildwinner.cyankitty.builder;

import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.Tree;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

public class ColumnComparator<T> extends ViewerComparator {
    private final Map<Integer, Comparator<T>> comparatorMap;
    private Comparator<T> defaultComparator = (a, b) -> 0;

    private int sortColumn = 0;
    private boolean sortReverse = false;

    private ColumnComparator(Map<Integer, Comparator<T>> comparatorMap, Comparator<T> defaultComparator) {
        this.comparatorMap = comparatorMap;
        if (defaultComparator != null) {
            this.defaultComparator = defaultComparator;
        }
    }

    public void setSortColumn(int column) {
        if (this.sortColumn == column) {
            this.sortReverse = !this.sortReverse;
        } else {
            this.sortColumn = column;
            this.sortReverse = false;
        }
    }

    public int getSortColumn() {
        return sortColumn;
    }

    public boolean isSortReverse() {
        return sortReverse;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int compare(Viewer viewer, Object e1, Object e2) {
        Comparator<T> cmp = comparatorMap.getOrDefault(sortColumn, defaultComparator);
        int result = cmp.compare((T) e1, (T) e2);
        return sortReverse ? -result : result;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public static class Builder<T> {
        private final Map<Integer, Comparator<T>> comparatorMap = new HashMap<>();
        private Comparator<T> defaultComparator = (a, b) -> 0;

        public Builder<T> column(int col, ViewerComparator viewerComparator) {
            return column(col, wrap(viewerComparator));
        }

        public Builder<T> column(int col, Comparator<T> comparator) {
            comparatorMap.put(col, comparator);
            return this;
        }

        public Builder<T> column(int[] cols, Comparator<T> comparator) {
            for (int c : cols) {
                comparatorMap.put(c, comparator);
            }
            return this;
        }

        public Builder<T> column(int[] cols, ViewerComparator viewerComparator) {
            return column(cols, wrap(viewerComparator));
        }

        public Builder<T> defaultComparator(Comparator<T> comparator) {
            this.defaultComparator = comparator;
            return this;
        }

        public Builder<T> defaultComparator(ViewerComparator viewerComparator) {
            this.defaultComparator = wrap(viewerComparator);
            return this;
        }

        public ColumnComparator<T> build() {
            return new ColumnComparator<>(comparatorMap, defaultComparator);
        }
    }

    public static <T> void attachSortHandlers(TableViewer viewer, ColumnComparator<T> comparator) {
        viewer.setComparator(comparator);
        Table table = viewer.getTable();
        int columnsCount = table.getColumnCount();
        for (int i = 0; i < columnsCount; i++) {
            int idx = i;
            table.getColumn(i).addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> {
                comparator.setSortColumn(idx);
                table.setSortColumn(table.getColumn(idx));
                table.setSortDirection(comparator.isSortReverse() ? SWT.UP : SWT.DOWN);
                viewer.refresh();
            }));
        }
    }

    public static <T> void attachSortHandlers(TreeViewer viewer, ColumnComparator<T> comparator) {
        viewer.setComparator(comparator);
        Tree tree = viewer.getTree();
        int columnsCount = tree.getColumnCount();
        for (int i = 0; i < columnsCount; i++) {
            int idx = i;
            tree.getColumn(i).addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> {
                comparator.setSortColumn(idx);
                tree.setSortColumn(tree.getColumn(idx));
                tree.setSortDirection(comparator.isSortReverse() ? SWT.UP : SWT.DOWN);
                viewer.refresh();
            }));
        }
    }

    private static <T> Comparator<T> wrap(ViewerComparator vc) {
        return (a, b) -> vc.compare(null, a, b);
    }
}
