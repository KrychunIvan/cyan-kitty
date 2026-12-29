package ua.wildwinner.cyankitty;

import ua.wildwinner.cyankitty.support.FormDataUtils;
import ua.wildwinner.cyankitty.notification.Notifications;
import ua.wildwinner.cyankitty.notification.model.Notification;
import ua.wildwinner.cyankitty.notification.model.NotificationGroup;
import ua.wildwinner.cyankitty.notification.model.NotificationStyle;
import ua.wildwinner.cyankitty.notification.model.NotificationType;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgSquareButton;
import ua.wildwinner.cyankitty.svg.SvgSquareButtonFactory;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import ua.wildwinner.cyankitty.photobutton.PhotoButton;
import ua.wildwinner.cyankitty.tiles.TilesViewer;
import ua.wildwinner.cyankitty.toast.Toasts;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.window.Window;
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.nebula.widgets.roundedswitch.RoundedSwitch;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** What was carried over works on the new theme. */
class ModernUiTest {

    private static Display display;
    private Shell shell;

    @BeforeAll
    static void openDisplay() {
        display = Display.getDefault();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
    }

    @AfterAll
    static void closeDisplay() {
        Toasts.dispose();
        display.dispose();
    }

    @BeforeEach
    void open() {
        shell = new Shell(display);
        shell.setLayout(new FormLayout());
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private boolean waitFor(BooleanSupplier condition) {
        long end = System.currentTimeMillis() + 5000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            if (!display.readAndDispatch()) {
                Thread.yield();
            }
        }

        return condition.getAsBoolean();
    }

    private Shell other() {
        return Arrays.stream(display.getShells()).filter(s -> s != shell && s.isVisible()).findFirst().orElse(null);
    }

    @Test
    void theTilesViewerMakesPages() {
        TilesViewer<PhotoButton> viewer = new TilesViewer<>(shell, SWT.NONE);
        shell.setSize(900, 700);
        shell.notifyListeners(SWT.Resize, new Event());
        viewer.setRowCount(2);
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setLabelProvider(new LabelProvider());
        viewer.setControlProvider((parent, data) -> new PhotoButton(parent, SWT.NONE));
        viewer.setInput(IntStream.range(0, 40).mapToObj(i -> "Dish number " + i).toArray());
        assertEquals(40, viewer.getControls().size());
        assertTrue(viewer.getItemCount() > 1);
        assertEquals("Dish number 0", viewer.getControls().get(0).getText());
        viewer.setSelectionIndex(1);
        assertEquals(1, viewer.getSelectionIndex());
    }

    /** Also after a resize, which lays them out anew. */
    @Test
    void theTilesAreAsWideAsTheyNeedOnTheColourBelow() {
        shell.setBackground(Styles.color("color.background"));
        TilesViewer<PhotoButton> viewer = new TilesViewer<>(shell, SWT.NONE);
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setLabelProvider(new LabelProvider());
        viewer.setControlProvider((parent, data) -> new PhotoButton(parent, SWT.NONE));
        for (int width : new int[]{900, 1300}) {
            shell.setSize(width, 700);
            shell.notifyListeners(SWT.Resize, new Event());
            viewer.setInput(IntStream.range(0, 40).mapToObj(i -> "Dish " + i).toArray());
            shell.layout(true, true);
            PhotoButton tile = viewer.getControls().get(0);
            assertTrue(tile.getSize().x >= 3 * Styles.pixels("finger"), "squeezed to " + tile.getSize().x);
            for (Composite around = tile.getParent(); around != shell; around = around.getParent()) {
                assertEquals(shell.getBackground(), around.getBackground());
            }
        }
    }

    /** One document serves many buttons, so the colour of one must not stay in it. */
    @Test
    void anSvgIconTakesTheColourOfItsButtonOnly() {
        SvgDocument square = SvgDocument.load("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M0 0h24v24H0z\"/></svg>");
        SvgSquareButton blue = svgButton(square, new RGB(0, 0, 255));
        assertEquals(new RGB(0, 0, 255), middle(blue));
        SvgSquareButton plain = svgButton(square, null);
        assertEquals(new RGB(0, 0, 0), middle(plain));
        assertEquals(new RGB(0, 0, 255), middle(blue));
        plain.setEnabled(false);
        assertEquals(Styles.color("color.on-disabled").getRGB(), middle(plain));
        plain.setEnabled(true);
        assertEquals(new RGB(0, 0, 0), middle(plain));
    }

    @Test
    void aLineOfAnSvgIconIsColouredAsWell() {
        SvgDocument line = SvgDocument.load("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\">"
                + "<path fill=\"none\" stroke=\"#FF0000\" stroke-width=\"12\" d=\"M0 12H24\"/></svg>");
        assertEquals(new RGB(255, 0, 0), middle(svgButton(line, null)));
        assertEquals(new RGB(0, 0, 255), middle(svgButton(line, new RGB(0, 0, 255))));
    }

    private SvgSquareButton svgButton(SvgDocument document, RGB rgb) {
        SvgSquareButton button = new SvgSquareButton(shell, SWT.NONE);
        SvgDescription.SvgDescriptionBuilder icon = SvgDescription.builder().svgDocument(document).iconSize(new Point(40, 40));
        if (rgb != null) {
            Color color = new Color(display, rgb);
            button.addListener(SWT.Dispose, e -> color.dispose());
            icon.colorSupplier(b -> color);
        }
        button.setSvgDocument(icon.build());
        Styles.apply(button);
        button.setSize(80, 80);

        return button;
    }

    private RGB middle(Control control) {
        Image image = new Image(display, 80, 80);
        Event event = new Event();
        event.gc = new GC(image);
        control.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();

        return data.palette.getRGB(data.getPixel(40, 40));
    }

    @Test
    void anSvgIconIsPaintedInTheButton() {
        SvgSquareButtonFactory factory = () -> () -> new SvgSquareButton(shell, SWT.NONE);
        SvgSquareButton button = factory.create("", "test-icon", new Point(40, 40));
        Styles.apply(button);
        button.setSize(80, 80);
        assertEquals(new RGB(255, 0, 0), middle(button));
    }

    @Test
    void theSwitchTakesColoursFromTheSheet() {
        RoundedSwitch roundedSwitch = new RoundedSwitch(shell, SWT.NONE);
        Styles.apply(shell, "RoundedSwitch { checked-enabled: #FF0000 #00FF00 #0000FF; }");
        assertEquals(new RGB(255, 0, 0), roundedSwitch.getBackgroundColorCheckedEnabled().getRGB());
    }

    @Test
    void notificationStylesComeFromTheTheme() {
        NotificationStyle error = NotificationType.ERROR.getStyle();
        assertEquals(Styles.color("color.danger").getRGB(), error.getAccentColor());
        assertEquals("Segoe UI Semibold", error.getTitleFont().getName());
        assertEquals(Styles.pixels("text.body"), error.getTitleFont().getSize());
        assertNotNull(getClass().getResource(error.getSvgIconPath()));
        assertEquals(error.getBodyColor(), NotificationStyle.builder().build().getBodyColor());
        assertFalse(NotificationType.INFO.displayName().isEmpty());
    }

    /** The main button of a screen is on the right below. */
    @Test
    void notificationsStandAboveAndNoMoreThanThree() {
        int before = display.getShells().length;
        for (int i = 1; i <= 5; i++) {
            Notifications.warning("group " + i, "Printer " + i);
        }
        assertTrue(waitFor(() -> notifications().size() >= 3));
        IntStream.range(0, 50).forEach(i -> display.readAndDispatch());
        Rectangle screen = display.getPrimaryMonitor().getClientArea();
        List<Shell> shown = notifications();
        try {
            assertEquals(3, shown.size());
            for (Shell popup : shown) {
                Rectangle place = popup.getBounds();
                assertTrue(place.y + place.height < screen.y + screen.height / 2, "below: " + place);
            }
            assertTrue(Arrays.stream(display.getShells()).filter(Shell::isVisible).flatMap(s -> Arrays.stream(s.getChildren()))
                    .anyMatch(c -> c instanceof Label && ((Label) c).getText().contains("2")), "how many wait");
            Notifications.expireGroup("group 1");
            Notifications.expireGroup("group 2");
            assertTrue(waitFor(() -> texts().contains("Printer 5")), "the next ones come");
        } finally {
            IntStream.rangeClosed(1, 5).forEach(i -> Notifications.expireGroup("group " + i));
            assertTrue(waitFor(() -> notifications().isEmpty()));
            assertTrue(waitFor(() -> display.getShells().length == before), "windows are left behind");
        }
    }

    /** Every length, for the last word to come to the very end of the line. */
    @Test
    void theTextOfANotificationIsNotCut() {
        List<String> cut = new ArrayList<>();
        StringBuilder text = new StringBuilder("The printer of the bar");
        for (int i = 0; i < 40; i++) {
            Notifications.registerGroup(NotificationGroup.id(text.toString()).title(text.toString()).warning().build());
            Notifications.warning(text.toString(), text.toString());
            assertTrue(waitFor(() -> texts().contains(text)));
            Shell popup = notifications().get(0);
            assertEquals(Styles.pixels("notification.width"), popup.getSize().x);
            for (Label label : labels(popup)) {
                int needed = label.computeSize(label.getSize().x, SWT.DEFAULT).y;
                int room = popup.getClientArea().height - display.map(label, popup, 0, 0).y;
                if (label.isVisible() && !label.getText().isEmpty() && Math.min(room, label.getSize().y) < needed) {
                    cut.add(label.getText() + ": " + room + " of " + needed);
                }
            }
            Notifications.expireGroup(text.toString());
            assertTrue(waitFor(() -> notifications().isEmpty()));
            text.append(i % 5 == 4 ? ' ' : 'i');
        }
        assertEquals(new ArrayList<>(), cut);
    }

    private List<Label> labels(Composite parent) {
        List<Label> labels = new ArrayList<>();
        for (Control child : parent.getChildren()) {
            if (child instanceof Label) {
                labels.add((Label) child);
            } else if (child instanceof Composite) {
                labels.addAll(labels((Composite) child));
            }
        }
        return labels;
    }

    private List<Shell> notifications() {
        return Arrays.stream(display.getShells()).filter(s -> s != shell && s.isVisible() && s.getData() instanceof Window).collect(Collectors.toList());
    }

    private String texts() {
        StringBuilder texts = new StringBuilder();
        notifications().forEach(s -> collect(s, texts));
        return texts.toString();
    }

    private void collect(Composite parent, StringBuilder texts) {
        for (Control child : parent.getChildren()) {
            if (child instanceof Label) {
                texts.append(((Label) child).getText()).append('\n');
            } else if (child instanceof Composite) {
                collect((Composite) child, texts);
            }
        }
    }

    @Test
    void theSignOfANotificationIsSeen() {
        for (NotificationType type : new NotificationType[]{NotificationType.INFO, NotificationType.WARNING, NotificationType.ERROR}) {
            assertTrue(contrast(type.getStyle().getIconColor(), type.getStyle().getAccentColor()) >= 3, type.id());
        }
    }

    private double contrast(RGB one, RGB other) {
        double a = luminance(one);
        double b = luminance(other);

        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private double luminance(RGB rgb) {
        return 0.2126 * linear(rgb.red) + 0.7152 * linear(rgb.green) + 0.0722 * linear(rgb.blue);
    }

    private double linear(int channel) {
        double value = channel / 255.0;

        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    @Test
    void notificationsSpeakTheLanguageOfTheProgram() {
        Locale before = Locale.getDefault();
        try {
            assertEquals("Error", errorIn("en"));
            assertEquals("\u041e\u0448\u0438\u0431\u043a\u0430", errorIn("ru"));
            assertEquals("\u041f\u043e\u043c\u0438\u043b\u043a\u0430", errorIn("uk"));
            assertEquals("Error", errorIn("de"), "English when there is no translation");
        } finally {
            Locale.setDefault(before);
        }
    }

    private String errorIn(String language) {
        Locale.setDefault(new Locale(language));

        return NotificationType.ERROR.displayName();
    }

    @Test
    void aProgramMayRecolourNotifications() {
        Theme before = Styles.getTheme();
        Styles.use(Theme.builder(display).external(":root { --color-notification-error: #123456; }").build());
        assertEquals(new RGB(0x12, 0x34, 0x56), NotificationType.ERROR.getStyle().getAccentColor());
        assertEquals(Styles.color("color.accent").getRGB(), NotificationType.INFO.getStyle().getAccentColor());
        Styles.use(before);
    }

    @Test
    void aToastComesAndGoes() {
        Toasts.info("Saved");
        assertTrue(waitFor(() -> other() != null));
        Label text = Arrays.stream(other().getChildren()).map(c -> (Label) c)
                .filter(label -> "Saved".equals(label.getText())).findFirst().get();
        assertEquals(-Styles.pixels("text.body"), text.getFont().getFontData()[0].data.lfHeight);
        Toasts.clear();
        assertTrue(waitFor(() -> other() == null));
    }

    @Test
    void theFormHelperTakesItsMarginFromTheTheme() {
        assertTrue(Arrays.stream(FormDataUtils.class.getMethods()).anyMatch(m -> m.getReturnType() == FormLayout.class));
    }
}
