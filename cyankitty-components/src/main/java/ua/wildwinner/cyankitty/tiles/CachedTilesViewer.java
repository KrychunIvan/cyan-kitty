package ua.wildwinner.cyankitty.tiles;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

import java.util.*;

public class CachedTilesViewer<C extends Control> extends TilesViewer<C> {
    private Map<Object, List<Composite>> memo = new HashMap<>();

    public CachedTilesViewer(Composite parent, int style) {
        super(parent, style);
    }

    @Override
    protected void inputChanged(Object input, Object oldInput) {
        if (subPanels != null) {
            memo.put(oldInput, new ArrayList<>(subPanels));
        }
        if (memo.containsKey(input)) {
            subPanels = memo.get(input);
        } else {
            subPanels = createTabs();
        }
        checkEmpty();
        setSelectionIndex(0);
    }

    public void clear() {
        memo.values().stream()
                .flatMap(Collection::stream)
                .forEach(Composite::dispose);
        memo.clear();
        refresh();
    }
}
