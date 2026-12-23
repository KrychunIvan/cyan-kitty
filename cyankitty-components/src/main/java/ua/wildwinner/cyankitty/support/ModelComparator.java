package ua.wildwinner.cyankitty.support;

import lombok.RequiredArgsConstructor;
import org.eclipse.jface.viewers.Viewer;
import org.eclipse.jface.viewers.ViewerComparator;

import java.util.Comparator;

/** Sorts a viewer by its elements; the comparator that JFace takes itself gets only their labels. */
@RequiredArgsConstructor
public class ModelComparator<T> extends ViewerComparator {

    private final Comparator<? super T> elements;

    @Override
    @SuppressWarnings("unchecked")
    public int compare(Viewer viewer, Object e1, Object e2) {
        return elements.compare((T) e1, (T) e2);
    }
}
