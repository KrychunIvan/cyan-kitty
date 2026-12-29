package ua.wildwinner.cyankitty.notification.internal;

import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.MouseAdapter;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.events.MouseTrackAdapter;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.support.FormDataUtils;
import ua.wildwinner.cyankitty.notification.model.Notification;
import ua.wildwinner.cyankitty.notification.model.NotificationStyle;
import ua.wildwinner.cyankitty.notification.model.NotificationType;
import ua.wildwinner.cyankitty.notification.model.OnClickListener;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgImageDescriptor;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Notification popup — MK Web Notifications style:
 * white card, left colored stripe with symbol icon, title + items/message on right.
 * <p>
 * Layout (card interior, left-to-right):
 * <pre>
 *  ╔══════╦═══════════════════════════╗
 *  ║  ⚠   ║  Title text         [×]   ║
 *  ║      ║  • item 1                 ║
 *  ║      ║  • item 2                 ║
 *  ╚══════╩═══════════════════════════╝
 *   stripe       content area
 * </pre>
 */
class NotificationPopup extends AbstractNotificationPopup {

    private static final Logger log = LoggerFactory.getLogger(NotificationPopup.class);

    private final int stripeWidth = Styles.pixels("notification.stripe");
    private final int iconSize = Styles.pixels("icon");
    private final int gap = Styles.pixels("gap");
    private final int textWidth = Styles.pixels("notification.width") - stripeWidth - 2 * gap;
    private final int minHeight = Styles.pixels("notification.min.height");

    private final String title;
    private final NotificationType notifType;
    private final Color accentColor;
    private final Color titleColor;
    private final Color bodyColor;
    private final Color closeColor;
    private final Color closeHoverColor;
    private final Font titleFont;
    private final Font bodyFont;
    private Image svgIcon;
    private Color stripeBackgroundColor;

    private String message;
    private final LinkedHashMap<String, String> items = new LinkedHashMap<>();

    private Label messageLabel;
    private Composite itemsComposite;
    private final LinkedHashMap<String, Label> itemLabels = new LinkedHashMap<>();

    private volatile boolean expired = false;
    private final CopyOnWriteArrayList<Runnable> expireCallbacks = new CopyOnWriteArrayList<>();

    private int stackOffset = 0;

    private final Notification notification;
    private final OnClickListener clickHandler;

    NotificationPopup(Display display, String title, NotificationType type) {
        this(display, title, type, null, null);
    }

    NotificationPopup(Display display, String title, NotificationType type,
                      Notification notification, OnClickListener clickHandler) {
        super(display);
        this.title = title != null ? title : "";
        this.notifType = type != null ? type : NotificationType.INFO;
        this.notification = notification;
        this.clickHandler = clickHandler;

        NotificationStyle style = this.notifType.getStyle();

        this.accentColor = new Color(display, style.getAccentColor());
        this.stripeBackgroundColor = new Color(display, style.getAccentColor());
        this.titleColor = new Color(display, style.getTitleColor());
        this.bodyColor = new Color(display, style.getBodyColor());
        this.closeColor = new Color(display, style.getCloseColor());
        this.closeHoverColor = new Color(display, style.getCloseHoverColor());

        NotificationStyle.FontSpec titleFontSpec = style.getTitleFont();
        NotificationStyle.FontSpec bodyFontSpec = style.getBodyFont();
        this.titleFont = Styles.font(titleFontSpec.getName(), titleFontSpec.getSize(), titleFontSpec.getSwtStyle());
        this.bodyFont = Styles.font(bodyFontSpec.getName(), bodyFontSpec.getSize(), bodyFontSpec.getSwtStyle());
    }

    void setMessage(String msg) {
        this.message = msg;
        if (messageLabel != null && !messageLabel.isDisposed()) {
            messageLabel.setText(msg != null ? msg : "");
            repack();
        }
    }

    void appendMessage(String msg) {
        this.message = (message == null || message.isEmpty()) ? msg : message + "\n" + msg;
        if (messageLabel != null && !messageLabel.isDisposed()) {
            messageLabel.setText(this.message);
            repack();
        }
    }

    void putItem(String key, String text) {
        items.put(key, text);
        rebuildItemLabels();
        repack();
    }

    void removeItem(String key) {
        items.remove(key);
        rebuildItemLabels();
        repack();
    }

    int itemCount() { return items.size(); }

    boolean isExpired() { return expired; }

    void expire() {
        if (expired) return;
        expired = true;
        expireCallbacks.forEach(this::safeRun);
        if (getShell() == null) {
            close(); // it has waited for its turn in vain
        } else {
            closeFade();
        }
    }

    void whenExpired(Runnable cb) {
        if (expired) cb.run(); else expireCallbacks.add(cb);
    }

    @Override
    public boolean close() {
        if (!expired) {
            expired = true;
            expireCallbacks.forEach(this::safeRun);
        }
        disposeResources();
        return super.close();
    }

    private void safeRun(Runnable r) {
        try { r.run(); } catch (Exception e) { log.error("expire callback error", e); }
    }

    private void disposeResources() {
        accentColor.dispose();
        stripeBackgroundColor.dispose();
        titleColor.dispose();
        bodyColor.dispose();
        closeColor.dispose();
        closeHoverColor.dispose();
        if (svgIcon != null && !svgIcon.isDisposed()) svgIcon.dispose();
    }

    void setStackOffset(int offset) {
        this.stackOffset = offset;
    }

    @Override
    public int open() {
        int result = super.open();
        placeShell(getShell(), stackOffset);
        return result;
    }

    void repositionAt(int newOffset) {
        this.stackOffset = newOffset;
        Shell s = getShell();
        if (s != null && !s.isDisposed()) placeShell(s, stackOffset);
    }

    int getShellHeight() {
        Shell s = getShell();
        return (s == null || s.isDisposed()) ? minHeight : Math.max(s.getSize().y, minHeight);
    }

    @Override
    protected Control createContents(Composite parent) {
        FormLayout shellLayout = new FormLayout();
        shellLayout.marginWidth = 0;
        shellLayout.marginHeight = 0;
        parent.setLayout(shellLayout);

        Composite stripe = new Composite(parent, SWT.NONE);
        stripe.setBackground(stripeBackgroundColor);
        stripe.setLayout(new FormLayout());
        stripe.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(0, 0))
                .left(new FormAttachment(0, 0))
                .bottom(new FormAttachment(100, 0))
                .build(stripeWidth, -1)
        );

        Label iconLabel = new Label(stripe, SWT.CENTER);
        iconLabel.setBackground(stripeBackgroundColor);
        Image icon = loadSvgIcon(notifType);
        if (icon != null) {
            iconLabel.setImage(icon);
        }
        iconLabel.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(50, -iconSize / 2))
                .left(new FormAttachment(0, 0))
                .right(new FormAttachment(100, 0))
                .bottom(new FormAttachment(50, iconSize / 2))
                .build(iconSize, iconSize)
        );
        Composite content = new Composite(parent, SWT.NONE);
        FormLayout contentLayout = new FormLayout();
        contentLayout.marginLeft = gap;
        contentLayout.marginRight = gap;
        contentLayout.marginTop = gap / 2;
        contentLayout.marginBottom = gap / 2;
        contentLayout.spacing = gap / 2;
        content.setLayout(contentLayout);
        content.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(0, 0))
                .left(new FormAttachment(stripe, 0))
                .right(new FormAttachment(100, 0))
                .bottom(new FormAttachment(100, 0))
                .build()
        );

        Label closeBtn = new Label(content, SWT.NONE);
        closeBtn.setText("\u2715");
        closeBtn.setFont(bodyFont);
        closeBtn.setForeground(closeColor);
        closeBtn.setCursor(display.getSystemCursor(SWT.CURSOR_HAND));
        closeBtn.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(0, 0))
                .right(new FormAttachment(100, 0))
                .build()
        );

        Label titleLabel = new Label(content, SWT.WRAP);
        titleLabel.setText(title.isEmpty() ? typeName(notifType) : title);
        titleLabel.setFont(titleFont);
        titleLabel.setForeground(titleColor);
        titleLabel.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(0, 0))
                .left(new FormAttachment(0, 0))
                .right(new FormAttachment(closeBtn, -gap / 2))
                .build(textWidth - closeBtn.computeSize(SWT.DEFAULT, SWT.DEFAULT).x - gap, -1)
        );
        closeBtn.addMouseTrackListener(new MouseTrackAdapter() {
            @Override public void mouseEnter(MouseEvent e) { closeBtn.setForeground(closeHoverColor); }
            @Override public void mouseExit(MouseEvent e)  { closeBtn.setForeground(closeColor); }
        });
        closeBtn.addMouseListener(new MouseAdapter() {
            @Override public void mouseUp(MouseEvent e) { expire(); }
        });

        messageLabel = new Label(content, SWT.WRAP);
        messageLabel.setText(message != null ? message : "");
        messageLabel.setFont(bodyFont);
        messageLabel.setForeground(bodyColor);
        messageLabel.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(titleLabel, gap / 2))
                .left(new FormAttachment(0, 0))
                .right(new FormAttachment(100, 0))
                .build(textWidth, -1)
        );
        if (message == null || message.isEmpty()) {
            messageLabel.setVisible(false);
        }
        if (clickHandler != null) {
            messageLabel.setCursor(display.getSystemCursor(SWT.CURSOR_HAND));
            messageLabel.addMouseListener(new MouseAdapter() {
                @Override public void mouseUp(MouseEvent e) { handleClick(); }
            });
        }

        itemsComposite = new Composite(content, SWT.NONE);
        FormLayout itemsLayout = new FormLayout();
        itemsLayout.marginWidth = 0;
        itemsLayout.marginHeight = 0;
        itemsLayout.spacing = gap / 4;
        itemsComposite.setLayout(itemsLayout);
        itemsComposite.setLayoutData(
            FormDataUtils.getBuilder()
                .top(new FormAttachment(messageLabel, gap / 2))
                .left(new FormAttachment(0, 0))
                .right(new FormAttachment(100, 0))
                .bottom(new FormAttachment(100, 0))
                .build()
        );

        rebuildItemLabels();
        return parent;
    }

    private void rebuildItemLabels() {
        if (itemsComposite == null || itemsComposite.isDisposed()) return;

        List<String> toRemove = new ArrayList<>();
        for (String key : itemLabels.keySet()) {
            if (!items.containsKey(key)) toRemove.add(key);
        }
        for (String key : toRemove) {
            Label lbl = itemLabels.remove(key);
            if (lbl != null && !lbl.isDisposed()) lbl.dispose();
        }

        Label prevLabel = null;
        for (Map.Entry<String, String> entry : items.entrySet()) {
            Label lbl = itemLabels.get(entry.getKey());
            if (lbl == null || lbl.isDisposed()) {
                lbl = new Label(itemsComposite, SWT.WRAP);
                lbl.setFont(bodyFont);
                lbl.setForeground(bodyColor);
                if (prevLabel == null) {
                    lbl.setLayoutData(
                        FormDataUtils.getBuilder()
                            .top(new FormAttachment(0, 0))
                            .left(new FormAttachment(0, 0))
                            .right(new FormAttachment(100, 0))
                            .build(textWidth, -1)
                    );
                } else {
                    lbl.setLayoutData(
                        FormDataUtils.getBuilder()
                            .top(new FormAttachment(prevLabel, gap / 4))
                            .left(new FormAttachment(0, 0))
                            .right(new FormAttachment(100, 0))
                            .build(textWidth, -1)
                    );
                }
                itemLabels.put(entry.getKey(), lbl);
            }
            lbl.setText("\u2022 " + entry.getValue());
            prevLabel = lbl;
        }
    }

    private void repack() {
        Shell s = getShell();
        if (s == null || s.isDisposed()) return;
        s.layout(true, true);
        s.pack();
        placeShell(s, stackOffset);
        s.redraw();
    }

    private void handleClick() {
        if (clickHandler != null && notification != null) {
            try {
                clickHandler.onClick(notification);
            } catch (Exception e) {
                log.error("Error in notification click handler", e);
            }
        }
    }

    private Image loadSvgIcon(NotificationType type) {
        NotificationStyle style = type.getStyle();
        String path = style.getSvgIconPath();
        try {
            SvgDocument svg = SvgDocument.load(getClass().getResourceAsStream(path));
            SvgDescription desc = SvgDescription.builder()
                    .svgDocument(svg)
                    .iconSize(new Point(iconSize, iconSize))
                    .build();
            svgIcon = new Image(display, new SvgImageDescriptor(desc).getImageData(style.getIconColor()));
            return svgIcon;
        } catch (Exception e) {
            log.warn("Could not load notification SVG icon: {}", path);
            return null;
        }
    }

    private static String typeName(NotificationType type) {
        return type.displayName();
    }
}
