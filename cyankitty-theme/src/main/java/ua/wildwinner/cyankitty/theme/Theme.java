package ua.wildwinner.cyankitty.theme;

import ua.wildwinner.cyankitty.css.ThemeCss;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Display;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Values of the look: colours, fonts, sizes, and the text to put into the styles of widgets.
 * <p>
 * The theme is made of two tables. The one of the library, theme.css, is complete. The external one, a file of the
 * installation, only overrides, so what is missing or unusable there comes from the first.
 * <p>
 * A value is a variable of :root, "--color-accent", or a rule by id, "#color-accent { color: .. }"; the rule wins.
 * In Java both are asked for as "color.accent". Results are cached: colours are asked for from paint listeners too.
 */
@Slf4j
public final class Theme {

    private static final String DEFAULTS_RESOURCE = "theme.css";
    private static final String COLOR_PREFIX = "color";
    /** Compared with a sanitized key: in styles it is written with a hyphen, in Java with a dot. */
    private static final String FONT_SIZE_PREFIX = "font-size";
    private static final Pattern ID_RULE = Pattern.compile("#([\\w-]+)\\s*\\{");

    private final Display display;
    private final StyleSheet sheet;
    private final ThemeCss css;
    /** The same without the external table; null when there is none. */
    private final Theme defaults;
    private final Map<String, Optional<RGB>> colors = new HashMap<>();
    private final Map<String, Optional<FontData>> fonts = new HashMap<>();
    private Map<String, String> tokens;

    private Theme(Display display, StyleSheet sheet, Theme defaults) {
        this.display = display;
        this.sheet = sheet;
        this.css = new ThemeCss(display, sheet.getRules());
        this.defaults = defaults;
    }

    public static ThemeBuilder builder(Display display) {
        return new ThemeBuilder(display);
    }

    public Optional<RGB> color(String key) {
        return colors.computeIfAbsent(key, k -> orDefault(resolve(k, this::resolveColor), d -> d.color(k)));
    }

    public Optional<FontData> font(String key) {
        return fonts.computeIfAbsent(key, k -> orDefault(resolve(k, css::resolveFont), d -> d.font(k)));
    }

    /** A size, rounded. */
    public int pixels(String key) {
        String value = token(key).orElseThrow(() -> new IllegalArgumentException("The theme has no " + key));

        return (int) Math.round(Expression.evaluate(value).value);
    }

    /** The value of a key as a text for CSS: #RRGGBB, 14px, 'Segoe UI'. */
    public Optional<String> token(String key) {
        Optional<RGB> rgb = color(key);
        if (rgb.isPresent()) {
            return rgb.map(this::hex);
        }
        Optional<FontData> font = font(key);
        if (font.isPresent()) {
            return font.map(fontData -> ThemeCss.sanitize(key).startsWith(FONT_SIZE_PREFIX)
                    ? Math.round(fontData.height * display.getDPI().y / 72) + "px"
                    : "'" + fontData.getName() + "'");
        }
        Optional<String> value = resolve(key, this::resolveVariable);
        Optional<String> own = defaults == null ? Optional.empty() : defaults.token(key);

        return value.isPresent() && (!own.isPresent() || isSize(value.get()) == isSize(own.get())) ? value : own;
    }

    /** Every value as a variable of :root, sizes counted: for a web page, which knows no finger. */
    public String toCss() {
        return tokens().entrySet().stream()
                .map(token -> token.getKey() + ": " + (isSize(token.getValue()) ? Expression.evaluate(token.getValue()) : token.getValue()) + ";")
                .collect(Collectors.joining(" ", ":root { ", " }"));
    }

    /** Works out a style of widgets: puts the values in, counts calc(), chooses by @media. */
    String substitute(String... sources) {
        return new StyleSheet(tokens(), Arrays.asList(sources)).getRules();
    }

    private Map<String, String> tokens() {
        if (tokens == null) {
            Set<String> keys = sheet.getVariables().stream()
                    .map(name -> name.substring(2))
                    .collect(Collectors.toCollection(TreeSet::new));
            Matcher ids = ID_RULE.matcher(sheet.getRules());
            while (ids.find()) {
                keys.add(ids.group(1));
            }
            Map<String, String> found = new HashMap<>();
            keys.forEach(key -> token(key).ifPresent(value -> found.put("--" + key, value)));
            tokens = found;
        }

        return tokens;
    }

    private Optional<RGB> resolveColor(String key) {
        Optional<RGB> byId = css.resolveColor(key);
        String name = ThemeCss.sanitize(key);
        if (byId.isPresent() || !name.startsWith(COLOR_PREFIX)) {
            return byId;
        }

        return resolveVariable(name).flatMap(value ->
                new ThemeCss(display, "#" + name + " { color: " + value + "; }").resolveColor(name));
    }

    private Optional<String> resolveVariable(String key) {
        String name = "--" + ThemeCss.sanitize(key);

        return sheet.getVariables().contains(name) ? Optional.of(sheet.getVariable(name)) : Optional.empty();
    }

    /**
     * The table comes from a file edited by hand. A bad value throws only when it is converted, here:
     * it costs its key, not the start of the program.
     */
    private <T> Optional<T> resolve(String key, Function<String, Optional<T>> resolver) {
        try {
            return resolver.apply(key);
        } catch (RuntimeException e) {
            log.warn("Theme value for '{}' is unusable: {}", key, e.toString());
            return Optional.empty();
        }
    }

    private <T> Optional<T> orDefault(Optional<T> value, Function<Theme, Optional<T>> other) {
        return value.isPresent() || defaults == null ? value : other.apply(defaults);
    }

    private boolean isSize(String value) {
        try {
            Expression.evaluate(value);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private String hex(RGB rgb) {
        return String.format("#%02X%02X%02X", rgb.red, rgb.green, rgb.blue);
    }

    static String read(URL resource) throws IOException {
        if (resource == null) {
            throw new FileNotFoundException("No such style sheet on the classpath");
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.openStream(), StandardCharsets.UTF_8))) {
            return reader.lines().collect(Collectors.joining("\n"));
        }
    }

    public static class ThemeBuilder {

        private final Display display;
        private final Map<String, String> variables = new HashMap<>();
        private String external = "";

        private ThemeBuilder(Display display) {
            this.display = display;
            Rectangle screen = display.getPrimaryMonitor().getBounds();
            screen(screen.width, screen.height);
        }

        /** The smallest side of a button, in pixels. Comes from the calibration. */
        public ThemeBuilder finger(int pixels) {
            return variable("--finger", pixels + "px");
        }

        /** The primary monitor when not set. */
        public ThemeBuilder screen(int width, int height) {
            variable(StyleSheet.SCREEN_WIDTH, width + "px");

            return variable(StyleSheet.SCREEN_HEIGHT, height + "px");
        }

        /** What the user has set by hand; wins over every table. */
        public ThemeBuilder variable(String name, String value) {
            variables.put(name, value);
            return this;
        }

        public ThemeBuilder external(String css) {
            external = css;
            return this;
        }

        /** A file that isn't there changes nothing. */
        public ThemeBuilder external(Path file) {
            if (!Files.isReadable(file)) {
                return this;
            }
            try {
                return external(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            } catch (IOException e) {
                log.warn("External theme {} is unreadable - using defaults", file, e);
                return this;
            }
        }

        public Theme build() {
            String table;
            try {
                table = read(Theme.class.getResource(DEFAULTS_RESOURCE));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            Theme defaults = new Theme(display, new StyleSheet(variables, Collections.singletonList(table)), null);

            return external.isEmpty() ? defaults
                    : new Theme(display, new StyleSheet(variables, Arrays.asList(table, external)), defaults);
        }
    }
}
