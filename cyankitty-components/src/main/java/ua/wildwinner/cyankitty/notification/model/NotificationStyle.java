package ua.wildwinner.cyankitty.notification.model;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.RGB;
import ua.wildwinner.cyankitty.theme.Styles;

/**
 * Style configuration for a notification type: colors, fonts, and SVG icon.
 */
public final class NotificationStyle {
    private final RGB accentColor;
    private final RGB iconColor;
    private final RGB titleColor;
    private final RGB bodyColor;
    private final RGB closeColor;
    private final RGB closeHoverColor;
    private final String svgIconPath;
    private final FontSpec titleFont;
    private final FontSpec bodyFont;

    NotificationStyle(RGB accentColor, RGB iconColor, RGB titleColor, RGB bodyColor,
                      RGB closeColor, RGB closeHoverColor, String svgIconPath,
                      FontSpec titleFont, FontSpec bodyFont) {
        this.accentColor = accentColor;
        this.iconColor = iconColor;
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

    /** Of the sign, on the accent. */
    public RGB getIconColor() {
        return iconColor;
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
                .iconColor(info.iconColor)
                .titleColor(info.titleColor)
                .bodyColor(info.bodyColor)
                .closeColor(info.closeColor)
                .closeHoverColor(info.closeHoverColor)
                .svgIconPath(info.svgIconPath)
                .titleFont(info.titleFont)
                .bodyFont(info.bodyFont);
    }

    /** The colours and fonts are the variables {@code --color-notification-*} and {@code --notification-*font} of the theme. */
    static NotificationStyle fromTheme(String typeId) {
        int size = Styles.pixels("text.body");

        return new Builder()
                .accentColor(Styles.color("color.notification." + typeId).getRGB())
                .iconColor(Styles.color("color.on-notification." + typeId).getRGB())
                .titleColor(Styles.color("color.notification.title").getRGB())
                .bodyColor(Styles.color("color.notification.text").getRGB())
                .closeColor(Styles.color("color.notification.close").getRGB())
                .closeHoverColor(Styles.color("color.notification.close.hover").getRGB())
                .titleFont(new FontSpec(Styles.family("notification.title.font"), size, SWT.NORMAL))
                .bodyFont(new FontSpec(Styles.family("notification.font"), size, SWT.NORMAL))
                .svgIconPath("/ua/wildwinner/cyankitty/notification/" + typeId + ".svg")
                .build();
    }

    public static final class Builder {
        private RGB accentColor;
        private RGB iconColor;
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

        public Builder iconColor(RGB v) {
            iconColor = v;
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
            return new NotificationStyle(accentColor, iconColor, titleColor, bodyColor,
                    closeColor, closeHoverColor, svgIconPath, titleFont, bodyFont);
        }
    }
}
