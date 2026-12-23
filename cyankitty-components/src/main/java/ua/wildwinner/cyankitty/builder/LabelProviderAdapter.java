package ua.wildwinner.cyankitty.builder;

import org.eclipse.jface.viewers.LabelProvider;

import java.util.function.Function;

public class LabelProviderAdapter<T> extends LabelProvider {
    @SuppressWarnings("unchecked")
    public static <T> LabelProviderAdapter create(Function<T, String> function) {
        return new LabelProviderAdapter() {
            @Override
            public String getText(Object element) {
                return function.apply((T) element);
            }
        };
    }

    @Override
    public String getText(Object element) {
        return element.toString();
    }
}
