package ua.wildwinner.cyankitty.theme;

import ua.wildwinner.cyankitty.css.SwtStandaloneCss;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.FontRegistry;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Styles of widgets with the values of the theme put in. The sheet of the library goes first, under any other.
 * <p>
 * A control created after its parent was styled needs {@link #apply} of its own.
 */
@Slf4j
public final class Styles {

    private static final String LIBRARY_RESOURCE = "components.css";
    private static final String KEY_PREFIX = "CSS:";

    private static final Map<String, String> ready = new HashMap<>();
    private static Theme theme;

    private Styles() {
    }

    /** Once, before the first window. */
    public static void use(Theme theme) {
        Styles.theme = theme;
        ready.clear();
    }

    public static Theme getTheme() {
        if (theme == null) {
            throw new IllegalStateException("The theme is not set, call Styles.use() before the first window");
        }

        return theme;
    }

    /** Only the sheet of the library. */
    public static void apply(Control root) {
        apply(root, "");
    }

    /**
     * @param classLoader of the owner of the resource: a plugin has its own, the styles are in its jar
     */
    public static void apply(Control root, ClassLoader classLoader, String resource) throws IOException {
        apply(root, Theme.read(classLoader.getResource(resource)));
    }

    public static void apply(Control root, String css) {
        try {
            SwtStandaloneCss.applyStyle(root, of(css));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What the engine gets. */
    public static String of(String css) throws IOException {
        String result = ready.get(css);
        if (result == null) {
            result = getTheme().substitute(Theme.read(Styles.class.getResource(LIBRARY_RESOURCE)), css);
            ready.put(css, result);
        }

        return result;
    }

    /** Belongs to the registry of JFace, don't dispose it. */
    public static Color color(String key) {
        RGB rgb = getTheme().color(key).orElseGet(() -> {
            log.warn("The theme has no {}", key);
            return new RGB(0, 0, 0);
        });

        return color(rgb);
    }

    /** For a colour chosen by the user. Belongs to the registry of JFace, don't dispose it. */
    public static Color color(RGB rgb) {
        ColorRegistry registry = JFaceResources.getColorRegistry();
        String cacheKey = KEY_PREFIX + rgb;
        if (!registry.hasValueFor(cacheKey)) {
            registry.put(cacheKey, rgb);
        }

        return registry.get(cacheKey);
    }

    public static int pixels(String key) {
        return getTheme().pixels(key);
    }

    /** By two values of the theme, "font" and "text.body". */
    public static Font font(String familyKey, String sizeKey) {
        return font(family(familyKey), pixels(sizeKey), SWT.NORMAL);
    }

    public static String family(String key) {
        return getTheme().token(key)
                .orElseThrow(() -> new IllegalArgumentException("The theme has no " + key))
                .replaceAll("['\"]", "");
    }

    /** Belongs to the registry of JFace, don't dispose it. */
    public static Font font(String family, int pixels, int style) {
        FontData data = new FontData(family, 1, style);
        FontRegistry registry = JFaceResources.getFontRegistry();
        String cacheKey = KEY_PREFIX + data.getName() + " " + data.getStyle() + " " + pixels;
        if (!registry.hasValueFor(cacheKey)) {
            data.height = pixels * 72f / Display.getCurrent().getDPI().y;
            registry.put(cacheKey, new FontData[]{data});
        }

        return registry.get(cacheKey);
    }
}
