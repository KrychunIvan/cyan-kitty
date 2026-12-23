package ua.wildwinner.cyankitty.flex;

/**
 * Alignment of flex items along the cross axis across all lines.
 * Corresponds to CSS {@code align-items}.
 */
public enum AlignItems {
    /** Items are stretched to fill the line's cross size (default). */
    STRETCH,
    /** Items are aligned at the start of the cross axis. */
    FLEX_START,
    /** Items are aligned at the end of the cross axis. */
    FLEX_END,
    /** Items are centered on the cross axis. */
    CENTER,
    /** Items are aligned along their baseline. */
    BASELINE;

    public static AlignItems fromString(String val) {
        if (val == null) return STRETCH;
        String s = val.trim().toLowerCase().replace('_', '-');
        switch (s) {
            case "flex-start":
            case "start":
                return FLEX_START;
            case "flex-end":
            case "end":
                return FLEX_END;
            case "center":
                return CENTER;
            case "baseline":
                return BASELINE;
            case "stretch":
            default:
                return STRETCH;
        }
    }
}
