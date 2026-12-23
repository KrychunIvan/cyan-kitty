package ua.wildwinner.cyankitty.input;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.*;

import java.util.HashMap;
import java.util.Map;

/**
 * A caption above an input or on its left, the input in a frame, and what is wrong with it below. The input is any one control made inside:
 * <pre>
 * Field field = new Field(parent, "Price");
 * Text price = new Text(field, SWT.SINGLE);
 * </pre>
 * In CSS the frame has the states :focus and :invalid; its texts have the classes "caption" and "error".
 */
public class Field extends Composite {

    public static final String FOCUS = "focus";
    public static final String INVALID = "invalid";
    private static final String REST = "";

    private final Label caption;
    private final Label error;
    /** Stays until the next check: a field that shrinks while it is being corrected moves all the others. */
    private boolean errorPlace;
    private boolean invalid;
    private boolean focused;

    private final Map<String, Color> borderColors = new HashMap<>();
    private final Map<String, Integer> borderWidths = new HashMap<>();
    private int borderRadius;
    private int minHeight;
    private int lines;
    private int gap;
    private int captionWidth;
    private boolean captionPercent;
    private Point padding = new Point(0, 0);
    private Rectangle frame = new Rectangle(0, 0, 0, 0);

    /** @param title null for a field without a caption; an empty one still keeps the place on the left */
    public Field(Composite parent, String title) {
        super(parent, SWT.DOUBLE_BUFFERED);
        caption = title == null ? null : label("caption", title);
        error = label("error", "");
        error.setVisible(false);
        setLayout(new FieldLayout());
        addListener(SWT.Paint, e -> paintFrame(e.gc));
        addListener(SWT.MouseDown, e -> {
            if (frame.contains(e.x, e.y)) {
                focusText(e.x);
            }
        });
        Listener focus = e -> {
            if (e.widget instanceof Control && isInside((Control) e.widget)) {
                focused = e.type == SWT.FocusIn;
                redraw();
            }
        };
        getDisplay().addFilter(SWT.FocusIn, focus);
        getDisplay().addFilter(SWT.FocusOut, focus);
        addListener(SWT.Dispose, e -> {
            getDisplay().removeFilter(SWT.FocusIn, focus);
            getDisplay().removeFilter(SWT.FocusOut, focus);
        });
    }

    /** The field around the input, or null. */
    public static Field of(Control input) {
        Control parent = input;
        while (parent != null && !(parent instanceof Field)) {
            parent = parent instanceof Shell ? null : parent.getParent();
        }

        return (Field) parent;
    }

    public Control getInput() {
        for (Control child : getChildren()) {
            if (child != caption && child != error) {
                return child;
            }
        }

        return null;
    }

    public String getTitle() {
        return caption == null ? "" : caption.getText().replace("&&", "&");
    }

    public String getError() {
        return invalid ? error.getText().replace("&&", "&") : null;
    }

    /** Typing or choosing takes the error away by itself. */
    public void setError(String message) {
        invalid = message != null;
        errorPlace = invalid;
        if (invalid) {
            error.setText(message.replace("&", "&&"));
            Listener corrected = new Listener() {
                @Override
                public void handleEvent(Event event) {
                    getInput().removeListener(SWT.Modify, this);
                    getInput().removeListener(SWT.Selection, this);
                    hideError();
                }
            };
            getInput().addListener(SWT.Modify, corrected);
            getInput().addListener(SWT.Selection, corrected);
        }
        error.setVisible(invalid);
        requestLayout();
        redraw();
    }

    private void hideError() {
        invalid = false;
        error.setVisible(false);
        redraw();
    }

    /** What is in the frame now: "", {@link #FOCUS} or {@link #INVALID}. */
    public String getState() {
        return invalid ? INVALID : focused ? FOCUS : REST;
    }

    public void setBorderColor(String state, Color color) {
        borderColors.put(state, color);
        redraw();
    }

    public void setBorderWidth(String state, int width) {
        borderWidths.put(state, width);
        redraw();
    }

    public void setBorderRadius(int radius) {
        borderRadius = radius;
        redraw();
    }

    /** Of the frame. */
    public void setMinHeight(int height) {
        minHeight = height;
    }

    /** How many lines of a long text to show. */
    public void setLines(int lines) {
        this.lines = lines;
    }

    /** On the left of the input; with zero it is above. */
    public void setCaptionWidth(int width, boolean percent) {
        captionWidth = width;
        captionPercent = percent;
    }

    /** Between the caption, the frame and the error. */
    public void setGap(int gap) {
        this.gap = gap;
    }

    /** Between the frame and a text; whatever else is inside pads itself and gets only the vertical one. */
    public void setPadding(int horizontal, int vertical) {
        padding = new Point(horizontal, vertical);
    }

    public Rectangle getFrame() {
        return new Rectangle(frame.x, frame.y, frame.width, frame.height);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        getInput().setEnabled(enabled);
    }

    private Label label(String cssClass, String text) {
        Label label = new Label(this, SWT.WRAP);
        WidgetElement.setCSSClass(label, cssClass);
        label.setText(text.replace("&", "&&"));

        return label;
    }

    private boolean isInside(Control control) {
        return !isDisposed() && of(control) == this;
    }

    /** A finger hits the frame as often as the line of text in it. */
    private void focusText(int x) {
        if (getInput() instanceof Text) {
            Text text = (Text) getInput();
            text.setFocus();
            text.setSelection(x < text.getLocation().x ? 0 : text.getCharCount());
        }
    }

    private void paintFrame(GC gc) {
        Control input = getInput();
        if (input == null) {
            return;
        }
        gc.setAntialias(SWT.ON);
        gc.setBackground(input.getBackground());
        int arc = 2 * borderRadius;
        gc.fillRoundRectangle(frame.x, frame.y, frame.width - 1, frame.height - 1, arc, arc);
        String state = getState();
        int width = borderWidths.getOrDefault(state, borderWidths.getOrDefault(REST, 0));
        Color color = borderColors.getOrDefault(state, borderColors.get(REST));
        if (width > 0 && color != null) {
            int inset = width / 2;
            gc.setForeground(color);
            gc.setLineWidth(width);
            gc.drawRoundRectangle(frame.x + inset, frame.y + inset,
                    frame.width - 1 - 2 * inset, frame.height - 1 - 2 * inset, arc, arc);
        }
    }

    private class FieldLayout extends Layout {

        @Override
        protected Point computeSize(Composite composite, int wHint, int hHint, boolean flushCache) {
            int titleWidth = caption == null ? 0 : caption.computeSize(SWT.DEFAULT, SWT.DEFAULT, flushCache).x;
            Control input = getInput();
            int inputWidth = input == null || input instanceof Text ? 0 : input.computeSize(SWT.DEFAULT, SWT.DEFAULT, flushCache).x;
            int width = wHint == SWT.DEFAULT ? Math.max(titleWidth, inputWidth + 2 * padding.y) : wHint;
            int left = frameLeft(width);
            int height = frameTop(width) + frameHeight(width - left);
            if (left > 0) {
                height = Math.max(height, caption.computeSize(captionRoom(left), SWT.DEFAULT, flushCache).y);
            }
            if (errorPlace) {
                height += gap + error.computeSize(width - left, SWT.DEFAULT, flushCache).y;
            }

            return new Point(width, hHint == SWT.DEFAULT ? height : hHint);
        }

        @Override
        protected void layout(Composite composite, boolean flushCache) {
            Rectangle area = getClientArea();
            int left = frameLeft(area.width);
            int width = area.width - left;
            int top = frameTop(area.width);
            int below = errorPlace ? gap + error.computeSize(width, SWT.DEFAULT, flushCache).y : 0;
            frame = new Rectangle(left, top, width, Math.max(0, area.height - top - below));
            if (left > 0) {
                int height = Math.min(frame.height, caption.computeSize(captionRoom(left), SWT.DEFAULT, flushCache).y);
                caption.setBounds(0, (frame.height - height) / 2, captionRoom(left), height);
            } else if (caption != null) {
                caption.setBounds(0, 0, area.width, Math.max(0, top - gap));
            }
            error.setBounds(left, area.height - below + gap, width, Math.max(0, below - gap));
            Control input = getInput();
            if (input != null) {
                int side = padding(input);
                int inputWidth = Math.max(0, frame.width - 2 * side);
                int height = isLine(input) ? Math.min(input.computeSize(inputWidth, SWT.DEFAULT, flushCache).y, frame.height - 2 * padding.y)
                        : frame.height - 2 * padding.y;
                input.setBounds(left + side, top + (frame.height - height) / 2, inputWidth, Math.max(0, height));
            }
            redraw();
        }

        /** More than zero when the caption is on the left. */
        private int frameLeft(int width) {
            return caption == null ? 0 : captionPercent ? width * captionWidth / 100 : captionWidth;
        }

        private int captionRoom(int left) {
            return Math.max(0, left - padding.x);
        }

        private int frameTop(int width) {
            return getTitle().isEmpty() || frameLeft(width) > 0 ? 0 : caption.computeSize(width, SWT.DEFAULT).y + gap;
        }

        private int frameHeight(int width) {
            Control input = getInput();
            if (input == null) {
                return minHeight;
            }
            int wanted = lines > 0 ? lines * ((Text) input).getLineHeight()
                    : input.computeSize(Math.max(0, width - 2 * padding(input)), SWT.DEFAULT).y;

            return Math.max(minHeight, wanted + 2 * padding.y);
        }

        private int padding(Control input) {
            return input instanceof Text ? padding.x : padding.y;
        }

        private boolean isLine(Control input) {
            return input instanceof Text && (input.getStyle() & SWT.MULTI) == 0;
        }
    }
}
