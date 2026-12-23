package ua.wildwinner.cyankitty.squarebutton;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Resource;
import org.eclipse.swt.widgets.Display;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Shapes drawn once for all buttons of a display. Use an image at once: the next call may dispose it. */
final class ShapeCache {

    private static final String KEY = ShapeCache.class.getName();
    private static final int KEPT = 64;

    /** The least recently used first. */
    private final Map<String, Image> shapes = new LinkedHashMap<>(16, 0.75f, true);

    private ShapeCache(Display display) {
        display.addListener(SWT.Dispose, e -> shapes.values().forEach(Resource::dispose));
    }

    static ShapeCache of(Display display) {
        ShapeCache cache = (ShapeCache) display.getData(KEY);
        if (cache == null) {
            cache = new ShapeCache(display);
            display.setData(KEY, cache);
        }

        return cache;
    }

    Image get(String key, Supplier<Image> supplier) {
        Image shape = shapes.get(key);
        if (shape == null) {
            shape = supplier.get();
            shapes.put(key, shape);
            if (shapes.size() > KEPT) {
                Iterator<Image> eldest = shapes.values().iterator();
                eldest.next().dispose();
                eldest.remove();
            }
        }

        return shape;
    }
}
