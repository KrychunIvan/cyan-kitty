package ua.wildwinner.cyankitty.notification.model;

/**
 * Merge rule for grouped notifications. Register via {@link ua.wildwinner.cyankitty.notification.Notifications#registerGroup}.
 */
public final class NotificationGroup {

    private final String groupId;
    private final String title;
    private final NotificationType type;
    private final MergeStrategy mergeStrategy;
    private final boolean persistent;
    private final boolean autoCloseWhenEmpty;

    private NotificationGroup(Builder b) {
        this.groupId = b.groupId;
        this.title = b.title;
        this.type = b.type;
        this.mergeStrategy = b.mergeStrategy;
        this.persistent = b.persistent;
        this.autoCloseWhenEmpty = b.autoCloseWhenEmpty;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public NotificationType getType() {
        return type;
    }

    public MergeStrategy getMergeStrategy() {
        return mergeStrategy;
    }

    public boolean isPersistent() {
        return persistent;
    }

    public boolean isAutoCloseWhenEmpty() {
        return autoCloseWhenEmpty;
    }

    public static Builder id(String groupId) {
        return new Builder(groupId);
    }

    public static final class Builder {
        private final String groupId;
        private String title;
        private NotificationType type = NotificationType.INFO;
        private MergeStrategy mergeStrategy = MergeStrategy.REPLACE;
        private boolean persistent = false;
        private boolean autoCloseWhenEmpty = false;

        private Builder(String groupId) {
            if (groupId == null || groupId.isEmpty()) {
                throw new IllegalArgumentException("groupId must not be empty");
            }
            this.groupId = groupId;
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder type(NotificationType type) {
            this.type = type;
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

        public Builder mergeStrategy(MergeStrategy strategy) {
            this.mergeStrategy = strategy;
            return this;
        }

        public Builder persistent() {
            this.persistent = true;
            return this;
        }

        public Builder autoCloseWhenEmpty(boolean value) {
            this.autoCloseWhenEmpty = value;
            return this;
        }

        public NotificationGroup build() {
            return new NotificationGroup(this);
        }
    }
}
