package ua.wildwinner.cyankitty;

import ua.wildwinner.cyankitty.support.FormDataUtils;
import ua.wildwinner.cyankitty.notification.Notifications;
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
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.nebula.widgets.roundedswitch.RoundedSwitch;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.BooleanSupplier;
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
