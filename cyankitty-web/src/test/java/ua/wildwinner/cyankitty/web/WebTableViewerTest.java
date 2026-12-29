package ua.wildwinner.cyankitty.web;

import com.sun.jna.platform.win32.Kernel32;
import lombok.AllArgsConstructor;
import org.eclipse.jface.viewers.*;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.*;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** Providers and listeners written for the viewers of JFace, on the real engine, off the desktop. */
class WebTableViewerTest {

    private static final int DEADLINE_MS = 20_000;

    private static Display display;
    private static Shell shell;

    private WebTableViewer viewer;
    private WebTable<Object> table;
    private final List<String> heard = new ArrayList<>();
    private final Item soup = new Item("Soup", 90);
    private final Item borsch = new Item("Borsch", 120);
    private final Item salad = new Item("Salad", 70);
    private final Item hot = new Item("Hot", 0, soup, borsch);
    private final Item cold = new Item("Cold", 0, salad);
    private final Item kitchen = new Item("Kitchen", 0, hot, cold);
    private final Map<Object, Object> parents = new IdentityHashMap<>();

    @AllArgsConstructor
    private static final class Item {
        String name;
        int price;
        final List<Item> inside;

        Item(String name, int price, Item... inside) {
            this(name, price, Arrays.asList(inside));
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final class Labels extends LabelProvider implements ITableLabelProvider, ITableColorProvider {
        final Image dot = new Image(display, 8, 8);
        final Color yellow = new Color(display, 255, 255, 0);

        @Override
        public String getColumnText(Object element, int column) {
            return column == 0 ? ((Item) element).name : String.valueOf(((Item) element).price);
        }

        @Override
        public Image getColumnImage(Object element, int column) {
            return column == 0 ? dot : null;
        }

        @Override
        public Color getBackground(Object element, int column) {
            return ((Item) element).price > 100 ? yellow : null;
        }

        @Override
        public Color getForeground(Object element, int column) {
            return null;
        }

        @Override
        public void dispose() {
            dot.dispose();
            yellow.dispose();
        }
    }

    private final class Tree extends ArrayContentProvider implements ITreeContentProvider {
        @Override
        public Object[] getChildren(Object parent) {
            return ((Item) parent).inside.toArray();
        }

        @Override
        public Object getParent(Object element) {
            return parents.get(element);
        }

        @Override
        public boolean hasChildren(Object element) {
            return !((Item) element).inside.isEmpty();
        }
    }

    @BeforeAll
    static void start() {
        Kernel32.INSTANCE.SetEnvironmentVariable("WEBVIEW2_USER_DATA_FOLDER", System.getenv("WEBVIEW2_USER_DATA_FOLDER") + "/viewer");
        display = Display.getDefault();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
        shell = new Shell(display);
        shell.setLayout(new FillLayout());
        shell.setBounds(-20_000, -20_000, 1200, 800);
        shell.setVisible(true);
    }

    @AfterAll
    static void stop() {
        shell.dispose();
    }

    @BeforeEach
    void open() {
        viewer = new WebTableViewer(shell);
        table = viewer.getTable();
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setLabelProvider(new Labels());
        viewer.addColumn("Name");
        viewer.addColumn("Price").width(6).right();
        viewer.addSelectionChangedListener(e -> heard.add("chose " + e.getSelection()));
        viewer.addDoubleClickListener(e -> heard.add("double " + e.getSelection()));
        viewer.addOpenListener(e -> heard.add("opened " + e.getSelection()));
        shell.layout();
        Arrays.asList(kitchen, hot, cold).forEach(parent -> parent.inside.forEach(child -> parents.put(child, parent)));
    }

    @AfterEach
    void close() {
        table.dispose();
    }

    private void flat() {
        viewer.setInput(Arrays.asList(soup, borsch, salad));
        untilRows("Soup", "Borsch", "Salad");
    }

    private static void until(String what, BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + DEADLINE_MS;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "waited in vain for " + what);
            if (!display.readAndDispatch()) {
                LockSupport.parkNanos(2_000_000);
            }
        }
    }

    private String evaluate(String script) {
        String[] result = {null};
        until("the engine", () -> table.getBrowser().isReady());
        table.getBrowser().evaluate(script, value -> result[0] = value);
        until(script, () -> result[0] != null);
        return result[0];
    }

    private void untilTrue(String script) {
        until(script, () -> evaluate(script).equals("true"));
    }

    private void untilRows(String... names) {
        String expected = String.join(",", names);
        String[] last = {null};
        try {
            until(expected, () -> expected.equals(last[0] = evaluate("Array.from(document.querySelectorAll('.row'))"
                    + ".sort(function (a, b) { return a.place - b.place }).map(function (r) { return r.querySelector('.text').textContent }).join()")));
        } catch (AssertionError e) {
            assertEquals(expected, last[0]);
        }
    }

    private static String row(String name) {
        return "Array.from(document.querySelectorAll('.row')).find(function (r) { return r.querySelector('.text').textContent === '" + name + "' })";
    }

    private void click(String name, String how) {
        evaluate(row(name) + ".querySelector('.text').dispatchEvent(new MouseEvent('click', {bubbles: true" + how + "}))");
    }

    @Test
    void theLabelProviderDrawsTheCells() {
        flat();
        assertEquals("120", evaluate(row("Borsch") + ".querySelector('.right .text').textContent"));
        assertEquals("rgb(255, 255, 0)", evaluate("getComputedStyle(" + row("Borsch") + ").backgroundColor"));
        assertEquals("", evaluate(row("Soup") + ".style.background"));
        untilTrue(row("Soup") + ".querySelector('img').naturalWidth === 8");
        assertEquals("1", evaluate("new Set(Array.from(document.images).map(function (i) { return i.src })).size"));
    }

    @Test
    void anImageIsThereAfterTheNextRefresh() {
        flat();
        viewer.setInput(Arrays.asList(cold, hot));
        untilRows("Cold", "Hot");
        untilTrue(row("Hot") + ".querySelector('img').naturalWidth === 8");
    }

    @Test
    void aFilterAndAComparatorWork() {
        flat();
        viewer.setComparator(new ViewerComparator());
        untilRows("Borsch", "Salad", "Soup");
        viewer.addFilter(new ViewerFilter() {
            @Override
            public boolean select(Viewer viewer, Object parent, Object element) {
                return ((Item) element).price < 100;
            }
        });
        untilRows("Salad", "Soup");
        assertEquals(2, table.getItemCount());
        assertSame(soup, table.getElementAt(1));
        assertNull(table.getElementAt(2));
    }

    @Test
    void aTreeOpensAsDeepAsSet() {
        viewer.setContentProvider(new Tree());
        viewer.setAutoExpandLevel(2);
        viewer.setComparator(new ViewerComparator());
        viewer.setInput(Arrays.asList(hot, cold));
        untilRows("Cold", "Salad", "Hot", "Borsch", "Soup");
        table.setExpanded(cold, false);
        untilRows("Cold", "Hot", "Borsch", "Soup");
        viewer.refresh();
        untilRows("Cold", "Hot", "Borsch", "Soup");
        viewer.setInput(Collections.singletonList(cold));
        untilRows("Cold", "Salad");
    }

    @Test
    void whatLiesInAClosedRowIsChosen() {
        viewer.setContentProvider(new Tree());
        table.addExpandListener((element, open) -> heard.add((open ? "opened " : "closed ") + element));
        viewer.setInput(Collections.singletonList(kitchen));
        untilRows("Kitchen");
        viewer.setSelection(new StructuredSelection(borsch));
        untilRows("Kitchen", "Hot", "Soup", "Borsch", "Cold");
        assertSame(borsch, viewer.getStructuredSelection().getFirstElement());
        assertEquals(Arrays.asList(soup, borsch), table.getSiblings(borsch));
        assertEquals(Arrays.asList(hot, cold), table.getSiblings(cold));
        assertEquals(Collections.singletonList("chose [Borsch]"), heard);
        evaluate(row("Hot") + ".querySelector('.arrow').click()");
        untilRows("Kitchen", "Hot", "Cold");
        assertEquals(Arrays.asList("chose [Borsch]", "chose [Hot]", "closed Hot"), heard);
        viewer.expandAll();
        untilRows("Kitchen", "Hot", "Soup", "Borsch", "Cold", "Salad");
    }

    /** As in the viewers of JFace: whoever chooses, the listeners hear of it. */
    @Test
    void theSelectionIsToldOfOnce() {
        flat();
        viewer.setSelection(new StructuredSelection(borsch), true);
        assertEquals(Collections.singletonList("chose [Borsch]"), heard);
        untilTrue(row("Borsch") + ".classList.contains('selected')");
        click("Salad", "");
        until("the choice", () -> heard.size() == 2);
        assertEquals("chose [Salad]", heard.get(1));
        viewer.refresh();
        assertSame(salad, viewer.getStructuredSelection().getFirstElement());
        viewer.setSelection(null);
        assertTrue(viewer.getSelection().isEmpty());
        assertEquals(3, heard.size());
        untilTrue("document.querySelector('.selected') === null");
    }

    @Test
    void whatIsChosenAndGoneIsNotChosen() {
        flat();
        viewer.setSelection(new StructuredSelection(borsch));
        viewer.setInput(Arrays.asList(soup, salad));
        assertTrue(viewer.getSelection().isEmpty());
        assertEquals("chose <empty selection>", heard.get(heard.size() - 1));
    }

    @Test
    void severalAreChosenWithCtrlAndShift() {
        table.setMulti(true);
        flat();
        click("Soup", "");
        click("Salad", ", ctrlKey: true");
        until("two", () -> viewer.getStructuredSelection().toList().equals(Arrays.asList(soup, salad)));
        click("Salad", ", ctrlKey: true");
        until("one", () -> viewer.getStructuredSelection().toList().equals(Collections.singletonList(soup)));
        click("Soup", "");
        click("Salad", ", shiftKey: true");
        until("three", () -> viewer.getStructuredSelection().size() == 3);
        untilTrue("document.querySelectorAll('.selected').length === 3");
    }

    @Test
    void aDoubleTapIsHeard() {
        flat();
        viewer.setSelection(new StructuredSelection(soup));
        heard.clear();
        evaluate(row("Soup") + ".querySelector('.text').dispatchEvent(new MouseEvent('dblclick', {bubbles: true}))");
        until("the taps", () -> heard.size() == 2);
        assertEquals(Arrays.asList("double [Soup]", "opened [Soup]"), heard);
    }

    /** The search of the menu marks what was found. */
    @Test
    void aColumnHasItsOwnLabelsWithMarks() {
        Color yellow = new Color(display, 255, 255, 0);
        viewer.addColumn("Found", new StyledCellLabelProvider() {
            @Override
            public void update(ViewerCell cell) {
                cell.setText("a<b " + cell.getElement());
                cell.setStyleRanges(new StyleRange[]{new StyleRange(4, 2, null, yellow)});
                super.update(cell);
            }
        });
        flat();
        assertEquals("a<b Soup", evaluate(row("Soup") + ".querySelectorAll('.text')[2].textContent"));
        assertEquals("So", evaluate(row("Soup") + ".querySelector('span').textContent"));
        assertEquals("rgb(255, 255, 0)", evaluate("getComputedStyle(" + row("Soup") + ".querySelector('span')).backgroundColor"));
        yellow.dispose();
    }

    @Test
    void oneRowIsReadAgain() {
        flat();
        soup.price = 95;
        borsch.price = 125;
        viewer.update(soup, null);
        untilTrue(row("Soup") + ".querySelector('.right .text').textContent === '95'");
        assertEquals("120", evaluate(row("Borsch") + ".querySelector('.right .text').textContent"));
    }

    @Test
    void aTapIsToldWithItsPlace() {
        flat();
        table.addTapListener((element, column) -> heard.add("tap " + element + " " + column));
        viewer.setSelection(new StructuredSelection(soup));
        heard.clear();
        click("Soup", ""); // the chosen one
        evaluate("document.getElementById('scroll').click()");
        until("the taps", () -> heard.size() == 2);
        assertEquals(Arrays.asList("tap Soup 0", "tap null -1"), heard);
    }

    /** Else it is silent, and nobody knows why nothing is dragged. */
    @Test
    void draggingOfSwtIsRefused() {
        assertThrows(UnsupportedOperationException.class, () -> viewer.addDragSupport(0, null, null));
        assertThrows(UnsupportedOperationException.class, () -> viewer.addDropSupport(0, null, null));
    }

    @Test
    void aSwipeIsNoTap() {
        flat();
        table.addSwipeListener(element -> heard.add("swipe " + element));
        table.addTapListener((element, column) -> heard.add("tap " + element));
        untilTrue("document.querySelector('.swipes') !== null");
        evaluate("['pointerdown', 'pointerup', 'click'].forEach(function (what, i) { " + row("Soup")
                + ".querySelector('.text').dispatchEvent(new PointerEvent(what, {bubbles: true, clientX: i ? 200 : 20, clientY: 60})) })");
        until("the swipe", () -> !heard.isEmpty());
        click("Borsch", "");
        until("the tap", () -> heard.contains("tap Borsch"));
        assertEquals("swipe Soup", heard.get(0));
        assertFalse(heard.contains("tap Soup"));
    }

    @Test
    void aMenuIsAskedForWithItsRow() {
        flat();
        table.addListener(SWT.MenuDetect, e -> heard.add("menu " + e.data));
        evaluate(row("Salad") + ".dispatchEvent(new MouseEvent('contextmenu', {bubbles: true, cancelable: true}))");
        evaluate("document.getElementById('head').dispatchEvent(new MouseEvent('contextmenu', {bubbles: true, cancelable: true}))");
        until("the menus", () -> heard.size() == 3);
        assertEquals(Arrays.asList("chose [Salad]", "menu Salad", "menu null"), heard);
    }

    /** The focus is with the table, not with the page: the keys come from SWT. */
    @Test
    void theKeysOfTheProgramAreHeard() {
        flat();
        for (int key : new int[]{SWT.ARROW_DOWN, SWT.ARROW_DOWN, SWT.CR}) {
            Event event = new Event();
            event.keyCode = key;
            table.notifyListeners(SWT.KeyDown, event);
        }
        assertEquals(Arrays.asList("chose [Soup]", "chose [Borsch]", "opened [Borsch]"), heard);
    }

    @Test
    void aTitleIsLeftToTheProgram() {
        WebTableColumn<Object> stock = viewer.addColumn("Stock");
        stock.onTitle(() -> {
            heard.add("title");
            table.sort(stock, true);
        });
        flat();
        evaluate("document.querySelectorAll('.title')[2].click()");
        until("the title", () -> heard.contains("title"));
        untilTrue("document.querySelectorAll('.title')[2].matches('.sorted.down')");
        untilRows("Soup", "Borsch", "Salad");
    }

    @Test
    void aPasswordIsTypedUnseen() {
        WebTableColumn<Object> password = viewer.addColumn("Password").secret().onEdit((element, text) -> {
            heard.add(element + " " + text);
            return null;
        });
        flat();
        table.edit(borsch, password);
        untilTrue("document.querySelector('input') !== null");
        assertEquals("password ", evaluate("document.querySelector('input').type + ' ' + document.querySelector('input').value"));
        evaluate("document.querySelector('input').value = '111'");
        evaluate("document.querySelector('input').onkeydown(new KeyboardEvent('keydown', {key: 'Enter'}))");
        until("the password", () -> heard.contains("Borsch 111"));
        untilTrue("document.querySelector('input') === null");
    }

    @Test
    void rowsAreAsHighAsTheirTexts() {
        table.setWrap(true);
        soup.name = "Soup\nhot\nno onion\nlarge";
        viewer.setInput(Arrays.asList(soup, borsch));
        untilTrue("document.querySelectorAll('.row').length === 2");
        untilTrue("document.querySelectorAll('.row')[0].offsetHeight > 1.4 * document.querySelectorAll('.row')[1].offsetHeight");
        assertEquals("true", evaluate("document.querySelectorAll('.row')[1].offsetTop >= document.querySelectorAll('.row')[0].offsetHeight"));
        soup.name = "Soup";
        viewer.update(soup, null);
        untilRows("Soup", "Borsch");
        untilTrue("document.querySelectorAll('.row')[0].offsetHeight === document.querySelectorAll('.row')[1].offsetHeight");
        viewer.setInput(IntStream.range(0, 200).mapToObj(i -> new Item("Line " + i, i)).collect(Collectors.toList()));
        untilTrue("document.querySelectorAll('.row').length === 200");
        viewer.reveal(table.getElementAt(150));
        untilTrue("document.getElementById('scroll').scrollTop > 0");
        until("the page", () -> table.getPage() > 1);
    }

    @Test
    void theProgramScrollsByRows() {
        viewer.setInput(IntStream.range(0, 200).mapToObj(i -> new Item("Line " + i, i)).collect(Collectors.toList()));
        untilTrue("document.querySelectorAll('.row').length > 5");
        table.scroll(10);
        untilTrue("Math.abs(document.getElementById('scroll').scrollTop - 10 * document.querySelector('.row').offsetHeight) < 2");
        table.scroll(-10);
        untilTrue("document.getElementById('scroll').scrollTop === 0");
    }

    /** Of a touch screen that reports a finger as a mouse. */
    @Test
    void aPressedMouseScrollsAndChoosesNothing() {
        viewer.setInput(IntStream.range(0, 200).mapToObj(i -> new Item("Line " + i, i)).collect(Collectors.toList()));
        untilTrue("document.querySelectorAll('.row').length > 5");
        table.addTapListener((element, column) -> heard.add("tap " + element));
        table.addSwipeListener(element -> heard.add("swipe " + element));
        untilTrue("document.querySelector('.swipes') !== null");
        evaluate("(function () { var row = " + row("Line 5") + ".querySelector('.text');"
                + "[['pointerdown', 500], ['pointermove', 460], ['pointermove', 260], ['pointerup', 260], ['click', 260]].forEach(function (e) {"
                + " row.dispatchEvent(new PointerEvent(e[0], {bubbles: true, pointerType: 'mouse', buttons: 1, clientX: 50, clientY: e[1]})) }) })()");
        untilTrue("document.getElementById('scroll').scrollTop >= 200");
        String tap = "(function () { var row = document.elementFromPoint(300, 400);"
                + "['pointerdown', 'click'].forEach(function (what) { row.dispatchEvent(new PointerEvent(what, {bubbles: true})) }) })()";
        evaluate(tap); // stops the rolling
        double stopped = Double.parseDouble(evaluate("document.getElementById('scroll').scrollTop"));
        evaluate(tap);
        until("the tap", () -> !heard.isEmpty());
        assertTrue(heard.get(0).startsWith("tap Line"), heard.toString());
        until("the choice", () -> heard.size() == 2);
        assertTrue(heard.get(1).startsWith("chose"), heard.toString());
        assertEquals(stopped, Double.parseDouble(evaluate("document.getElementById('scroll').scrollTop")));
    }

    @Test
    void theHeaderAndAColumnAreTakenAway() {
        WebTableColumn<Object> stock = viewer.addColumn("Stock").visible(false);
        flat();
        assertEquals("2", evaluate("document.querySelectorAll('.title').length"));
        stock.visible(true);
        untilTrue("document.querySelectorAll('.title').length === 3");
        table.setHeaderVisible(false);
        untilTrue("document.getElementById('head').offsetHeight === 0");
    }

    @Test
    void theFontOfThePersonGrowsTheRows() {
        flat();
        double before = Double.parseDouble(evaluate("document.querySelector('.row').offsetHeight"));
        org.eclipse.swt.graphics.Font font = new org.eclipse.swt.graphics.Font(display, "Arial", 60, SWT.BOLD);
        table.setTextFont(font);
        font.dispose();
        untilTrue("document.querySelector('.row').offsetHeight > " + before);
        untilTrue("getComputedStyle(document.querySelector('.text')).fontFamily.indexOf('Arial') >= 0");
        table.setTextFont(null);
        untilTrue("document.querySelector('.row').offsetHeight === " + before);
    }
}
