package ua.wildwinner.cyankitty.notification.model;

import java.util.ResourceBundle;

/**
 * Notification type with colors, fonts, and icon.
 */
public interface NotificationType {
    String id();

    String displayName();

    NotificationStyle getStyle();

    NotificationType INFO = new InfoType();
    NotificationType WARNING = new WarningType();
    NotificationType ERROR = new ErrorType();

    class InfoType implements NotificationType {
        @Override
        public String id() {
            return "info";
        }

        @Override
        public String displayName() {
            return ResourceBundle.getBundle("ua.wildwinner.cyankitty.notification.messages").getString("info");
        }

        @Override
        public NotificationStyle getStyle() {
            return NotificationStyle.fromTheme("info");
        }
    }

    class WarningType implements NotificationType {
        @Override
        public String id() {
            return "warning";
        }

        @Override
        public String displayName() {
            return ResourceBundle.getBundle("ua.wildwinner.cyankitty.notification.messages").getString("warning");
        }

        @Override
        public NotificationStyle getStyle() {
            return NotificationStyle.fromTheme("warning");
        }
    }

    class ErrorType implements NotificationType {
        @Override
        public String id() {
            return "error";
        }

        @Override
        public String displayName() {
            return ResourceBundle.getBundle("ua.wildwinner.cyankitty.notification.messages").getString("error");
        }

        @Override
        public NotificationStyle getStyle() {
            return NotificationStyle.fromTheme("error");
        }
    }
}
