package ua.wildwinner.cyankitty.notification.model;

public enum MergeStrategy {
    /** Replace message entirely. */
    REPLACE,

    /** Append messages sequentially. */
    APPEND,

    /** Maintain map of items; notify adds/updates, resolve removes. */
    TRACKED_LIST
}
