package ua.wildwinner.cyankitty.gallery;

import ua.wildwinner.cyankitty.dialog.CountdownDialog;
import ua.wildwinner.cyankitty.dialog.DateRangeInputDialog;
import ua.wildwinner.cyankitty.dialog.DoubleInputDialog;
import ua.wildwinner.cyankitty.dialog.IntegerInputDialog;
import ua.wildwinner.cyankitty.dialog.Messages;
import ua.wildwinner.cyankitty.dialog.ModalFrame;
import ua.wildwinner.cyankitty.dialog.NumberRangeInputDialog;
import ua.wildwinner.cyankitty.dialog.RelaxShell;
import ua.wildwinner.cyankitty.dialog.SquareButtonColorsDialog;
import ua.wildwinner.cyankitty.dialog.TextInputDialog;
import ua.wildwinner.cyankitty.notification.Notifications;
import ua.wildwinner.cyankitty.toast.Toasts;
import ua.wildwinner.cyankitty.progress.BusySpinner;
import ua.wildwinner.cyankitty.progress.WarnStepbar;
import ua.wildwinner.cyankitty.squarebutton.BaseSquareButton;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgSquareButton;
import ua.wildwinner.cyankitty.swtbot.server.SwtBotControlServer;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import ua.wildwinner.cyankitty.photobutton.PhotoButton;
import ua.wildwinner.cyankitty.tiles.TilesViewer;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.window.Window;
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.web.WebViewPopup;

import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.stream.IntStream;

/**
 * The buttons and the cards in every variant, on one page: the stand of the UI tests.
 * {@code -Dgallery.screen=1920x1080 -Dgallery.finger=67}: the terminal to look like.
 * {@code -Dgallery.offscreen=true}: for tests, does not show up on the desktop or take the focus.
 * {@code -Dswtbot.control=true}: open the test bridge.
 */
public final class Gallery {

    private static final int OFFSCREEN = -20_000;
    private static final String PLUS = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\">"
            + "<path d=\"M10 4h4v6h6v4h-6v6h-4v-6H4v-4h6z\"/></svg>";

    private final Shell shell;
    private final Composite page;
    private final RelaxShell relaxShell;
    private final Executor background = task -> new Thread(task, "background").start();
    private Label pressed;

    private Gallery(Display display) throws IOException {
        relaxShell = new RelaxShell(display, "Cyan Kitty");
        shell = new Shell(display);
        shell.addListener(SWT.Dispose, e -> relaxShell.dispose());
        String version = Theme.class.getPackage().getImplementationVersion();
        shell.setText("Cyan Kitty" + (version == null ? "" : " " + version));
        shell.setLayout(new FillLayout());
        ScrolledComposite scroll = new ScrolledComposite(shell, SWT.H_SCROLL | SWT.V_SCROLL);
        page = new Composite(scroll, SWT.NONE);
        page.setLayout(new GridLayout());
        buttons();
        svgButtons();
        photoButtons();
        tiles();
        cards();
        pages();
        dialogs();
        waiting();
        messages();
        Styles.apply(shell, Gallery.class.getClassLoader(), "ua/wildwinner/cyankitty/gallery/gallery.css");
        page.pack();
        scroll.setContent(page);
        shell.pack();
    }

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ENGLISH); // whatever the system speaks
        String[] screen = System.getProperty("gallery.screen", "1920x1080").split("x");
        Display display = new Display();
        Styles.use(Theme.builder(display)
                .screen(Integer.parseInt(screen[0]), Integer.parseInt(screen[1]))
                .finger(Integer.getInteger("gallery.finger", 67))
                .build());
        if (Boolean.getBoolean("gallery.offscreen")) {
            display.addFilter(SWT.Show, e -> { // dialogs and lists as well
                if (e.widget instanceof Shell) {
                    ((Shell) e.widget).setLocation(OFFSCREEN, OFFSCREEN);
                }
            });
        }
        Gallery gallery = new Gallery(display);
        Shell shell = gallery.shell;
        Messages.use(() -> shell);
        Messages.use(gallery.relaxShell);
        SwtBotControlServer bridge = SwtBotControlServer.isEnabled() ? new SwtBotControlServer(display) : null;
        if (bridge != null) {
            bridge.start();
        }
        if (Boolean.getBoolean("gallery.offscreen")) {
            shell.setVisible(true);
        } else {
            shell.open();
            WebViewPopup.prewarmDatePicker(shell); // a cold engine takes a second or two, the first tap should not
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
        button(others, SWT.NONE, "", "Badge").setBadge("3");
    }

    private void svgButtons() {
        Composite row = row("SvgSquareButton");
        svgButton(row, "", "Add");
        svgButton(row, "", "Add off").setEnabled(false);
        svgButton(row, "primary", "Add a dish");
    }

    /** The sign takes the colour of the text. */
    private SvgSquareButton svgButton(Composite row, String cssClass, String text) {
        SvgSquareButton button = new SvgSquareButton(row, SWT.LEFT);
        WidgetElement.setCSSClass(button, cssClass);
        button.setText(text);
        int size = Styles.pixels("icon");
        button.setSvgDocument(SvgDescription.builder().svgDocument(SvgDocument.load(PLUS)).iconSize(new Point(size, size))
                .colorSupplier(shown -> shown.getCurrentColors()[3]).build());
        button.addListener(SWT.Selection, e -> say(button.getText()));

        return button;
    }

    private void photoButtons() {
        Composite levels = row("PhotoButton: levels");
        PhotoButton kitchen = photoButton(levels, SWT.TOGGLE, "Kitchen");
        WidgetElement.setCSSClass(kitchen, "super-group");
        kitchen.setSelection(true);
        PhotoButton bar = photoButton(levels, SWT.TOGGLE, "Bar");
        WidgetElement.setCSSClass(bar, "super-group");
        bar.setPhoto(null);
        WidgetElement.setCSSClass(photoButton(levels, SWT.NONE, "Salads"), "group");
        photoButton(levels, SWT.NONE, "Steak").setNote("420.00");

        Composite dishes = row("PhotoButton: a dish");
        PhotoButton taken = photoButton(dishes, SWT.NONE, "Baked vegetables");
        taken.setNote("120.00");
        taken.setBadge("2");
        PhotoButton stop = photoButton(dishes, SWT.NONE, "Mackerel with vegetables");
        stop.setNote("Stop", true);
        stop.setEnabled(false);
        PhotoButton plain = photoButton(dishes, SWT.NONE, "Without a photo");
        plain.setPhoto(null);
        plain.setNote("280.00");
        plain.setBadge("12");
        PhotoButton longName = photoButton(dishes, SWT.NONE, "Potatoes baked with bacon, onions and rosemary");
        longName.setNote("95.00");
        PhotoButton labelled = photoButton(dishes, SWT.NONE, "Price on the photo");
        labelled.setNote("95.00");
        labelled.setNoteOnPhoto(true);

        Composite photos = row("PhotoButton: photo");
        photoButton(photos, SWT.NONE, "On the right").setPhoto(picture(), SWT.RIGHT);
        photoButton(photos, SWT.NONE, "Above").setPhoto(picture(), SWT.TOP);
        photoButton(photos, SWT.NONE, "Below").setPhoto(picture(), SWT.BOTTOM);
        PhotoButton whole = photoButton(photos, SWT.NONE, "Whole button");
        whole.setPhoto(picture(), SWT.FILL);
        whole.setNote("310.00");
        whole.setBadge("1");
    }

    private void tiles() {
        Composite row = row("TilesViewer");
        Composite place = new Composite(row, SWT.NONE);
        WidgetElement.setCSSClass(place, "tiles");
        place.setLayout(new FormLayout());
        int gap = Styles.pixels("gap");
        place.setLayoutData(new GridData(4 * 3 * Styles.pixels("finger") + 8 * gap, 2 * Styles.pixels("tile") + gap));
        TilesViewer<PhotoButton> tiles = new TilesViewer<>(place, SWT.NONE);
        tiles.setRowCount(2);
        tiles.setContentProvider(ArrayContentProvider.getInstance());
        tiles.setLabelProvider(new LabelProvider());
        tiles.setControlProvider((parent, dish) -> photoButton(parent, SWT.NONE, dish.toString()));
        button(row, SWT.NONE, "", "Previous page").addListener(SWT.Selection, e -> turn(tiles, -1));
        button(row, SWT.NONE, "", "Next page").addListener(SWT.Selection, e -> turn(tiles, 1));
        place.setSize(place.computeSize(SWT.DEFAULT, SWT.DEFAULT)); // the viewer counts the columns by it
        tiles.setInput(IntStream.rangeClosed(1, 14).mapToObj(i -> "Dish " + i).toArray());
    }

    private void turn(TilesViewer<?> tiles, int by) {
        tiles.setSelectionIndex(Math.max(0, Math.min(tiles.getItemCount() - 1, tiles.getSelectionIndex() + by)));
    }

    private void cards() {
        Composite row = row("Card");
        card(row, "No 47", "New", "Main street, 12");
        card(row, "No 48", "Cooking", "Garden street, 7").selected.setValue(true);
        card(row, "No 49", "Closed", "Self-pickup").setEnabled(false);
    }

    private void pages() {
        Composite row = row("Web page");
        SquareButton date = button(row, SWT.NONE, "", "Date");
        date.addListener(SWT.Selection, e -> WebViewPopup.openDatePicker(shell, date, null, this::say));
        dialog(row, "Table", () -> new MenuShell(shell, this::say).open());
        dialog(row, "Viewer", () -> new BillShell(shell, this::say).open());
    }

    private void dialogs() {
        Composite row = row("Dialog");
        dialog(row, "Form", () -> {
            DishDialog dialog = new DishDialog(shell);
            say(dialog.open() == Window.OK ? "saved " + dialog.getSaved() : "cancelled");
        });
        dialog(row, "Question", () -> say("answer " + Messages.box().question().title("Close the bill without tickets?")
                .message("The kitchen has not got two dishes yet.")
                .cancel().no("Close without tickets").yes("Print and close").open().raw()));
        dialog(row, "Failure", () -> Messages.box().error().title("The receipt is not printed").ok()
                .message("The bill is still open. Check the paper and print again.").open());
        dialog(row, "Warning", () -> Messages.box().warning().ok().cancel().delayedConfirm(3)
                .message("The register does not answer.").open());
        dialog(row, "Deletion", () -> Messages.box().question().title("Delete the dish?").cancel().yes("Delete")
                .irreversible().message("It cannot be brought back.").open());
        dialog(row, "Number", () -> {
            DoubleInputDialog dialog = new DoubleInputDialog(shell, "How much?", "Kilograms");
            dialog.setMax(20.0);
            dialog.open();
            say("weight " + dialog.getResult());
        });
        dialog(row, "Actions", () -> {
            ModalFrame dialog = new ModalFrame(shell, "More");
            for (String name : new String[]{"Merge", "Move to another table", "Split", "Discount card", "Reserve"}) {
                dialog.addControl(parent -> new SquareButton(parent, SWT.PUSH).setText(name));
            }
            dialog.open();
        });
        dialog(row, "Countdown", () -> new CountdownDialog(shell, 5, () -> say("time is out")).open());
    }

    private void waiting() {
        Composite ranges = row("Input, colours");
        dialog(ranges, "Name", () -> {
            TextInputDialog dialog = new TextInputDialog(shell, "Name of the bill", "Letters and digits", "[\\w ]+");
            say(dialog.open() == Window.OK ? "name " + dialog.getValue() : "cancelled");
        });
        dialog(ranges, "Guests", () -> {
            IntegerInputDialog dialog = new IntegerInputDialog(shell, "How many guests?", "From 1 to 50");
            dialog.setMin(1);
            dialog.setMax(50);
            say(dialog.open() == Window.OK ? "guests " + dialog.getResult() : "cancelled");
        });
        dialog(ranges, "Period", () -> {
            DateRangeInputDialog dialog = new DateRangeInputDialog(shell, "Report for a period");
            say(dialog.open() == Window.OK ? "period " + dialog.getFrom() + " - " + dialog.getTo() : "cancelled");
        });
        dialog(ranges, "Receipts", () -> {
            NumberRangeInputDialog dialog = new NumberRangeInputDialog(shell, "Receipts by number");
            say(dialog.open() == Window.OK ? "receipts " + dialog.getFrom() + " - " + dialog.getTo() : "cancelled");
        });
        RGB fill = Styles.color("color-group").getRGB();
        RGB font = Styles.color("color-on-group").getRGB();
        dialog(ranges, "Colours", () -> new SquareButtonColorsDialog(shell, new RGB[]{fill, fill, font, font}).open());

        Composite waiting = row("Waiting");
        new BusySpinner(waiting);
        dialog(waiting, "Wait", () -> {
            relaxShell.during("The Z report is being printed", background, () -> pause(1500));
            say("printed");
        });
        dialog(waiting, "Refusal", () -> {
            try {
                relaxShell.during("The Z report is being printed", background, () -> {
                    pause(300);
                    throw new IOException("The register is out of paper");
                });
            } catch (IOException e) {
                Messages.handleException("The Z report", e);
            }
        });

        Composite flow = row("WarnStepbar");
        WarnStepbar steps = new WarnStepbar(flow, SWT.NONE);
        steps.setSteps(new String[]{"Open tables", "Cards", "Z report", "Done"});
        steps.setLayoutData(new GridData());
        steps.setCurrentStep(1);
        button(flow, SWT.NONE, "", "Next step").addListener(SWT.Selection, e -> {
            steps.setCurrentStep((steps.getCurrentStep() + 1) % 4);
            steps.clearWarnings();
            if (steps.getCurrentStep() > 1) {
                steps.warnStep(1);
            }
        });
    }

    private void messages() {
        Composite row = row("Toast, notification");
        dialog(row, "Done", () -> Toasts.success("The sauce is removed from the bill"));
        dialog(row, "Attention", () -> Toasts.warning("The mackerel is in the stop list, it cannot be ordered until the kitchen takes it off"));
        dialog(row, "Notify", () -> {
            for (String printer : new String[]{"kitchen", "bar", "cellar", "terrace"}) {
                Notifications.warning(printer, "The printer of the " + printer + " does not answer");
            }
        });
    }

    private void pause(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Opened later: the test bridge waits until the tap is handled, and a dialog takes as long as it is open. */
    private void dialog(Composite row, String name, Runnable open) {
        SquareButton button = new SquareButton(row, SWT.NONE);
        button.setText(name);
        button.addListener(SWT.Selection, e -> shell.getDisplay().asyncExec(open));
    }

    private OrderCard card(Composite row, String... order) {
        OrderCard card = new OrderCard(row, order);
        card.onTap(shown -> {
            card.selected.setValue(!card.selected.getValue());
            say(shown[0]);
        });

        return card;
    }

    private PhotoButton photoButton(Composite row, int style, String text) {
        PhotoButton button = new PhotoButton(row, style);
        button.setText(text);
        button.setPhoto(picture());
        button.addListener(SWT.Selection, e -> {
            button.setSelection(!button.getSelection());
            say(button.getText());
        });

        return button;
    }

    private void say(String text) {
        pressed.setText("Pressed: " + text);
        pressed.requestLayout();
    }

    private Composite row(String name) {
        Composite row = new Composite(page, SWT.NONE);
        row.setLayout(new GridLayout(9, false));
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
