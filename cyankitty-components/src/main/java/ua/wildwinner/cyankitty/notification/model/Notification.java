package ua.wildwinner.cyankitty.notification.model;

/**
 * Immutable notification event. Consumers create and publish; {@link ua.wildwinner.cyankitty.notification.internal.NotificationManager}
 * handles merging, display, and lifecycle according to registered {@link NotificationGroup} rules.
 */
public final class Notification {

    final String groupId;
    final String itemKey;
    final String message;
    final NotificationType type;
    final OnClickListener clickHandler;
    final long ttl;

    private Notification(Builder b) {
        this.groupId = b.groupId;
        this.itemKey = b.itemKey;
        this.message = b.message;
        this.type = b.type;
        this.clickHandler = b.clickHandler;
        this.ttl = b.ttl;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getItemKey() {
        return itemKey;
    }

    public String getMessage() {
        return message;
    }

    public NotificationType getType() {
        return type;
    }

    public OnClickListener getClickHandler() {
        return clickHandler;
    }

    public long getTtl() {
        return ttl;
    }

    public static Notification of(String groupId, String message) {
        return builder().groupId(groupId).message(message).build();
    }

    public static Notification of(String groupId, String itemKey, String message) {
        return builder().groupId(groupId).itemKey(itemKey).message(message).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String groupId;
        private String itemKey;
        private String message;
        private NotificationType type;
        private OnClickListener clickHandler;
        private long ttl = 0;

        public Builder groupId(String groupId) {
            this.groupId = groupId;
            return this;
        }

        public Builder itemKey(String itemKey) {
            this.itemKey = itemKey;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public Builder type(NotificationType type) {
            this.type = type;
            return this;
        }

        public Builder clickHandler(OnClickListener handler) {
            this.clickHandler = handler;
            return this;
        }

        public Builder ttl(long milliseconds) {
            this.ttl = milliseconds;
            return this;
        }

        public Builder info() {
            return type(NotificationType.INFO);
        }

        public Builder warning() {
            return type(NotificationType.WARNING);
        }

        public Builder error() {
            return type(NotificationType.ERROR);
        }

        public Notification build() {
            if (message == null || message.isEmpty()) {
                throw new IllegalStateException("Notification message must not be empty");
            }
            return new Notification(this);
        }
    }

    @Override
    public String toString() {
        return "Notification{groupId=" + groupId + ", itemKey=" + itemKey + ", message=" + message + "}";
    }
}
