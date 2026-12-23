package ua.wildwinner.cyankitty.flex;

/**
 * Alignment override for an individual flex item along the cross axis.
 * Corresponds to CSS {@code align-self}.
 */
public enum AlignSelf {
    /** Inherits container's {@link AlignItems}. */
    AUTO,
    /** Stretches to fill line cross size. */
    STRETCH,
    /** Aligned at the start of the cross axis. */
    FLEX_START,
    /** Aligned at the end of the cross axis. */
    FLEX_END,
    /** Centered on the cross axis. */
    CENTER,
    /** Aligned along baseline. */
    BASELINE;

    public AlignItems resolve(AlignItems defaultAlign) {
        if (this == AUTO) {
            return defaultAlign != null ? defaultAlign : AlignItems.STRETCH;
        }
        switch (this) {
            case FLEX_START:
                return AlignItems.FLEX_START;
            case FLEX_END:
                return AlignItems.FLEX_END;
            case CENTER:
                return AlignItems.CENTER;
            case BASELINE:
                return AlignItems.BASELINE;
            case STRETCH:
            default:
                return AlignItems.STRETCH;
        }
    }

    public static AlignSelf fromAlignItems(AlignItems ai) {
        if (ai == null) return AUTO;
        switch (ai) {
            case FLEX_START:
                return FLEX_START;
            case FLEX_END:
                return FLEX_END;
            case CENTER:
                return CENTER;
            case BASELINE:
                return BASELINE;
            case STRETCH:
            default:
                return STRETCH;
        }
    }

    public static AlignSelf fromString(String val) {
        if (val == null) return AUTO;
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
                return STRETCH;
            case "auto":
            default:
                return AUTO;
        }
    }
}
