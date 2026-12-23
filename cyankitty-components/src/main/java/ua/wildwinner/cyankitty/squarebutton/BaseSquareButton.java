package ua.wildwinner.cyankitty.squarebutton;

/*
 * Copyright (C) 2009-2010 Strategic Network Applications, Inc. <snapps.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Modified for Cyan Kitty.

import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.DisposeEvent;
import org.eclipse.swt.events.PaintEvent;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.*;

/**
 * The SquareButton class is a simple SWT widget that can be used in place of
 * a native SWT button. Unlike the native button, this should look exactly the
 * same on all platforms, which is very helpful when designing tightly spaced
 * multi-platform layouts (I'm looking at you, gigantic blue Mac OS X buttons).
 * <p>
 * Here's a simple example:
 * <p><code>
 * SquareButton myButton = new SquareButton(composite, SWT.NONE);<br>
 * myButton.setText("This is my button"); <br>
 * myButton.addSelectionListener(new SelectionAdapter() { <br>
 * public void widgetSelected(SelectionEvent event) { <br>
 * doSomethingAmazing();    // the click action <br>
 * } <br>
 * }); <br>
 * </code><p>
 * The default button style looks sort of similar to the buttons on the Gmail
 * web interface. You can very easily create your own styles that look different.
 * Colors can be specified for when the button is unselected, inactive, focused,
 * clicked, and hovered over. If two different background colors are specified
 * for a given button style, the button background will be a top-to-bottom
 * blended gradient of the two colors.
 * <p>
 * You can also specify a background image to be used, either cropped, centered,
 * stretched, tiled, or set such that the button is exactly the size of the
 * background image.
 * <p>
 * This code may be used under the terms of the Apache license, version 2.0.
 * Copyright 2009-2010 Strategic Network Applications, Inc. (http://www.snapps.com).
 * <p>
 *
 * @author Julian Robichaux
 * @version 1.0
 */


public class BaseSquareButton extends Canvas {
    public static int BG_IMAGE_CROP = 0;
    public static int BG_IMAGE_STRETCH = 1;
    public static int BG_IMAGE_TILE = 2;
    public static int BG_IMAGE_CENTER = 3;
    public static int BG_IMAGE_FIT = 4;
    private int outlineOffset;
    private int outlineWidth;
    protected Listener keyListener;
    protected Image image, backgroundImage;
    protected String text;
    protected Font font = super.getFont();
    protected Color fontColor, hoverFontColor, clickedFontColor, inactiveFontColor, selectedFontColor;
    protected Color borderColor, hoverBorderColor, clickedBorderColor, inactiveBorderColor, selectedBorderColor;
    protected Color currentColor, currentColor2, currentFontColor, currentBorderColor;
    protected Color backgroundColor, backgroundColor2;
    protected Color clickedColor, clickedColor2;
    protected Color hoverColor, hoverColor2;
    protected Color inactiveColor, inactiveColor2;
    protected Color selectedColor, selectedColor2;
    protected int innerMarginWidth;
    protected int innerMarginHeight;
    protected int borderWidth;
    protected int imagePadding;
    protected boolean enabled = true;
    protected boolean roundedCorners = true;
    protected boolean isFocused = false;
    protected boolean selectionBorder = true;
    protected int backgroundImageStyle = 0;
    protected int imageStyle = 0;
    /** Less than zero: a tenth of the height, as it was before the style sheets. */
    private int borderRadius = -1;
    private int minWidth, minHeight;
    private int lastWidth, lastHeight;

    private static final int superSampling = Integer.parseInt(System.getProperty("bsb.super-sampling-rate", "2"));

    // to avoid collision with SWT.EMBEDDED which prevent send traverse event
    private static final int CENTER = SWT.CASCADE;

    public BaseSquareButton(Composite parent, int style) {
        super(parent, checkStyle(style));
        this.setBackgroundMode(SWT.INHERIT_DEFAULT);

        setDefaultColors();
        addListeners();
    }

    private static int checkStyle(int style) {
        if ((style & SWT.CENTER) != 0) {
            style = style & ~SWT.CENTER | CENTER;
        }
        style |= SWT.NO_REDRAW_RESIZE | SWT.NO_MERGE_PAINTS | SWT.DOUBLE_BUFFERED;
        return style;
    }

    protected void widgetDisposed(DisposeEvent e) {
        // TODO clean up here (listeners?)
    }

    protected void addListeners() {
        addDisposeListener(BaseSquareButton.this::widgetDisposed);

        addPaintListener(BaseSquareButton.this::paintControl);

        // NO_REDRAW_RESIZE keeps SWT from repainting on resize, so a growing button would only
        // paint the newly-exposed strip and leave the previously-centered content as a ghost.
        // Force a full redraw on resize; DOUBLE_BUFFERED keeps it flicker-free.
        this.addListener(SWT.Resize, e -> redraw());

        // MOUSE EVENTS
        this.addListener(SWT.MouseEnter, BaseSquareButton.this::setHoverColor);
        this.addListener(SWT.MouseExit, e -> {
            if (isFocused) {
                BaseSquareButton.this.setSelectedColor(e);
            } else {
                BaseSquareButton.this.setNormalColor(e);
            }
        });
        this.addListener(SWT.MouseUp, e -> {
            if (e.button == 1) {
                BaseSquareButton.this.setHoverColor(e);
                if ((e.count == 1) && enabled && (getClientArea().contains(e.x, e.y))) {
                    doButtonClicked();
                }
            }
        });
        this.addListener(SWT.MouseHover, BaseSquareButton.this::setHoverColor);
        this.addListener(SWT.MouseDown, e -> {
            if (e.button == 1) {
                BaseSquareButton.this.setClickedColor(e);
            }
        });

        // TAB TRAVERSAL (a KeyDown listener is also required)
        this.addListener(SWT.Traverse, e -> {
            switch (e.detail) {
                case SWT.TRAVERSE_ESCAPE:
                case SWT.TRAVERSE_RETURN:
                case SWT.TRAVERSE_TAB_NEXT:
                case SWT.TRAVERSE_TAB_PREVIOUS:
                case SWT.TRAVERSE_PAGE_NEXT:
                case SWT.TRAVERSE_PAGE_PREVIOUS:
                    e.doit = true;
                    break;
            }
        });
        this.addListener(SWT.FocusIn, e -> {
            isFocused = true;
            BaseSquareButton.this.setSelectedColor(e);
            redraw();
        });
        this.addListener(SWT.FocusOut, e -> {
            isFocused = false;
            BaseSquareButton.this.setNormalColor(e);
            redraw();
        });

        this.addListener(SWT.KeyUp, e -> {
            isFocused = true;
            BaseSquareButton.this.setSelectedColor(e);
            redraw();
        });
        keyListener = e -> {
            // required for tab traversal to work
            switch (e.character) {
                case ' ':
                case '\r':
                case '\n':
                    BaseSquareButton.this.setClickedColor(e);
                    redraw();
                    doButtonClicked();
                    break;
            }
        };
        setTraversable(true);
    }

    /**
     * SelectionListeners are notified when the button is clicked
     *
     * @param listener
     */
    public void addSelectionListener(SelectionListener listener) {
        addListener(SWT.Selection, new TypedListener(listener));
    }

    public void removeSelectionListener(SelectionListener listener) {
        removeListener(SWT.Selection, listener);
    }

    protected void setTraversable(boolean canTraverse) {
        // TODO is there a better way to do this?
        try {
            if (canTraverse)
                this.addListener(SWT.KeyDown, keyListener);
            else
                this.removeListener(SWT.KeyDown, keyListener);
        } catch (Exception ignore) {
        }
    }

    protected void doButtonClicked() {
        Event e = new Event();
        e.item = this;
        e.widget = this;
        e.type = SWT.Selection;
        notifyListeners(SWT.Selection, e);
    }

    /** Those of a native control, until a style sheet or the program sets others. */
    protected void setDefaultColors() {
        fontColor = hoverFontColor = clickedFontColor = inactiveFontColor = selectedFontColor = getForeground();
        borderColor = hoverBorderColor = clickedBorderColor = inactiveBorderColor = selectedBorderColor = getForeground();
        backgroundColor = hoverColor = clickedColor = inactiveColor = selectedColor = super.getBackground();
        backgroundColor2 = hoverColor2 = clickedColor2 = inactiveColor2 = selectedColor2 = super.getBackground();
    }

    protected Color getSavedColor(int r, int g, int b) {
        String colorString = "SB_DEFAULT:" + r + "-" + g + "-" + b;
        ColorRegistry colorRegistry = JFaceResources.getColorRegistry();
        if (!colorRegistry.hasValueFor(colorString)) {
            colorRegistry.put(colorString, new RGB(r, g, b));
        }
        return colorRegistry.get(colorString);
    }

    protected void setNormalColor(Event e) {
        setMouseEventColor(backgroundColor, backgroundColor2, borderColor, fontColor);
    }

    protected void setHoverColor(Event e) {
        setMouseEventColor(hoverColor, hoverColor2, hoverBorderColor, hoverFontColor);
    }

    protected void setClickedColor(Event e) {
        setMouseEventColor(clickedColor, clickedColor2, clickedBorderColor, clickedFontColor);
    }

    protected void setInactiveColor(Event e) {
        setMouseEventColor(inactiveColor, inactiveColor2, inactiveBorderColor, inactiveFontColor);
    }

    protected void setSelectedColor(Event e) {
        setMouseEventColor(selectedColor, selectedColor2, selectedBorderColor, selectedFontColor);
    }

    protected void setMouseEventColor(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (!this.enabled)
            return;

        if (currentColor == null) {
            currentColor = backgroundColor;
            currentColor2 = backgroundColor2;
            currentBorderColor = borderColor;
            currentFontColor = fontColor;
        }

        boolean redrawFlag = false;
        if ((bgColor1 != null) && (!currentColor.equals(bgColor1))) {
            currentColor = currentColor2 = bgColor1;
            if (bgColor2 != null) {
                currentColor2 = bgColor2;
            }
            redrawFlag = true;
        }
        if ((bdrColor != null) && (!currentBorderColor.equals(bdrColor))) {
            currentBorderColor = bdrColor;
            redrawFlag = true;
        }
        if ((fntColor != null) && (!currentFontColor.equals(fntColor))) {
            currentFontColor = fntColor;
            redrawFlag = true;
        }
        if (redrawFlag) {
            redraw();
        }
    }

    private void paintControl(PaintEvent e) {
        if (currentColor == null) {
            currentColor = backgroundColor;
            currentColor2 = backgroundColor2;
            currentBorderColor = borderColor;
            currentFontColor = fontColor;
        }

        if (getClientArea().isEmpty()) {
            return;
        }
        GC gc = e.gc;
        gc.setAdvanced(true);
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON);
        gc.setInterpolation(SWT.HIGH);
        Rectangle r = getClientArea();

        int side = Math.min(r.width, r.height);
        int arc = borderRadius < 0 ? Math.min(Math.max(borderWidth, r.height / 10), side / 2)
                : Math.min(borderRadius * 2, side);
        if (roundedCorners) {
            drawRoundedButton(gc, r, arc, superSampling);
        } else {
            drawRectangleButton(gc, r);
        }

        drawBackgroundImage(gc, r);

        if (isFocused && selectionBorder && outlineWidth > 0) {
            drawFocus(gc, r, arc);
        }

        drawContent(gc, r);
    }

    /** Over the filled shape. */
    protected void drawContent(GC gc, Rectangle r) {
        drawTextAndImage(gc, innerMarginWidth, innerMarginHeight,
                r.width - innerMarginWidth * 2, r.height - innerMarginHeight * 2);
    }

    /** Smoothing is the most expensive part of painting, and a page of buttons needs one or two shapes. */
    private void drawRoundedButton(GC gc, Rectangle r, int arc, int S) {
        Color outside = getParent().getBackground();
        String key = r.width + "x" + r.height + " " + arc + " " + borderWidth + currentColor.getRGB()
                + currentColor2.getRGB() + currentBorderColor.getRGB() + outside.getRGB();
        Image shape = ShapeCache.of(getDisplay()).get(key, () -> createRoundedShape(r, arc, S, outside));
        gc.setAdvanced(false); // a plain copy, much faster
        gc.drawImage(shape, r.x, r.y);
        gc.setAdvanced(true);
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON);
        gc.setInterpolation(SWT.HIGH);
    }

    private Image createRoundedShape(Rectangle r, int arc, int S, Color outside) {
        Image large = createLargeShape(r, arc, Math.max(1, S), outside);
        Image shape = new Image(getDisplay(), r.width, r.height);
        GC gc = new GC(shape);
        gc.setAdvanced(true);
        gc.setInterpolation(SWT.HIGH);
        Rectangle size = large.getBounds();
        gc.drawImage(large, 0, 0, size.width, size.height, 0, 0, r.width, r.height);
        gc.dispose();
        large.dispose();

        return shape;
    }

    private Image createLargeShape(Rectangle r, int arc, int S, Color bgc) {
        int w = Math.max(2, r.width * S);
        int h = Math.max(2, r.height * S);
        int arcS = Math.max(1, arc * S);

        Image ssBuf = new Image(getDisplay(), w, h);
        GC g = new GC(ssBuf);
        try {
            g.setAdvanced(true);
            g.setAntialias(SWT.ON);
            g.setTextAntialias(SWT.ON);
            g.setInterpolation(SWT.HIGH);

            g.setBackground(bgc);
            g.fillRectangle(0, 0, w, h);

            Path pFill = roundedRectangle(g, 0, 0, w, h, arcS, arcS);
            Pattern grad = new Pattern(getDisplay(), 0, 0, 0, h, currentColor, currentColor2);
            try {
                g.setBackgroundPattern(grad);
                g.fillPath(pFill);
            } finally {
                g.setBackgroundPattern(null);
                grad.dispose();
                pFill.dispose();
            }

            if (borderWidth == 0) {
                return ssBuf;
            }
            float lw = Math.max(1f, borderWidth * (float) S);
            float inset = lw / 2f;
            float arcStroke = Math.max(1f, arcS - lw);

            Path pStroke = roundedRectangle(g, inset, inset, w - 2f * inset, h - 2f * inset, arcStroke, arcStroke);
            g.setLineWidth(Math.max(1, Math.round(lw)));
            g.setLineJoin(SWT.JOIN_ROUND);
            g.setLineCap(SWT.CAP_ROUND);
            g.setForeground(currentBorderColor);
            g.drawPath(pStroke);
            pStroke.dispose();

            return ssBuf;
        } finally {
            g.dispose();
        }
    }

    private Path roundedRectangle(GC gc, float x, float y, float w, float h, float dW, float dH) {
        float rx = Math.max(0, dW) / 2f, ry = Math.max(0, dH) / 2f;
        float R = x + w, B = y + h;
        rx = Math.min(rx, (R - x) / 2f);
        ry = Math.min(ry, (B - y) / 2f);

        Path p = new Path(gc.getDevice());
        p.moveTo(x, y + ry);
        p.addArc(x, y, 2 * rx, 2 * ry, 180, -90);
        p.lineTo(R - rx, y);
        p.addArc(R - 2 * rx, y, 2 * rx, 2 * ry, 90, -90);
        p.lineTo(R, B - ry);
        p.addArc(R - 2 * rx, B - 2 * ry, 2 * rx, 2 * ry, 0, -90);
        p.lineTo(x + rx, B);
        p.addArc(x, B - 2 * ry, 2 * rx, 2 * ry, 270, -90);
        p.lineTo(x, y + ry);
        p.close();
        return p;
    }

    private void drawRectangleButton(GC gc, Rectangle r) {
        gc.setLineWidth(borderWidth);
        gc.setForeground(currentBorderColor);
        gc.drawRectangle(r.x + borderWidth / 2, r.y + borderWidth / 2,
                r.width - borderWidth, r.height - borderWidth);

        gc.setClipping(r.x + borderWidth, r.y + borderWidth,
                r.width - 2 * borderWidth,
                r.height - 2 * borderWidth);
        gc.setForeground(currentColor);
        gc.setBackground(currentColor2);
        gc.fillGradientRectangle(r.x + borderWidth, r.y + borderWidth,
                r.width - 2 * borderWidth,
                r.height - 2 * borderWidth, true);
        gc.setClipping((Region) null);

//        drawBackgroundImage(gc, r); ?
    }

    private void drawFocus(GC gc, Rectangle r, int arc) {
        gc.setLineWidth(outlineWidth);
        gc.setLineStyle(SWT.LINE_DOT);
        gc.setLineCap(SWT.CAP_ROUND);
        gc.setLineJoin(SWT.JOIN_ROUND);
        gc.setForeground(clickedBorderColor);

        if (roundedCorners) {
            Path focus = roundedRectangle(gc,
                    r.x + outlineOffset, r.y + outlineOffset,
                    r.width - 2 * outlineOffset - 1, r.height - 2 * outlineOffset - 1,
                    Math.max(1, arc - 2 * outlineOffset),
                    Math.max(1, arc - 2 * outlineOffset));
            gc.drawPath(focus);
            focus.dispose();
        } else {
            gc.drawRectangle(r.x + outlineOffset, r.y + outlineOffset,
                    r.width - 2 * outlineOffset, r.height - 2 * outlineOffset);
        }
        gc.setLineDash(null);
    }

    private Path roundedRectangle(GC gc, int x, int y, int w, int h, int rW, int rH) {
        Path p = new Path(gc.getDevice());

        p.moveTo(x + rW, y);
        p.addArc(x + w - rW, y, rW, rH, 90, -90);
        p.addArc(x + w - rW, y + h - rH, rW, rH, 0, -90);
        p.addArc(x, y + h - rH, rW, rH, 270, -90);
        p.addArc(x, y, rW, rH, 180, -90);
        p.close();

        return p;
    }

    private Point calculateContentSize(Point textSize, Point imageSize) {
        int totalContentWidth = imageSize.x + textSize.x + (textSize.x != 0 && imageSize.x != 0 ? imagePadding : 0);
        int totalContentHeight = Math.max(textSize.y, imageSize.y);

        if ((getStyle() & SWT.TOP) != 0 || (getStyle() & SWT.BOTTOM) != 0) {
            totalContentWidth = Math.max(textSize.x, imageSize.x);
            totalContentHeight = imageSize.y + textSize.y + (textSize.y != 0 && imageSize.y != 0 ? imagePadding : 0);
        }

        return new Point(totalContentWidth, totalContentHeight);
    }

    protected Point imagePosition(GC gc) {
        gc.setFont(font);
        Point size = getSize();
        int x = innerMarginWidth;
        int y = innerMarginHeight;
        int width = size.x - innerMarginWidth * 2;
        int height = size.y - innerMarginHeight * 2;
        if (text != null || image != null) {
            int textWidth = 0;
            int textHeight = 0;
            int imageWidth = 0;
            int imageHeight = 0;

            if (image != null) {
                ImageData imageData = image.getImageData();
                imageWidth = imageData.width;
                imageHeight = imageData.height;
            }

            if (text != null) {
                int lineH = gc.getFontMetrics().getHeight();
                for (String ln : wrappedLines(gc, imageWidth, getSize().x)) {
                    textWidth = Math.max(textWidth, gc.stringExtent(ln).x);
                    textHeight += lineH;
                }
            }

            Point contentSize = calculateContentSize(new Point(textWidth, textHeight), new Point(imageWidth, imageHeight));

            int contentX = x + (width - contentSize.x) / 2;
            int contentY = y + (height - contentSize.y) / 2;

            int contentCenterX = contentX + contentSize.x / 2;
            int contentCenterY = contentY + contentSize.y / 2;

            int imageX, imageY;

            int style = getStyle();
            if ((style & SWT.TOP) != 0) {
                imageX = contentCenterX - imageWidth / 2;
                imageY = contentY;
            } else if ((style & SWT.BOTTOM) != 0) {
                imageX = contentCenterX - imageWidth / 2;
                imageY = contentY + textHeight + (text != null ? imagePadding : 0);
            } else if ((style & SWT.RIGHT) != 0) {
                imageX = contentX + textWidth + (text != null ? imagePadding : 0);
                imageY = contentCenterY - imageHeight / 2;
            } else {
                imageX = contentX;
                imageY = contentCenterY - imageHeight / 2;
            }
            return new Point(imageX, imageY);
        }
        return new Point(x, y);
    }

    /**
     * The text broken into display lines: on explicit line breaks always, and - when SWT.WRAP is set
     * and the button already has a width - greedily word-wrapped to the space left after the icon
     * (the full interior for a vertical TOP/BOTTOM layout, interior minus the icon for a side layout).
     * A single word wider than that space overflows on its own line rather than being split mid-word.
     */
    private String[] wrappedLines(GC gc, int imageWidth, int width) {
        if (text == null) {
            return new String[0];
        }
        String[] paragraphs = text.split("\\R");
        if ((getStyle() & SWT.WRAP) == 0) {
            return paragraphs;
        }
        boolean vertical = (getStyle() & SWT.TOP) != 0 || (getStyle() & SWT.BOTTOM) != 0;
        int avail = width - innerMarginWidth * 2
                - (vertical ? 0 : imageWidth + (imageWidth != 0 ? imagePadding : 0));
        if (avail <= 0) {
            return paragraphs;
        }
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (String paragraph : paragraphs) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() == 0 || gc.stringExtent(candidate).x <= avail) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            lines.add(line.toString());
        }
        return lines.toArray(new String[0]);
    }

    private void drawTextAndImage(GC gc, int x, int y, int width, int height) {
        gc.setFont(font);
        gc.setForeground(currentFontColor);

        if (text != null || image != null) {
            int textWidth = 0, textHeight = 0, imageWidth = 0, imageHeight = 0;

            FontMetrics fm = gc.getFontMetrics();
            int lineH = fm.getHeight();

            if (image != null) {
                ImageData imageData = image.getImageData();
                imageWidth = imageData.width;
                imageHeight = imageData.height;
            }

            String[] lines = new String[0];
            if (text != null) {
                lines = wrappedLines(gc, imageWidth, getSize().x);
                for (String ln : lines) {
                    int w = gc.stringExtent(ln).x;
                    if (w > textWidth) {
                        textWidth = w;
                    }
                }
                textHeight = lineH * lines.length;
            }

            Point contentSize = calculateContentSize(new Point(textWidth, textHeight),
                    new Point(imageWidth, imageHeight));

            int contentX = x + (width - contentSize.x) / 2;
            int contentY = y + (height - contentSize.y) / 2;

            int contentCenterX = contentX + contentSize.x / 2;
            int contentCenterY = contentY + contentSize.y / 2;

            int textX, textY, imageX, imageY;
            int style = getStyle();
            if ((style & SWT.UP) != 0) {
                textX = contentCenterX - textWidth / 2;
                textY = contentY + imageHeight + (image != null ? imagePadding : 0);
                imageX = contentCenterX - imageWidth / 2;
                imageY = contentY;
            } else if ((style & SWT.DOWN) != 0) {
                textX = contentCenterX - textWidth / 2;
                textY = contentY;
                imageX = contentCenterX - imageWidth / 2;
                imageY = contentY + textHeight + (text != null ? imagePadding : 0);
            } else if ((style & SWT.RIGHT) != 0) {
                textX = contentX;
                textY = contentCenterY - textHeight / 2;
                imageX = contentX + textWidth + (text != null ? imagePadding : 0);
                imageY = contentCenterY - imageHeight / 2;
            } else {
                textX = contentX + imageWidth + (image != null ? imagePadding : 0);
                textY = contentCenterY - textHeight / 2;
                imageX = contentX;
                imageY = contentCenterY - imageHeight / 2;
            }

            if (image != null) {
                gc.drawImage(image, imageX, imageY);
            }

            if (text != null) {
                drawTextLines(gc, lines, textX, textY, lineH);
            }
        }
    }

    private void drawTextLines(GC gc, String[] lines, int x, int topY, int lineH) {
        final int flags = SWT.DRAW_TRANSPARENT;
        int maxW = 0;
        int[] widths = new int[lines.length];
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            int w = gc.stringExtent(ln).x;
            widths[i] = w;
            if (w > maxW) {
                maxW = w;
            }
        }
        for (int i = 0; i < lines.length; i++) {
            String ln = lines[i];
            int w = widths[i];
            int xOff = 0;
            if ((getStyle() & CENTER) != 0) {
                xOff = (maxW - w) / 2;
            } else if ((getStyle() & SWT.RIGHT_TO_LEFT) != 0) {
                xOff = maxW - w;
            }

            gc.drawText(ln, x + xOff, topY, flags);
            topY += lineH;
        }
    }

    private void drawBackgroundImage(GC gc, Rectangle rect) {
        if (backgroundImage == null) {
            return;
        }

        Rectangle imgBounds = backgroundImage.getBounds();

        if (backgroundImageStyle == BG_IMAGE_STRETCH) {
            gc.drawImage(backgroundImage, 0, 0, imgBounds.width, imgBounds.height, rect.x, rect.y, rect.width, rect.height);
        } else if (backgroundImageStyle == BG_IMAGE_CENTER) {
            int x = (imgBounds.width - rect.width) / 2;
            int y = (imgBounds.height - rect.height) / 2;
            Rectangle centerRect = new Rectangle(rect.x, rect.y, rect.width, rect.height);
            if (x < 0) {
                centerRect.x -= x;
                x = 0;
            }
            if (y < 0) {
                centerRect.y -= y;
                y = 0;
            }
            drawClippedImage(gc, backgroundImage, x, y, centerRect);

        } else if (backgroundImageStyle == BG_IMAGE_TILE) {
            for (int y = 0; y < rect.height; y += imgBounds.height) {
                Rectangle tileRect = new Rectangle(rect.x, y + rect.y, rect.width, rect.height - y);

                for (int x = 0; x < rect.width; x += imgBounds.width) {
                    tileRect.x += drawClippedImage(gc, backgroundImage, 0, 0, tileRect);
                    tileRect.width -= x;
                }
            }

        } else {
            // default is BG_IMAGE_CROP
            drawClippedImage(gc, backgroundImage, 0, 0, rect);
        }
    }

    private int drawClippedImage(GC gc, Image image, int x, int y, Rectangle rect) {
        if (image == null) {
            return 0;
        }
        Rectangle imgBounds = image.getBounds();
        int width = Math.min(imgBounds.width - x, rect.width);
        int height = Math.min(imgBounds.height - y, rect.height);
        gc.drawImage(image, x, y, width, height, rect.x, rect.y, width, height);

        return width;
    }

    public Point computeSize(int wHint, int hHint, boolean changed) {
        if ((wHint == SWT.DEFAULT) && (hHint == SWT.DEFAULT) && !changed &&
                (lastWidth > 0) && (lastHeight > 0)) {
            return new Point(lastWidth, lastHeight);
        }

        Point imageSize = new Point(0, 0);
        Point textSize = new Point(0, 0);
        if (image != null) {
            Rectangle bounds = image.getBounds();
            imageSize = new Point(bounds.width, bounds.height);
        }
        if (text != null) {
            GC gc = new GC(this);
            // Measure in the same GC mode paintControl draws in: advanced (GDI+) text is a few px wider
            // than plain GDI, and measuring plain made SWT.WRAP labels wrap and clip at paint time.
            gc.setAdvanced(true);
            gc.setTextAntialias(SWT.ON);
            gc.setFont(font);
            if (wHint == SWT.DEFAULT) {
                textSize = gc.textExtent(text);
            } else {
                for (String line : wrappedLines(gc, imageSize.x, wHint)) {
                    textSize.x = Math.max(textSize.x, gc.stringExtent(line).x);
                    textSize.y += gc.getFontMetrics().getHeight();
                }
            }
            gc.dispose();
        }

        Point content = calculateContentSize(textSize, imageSize);
        int width = Math.max(minWidth, content.x + innerMarginWidth * 2);
        int height = Math.max(minHeight, content.y + innerMarginHeight * 2);

        if (wHint != SWT.DEFAULT) {
            width = wHint;
        }
        if (hHint != SWT.DEFAULT) {
            height = hHint;
        }

        if (backgroundImage != null && backgroundImageStyle == BG_IMAGE_FIT) {
            width = backgroundImage.getBounds().width;
            height = backgroundImage.getBounds().height;
        }

        if (wHint == SWT.DEFAULT && hHint == SWT.DEFAULT) {
            lastWidth = width;
            lastHeight = height;
        }
        return new Point(width, height);
    }

    /** The preferred size has to be measured again. */
    protected void contentChanged() {
        lastWidth = 0;
        lastHeight = 0;
        redraw();
    }

    public int getBorderRadius() {
        return borderRadius;
    }

    /** In pixels, never more than half of the smaller side: any large one makes a pill. */
    public void setBorderRadius(int borderRadius) {
        this.borderRadius = borderRadius;
        redraw();
    }

    /** The dotted line of the keyboard focus. */
    public void setOutline(int width, int offset) {
        outlineWidth = width;
        outlineOffset = offset;
        redraw();
    }

    public int getOutlineWidth() {
        return outlineWidth;
    }

    public int getOutlineOffset() {
        return outlineOffset;
    }

    public void setMinSize(int minWidth, int minHeight) {
        this.minWidth = minWidth;
        this.minHeight = minHeight;
        contentChanged();
    }

    public Point getMinSize() {
        return new Point(minWidth, minHeight);
    }

    public Image getImage() {
        return image;
    }

    /**
     * This is an image that will be displayed to the side of the
     * text inside the button (if any). By default the image will be
     * to the left of the text; however, setImageStyle can be used to
     * specify that it's either to the right or left. If there is no
     * text, the image will be centered inside the button.
     *
     * @param image
     */
    public void setImage(Image image) {
        this.image = image;
        contentChanged();
    }

    public Image getBackgroundImage() {
        return backgroundImage;
    }

    public void setImagePadding(int imagePadding) {
        this.imagePadding = imagePadding;
    }

    /**
     * This is an image that will be used as a background image for the
     * button, drawn in the manner specified by the backgroundImageStyle
     * setting. The order in which the button is drawn is: background
     * color, then background image, then button image and text. So if the
     * background image has transparency, the background color will show
     * through the transparency.
     */
    public void setBackgroundImage(Image backgroundImage) {
        this.backgroundImage = backgroundImage;
        redraw();
    }

    public int getBackgroundImageStyle() {
        return backgroundImageStyle;
    }

    /**
     * Set the style with which the background image is drawn (default is
     * BG_IMAGE_CROP). The different styles are:
     * <p><ul>
     * <li>BG_IMAGE_CROP: the image is drawn once, with the top left corner
     * of the image at the top left corner of the button. Any part of the image
     * that is too wide or too tall to fit inside the button area is clipped
     * (cropped) off.</li>
     * <li>BG_IMAGE_STRETCH: the image is stretched (or squashed) to exactly
     * fit the button area.</li>
     * <li>BG_IMAGE_TILE: the image is tiled vertically and horizontally to
     * cover the entire button area.</li>
     * <li>BG_IMAGE_CENTER: the center of the image is placed inside the center
     * of the button. Any part of the image that is too tall or too wide to fit
     * will be clipped.</li>
     * <li>BG_IMAGE_FIT: the button will be the exact size of the image. Note that
     * this can sometimes truncate the text inside the button.</li>
     * </ul>
     *
     * @param backgroundImageStyle
     */
    public void setBackgroundImageStyle(int backgroundImageStyle) {
        this.backgroundImageStyle = backgroundImageStyle;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
        contentChanged();
    }

    public Font getFont() {
        return font;
    }

    public void setFont(Font font) {
        if (font != null) {
            this.font = font;
            super.setFont(font);
            // The font changes the measured text extent — drop the cached preferred
            // size, otherwise computeSize keeps answering with the pre-change bounds
            // (e.g. a CSS engine restyling the button after it was first laid out).
            contentChanged();
        }
    }

    public boolean getEnabled() {
        return enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Set whether or not this button is enabled (active) or
     * not (inactive). This setting can be changed dynamically
     * after the button has been drawn.
     * <p>
     * An inactive button does not change color
     * when it is hovered over or clicked, does not receive focus
     * or participate in the tab order of the widget container,
     * and does not notify listeners when clicked.
     */
    public void setEnabled(boolean enabled) {
        boolean oldSetting = this.enabled;
        this.enabled = enabled;
        if (oldSetting != enabled) {
            if (!enabled) {
                this.enabled = true;
                this.setInactiveColor(null);
                this.setTraversable(false);
                this.enabled = false;
            } else {
                this.setNormalColor(null);
                this.setTraversable(true);
            }
        }
        redraw();
    }

    public int getInnerMarginWidth() {
        return innerMarginWidth;
    }

    /**
     * Set the inner margin between the left and right of the text
     * inside the button and the button borders, in pixels. Like the
     * left and right padding for the text. Default is 8 pixels.
     *
     * @param innerMarginWidth
     */
    public void setInnerMarginWidth(int innerMarginWidth) {
        if (innerMarginWidth >= 0)
            this.innerMarginWidth = innerMarginWidth;
    }

    public int getInnerMarginHeight() {
        return innerMarginHeight;
    }

    /**
     * Set the inner margin between the top and bottom of the text
     * inside the button and the button borders, in pixels. Like the
     * top and bottom padding for the text. Default is 4 pixels.
     *
     * @param innerMarginHeight
     */
    public void setInnerMarginHeight(int innerMarginHeight) {
        if (innerMarginHeight >= 0)
            this.innerMarginHeight = innerMarginHeight;
    }

    /**
     * Set whether or not the button should have rounded corners
     * (default is true).
     *
     * @param roundedCorners
     */
    public void setRoundedCorners(boolean roundedCorners) {
        this.roundedCorners = roundedCorners;
    }

    public boolean hasRoundedCorners() {
        return roundedCorners;
    }

    /**
     * Set whether or not a dotted-line border should be drawn around
     * the text inside the button when the button has tab focus. Default is
     * false (no selection border). If a selection border is used, it will
     * be the same color as the font color. Note that you can also use
     * setSelectedColors() to change the look of the button when it has
     * focus.
     *
     * @param selectionBorder
     */
    public void setSelectionBorder(boolean selectionBorder) {
        this.selectionBorder = selectionBorder;
    }

    public boolean hasSelectionBorder() {
        return selectionBorder;
    }

    public int getBorderWidth() {
        return borderWidth;
    }

    /**
     * Set the width of the button border, in pixels (default is 1).
     *
     * @param borderWidth
     */
    public void setBorderWidth(int borderWidth) {
        this.borderWidth = borderWidth;
    }

    /**
     * The colors of the button in its "default" state (not clicked, selected, etc.)
     *
     * @param bgColor1 the gradient color at the top of the button
     * @param bgColor2 the gradient color at the bottom of the button (if you don't want a gradient, set this to bgColor1)
     * @param bdrColor the color of the border around the button (if you don't want a border, use getBackground())
     * @param fntColor the color of the font inside the button
     */
    public void setDefaultColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.backgroundColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.backgroundColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.borderColor = bdrColor;
        }
        if (fntColor != null) {
            this.fontColor = fntColor;
        }
    }

    /**
     * The colors of the button when the mouse is hovering over it
     *
     * @param bgColor1 the gradient color at the top of the button
     * @param bgColor2 the gradient color at the bottom of the button (if you don't want a gradient, set this to bgColor1)
     * @param bdrColor the color of the border around the button (if you don't want a border, use getBackground())
     * @param fntColor the color of the font inside the button
     */
    public void setHoverColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.hoverColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.hoverColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.hoverBorderColor = bdrColor;
        }
        if (fntColor != null) {
            this.hoverFontColor = fntColor;
        }
    }

    /**
     * The colors of the button when it is being clicked (MouseDown)
     *
     * @param bgColor1 the gradient color at the top of the button
     * @param bgColor2 the gradient color at the bottom of the button (if you don't want a gradient, set this to bgColor1)
     * @param bdrColor the color of the border around the button (if you don't want a border, use getBackground())
     * @param fntColor the color of the font inside the button
     */
    public void setClickedColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.clickedColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.clickedColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.clickedBorderColor = bdrColor;
        }
        if (fntColor != null) {
            this.clickedFontColor = fntColor;
        }
    }

    /**
     * The colors of the button when it has focus
     *
     * @param bgColor1 the gradient color at the top of the button
     * @param bgColor2 the gradient color at the bottom of the button (if you don't want a gradient, set this to bgColor1)
     * @param bdrColor the color of the border around the button (if you don't want a border, use getBackground())
     * @param fntColor the color of the font inside the button
     */
    public void setSelectedColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.selectedColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.selectedColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.selectedBorderColor = bdrColor;
        }
        if (fntColor != null) {
            this.selectedFontColor = fntColor;
        }
    }

    /**
     * The colors of the button when it is in an inactive (not enabled) state
     *
     * @param bgColor1 the gradient color at the top of the button
     * @param bgColor2 the gradient color at the bottom of the button (if you don't want a gradient, set this to bgColor1)
     * @param bdrColor the color of the border around the button (if you don't want a border, use getBackground())
     * @param fntColor the color of the font inside the button
     */
    public void setInactiveColors(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.inactiveColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.inactiveColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.inactiveBorderColor = bdrColor;
        }
        if (fntColor != null) {
            this.inactiveFontColor = fntColor;
        }
    }

    protected void setCurrentColor(Color bgColor1, Color bgColor2, Color bdrColor, Color fntColor) {
        if (bgColor1 != null) {
            this.currentColor = bgColor1;
        }
        if (bgColor2 != null) {
            this.currentColor2 = bgColor2;
        }
        if (bdrColor != null) {
            this.currentBorderColor = bdrColor;
        }
        if (fntColor != null) {
            this.currentFontColor = fntColor;
        }
    }

    public Color[] getCurrentColors() {
        return new Color[]{currentColor, currentColor2, currentBorderColor, currentFontColor};
    }
}
