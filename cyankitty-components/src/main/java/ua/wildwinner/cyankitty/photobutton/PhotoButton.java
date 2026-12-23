package ua.wildwinner.cyankitty.photobutton;

import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.Composite;

/**
 * One of many to choose from: a photo, a name, a note in the bottom corner (a price) and a badge in the top one
 * (how many are taken). Everything but the name is optional.
 * <p>
 * In CSS it is a button with "photo", "note" and "min-font-size" of its own.
 * <p>
 * The photo is scaled once per size and the texts are laid out once per change, so repainting a page is cheap.
 * A name that doesn't fit is set smaller, down to min-font-size, before it is cut.
 */
public class PhotoButton extends SquareButton {

    private String note = "";
    private boolean warning;
    private boolean noteOnPhoto;
    private Image photo;
    private int photoSide = SWT.LEFT;

    private int minFontSize;
    private double photoWidth, photoHeight, photoShade, photoOpacity;
    private Color coverColor;
    private Color labelColor, labelFontColor, warningColor;
    private String noteFamily;

    Layout layout;
    private Image preparedPhoto;
    private String preparedFor;

    /** @param style {@link SWT#NONE} or {@link SWT#TOGGLE} */
    public PhotoButton(Composite parent, int style) {
        super(parent, style);
        addListener(SWT.Dispose, e -> forgetPreparedPhoto());
        addListener(SWT.Resize, e -> contentChanged());
        Styles.apply(this);
    }

    public void setMinFontSize(int pixels) {
        minFontSize = pixels;
        contentChanged();
    }

    /**
     * @param width share of the button when the photo is at a side, from 0 to 1
     * @param height the same above or below
     * @param shade how dark the photo gets behind a name, from 0 to 1
     * @param opacity in a disabled button, from 0 to 1
     * @param coverColor of a name over the photo
     */
    public void setPhotoStyle(double width, double height, double shade, double opacity, Color coverColor) {
        photoWidth = width;
        photoHeight = height;
        photoShade = shade;
        photoOpacity = opacity;
        this.coverColor = coverColor;
        contentChanged();
    }

    public void setNoteStyle(Color label, Color labelFont, Color warning, String family) {
        labelColor = label;
        labelFontColor = labelFont;
        warningColor = warning;
        noteFamily = family;
        contentChanged();
    }

    public String getNote() {
        checkWidget();
        return note;
    }

    public void setNote(String note) {
        setNote(note, false);
    }

    /** @param warning "Stop" instead of a price */
    public void setNote(String note, boolean warning) {
        checkWidget();
        checkNotNull(note);
        this.note = note;
        this.warning = warning;
        contentChanged();
    }

    /** Leaves the whole height to the name. For low buttons. */
    public void setNoteOnPhoto(boolean noteOnPhoto) {
        checkWidget();
        this.noteOnPhoto = noteOnPhoto;
        contentChanged();
    }

    /** On the left; null takes it away. */
    public void setPhoto(Image photo) {
        setPhoto(photo, SWT.LEFT);
    }

    /**
     * @param side {@link SWT#LEFT}, {@link SWT#RIGHT}, {@link SWT#TOP}, {@link SWT#BOTTOM}, or {@link SWT#FILL}
     *             for the whole button with the name over it
     */
    public void setPhoto(Image photo, int side) {
        checkWidget();
        checkSide(side, SWT.LEFT, SWT.RIGHT, SWT.TOP, SWT.BOTTOM, SWT.FILL);
        this.photo = photo;
        this.photoSide = side;
        forgetPreparedPhoto();
        contentChanged();
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        checkWidget();
        Point size = getMinSize();

        return new Point(wHint == SWT.DEFAULT ? size.x : wHint, hHint == SWT.DEFAULT ? size.y : hHint);
    }

    @Override
    protected void contentChanged() {
        layout = null;
        super.contentChanged();
    }

    private boolean isCovered() {
        return photo != null && photoSide == SWT.FILL;
    }

    private void forgetPreparedPhoto() {
        if (preparedPhoto != null) {
            preparedPhoto.dispose();
            preparedPhoto = null;
        }
    }

    final class Layout {

        final Rectangle photoArea = new Rectangle(0, 0, 0, 0);
        final Rectangle nameArea;
        final Rectangle noteArea = new Rectangle(0, 0, 0, 0);
        final Rectangle badgeArea;
        final boolean noteLabelled = photo != null && (noteOnPhoto || isCovered());
        final Font noteFont = Styles.font(noteFamily, getFontSize(), SWT.NORMAL);
        Font nameFont;
        TextLines name;

        private Layout(GC gc, Rectangle area) {
            Rectangle room = photo == null ? area : placePhoto(area);
            nameArea = new Rectangle(room.x + innerMarginWidth, room.y + innerMarginHeight,
                    Math.max(1, room.width - 2 * innerMarginWidth), Math.max(1, room.height - 2 * innerMarginHeight));
            badgeArea = placeBadge(gc, area);
            if (!note.isEmpty()) {
                placeNote(gc);
            }
            placeName(gc);
        }

        /** Answers what is left for the texts. */
        private Rectangle placePhoto(Rectangle area) {
            photoArea.width = area.width;
            photoArea.height = area.height;
            Rectangle rest = new Rectangle(0, 0, area.width, area.height);
            switch (photoSide) {
                case SWT.LEFT:
                case SWT.RIGHT:
                    photoArea.width = Math.max(1, (int) Math.round(photoWidth * area.width));
                    rest.width -= photoArea.width;
                    break;
                case SWT.TOP:
                case SWT.BOTTOM:
                    photoArea.height = Math.max(1, (int) Math.round(photoHeight * area.height));
                    rest.height -= photoArea.height;
                    break;
                default:
                    return rest;
            }
            rest.x = photoSide == SWT.LEFT ? photoArea.width : 0;
            rest.y = photoSide == SWT.TOP ? photoArea.height : 0;
            photoArea.x = photoSide == SWT.RIGHT ? rest.width : 0;
            photoArea.y = photoSide == SWT.BOTTOM ? rest.height : 0;

            return rest;
        }

        private void placeNote(GC gc) {
            Point text = extent(gc, noteFont, note);
            int padding = noteLabelled ? innerMarginHeight : 0;
            noteArea.width = text.x + 2 * padding;
            noteArea.height = text.y;
            Rectangle place = noteLabelled ? photoArea : nameArea;
            boolean atLeft = noteLabelled && !isCovered();
            noteArea.x = atLeft ? place.x + padding : place.x + place.width - noteArea.width - padding;
            noteArea.y = place.y + place.height - noteArea.height - padding;
            if (!noteLabelled || isCovered()) {
                nameArea.height = Math.max(1, noteArea.y - nameArea.y);
            }
        }

        private void placeName(GC gc) {
            int firstRoom = badgeArea.isEmpty() ? nameArea.width
                    : Math.min(nameArea.width, badgeArea.x - nameArea.x - badgeArea.y); // as far from it as it is from the edge
            FontData own = getFont().getFontData()[0];
            setName(gc, getFont(), firstRoom);
            for (int size = getFontSize() - 1; !name.whole && size >= minFontSize; size--) {
                setName(gc, Styles.font(own.getName(), size, own.getStyle()), firstRoom);
            }
            if (note.isEmpty() && badgeArea.isEmpty()) {
                nameArea.y += (nameArea.height - name.height) / 2;
            }
            nameArea.height = name.height;
        }

        private void setName(GC gc, Font font, int firstRoom) {
            gc.setFont(font);
            nameFont = font;
            name = new TextLines(gc, getText() == null ? "" : getText(), true, nameArea.width, firstRoom, nameArea.height);
        }
    }

    /** In pixels. */
    private int getFontSize() {
        return Math.round(getFont().getFontData()[0].height * getDisplay().getDPI().y / 72);
    }

    @Override
    protected void drawContent(GC gc, Rectangle area) {
        gc.setAdvanced(false); // text is measured and drawn by GDI: GDI+ makes it wider
        if (layout == null) {
            layout = new Layout(gc, area);
        }
        if (photo != null) {
            gc.drawImage(getPreparedPhoto(area), layout.photoArea.x, layout.photoArea.y);
        }
        gc.setForeground(isCovered() && isEnabled() ? coverColor : currentFontColor);
        gc.setFont(layout.nameFont);
        int y = layout.nameArea.y;
        for (String line : layout.name.lines) {
            gc.drawString(line, layout.nameArea.x, y, true);
            y += layout.name.lineHeight;
        }
        if (!note.isEmpty()) {
            paintNote(gc);
        }
        drawBadge(gc, layout.badgeArea);
    }

    private void paintNote(GC gc) {
        Rectangle place = layout.noteArea;
        if (layout.noteLabelled) {
            gc.setBackground(labelColor);
            gc.fillRectangle(place);
        }
        gc.setFont(layout.noteFont);
        gc.setForeground(warning ? warningColor : layout.noteLabelled ? labelFontColor : currentFontColor);
        gc.drawString(note, place.x + (layout.noteLabelled ? innerMarginHeight : 0), place.y, true);
    }

    private Point extent(GC gc, Font font, String text) {
        gc.setFont(font);

        return gc.stringExtent(text);
    }

    private Image getPreparedPhoto(Rectangle area) {
        Rectangle place = layout.photoArea;
        int radius = Math.max(0, Math.min(getBorderRadius(), Math.min(area.width, area.height) / 2));
        double opacity = isEnabled() ? 1 : photoOpacity;
        double shade = isCovered() && isEnabled() ? photoShade : 0;
        boolean grayscale = !isEnabled();
        String key = place + " " + radius + " " + opacity + " " + shade;
        if (preparedPhoto != null && !key.equals(preparedFor)) {
            forgetPreparedPhoto();
        }
        if (preparedPhoto == null) {
            boolean left = photoSide != SWT.RIGHT;
            boolean right = photoSide != SWT.LEFT;
            boolean top = photoSide != SWT.BOTTOM;
            boolean bottom = photoSide != SWT.TOP;
            int[] radii = {left && top ? radius : 0, right && top ? radius : 0,
                    right && bottom ? radius : 0, left && bottom ? radius : 0};
            preparedPhoto = new Image(getDisplay(), new Photo(photo.getImageData())
                    .fit(place.width, place.height, radii, opacity, shade, grayscale));
            preparedFor = key;
        }

        return preparedPhoto;
    }

    private void checkNotNull(Object argument) {
        if (argument == null) {
            SWT.error(SWT.ERROR_NULL_ARGUMENT);
        }
    }

    private void checkSide(int side, int... allowed) {
        for (int one : allowed) {
            if (side == one) {
                return;
            }
        }
        throw new IllegalArgumentException("Unsupported side " + side);
    }
}
