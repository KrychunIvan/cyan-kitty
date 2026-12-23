package ua.wildwinner.cyankitty.flex;

/**
 * Wrapping mode for {@link FlexLayout}.
 * Corresponds to CSS {@code flex-wrap}.
 */
public enum FlexWrap {
    /** Single-line flex container. Items will shrink rather than wrap. */
    NOWRAP,
    /** Multi-line flex container. Items wrap onto multiple lines in cross-axis direction. */
    WRAP,
    /** Multi-line flex container. Items wrap onto multiple lines in reverse cross-axis direction. */
    WRAP_REVERSE;

    public boolean isWrap() {
        return this == WRAP || this == WRAP_REVERSE;
    }

    public boolean isReverse() {
        return this == WRAP_REVERSE;
    }

    public static FlexWrap fromString(String val) {
        if (val == null) return NOWRAP;
        String s = val.trim().toLowerCase().replace('_', '-');
        switch (s) {
            case "wrap":
                return WRAP;
            case "wrap-reverse":
                return WRAP_REVERSE;
            case "nowrap":
            default:
                return NOWRAP;
        }
    }
}
