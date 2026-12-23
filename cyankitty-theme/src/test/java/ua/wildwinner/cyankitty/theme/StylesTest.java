package ua.wildwinner.cyankitty.theme;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.*;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/** Style sheets on native controls. */
class StylesTest {

    private static final RGB RED = new RGB(255, 0, 0);
    private static final RGB BLUE = new RGB(0, 0, 255);
    private static final String CSS = "Label { color: var(--color-danger); font-family: 'Arial'; font-size: 21px; font-weight: bold; }"
            + ".note, .card > Label { color: #0000FF; background-color: #FF0000; }"
            + "Composite { background-color: #0000FF; padding: 1px 2px 3px 4px; gap: calc(var(--finger) / 10); }"
            + ".wide { width: 300px; }";

    private static Display display;
    private Shell shell;

    @BeforeAll
    static void openDisplay() {
        display = new Display();
    }

    @AfterAll
    static void closeDisplay() {
        display.dispose();
    }

    @BeforeEach
    void open() {
        shell = new Shell(display);
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(60).external(":root { --color-danger: #FF0000; }").build());
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private Label label(Composite parent, String cssClass) {
        Label label = new Label(parent, SWT.NONE);
        WidgetElement.setCSSClass(label, cssClass);

        return label;
    }

    @Test
    void aNativeControlGetsItsColoursAndAFontInPixels() {
        Label label = label(shell, "");
        Styles.apply(shell, CSS);
        assertEquals(RED, label.getForeground().getRGB());
        FontData font = label.getFont().getFontData()[0];
        assertEquals("Arial", font.getName());
        assertEquals(SWT.BOLD, font.getStyle());
        assertEquals(-21, font.data.lfHeight, "not rounded to points either");
    }

    @Test
    void classesAndParentsChooseTheRule() {
        Composite card = new Composite(shell, SWT.NONE);
        Label inCard = label(card, "");
        Label note = label(shell, "wide note");
        Styles.apply(shell, CSS);
        assertEquals(BLUE, note.getForeground().getRGB());
        assertEquals(RED, inCard.getForeground().getRGB());
        WidgetElement.setCSSClass(card, "card");
        Styles.apply(card, CSS);
        assertEquals(BLUE, inCard.getForeground().getRGB(), "a new class after the next apply");
    }

    @Test
    void layoutsTakeTheirSpaceFromTheSheet() {
        GridLayout grid = new GridLayout();
        FormLayout form = new FormLayout();
        RowLayout row = new RowLayout();
        FillLayout fill = new FillLayout();
        for (Layout layout : new Layout[]{grid, form, row, fill}) {
            new Composite(shell, SWT.NONE).setLayout(layout);
        }
        Styles.apply(shell, CSS);
        assertArrayEquals(new int[]{1, 2, 3, 4, 0, 6, 6}, new int[]{grid.marginTop, grid.marginRight, grid.marginBottom,
                grid.marginLeft, grid.marginWidth, grid.horizontalSpacing, grid.verticalSpacing});
        assertArrayEquals(new int[]{1, 2, 3, 4, 6}, new int[]{form.marginTop, form.marginRight, form.marginBottom,
                form.marginLeft, form.spacing});
        assertArrayEquals(new int[]{1, 2, 3, 4, 6}, new int[]{row.marginTop, row.marginRight, row.marginBottom,
                row.marginLeft, row.spacing});
        assertArrayEquals(new int[]{4, 1, 6}, new int[]{fill.marginWidth, fill.marginHeight, fill.spacing});
    }

    @Test
    void theWidthGoesToTheLayoutData() {
        shell.setLayout(new GridLayout());
        Label label = label(shell, "wide");
        label.setLayoutData(new GridData());
        Styles.apply(shell, CSS);
        shell.pack();
        assertEquals(300, label.getSize().x);
    }

    @Test
    void applyingAgainMakesNoNewFonts() {
        Label label = label(shell, "");
        Styles.apply(shell, CSS);
        Font font = label.getFont();
        Styles.apply(shell, CSS);
        assertSame(font, label.getFont());
    }

    @Test
    void anotherThemeIsTakenAtOnce() {
        Label label = label(shell, "");
        Styles.apply(shell, CSS);
        Color before = Styles.color("color.danger");
        Styles.use(Theme.builder(display).external(":root { --color-danger: #0000FF; }").build());
        Styles.apply(shell, CSS);
        assertEquals(BLUE, label.getForeground().getRGB());
        assertEquals(RED, before.getRGB());
        assertEquals(BLUE, Styles.color("color.danger").getRGB());
    }

    @Test
    void withoutAThemeSaysWhatIsMissing() {
        Styles.use(null);
        assertThrows(IllegalStateException.class, () -> Styles.apply(shell));
    }

    @Test
    void registryFontsKeepTheirPixels() {
        assertEquals(-21, Styles.font("Arial", 21, SWT.NORMAL).getFontData()[0].data.lfHeight);
        assertEquals("Segoe UI", Styles.font("font", "text.body").getFontData()[0].getName());
    }

    /** Switching the painting of a control off and on is the dearest call there is while styling. */
    @Test
    void theFontIsSetWithoutStoppingThePainting() {
        shell.setLayoutDeferred(true); // when the Eclipse handler does it
        int[] calls = {0};
        Composite composite = new Composite(shell, SWT.NONE) {
            @Override
            public void setRedraw(boolean redraw) {
                calls[0]++;
                super.setRedraw(redraw);
            }
        };
        WidgetElement.setCSSClass(composite, "spy");
        Styles.apply(shell, ".spy { font-family: 'Arial'; font-size: 21px; }");
        assertEquals("Arial", composite.getFont().getFontData()[0].getName());
        assertEquals(0, calls[0]);
    }
}
