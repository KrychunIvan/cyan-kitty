package ua.wildwinner.cyankitty.flex;

/**
 * Direction of the main axis in a {@link FlexLayout}.
 * Corresponds to CSS {@code flex-direction}.
 */
public enum FlexDirection {
    /** Main axis is horizontal, from left to right. */
    ROW,
    /** Main axis is horizontal, from right to left. */
    ROW_REVERSE,
    /** Main axis is vertical, from top to bottom. */
    COLUMN,
    /** Main axis is vertical, from bottom to top. */
    COLUMN_REVERSE;

    public boolean isRow() {
        return this == ROW || this == ROW_REVERSE;
    }

    public boolean isColumn() {
        return this == COLUMN || this == COLUMN_REVERSE;
    }

    public boolean isReverse() {
        return this == ROW_REVERSE || this == COLUMN_REVERSE;
    }

    public static FlexDirection fromString(String val) {
        if (val == null) return ROW;
        String s = val.trim().toLowerCase().replace('_', '-');
        switch (s) {
            case "row-reverse":
                return ROW_REVERSE;
            case "column":
                return COLUMN;
            case "column-reverse":
                return COLUMN_REVERSE;
            case "row":
            default:
                return ROW;
        }
    }
}
