package ua.wildwinner.cyankitty.notification.internal;

import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.support.SwtThreadHelper;
import ua.wildwinner.cyankitty.support.WindowShadow;
import ua.wildwinner.cyankitty.notification.model.MergeStrategy;
import ua.wildwinner.cyankitty.notification.model.Notification;
import ua.wildwinner.cyankitty.notification.model.NotificationGroup;
import ua.wildwinner.cyankitty.notification.model.NotificationType;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * Singleton managing notification popup lifecycle: three stand one under another, the others wait and are counted below.
 * Internal use via {@link ua.wildwinner.cyankitty.notification.Notifications} facade.
 * All state mutations run on SWT UI thread via {@code SwtThreadHelper.asyncCall} with error handling.
 */
public class NotificationManager {

    public static final NotificationManager INSTANCE = new NotificationManager();

    private static final Logger log = LoggerFactory.getLogger(NotificationManager.class);

    private final Map<String, NotificationGroup> groups = new HashMap<>();
    private final Map<String, NotificationPopup> activeGrouped = new HashMap<>();
    private final List<NotificationPopup> allActive = new ArrayList<>();

    private static final int MAX_SHOWN = 3;

    private Shell more;

    private NotificationManager() { }

    public void registerGroup(NotificationGroup group) {
        groups.put(group.getGroupId(), group);
    }

    public void notify(Notification n) {
        SwtThreadHelper.asyncCall(() -> {
            try {
                notifyOnUiThread(n);
            } catch (Exception e) {
                log.error("Error processing notification: {}", n, e);
            }
        });
    }

    public void resolve(String groupId, String itemKey) {
        SwtThreadHelper.asyncCall(() -> {
            try {
                resolveOnUiThread(groupId, itemKey);
            } catch (Exception e) {
                log.error("Error resolving notification: groupId={}, itemKey={}", groupId, itemKey, e);
            }
        });
    }

    public void expireGroup(String groupId) {
        SwtThreadHelper.asyncCall(() -> {
            try {
                expireGroupOnUiThread(groupId);
            } catch (Exception e) {
                log.error("Error expiring group: {}", groupId, e);
            }
        });
    }

    private void notifyOnUiThread(Notification n) {
        String groupId = n.getGroupId();

        if (groupId != null) {
            NotificationPopup existing = activeGrouped.get(groupId);
            if (existing != null && !existing.isExpired()) {
                applyMerge(existing, n, groups.get(groupId));
                return;
            }
            NotificationGroup group = groups.get(groupId);
            NotificationPopup popup = createPopup(n, group);
            activeGrouped.put(groupId, popup);
            popup.whenExpired(() -> SwtThreadHelper.asyncCall(() -> {
                try {
                    activeGrouped.remove(groupId);
                    allActive.remove(popup);
                    repositionAll();
                } catch (Exception e) {
                    log.error("Error cleaning up expired group: {}", groupId, e);
                }
            }));
            showPopup(popup);
        } else {
            NotificationPopup popup = createPopup(n, null);
            popup.whenExpired(() -> SwtThreadHelper.asyncCall(() -> {
                try {
                    allActive.remove(popup);
                    repositionAll();
                } catch (Exception e) {
                    log.error("Error cleaning up expired ungrouped notification", e);
                }
            }));
            showPopup(popup);
        }
    }

    private void resolveOnUiThread(String groupId, String itemKey) {
        NotificationPopup popup = activeGrouped.get(groupId);
        if (popup == null || popup.isExpired()) return;

        popup.removeItem(itemKey);

        NotificationGroup group = groups.get(groupId);
        if (group != null && group.isAutoCloseWhenEmpty() && popup.itemCount() == 0) {
            popup.expire();
        }
    }

    private void expireGroupOnUiThread(String groupId) {
        NotificationPopup popup = activeGrouped.get(groupId);
        if (popup != null) popup.expire();
    }

    private void applyMerge(NotificationPopup popup, Notification n, NotificationGroup group) {
        MergeStrategy strategy = group != null ? group.getMergeStrategy() : MergeStrategy.REPLACE;
        switch (strategy) {
            case REPLACE:
                popup.setMessage(n.getMessage());
                break;
            case APPEND:
                popup.appendMessage(n.getMessage());
                break;
            case TRACKED_LIST:
                String key = n.getItemKey() != null ? n.getItemKey() : n.getMessage();
                popup.putItem(key, n.getMessage());
                break;
        }
    }

    private NotificationPopup createPopup(Notification n, NotificationGroup group) {
        String title = group != null ? group.getTitle() : "";
        NotificationType type = n.getType() != null ? n.getType()
                : group != null ? group.getType()
                : NotificationType.INFO;
        boolean persistent = group != null && group.isPersistent();

        NotificationPopup popup = new NotificationPopup(Display.getDefault(), title, type, n, n.getClickHandler());

        // Set TTL (time-to-live): use explicit TTL if set, else use group persistent setting
        if (n.getTtl() > 0) {
            popup.setDelayClose(n.getTtl());
        } else if (!persistent) {
            popup.setDelayClose(8_000L);  // default auto-close for non-persistent
        }

        if (n.getItemKey() != null) {
            popup.putItem(n.getItemKey(), n.getMessage());
        } else {
            popup.setMessage(n.getMessage());
        }
        return popup;
    }

    private void showPopup(NotificationPopup popup) {
        allActive.add(popup);
        repositionAll();
    }

    private void repositionAll() {
        int offset = 0;
        int count = 0;
        for (NotificationPopup p : new ArrayList<>(allActive)) {
            if (p.isExpired() || ++count > MAX_SHOWN) {
                continue;
            }
            p.setStackOffset(offset);
            if (p.getShell() == null) {
                p.open();
            } else {
                p.repositionAt(offset);
            }
            offset += p.getShellHeight() + Styles.pixels("gap");
        }
        showMore(count - MAX_SHOWN, offset);
    }

    /** How many wait. */
    private void showMore(int count, int offset) {
        if (more != null) {
            more.dispose();
            more = null;
        }
        if (count <= 0) {
            return;
        }
        Display display = Display.getDefault();
        more = new Shell(display, SWT.NO_TRIM | SWT.ON_TOP | SWT.NO_FOCUS);
        WindowShadow.add(more);
        more.setBackground(Styles.color("color.card"));
        FillLayout layout = new FillLayout();
        layout.marginWidth = Styles.pixels("gap");
        layout.marginHeight = Styles.pixels("gap") / 2;
        more.setLayout(layout);
        Label label = new Label(more, SWT.CENTER);
        label.setText(MessageFormat.format(ResourceBundle.getBundle("ua.wildwinner.cyankitty.notification.messages").getString("more"), count));
        label.setFont(Styles.font("notification.font", "text.body"));
        label.setBackground(more.getBackground());
        label.setForeground(Styles.color("color.notification.text"));
        more.pack();
        Rectangle area = display.getPrimaryMonitor().getClientArea();
        more.setLocation(area.x + area.width - more.getSize().x - Styles.pixels("margin"), area.y + Styles.pixels("notification.top") + offset);
        more.setVisible(true);
    }
}
