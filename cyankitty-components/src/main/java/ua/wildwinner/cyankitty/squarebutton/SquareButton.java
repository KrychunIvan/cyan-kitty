package ua.wildwinner.cyankitty.squarebutton;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Event;
import ua.wildwinner.cyankitty.theme.Styles;

public class SquareButton extends BaseSquareButton {

    private boolean selection = false;
    private int style;
    private Color checkedColor, checkedColor2, checkedBorderColor, checkedFontColor;
    private String badge = "";
    private Color badgeColor, badgeFontColor;
    private Font badgeFont;
    private int badgePadding, badgeBorder;

    public SquareButton(Composite parent, int style) {
        super(parent, style);
        this.style = style;
    }

    @Override
    public void setDefaultColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        super.setDefaultColors(bgColor1, bgColor2, bdrColor, fntColor);
        super.setHoverColors(changeBrightness(bgColor1, 0.9f), changeBrightness(bgColor2, 0.9f),
                changeBrightness(bdrColor, 0.9f), changeBrightness(fntColor, 0.9f));
        setSelectedColors(changeBrightness(bgColor1, 0.8f), changeBrightness(bgColor2, 0.8f),
                changeBrightness(bdrColor, 0.8f), changeBrightness(fntColor, 0.8f));
        setClickedColors(changeBrightness(bgColor1, 0.7f), changeBrightness(bgColor2, 0.7f),
                changeBrightness(bdrColor, 0.7f), changeBrightness(fntColor, 0.7f));
    }

    @Override
    public void setClickedColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        super.setClickedColors(bgColor1, bgColor2, bdrColor, fntColor);
    }

    @Override
    public void setSelectedColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        super.setSelectedColors(bgColor1, bgColor2, bdrColor, fntColor);
    }

    private Color changeBrightness(Color color, float factor) {
        if (color == null) {
            return null;
        }
        float[] hsb = color.getRGB().getHSB();
        // Increase the brightness to factor
        float brightness = hsb[2] * factor;
        brightness = brightness >= 1 ? 1 : brightness;
        if (hsb[0] == 0 && brightness == 1) {
            hsb[0] += 20;
        }
        java.awt.Color c = java.awt.Color.getHSBColor(hsb[0] / 360f, hsb[1], brightness);

        return getSavedColor(c.getRed(), c.getGreen(), c.getBlue());
    }

    public boolean isToggle() {
        return (style & SWT.TOGGLE) != 0;
    }

    public boolean getSelection() {
        this.checkWidget();
        if (!isDisposed() && ((style & SWT.TOGGLE) != 0)) {
            return selection;
        }
        return false;
    }

    public void setSelection(boolean selected) {
        this.checkWidget();
        if ((style & SWT.TOGGLE) == 0) return;
        if (isEnabled()) {
            this.selection = selected;
            setNormalColor(null);
        }
    }

    public String getBadge() {
        checkWidget();
        return badge;
    }

    /** A count in a circle in the top right corner, over whatever is there. Empty takes it away. */
    public void setBadge(String badge) {
        checkWidget();
        if (badge == null) {
            SWT.error(SWT.ERROR_NULL_ARGUMENT);
        }
        this.badge = badge;
        contentChanged();
    }

    public void setBadgeStyle(Color fill, Color font, String family, int fontSize, int padding, int border) {
        badgeColor = fill;
        badgeFontColor = font;
        badgeFont = Styles.font(family, fontSize, SWT.NORMAL);
        badgePadding = padding;
        badgeBorder = border;
        contentChanged();
    }

    @Override
    protected void drawContent(GC gc, Rectangle area) {
        super.drawContent(gc, area);
        gc.setAdvanced(false); // measured and drawn by GDI, as everywhere
        drawBadge(gc, placeBadge(gc, area));
    }

    /** Empty when there is no badge, or no style for it yet. */
    protected Rectangle placeBadge(GC gc, Rectangle area) {
        if (badge.isEmpty() || badgeFont == null) {
            return new Rectangle(0, 0, 0, 0);
        }
        gc.setFont(badgeFont);
        Point text = gc.stringExtent(badge);
        int height = text.y + 2 * badgeBorder;
        int width = Math.max(height, text.x + 2 * (badgePadding + badgeBorder));

        return new Rectangle(area.width - width - badgeBorder, badgeBorder, width, height);
    }

    protected void drawBadge(GC gc, Rectangle place) {
        if (place.isEmpty()) {
            return;
        }
        gc.setAntialias(SWT.ON);
        if (badgeBorder > 0) {
            fillPill(gc, place, 0, badgeFontColor);
        }
        fillPill(gc, place, badgeBorder, badgeColor);
        gc.setAdvanced(false);

        gc.setFont(badgeFont);
        Point text = gc.stringExtent(badge);
        gc.setForeground(badgeFontColor);
        gc.drawString(badge, place.x + (place.width - text.x) / 2, place.y + (place.height - text.y) / 2, true);
    }

    private void fillPill(GC gc, Rectangle area, int inset, Color color) {
        int height = area.height - 2 * inset;
        gc.setBackground(color);
        gc.fillRoundRectangle(area.x + inset, area.y + inset, area.width - 2 * inset, height, height, height);
    }

    @Override
    public Color getBackground() {
        return backgroundColor;
    }

    /** Of a chosen toggle. Without them it looks as under the finger. */
    public void setCheckedColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        checkedColor = bgColor1;
        checkedColor2 = bgColor2;
        checkedBorderColor = bdrColor;
        checkedFontColor = fntColor;
    }

    @Override
    protected void setNormalColor(Event e) {
        if (selection) {
            setCheckedColor(1);
        } else {
            super.setNormalColor(e);
        }
    }

    @Override
    protected void setHoverColor(Event e) {
        if (selection) {
            setCheckedColor(0.9f);
        } else {
            super.setHoverColor(e);
        }
    }

    @Override
    protected void setSelectedColor(Event e) {
        if (selection) {
            setCheckedColor(0.8f);
        } else {
            super.setSelectedColor(e);
        }
    }

    /** After the colours were set: the ones being shown were taken before. */
    public void refreshColors() {
        boolean wasEnabled = enabled;
        enabled = true;
        if (!wasEnabled) {
            setInactiveColor(null);
        } else if (isFocused) {
            setSelectedColor(null);
        } else {
            setNormalColor(null);
        }
        enabled = wasEnabled;
    }

    private void setCheckedColor(float brightness) {
        if (checkedColor != null) {
            setMouseEventColor(checkedColor, checkedColor2, checkedBorderColor, checkedFontColor);
        } else if (brightness == 1) {
            setMouseEventColor(clickedColor, clickedColor2, clickedBorderColor, clickedFontColor);
        } else {
            setMouseEventColor(changeBrightness(clickedColor, brightness), changeBrightness(clickedColor2, brightness),
                    changeBrightness(clickedBorderColor, brightness), clickedFontColor);
        }
    }
}
