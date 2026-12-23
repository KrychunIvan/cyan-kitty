package ua.wildwinner.cyankitty.flex;

/**
 * Alignment of flex items along the main axis of each flex line.
 * Corresponds to CSS {@code justify-content}.
 */
public enum JustifyContent {
    /** Items are packed toward the start line. */
    FLEX_START,
    /** Items are packed toward the end line. */
    FLEX_END,
    /** Items are centered along the line. */
    CENTER,
    /** Items are evenly distributed. First item is at start, last at end. */
    SPACE_BETWEEN,
    /** Items are evenly distributed with equal space around them. */
    SPACE_AROUND,
    /** Items are distributed so that the spacing between any two adjacent items and edges is equal. */
    SPACE_EVENLY;

    public static JustifyContent fromString(String val) {
        if (val == null) return FLEX_START;
        String s = val.trim().toLowerCase().replace('_', '-');
        switch (s) {
            case "flex-end":
            case "end":
                return FLEX_END;
            case "center":
                return CENTER;
            case "space-between":
                return SPACE_BETWEEN;
            case "space-around":
                return SPACE_AROUND;
            case "space-evenly":
                return SPACE_EVENLY;
            case "flex-start":
            case "start":
            default:
                return FLEX_START;
        }
    }
}
