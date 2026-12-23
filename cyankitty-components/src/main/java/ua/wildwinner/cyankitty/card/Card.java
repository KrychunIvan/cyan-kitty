package ua.wildwinner.cyankitty.card;

import org.eclipse.core.databinding.observable.Realm;
import org.eclipse.core.databinding.observable.value.IObservableValue;
import org.eclipse.core.databinding.observable.value.WritableValue;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.squarebutton.BaseSquareButton;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * A view of one object: a container that draws the frame, keeps the states and catches taps on anything inside.
 * A subclass makes its widgets in the constructor, gives {@link #props} their value last, and shows it in
 * {@link #render}:
 * <pre>
 * class DeliveryCard extends Card&lt;Delivery&gt; {
 *     private final Label title;
 *
 *     DeliveryCard(Composite parent, Delivery delivery) {
 *         super(parent);
 *         setLayout(new GridLayout());
 *         title = new Label(this, SWT.NONE);
 *         props.setValue(delivery);
 *     }
 *
 *     protected void render(Delivery delivery) {
 *         setText(title, delivery.getTitle());
 *     }
 * }
 * </pre>
 * In CSS every subclass is "Card", with :checked, :active and :disabled; kinds differ by classes. The widgets
 * inside are windows of their own, so for a page of dozens a painted button is twice as fast.
 */
public abstract class Card<T> extends Composite {

    /** Windows Server turns touch holds into no right click at all, so the time is counted here. */
    private static final int LONG_TAP_MS = 500;
    private static final String FULL_TEXT = Card.class.getName() + ".text";
    private static final String HOOKED = Card.class.getName() + ".hooked";
    private static final String ELLIPSIS = "\u2026";

    /** What is shown. Another object is always drawn, even an equal one: entities are often equal by id only. */
    public final IObservableValue<T> props;
    public final IObservableValue<Boolean> selected;

    private final List<Consumer<T>> longTapListeners = new ArrayList<>();
    private final Runnable longTap = this::longTap;
    /** Widgets, classes and states at the last styling; the CSS engine runs again only when they change. */
    private String appliedStyles = "";
    private boolean pressed;

    private Color borderColor;
    private int borderWidth;
    private int borderRadius;
    private int minWidth;
    private int minHeight;

    protected Card(Composite parent) {
        super(parent, SWT.DOUBLE_BUFFERED);
        Realm realm = new DisplayRealm(getDisplay());
        props = new WritableValue<>(realm, null, null);
        selected = new WritableValue<>(realm, false, Boolean.class);
        setBackgroundMode(SWT.INHERIT_FORCE);
        addListener(SWT.Paint, e -> paintFrame(e.gc));
        addListener(SWT.Resize, e -> arrange());
        props.addValueChangeListener(e -> refresh());
        selected.addValueChangeListener(e -> refresh());
        hook(this);
    }

    /** Shows the data in the widgets. May add and dispose them, and change their CSS classes. */
    protected abstract void render(T data);

    /** The sheet of the library. A program with styles of its own applies them here. */
    protected void applyStyles() {
        Styles.apply(this);
    }

    /** Shows the same object again, for data that changes inside. */
    public final void refresh() {
        if (isDisposed() || props.getValue() == null) {
            return;
        }
        render(props.getValue());
        hookChildren(this);
        restyle();
        arrange();
    }

    public void onTap(Consumer<T> listener) {
        addListener(SWT.Selection, e -> listener.accept(props.getValue()));
    }

    public void onLongTap(Consumer<T> listener) {
        longTapListeners.add(listener);
    }

    public boolean isPressed() {
        return pressed;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        refresh();
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        Point size = super.computeSize(wHint, hHint, changed);

        return new Point(wHint == SWT.DEFAULT ? Math.max(size.x, minWidth) : size.x,
                hHint == SWT.DEFAULT ? Math.max(size.y, minHeight) : size.y);
    }

    public void setBorder(Color color, int width, int radius) {
        borderColor = color;
        borderWidth = width;
        borderRadius = radius;
        redraw();
    }

    public Color getBorderColor() {
        return borderColor;
    }

    public int getBorderWidth() {
        return borderWidth;
    }

    public int getBorderRadius() {
        return borderRadius;
    }

    public void setMinSize(int width, int height) {
        minWidth = width;
        minHeight = height;
    }

    public Point getMinSize() {
        return new Point(minWidth, minHeight);
    }

    /** Shows as much of the text as fits in the width; a label with SWT.WRAP is left to break it. */
    protected void setText(Label label, String text) {
        String shown = text == null ? "" : text;
        label.setData(FULL_TEXT, shown);
        show(label, shown);
    }

    /** Whether a tap on this child is a tap on the card. Not so for what is pressed or typed in by itself. */
    protected boolean isPartOfCard(Control child) {
        return !(child instanceof BaseSquareButton || child instanceof Button || child instanceof Text
                || child instanceof Combo || child instanceof Spinner);
    }

    private void restyle() {
        String styles = pressed + "|" + selected.getValue() + "|" + isEnabled() + classesOf(this);
        if (!styles.equals(appliedStyles)) {
            appliedStyles = styles;
            applyStyles();
        }
        redraw();
    }

    private String classesOf(Control control) {
        StringBuilder classes = new StringBuilder("|").append(control.hashCode()).append(WidgetElement.getCSSClass(control));
        if (control instanceof Composite) {
            for (Control child : ((Composite) control).getChildren()) {
                classes.append(classesOf(child));
            }
        }

        return classes.toString();
    }

    /** Layouts measure whole texts, so these come back before and are cut after. Styling puts layouts off. */
    private void arrange() {
        eachText(this, this::show);
        layout(true, true);
        if (isLayoutDeferred()) {
            getDisplay().asyncExec(() -> {
                if (!isDisposed()) {
                    eachText(this, this::cut);
                }
            });
        } else {
            eachText(this, this::cut);
        }
    }

    private void eachText(Composite parent, BiConsumer<Label, String> action) {
        for (Control child : parent.getChildren()) {
            if (child instanceof Label && child.getData(FULL_TEXT) != null) {
                action.accept((Label) child, (String) child.getData(FULL_TEXT));
            } else if (child instanceof Composite) {
                eachText((Composite) child, action);
            }
        }
    }

    private void cut(Label label, String text) {
        int width = label.getSize().x;
        if (width == 0 || (label.getStyle() & SWT.WRAP) != 0) {
            return;
        }
        GC gc = new GC(label);
        String shown = text;
        if (gc.textExtent(text).x > width) {
            String cut = text;
            while (!cut.isEmpty() && gc.textExtent(cut + ELLIPSIS).x > width) {
                cut = cut.substring(0, cut.length() - 1);
            }
            shown = cut + ELLIPSIS;
        }
        gc.dispose();
        show(label, shown);
    }

    private void show(Label label, String text) {
        String escaped = text.replace("&", "&&"); // Label reads '&' as a mnemonic
        if (!escaped.equals(label.getText())) {
            label.setText(escaped);
        }
    }

    private void paintFrame(GC gc) {
        Point size = getSize();
        gc.setAntialias(SWT.ON);
        gc.setBackground(getParent().getBackground());
        gc.fillRectangle(0, 0, size.x, size.y);
        gc.setBackground(getBackground());
        int arc = 2 * borderRadius;
        gc.fillRoundRectangle(0, 0, size.x - 1, size.y - 1, arc, arc);
        if (borderWidth > 0 && borderColor != null) {
            int inset = borderWidth / 2;
            gc.setForeground(borderColor);
            gc.setLineWidth(borderWidth);
            gc.drawRoundRectangle(inset, inset, size.x - 1 - 2 * inset, size.y - 1 - 2 * inset, arc, arc);
        }
    }

    /** Taps land on whatever child is under the finger, so every widget of the card forwards them. */
    private void hook(Control control) {
        if (control.getData(HOOKED) != null) {
            return;
        }
        control.setData(HOOKED, true);
        control.addListener(SWT.MouseDown, e -> {
            if (e.button == 1) {
                press(true);
                getDisplay().timerExec(LONG_TAP_MS, longTap);
            }
        });
        control.addListener(SWT.MouseUp, e -> {
            getDisplay().timerExec(-1, longTap);
            if (e.button == 1 && pressed) {
                press(false);
                Point size = control.getSize();
                if (e.x >= 0 && e.y >= 0 && e.x < size.x && e.y < size.y) {
                    notifyListeners(SWT.Selection, new Event());
                }
            }
        });
        control.addListener(SWT.DragDetect, e -> getDisplay().timerExec(-1, longTap));
        control.addListener(SWT.MenuDetect, e -> {
            getDisplay().timerExec(-1, longTap);
            pressed = true;
            longTap();
        });
    }

    private void hookChildren(Composite parent) {
        for (Control child : parent.getChildren()) {
            if (isPartOfCard(child)) {
                hook(child);
                if (child instanceof Composite) {
                    hookChildren((Composite) child);
                }
            }
        }
    }

    private void press(boolean down) {
        pressed = down;
        restyle();
    }

    /** Lets go of the press, so lifting the finger after it is not a tap as well. */
    private void longTap() {
        if (isDisposed() || !pressed) {
            return;
        }
        press(false);
        new ArrayList<>(longTapListeners).forEach(listener -> listener.accept(props.getValue()));
    }
}
