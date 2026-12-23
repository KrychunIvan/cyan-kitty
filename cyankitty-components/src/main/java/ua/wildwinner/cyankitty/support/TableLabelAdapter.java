package ua.wildwinner.cyankitty.support;

import org.eclipse.jface.viewers.ILabelProviderListener;
import org.eclipse.jface.viewers.ITableColorProvider;
import org.eclipse.jface.viewers.ITableLabelProvider;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Image;

import java.util.function.BiFunction;

public abstract class TableLabelAdapter implements ITableLabelProvider, ITableColorProvider {
    @Override
    public Color getForeground(Object o, int i) {
        return null;
    }

    @Override
    public Color getBackground(Object o, int i) {
        return null;
    }

    @Override
    public Image getColumnImage(Object o, int i) {
        return null;
    }

    @Override
    public String getColumnText(Object o, int i) {
        return null;
    }

    @Override
    public void addListener(ILabelProviderListener iLabelProviderListener) {
    }

    @Override
    public void dispose() {
    }

    @Override
    public boolean isLabelProperty(Object o, String s) {
        return false;
    }

    @Override
    public void removeListener(ILabelProviderListener iLabelProviderListener) {
    }

    @SuppressWarnings("unchecked")
    public static <T> TableLabelAdapter create(BiFunction<T, Integer, String> toString) {
        return new TableLabelAdapter() {
            @Override
            public String getColumnText(Object o, int i) {
                return toString.apply(((T) o), i);
            }
        };
    }
}
