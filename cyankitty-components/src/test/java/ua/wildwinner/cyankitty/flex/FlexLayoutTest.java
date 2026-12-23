package ua.wildwinner.cyankitty.flex;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.FormLayout;
import org.eclipse.swt.layout.FormData;
import org.eclipse.swt.layout.FormAttachment;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlexLayoutTest {

    private static Display display;
    private static Shell shell;

    @BeforeAll
    static void setUp() {
        display = new Display();
        shell = new Shell(display);
    }

    @AfterAll
    static void tearDown() {
        if (shell != null && !shell.isDisposed()) {
            shell.dispose();
        }
        if (display != null && !display.isDisposed()) {
            display.dispose();
        }
    }

    private Composite createTestComposite(int width, int height) {
        Composite comp = new Composite(shell, SWT.NONE);
        comp.setSize(width, height);
        return comp;
    }

    @Test
    void testRowGrowDistribution() {
        Composite comp = createTestComposite(300, 50);
        FlexLayout layout = FlexLayout.row();
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(50).grow(1.0f));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(50).grow(2.0f));

        Label c3 = new Label(comp, SWT.NONE);
        c3.setLayoutData(FlexData.create().basis(50).grow(0.0f));

        comp.layout(true);

        // Available free space = 300 - 150 = 150
        // Grow ratio = 1:2:0 -> c1 gets +50, c2 gets +100, c3 gets +0
        assertEquals(new Rectangle(0, 0, 100, 50), c1.getBounds());
        assertEquals(new Rectangle(100, 0, 150, 50), c2.getBounds());
        assertEquals(new Rectangle(250, 0, 50, 50), c3.getBounds());
    }

    @Test
    void testRowShrinkDistribution() {
        Composite comp = createTestComposite(200, 40);
        FlexLayout layout = FlexLayout.row();
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(150).shrink(1.0f));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(150).shrink(2.0f));

        comp.layout(true);

        // Total basis = 300, available = 200, overflow = 100
        // Scaled shrink: c1 = 150*1 = 150, c2 = 150*2 = 300 -> 1:2
        // c1 shrinks by 33 -> 117
        // c2 shrinks by 67 -> 83
        assertEquals(117, c1.getBounds().width);
        assertEquals(83, c2.getBounds().width);
        assertEquals(200, c1.getBounds().width + c2.getBounds().width);
    }

    @Test
    void testJustifyContentSpaceBetween() {
        Composite comp = createTestComposite(300, 50);
        FlexLayout layout = FlexLayout.row().justifyContent(JustifyContent.SPACE_BETWEEN);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(50));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(50));

        Label c3 = new Label(comp, SWT.NONE);
        c3.setLayoutData(FlexData.create().basis(50));

        comp.layout(true);

        // Free space = 300 - 150 = 150 across 2 gaps -> 75 per gap
        // c1: 0..50, c2: 125..175, c3: 250..300
        assertEquals(0, c1.getBounds().x);
        assertEquals(125, c2.getBounds().x);
        assertEquals(250, c3.getBounds().x);
    }

    @Test
    void testJustifyContentCenter() {
        Composite comp = createTestComposite(300, 50);
        FlexLayout layout = FlexLayout.row().justifyContent(JustifyContent.CENTER);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(100));

        comp.layout(true);

        // Free space = 300 - 100 = 200 / 2 = 100 offset
        assertEquals(100, c1.getBounds().x);
    }

    @Test
    void testJustifyContentSpaceEvenly() {
        Composite comp = createTestComposite(400, 50);
        FlexLayout layout = FlexLayout.row().justifyContent(JustifyContent.SPACE_EVENLY);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(100));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(100));

        comp.layout(true);

        // Free space = 400 - 200 = 200 across 3 spaces -> 66, 67, 67
        int gap = 200 / 3; // 66
        assertEquals(gap, c1.getBounds().x);
        assertEquals(gap + 100 + gap, c2.getBounds().x);
    }

    @Test
    void testMultiLineWrapAndHeightForWidth() {
        Composite comp = createTestComposite(150, 100);
        FlexLayout layout = FlexLayout.wrapRow().gap(10);
        comp.setLayout(layout);

        // 4 items with fixed size 60x30
        for (int i = 0; i < 4; i++) {
            Label c = new Label(comp, SWT.NONE);
            c.setLayoutData(FlexData.create().fixedSize(60, 30));
        }

        // Row 1: item 0 (60) + gap (10) + item 1 (60) = 130 <= 150
        // Item 2 would need 130 + 10 + 60 = 200 > 150 -> wraps to Row 2
        // Row 2: item 2 (60) + gap (10) + item 3 (60) = 130
        // Total lines = 2, height = 30 + 10 (rowGap) + 30 = 70
        Point computed = layout.computeSize(comp, 150, SWT.DEFAULT, true);
        assertEquals(150, computed.x);
        assertEquals(70, computed.y);

        comp.setSize(150, 70);
        comp.layout(true);

        Control[] kids = comp.getChildren();
        assertEquals(0, kids[0].getBounds().y);
        assertEquals(0, kids[1].getBounds().y);
        assertEquals(40, kids[2].getBounds().y); // 30 + 10 rowGap
        assertEquals(40, kids[3].getBounds().y);
    }

    @Test
    void testAlignItemsAndAlignSelf() {
        Composite comp = createTestComposite(300, 100);
        FlexLayout layout = FlexLayout.row().alignItems(AlignItems.CENTER);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(80).height(40)); // inherits align-items: center

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(80).height(40).alignSelf(AlignSelf.STRETCH));

        Label c3 = new Label(comp, SWT.NONE);
        c3.setLayoutData(FlexData.create().basis(80).height(40).alignSelf(AlignSelf.FLEX_END));

        comp.layout(true);

        // Container height = 100
        // c1: centered -> y = (100 - 40) / 2 = 30, height = 40
        assertEquals(30, c1.getBounds().y);
        assertEquals(40, c1.getBounds().height);

        // c2: stretch -> y = 0, height = 100
        assertEquals(0, c2.getBounds().y);
        assertEquals(100, c2.getBounds().height);

        // c3: flex-end -> y = 100 - 40 = 60, height = 40
        assertEquals(60, c3.getBounds().y);
        assertEquals(40, c3.getBounds().height);
    }

    @Test
    void testColumnDirection() {
        Composite comp = createTestComposite(100, 300);
        FlexLayout layout = FlexLayout.column().justifyContent(JustifyContent.SPACE_BETWEEN);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(50));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(50));

        comp.layout(true);

        assertEquals(0, c1.getBounds().y);
        assertEquals(250, c2.getBounds().y); // 300 - 50 = 250
        assertEquals(100, c1.getBounds().width); // default stretch
    }

    @Test
    void testVisualOrder() {
        Composite comp = createTestComposite(200, 50);
        FlexLayout layout = FlexLayout.row();
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(100).order(2));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(100).order(1));

        comp.layout(true);

        // c2 has lower order (1), so c2 is positioned first (x = 0), c1 second (x = 100)
        assertEquals(100, c1.getBounds().x);
        assertEquals(0, c2.getBounds().x);
    }

    @Test
    void testPaddingAndMargins() {
        Composite comp = createTestComposite(200, 100);
        FlexLayout layout = FlexLayout.row().padding(10, 20, 10, 20); // top 10, right 20, bottom 10, left 20
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(50).margin(5, 10, 5, 10)); // top 5, right 10, bottom 5, left 10

        comp.layout(true);

        // x = paddingLeft (20) + marginLeft (10) = 30
        // y = paddingTop (10) + marginTop (5) = 15
        assertEquals(30, c1.getBounds().x);
        assertEquals(15, c1.getBounds().y);
    }

    @Test
    void testCssParserLayout() {
        String css = "flex-direction: column; flex-wrap: wrap; justify-content: space-between; " +
                "align-items: center; align-content: flex-end; gap: 12px 16px; padding: 10px 15px;";
        FlexLayout layout = FlexLayout.from(css);

        assertEquals(FlexDirection.COLUMN, layout.direction);
        assertEquals(FlexWrap.WRAP, layout.wrap);
        assertEquals(JustifyContent.SPACE_BETWEEN, layout.justifyContent);
        assertEquals(AlignItems.CENTER, layout.alignItems);
        assertEquals(AlignContent.FLEX_END, layout.alignContent);
        assertEquals(12, layout.rowGap);
        assertEquals(16, layout.columnGap);
        assertEquals(10, layout.paddingTop);
        assertEquals(15, layout.paddingRight);
        assertEquals(10, layout.paddingBottom);
        assertEquals(15, layout.paddingLeft);
    }

    @Test
    void testCssParserFlexData() {
        String css = "flex: 2 1 120px; align-self: flex-end; margin: 4px 8px; min-width: 50px; max-width: 200px;";
        FlexData data = FlexData.from(css);

        assertEquals(2.0f, data.grow);
        assertEquals(1.0f, data.shrink);
        assertEquals(120, data.basis);
        assertEquals(AlignSelf.FLEX_END, data.alignSelf);
        assertEquals(4, data.marginTop);
        assertEquals(8, data.marginRight);
        assertEquals(4, data.marginBottom);
        assertEquals(8, data.marginLeft);
        assertEquals(50, data.minWidth);
        assertEquals(200, data.maxWidth);
    }

    @Test
    void testRowReverse() {
        Composite comp = createTestComposite(300, 50);
        FlexLayout layout = FlexLayout.rowReverse().justifyContent(JustifyContent.FLEX_START);
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(100));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(100));

        comp.layout(true);

        // ROW_REVERSE packs from the right:
        // c1 is first item -> rightmost: x = 300 - 100 = 200
        // c2 is second item -> to the left of c1: x = 200 - 100 = 100
        assertEquals(200, c1.getBounds().x);
        assertEquals(100, c2.getBounds().x);
    }

    @Test
    void testBasisPercent() {
        Composite comp = createTestComposite(400, 50);
        FlexLayout layout = FlexLayout.row();
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basisPercent(25.0f)); // 25% of 400 = 100

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basisPercent(50.0f)); // 50% of 400 = 200

        comp.layout(true);

        assertEquals(100, c1.getBounds().width);
        assertEquals(200, c2.getBounds().width);
    }

    @Test
    void testExcludedControlIgnored() {
        Composite comp = createTestComposite(300, 50);
        FlexLayout layout = FlexLayout.row();
        comp.setLayout(layout);

        Label c1 = new Label(comp, SWT.NONE);
        c1.setLayoutData(FlexData.create().basis(100));

        Label c2 = new Label(comp, SWT.NONE);
        c2.setLayoutData(FlexData.create().basis(100).exclude(true));

        Label c3 = new Label(comp, SWT.NONE);
        c3.setLayoutData(FlexData.create().basis(100));

        comp.layout(true);

        // c2 is excluded, c3 should be immediately after c1
        assertEquals(0, c1.getBounds().x);
        assertEquals(100, c3.getBounds().x);
    }

    @Test
    void testFlexCompositeFluent() {
        FlexComposite flexComp = new FlexComposite(shell, SWT.NONE)
                .row()
                .wrap()
                .gap(8)
                .justifyContent(JustifyContent.SPACE_AROUND)
                .padding(12);

        Label label = flexComp.add(new Label(flexComp, SWT.NONE), FlexData.ofGrow(1));
        flexComp.setSize(200, 60);
        flexComp.layout(true);

        assertEquals(FlexDirection.ROW, flexComp.getFlexLayout().direction);
        assertTrue(flexComp.getFlexLayout().wrap.isWrap());
        assertEquals(8, flexComp.getFlexLayout().rowGap);
        assertEquals(12, flexComp.getFlexLayout().paddingTop);
        assertTrue(label.getLayoutData() instanceof FlexData);
        assertEquals(1.0f, ((FlexData) label.getLayoutData()).grow);
    }

    /** What AdaptiveRowComposite was for: a row of buttons above other content. */
    @Test
    void aWrappedRowPushesDownWhatIsBelowIt() {
        Shell window = new Shell(display);
        window.setLayout(new FormLayout());
        FlexComposite row = new FlexComposite(window, SWT.NONE).row().wrap().gap(5);
        for (int i = 0; i < 4; i++) {
            row.add(new Composite(row, SWT.NONE), FlexData.ofFixed(100, 40));
        }
        FormData top = new FormData();
        top.left = new FormAttachment(0);
        top.right = new FormAttachment(100);
        row.setLayoutData(top);
        Composite below = new Composite(window, SWT.NONE);
        FormData under = new FormData();
        under.top = new FormAttachment(row);
        below.setLayoutData(under);

        window.setSize(window.computeSize(415, 300));
        window.layout();
        assertEquals(40, below.getLocation().y);
        window.setSize(window.computeSize(414, 300));
        window.layout();
        assertEquals(85, below.getLocation().y);
        window.setSize(window.computeSize(415, 300));
        window.layout();
        assertEquals(40, below.getLocation().y, "and back");
        window.dispose();
    }
}
