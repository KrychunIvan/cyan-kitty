package ua.wildwinner.cyankitty.notification.model;

/**
 * Callback for notification body clicks (close button always dismisses).
 */
@FunctionalInterface
public interface OnClickListener {
    void onClick(Notification notification);
}
