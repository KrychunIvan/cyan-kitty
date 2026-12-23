package ua.wildwinner.cyankitty.notification.model;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.RGB;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Style configuration for a notification type: colors, fonts, and SVG icon.
 */
public final class NotificationStyle {
    private final RGB accentColor;
    private final RGB titleColor;
    private final RGB bodyColor;
    private final RGB closeColor;
    private final RGB closeHoverColor;
    private final String svgIconPath;
    private final FontSpec titleFont;
    private final FontSpec bodyFont;

    NotificationStyle(RGB accentColor, RGB titleColor, RGB bodyColor,
                      RGB closeColor, RGB closeHoverColor, String svgIconPath,
                      FontSpec titleFont, FontSpec bodyFont) {
        this.accentColor = accentColor;
        this.titleColor = titleColor;
        this.bodyColor = bodyColor;
        this.closeColor = closeColor;
        this.closeHoverColor = closeHoverColor;
        this.svgIconPath = svgIconPath;
        this.titleFont = titleFont;
        this.bodyFont = bodyFont;
    }

    public RGB getAccentColor() {
        return accentColor;
    }

    public RGB getTitleColor() {
        return titleColor;
    }

    public RGB getBodyColor() {
        return bodyColor;
    }

    public RGB getCloseColor() {
        return closeColor;
    }

    public RGB getCloseHoverColor() {
        return closeHoverColor;
    }

    public String getSvgIconPath() {
        return svgIconPath;
    }

    public FontSpec getTitleFont() {
        return titleFont;
    }

    public FontSpec getBodyFont() {
        return bodyFont;
    }

    public static final class FontSpec {
        private final String name;
        private final int size;
        private final int swtStyle;

        public FontSpec(String name, int size, int swtStyle) {
            this.name = name;
            this.size = size;
            this.swtStyle = swtStyle;
        }

        public String getName() {
            return name;
        }

        public int getSize() {
            return size;
        }

        public int getSwtStyle() {
            return swtStyle;
        }
    }

    /** Starts from the style of {@link NotificationType#INFO}. */
    public static Builder builder() {
        NotificationStyle info = NotificationType.INFO.getStyle();

        return new Builder()
                .accentColor(info.accentColor)
                .titleColor(info.titleColor)
                .bodyColor(info.bodyColor)
                .closeColor(info.closeColor)
                .closeHoverColor(info.closeHoverColor)
                .svgIconPath(info.svgIconPath)
                .titleFont(info.titleFont)
                .bodyFont(info.bodyFont);
    }

    /**
     * Loads notification styling from {@code notification.css} classpath resource.
     * Looks for a block matching {@code .notification-{typeId} { ... }}.
     * Custom CSS properties supported: {@code --accent-color}, {@code --title-color},
     * {@code --body-color}, {@code --close-color}, {@code --close-hover-color},
     * {@code --title-font}, {@code --body-font}, {@code --icon-path}.
     *
     * @return parsed style, or {@code null} if the resource is absent or the block is not found
     */
    public static NotificationStyle fromCss(String typeId) {
        try {
            String css = loadCssResource();
            if (css == null) return null;
            return parseTypeBlock(css, typeId);
        } catch (Exception e) {
            LoggerFactory.getLogger(NotificationStyle.class)
                    .warn("Failed to load notification CSS for type '{}': {}", typeId, e.getMessage());
            return null;
        }
    }

    private static String loadCssResource() throws IOException {
        InputStream is = NotificationStyle.class.getResourceAsStream("/ua/wildwinner/cyankitty/css/notification.css");
        if (is == null) return null;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return Styles.of(sb.toString());
        }
    }

    private static NotificationStyle parseTypeBlock(String css, String typeId) {
        String selector = ".notification-" + typeId;
        int selectorPos = css.indexOf(selector);
        if (selectorPos < 0) return null;

        int braceOpen = css.indexOf('{', selectorPos);
        int braceClose = css.indexOf('}', braceOpen);
        if (braceOpen < 0 || braceClose < 0) return null;

        Map<String, String> props = new HashMap<>();
        for (String line : css.substring(braceOpen + 1, braceClose).split(";")) {
            line = line.trim();
            int colon = line.indexOf(':');
            if (colon < 0) continue;
            String key = line.substring(0, colon).trim();
            String val = line.substring(colon + 1).trim();
            if (!key.isEmpty() && !val.isEmpty()) props.put(key, val);
        }
        if (props.isEmpty()) return null;

        Builder b = new Builder();
        applyColor(props, "--accent-color", b::accentColor);
        applyColor(props, "--title-color", b::titleColor);
        applyColor(props, "--body-color", b::bodyColor);
        applyColor(props, "--close-color", b::closeColor);
        applyColor(props, "--close-hover-color", b::closeHoverColor);
        applyFont(props, "--title-font", b::titleFont);
        applyFont(props, "--body-font", b::bodyFont);
        String iconPath = props.get("--icon-path");
        if (iconPath != null) b.svgIconPath(iconPath);
        return b.build();
    }

    private static void applyColor(Map<String, String> props, String key, Consumer<RGB> setter) {
        String val = props.get(key);
        if (val == null || !val.startsWith("#") || val.length() != 7) return;
        try {
            int hex = Integer.parseInt(val.substring(1), 16);
            setter.accept(new RGB((hex >> 16) & 0xFF, (hex >> 8) & 0xFF, hex & 0xFF));
        } catch (NumberFormatException e) {
            LoggerFactory.getLogger(NotificationStyle.class).warn("Invalid color '{}': {}", key, val);
        }
    }

    private static void applyFont(Map<String, String> props, String key, Consumer<FontSpec> setter) {
        String val = props.get(key);
        if (val == null) return;
        String[] parts = val.split(",");
        if (parts.length < 2) return;
        try {
            String name = parts[0].trim().replace("'", "");
            int size = Integer.parseInt(parts[1].trim().replace("px", ""));
            int style = SWT.NORMAL;
            if (parts.length > 2) {
                String s = parts[2].trim().toLowerCase();
                if (s.contains("bold")) style |= SWT.BOLD;
                if (s.contains("italic")) style |= SWT.ITALIC;
            }
            setter.accept(new FontSpec(name, size, style));
        } catch (NumberFormatException e) {
            LoggerFactory.getLogger(NotificationStyle.class).warn("Invalid font '{}': {}", key, val);
        }
    }

    public static final class Builder {
        private RGB accentColor;
        private RGB titleColor;
        private RGB bodyColor;
        private RGB closeColor;
        private RGB closeHoverColor;
        private String svgIconPath = "";
        private FontSpec titleFont;
        private FontSpec bodyFont;

        public Builder accentColor(RGB v) {
            accentColor = v;
            return this;
        }

        public Builder titleColor(RGB v) {
            titleColor = v;
            return this;
        }

        public Builder bodyColor(RGB v) {
            bodyColor = v;
            return this;
        }

        public Builder closeColor(RGB v) {
            closeColor = v;
            return this;
        }

        public Builder closeHoverColor(RGB v) {
            closeHoverColor = v;
            return this;
        }

        public Builder svgIconPath(String v) {
            svgIconPath = v;
            return this;
        }

        public Builder titleFont(FontSpec v) {
            titleFont = v;
            return this;
        }

        public Builder bodyFont(FontSpec v) {
            bodyFont = v;
            return this;
        }

        public NotificationStyle build() {
            return new NotificationStyle(accentColor, titleColor, bodyColor,
                    closeColor, closeHoverColor, svgIconPath, titleFont, bodyFont);
        }
    }
}
