package ua.wildwinner.cyankitty.flex;

/**
 * Alignment of flex lines along the cross axis when extra space is available in multi-line layouts.
 * Corresponds to CSS {@code align-content}.
 */
public enum AlignContent {
    /** Lines stretch to take up the remaining space (default). */
    STRETCH,
    /** Lines are packed toward the start of the cross axis. */
    FLEX_START,
    /** Lines are packed toward the end of the cross axis. */
    FLEX_END,
    /** Lines are centered on the cross axis. */
    CENTER,
    /** Lines are evenly distributed. First line at start, last at end. */
    SPACE_BETWEEN,
    /** Lines are evenly distributed with equal space around each line. */
    SPACE_AROUND,
    /** Lines are distributed with equal space between each line and edges. */
    SPACE_EVENLY;

    public static AlignContent fromString(String val) {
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
            case "space-between":
                return SPACE_BETWEEN;
            case "space-around":
                return SPACE_AROUND;
            case "space-evenly":
                return SPACE_EVENLY;
            case "stretch":
            default:
                return STRETCH;
        }
    }
}
