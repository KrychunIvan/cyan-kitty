package ua.wildwinner.cyankitty.notification;

import ua.wildwinner.cyankitty.notification.internal.NotificationManager;
import ua.wildwinner.cyankitty.notification.model.*;

/**
 * Static facade for notification system. Thread-safe.
 */
public final class Notifications {

    private Notifications() { }
    public static void registerGroup(NotificationGroup group) {
        NotificationManager.INSTANCE.registerGroup(group);
    }

    public static void notify(Notification notification) {
        NotificationManager.INSTANCE.notify(notification);
    }

    public static void info(String groupId, String message) {
        notify(Notification.builder().groupId(groupId).message(message).info().build());
    }

    public static void warning(String groupId, String message) {
        notify(Notification.builder().groupId(groupId).message(message).warning().build());
    }

    public static void error(String groupId, String message) {
        notify(Notification.builder().groupId(groupId).message(message).error().build());
    }

    public static void info(String groupId, String message, OnClickListener clickHandler) {
        notify(Notification.builder().groupId(groupId).message(message).info().clickHandler(clickHandler).build());
    }

    public static void warning(String groupId, String message, OnClickListener clickHandler) {
        notify(Notification.builder().groupId(groupId).message(message).warning().clickHandler(clickHandler).build());
    }

    public static void error(String groupId, String message, OnClickListener clickHandler) {
        notify(Notification.builder().groupId(groupId).message(message).error().clickHandler(clickHandler).build());
    }

    public static void resolve(String groupId, String itemKey) {
        NotificationManager.INSTANCE.resolve(groupId, itemKey);
    }

    public static void expireGroup(String groupId) {
        NotificationManager.INSTANCE.expireGroup(groupId);
    }
}
