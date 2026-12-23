package ua.wildwinner.cyankitty.gallery;

import ua.wildwinner.cyankitty.squarebutton.BaseSquareButton;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.swtbot.server.SwtBotControlServer;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import ua.wildwinner.cyankitty.tiles.Tile;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;

import java.io.IOException;

/**
 * The buttons and the tiles in every variant, on one page: the stand of the UI tests.
 * {@code -Dgallery.screen=1920x1080 -Dgallery.finger=67}: the terminal to look like.
 * {@code -Dgallery.offscreen=true}: for tests, does not show up on the desktop or take the focus.
 * {@code -Dswtbot.control=true}: open the test bridge.
 */
public final class Gallery {

    private final Shell shell;
    private final Composite page;
    private Label pressed;

    private Gallery(Display display) throws IOException {
        shell = new Shell(display);
        String version = Theme.class.getPackage().getImplementationVersion();
        shell.setText("Cyan Kitty" + (version == null ? "" : " " + version));
        shell.setLayout(new FillLayout());
        ScrolledComposite scroll = new ScrolledComposite(shell, SWT.H_SCROLL | SWT.V_SCROLL);
        page = new Composite(scroll, SWT.NONE);
        page.setLayout(new GridLayout());
        buttons();
        tiles();
        Styles.apply(shell, Gallery.class.getClassLoader(), "ua/wildwinner/cyankitty/gallery/gallery.css");
        page.pack();
        scroll.setContent(page);
        shell.pack();
    }

    public static void main(String[] args) throws IOException {
        String[] screen = System.getProperty("gallery.screen", "1920x1080").split("x");
        Display display = new Display();
        Styles.use(Theme.builder(display)
                .screen(Integer.parseInt(screen[0]), Integer.parseInt(screen[1]))
                .finger(Integer.getInteger("gallery.finger", 67))
                .build());
        Shell shell = new Gallery(display).shell;
        SwtBotControlServer bridge = SwtBotControlServer.isEnabled() ? new SwtBotControlServer(display) : null;
        if (bridge != null) {
            bridge.start();
        }
        if (Boolean.getBoolean("gallery.offscreen")) {
            shell.setLocation(-20_000, -20_000);
            shell.setVisible(true);
        } else {
            shell.open();
        }
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
        if (bridge != null) {
            bridge.stop();
        }
        display.dispose();
    }

    private void buttons() {
        pressed = label(page, "title", "Press something");
        for (String name : new String[]{"Normal", "Primary", "On card", "Delete", "Irreversible", "Chosen", "Super group", "Group"}) {
            String cssClass = name.toLowerCase().replace(' ', '-');
            Composite row = row(name);
            if (cssClass.equals("on-card") || cssClass.equals("delete")) {
                WidgetElement.setCSSClass(row, "card");
            }
            button(row, SWT.NONE, cssClass, name);
            button(row, SWT.NONE, cssClass, name + " off").setEnabled(false);
        }
        Composite images = row("Image");
        button(images, SWT.LEFT, "", "Left").setImage(icon());
        button(images, SWT.RIGHT, "", "Right").setImage(icon());
        button(images, SWT.TOP, "", "Top").setImage(icon());
        button(images, SWT.BOTTOM, "", "Bottom").setImage(icon());
        button(images, SWT.NONE, "", "").setImage(icon());

        Composite texts = row("Text");
        button(texts, SWT.WRAP | SWT.CENTER, "wide", "Print and close the bill");
        button(texts, SWT.CENTER, "", "In the\nmiddle");

        Composite backgrounds = row("Background");
        String[] fits = {"crop", "stretch", "tile", "center"};
        int[] styles = {BaseSquareButton.BG_IMAGE_CROP, BaseSquareButton.BG_IMAGE_STRETCH,
                BaseSquareButton.BG_IMAGE_TILE, BaseSquareButton.BG_IMAGE_CENTER};
        for (int i = 0; i < fits.length; i++) {
            SquareButton button = button(backgrounds, SWT.NONE, "wide", fits[i]);
            button.setBackgroundImage(picture());
            button.setBackgroundImageStyle(styles[i]);
        }

        Composite others = row("Toggle, corners");
        SquareButton toggle = button(others, SWT.TOGGLE, "", "Toggle");
        toggle.addListener(SWT.Selection, e -> toggle.setSelection(!toggle.getSelection()));
        button(others, SWT.NONE, "square", "Square");
        button(others, SWT.NONE, "pill", "Pill");
        button(others, SWT.NONE, "bordered", "Border");
        button(others, SWT.NONE, "warning", "Own style");
    }

    private void tiles() {
        Composite levels = row("Tile: levels");
        Tile kitchen = tile(levels, SWT.TOGGLE, "Kitchen");
        WidgetElement.setCSSClass(kitchen, "super-group");
        kitchen.setSelection(true);
        Tile bar = tile(levels, SWT.TOGGLE, "Bar");
        WidgetElement.setCSSClass(bar, "super-group");
        bar.setPhoto(null);
        WidgetElement.setCSSClass(tile(levels, SWT.NONE, "Salads"), "group");
        tile(levels, SWT.NONE, "Steak").setNote("420.00");

        Composite dishes = row("Tile: a dish");
        Tile taken = tile(dishes, SWT.NONE, "Baked vegetables");
        taken.setNote("120.00");
        taken.setBadge("2");
        Tile stop = tile(dishes, SWT.NONE, "Mackerel with vegetables");
        stop.setNote("Stop", true);
        stop.setEnabled(false);
        Tile plain = tile(dishes, SWT.NONE, "Without a photo");
        plain.setPhoto(null);
        plain.setNote("280.00");
        plain.setBadge("12");
        Tile longName = tile(dishes, SWT.NONE, "Potatoes baked with bacon, onions and rosemary");
        longName.setNote("95.00");
        Tile labelled = tile(dishes, SWT.NONE, "Price on the photo");
        labelled.setNote("95.00");
        labelled.setNoteOnPhoto(true);

        Composite photos = row("Tile: photo");
        tile(photos, SWT.NONE, "On the right").setPhoto(picture(), SWT.RIGHT);
        tile(photos, SWT.NONE, "Above").setPhoto(picture(), SWT.TOP);
        tile(photos, SWT.NONE, "Below").setPhoto(picture(), SWT.BOTTOM);
        Tile whole = tile(photos, SWT.NONE, "Whole tile");
        whole.setPhoto(picture(), SWT.FILL);
        whole.setNote("310.00");
        whole.setBadge("1");
    }

    private Tile tile(Composite row, int style, String text) {
        Tile tile = new Tile(row, style);
        tile.setText(text);
        tile.setPhoto(picture());
        tile.addListener(SWT.Selection, e -> {
            tile.setSelection(!tile.getSelection());
            say(tile.getText());
        });

        return tile;
    }

    private void say(String text) {
        pressed.setText("Pressed: " + text);
        pressed.requestLayout();
    }

    private Composite row(String name) {
        Composite row = new Composite(page, SWT.NONE);
        row.setLayout(new GridLayout(7, false));
        label(row, "caption", name).setLayoutData(new GridData());

        return row;
    }

    private SquareButton button(Composite row, int style, String cssClass, String text) {
        SquareButton button = new SquareButton(row, style);
        WidgetElement.setCSSClass(button, cssClass);
        button.setText(text);
        button.addListener(SWT.Selection, e -> say(button.getText()));

        return button;
    }

    private Label label(Composite parent, String cssClass, String text) {
        Label label = new Label(parent, SWT.NONE);
        WidgetElement.setCSSClass(label, cssClass);
        label.setText(text);

        return label;
    }

    /** Drawn here, so that the gallery carries nobody's pictures. Lives as long as the gallery. */
    private Image icon() {
        int size = Styles.pixels("icon");
        ImageData data = new ImageData(size, size, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        data.alphaData = new byte[size * size];
        int accent = data.palette.getPixel(Styles.color("color-accent").getRGB());
        int header = data.palette.getPixel(Styles.color("color-header").getRGB());
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double distance = Math.hypot(x - size / 2.0 + 0.5, y - size / 2.0 + 0.5);
                data.setPixel(x, y, y < size / 2 ? accent : header);
                data.setAlpha(x, y, (int) (255 * Math.max(0, Math.min(1, size / 2.0 - distance))));
            }
        }
        return new Image(shell.getDisplay(), data);
    }

    private Image picture() {
        int size = 2 * Styles.pixels("icon");
        ImageData data = new ImageData(size, size, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                data.setPixel(x, y, Math.hypot(x - size / 2.0, y - size / 2.0) < size / 3.0 ? 0xF4C095
                        : 0xD6E8D8 - 0x10000 * (40 * y / size));
            }
        }
        return new Image(shell.getDisplay(), data);
    }
}
