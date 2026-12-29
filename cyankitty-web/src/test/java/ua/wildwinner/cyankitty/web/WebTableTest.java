package ua.wildwinner.cyankitty.web;

import com.sun.jna.platform.win32.Kernel32;
import lombok.AllArgsConstructor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** On the real engine, off the desktop. */
class WebTableTest {

    private static final int DEADLINE_MS = 20_000;

    private static Display display;
    private static Shell shell;

    private WebTable<Item> table;
    private WebTableColumn<Item> name;
    private WebTableColumn<Item> price;
    private Item hot;
    private Item cold;
    private Item soup;
    private final List<String> heard = new ArrayList<>();

    @AllArgsConstructor
    private static final class Item {
        String name;
        Integer price;
        Boolean stopped;
        final List<Item> inside = new ArrayList<>();

        /** As models of programs do: a fresh copy is the same thing. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Item && ((Item) other).name.equals(name);
        }

        @Override
        public int hashCode() {
            return name.hashCode();
        }
    }

    @BeforeAll
    static void start() {
        Kernel32.INSTANCE.SetEnvironmentVariable("WEBVIEW2_USER_DATA_FOLDER", System.getenv("WEBVIEW2_USER_DATA_FOLDER") + "/table");
        display = Display.getDefault();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).external(":root { --color-accent: #123456; }").build());
        shell = new Shell(display);
        shell.setLayout(new FillLayout());
        shell.setBounds(-20_000, -20_000, 1200, 800);
        WebTable.prewarm(display);
        shell.setVisible(true);
    }

    @AfterAll
    static void stop() {
        shell.dispose();
    }

    @BeforeEach
    void open() {
        table = new WebTable<>(shell);
        name = table.addColumn("Name", item -> item.name).sortBy(Comparator.comparing(item -> item.name));
        price = table.addColumn("Price", item -> item.price).width(6).right().sortBy(Comparator.comparing(item -> item.price == null ? 0 : item.price))
                .onEdit((item, text) -> {
                    if (!text.matches("\\d+")) {
                        return "Not a number";
                    }
                    item.price = Integer.valueOf(text);
                    return null;
                });
        table.addCheckColumn("Stop", item -> item.stopped, (item, stopped) -> item.stopped = stopped).width(4);
        table.setChildren(item -> item.inside);
        table.setRowStyle(item -> item.price == null ? "group" : null);
        hot = new Item("Hot", null, null);
        hot.inside.addAll(Arrays.asList(soup = new Item("Soup", 90, false), new Item("Borsch", 120, true)));
        cold = new Item("Cold", null, null);
        cold.inside.add(new Item("Salad", 70, false));
        table.addSelectionListener(item -> heard.add("chose " + item.name));
        table.addOpenListener(item -> heard.add("opened " + item.name));
        table.setInput(Arrays.asList(hot, cold));
        shell.layout();
        untilRows("Hot", "Cold");
    }

    @AfterEach
    void close() {
        table.dispose();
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

    /** The first column, from top to bottom. */
    private String shown() {
        return evaluate("Array.from(document.querySelectorAll('.row')).sort(function (a, b) { return a.place - b.place })"
                + ".map(function (r) { return r.querySelector('.text').textContent }).join()");
    }

    private void untilRows(String... names) {
        String expected = String.join(",", names);
        String[] last = {null};
        try {
            until(expected, () -> expected.equals(last[0] = shown()));
        } catch (AssertionError e) {
            assertEquals(expected, last[0]);
        }
    }

    private static String row(String name) {
        return "Array.from(document.querySelectorAll('.row')).find(function (r) { return r.querySelector('.text').textContent === '" + name + "' })";
    }

    private void click(String name, String part) {
        evaluate(row(name) + ".querySelector('" + part + "').click()");
    }

    @Test
    void aBranchOpensAndCloses() {
        click("Hot", ".arrow");
        untilRows("Hot", "Soup", "Borsch", "Cold");
        assertTrue(table.isExpanded(hot));
        table.expandAll();
        untilRows("Hot", "Soup", "Borsch", "Cold", "Salad");
        table.setExpanded(hot, false);
        untilRows("Hot", "Cold", "Salad");
        table.collapseAll();
        untilRows("Hot", "Cold");
    }

    @Test
    void theChosenRowIsToldAndMarked() {
        table.setExpanded(hot, true);
        untilRows("Hot", "Soup", "Borsch", "Cold");
        click("Soup", ".text");
        until("the choice", () -> heard.contains("chose Soup"));
        assertSame(soup, table.getSelection());
        assertEquals("Soup", evaluate("document.querySelector('.selected .text').textContent"));
        assertEquals(1, heard.size());
        table.setExpanded(hot, false);
        assertSame(hot, table.getSelection());
        assertEquals("chose Hot", heard.get(1));
    }

    @Test
    void freshDataKeepsWhatIsOpenAndChosen() {
        table.setExpanded(hot, true);
        table.setSelection(soup);
        Item again = new Item("Hot", null, null);
        again.inside.add(new Item("Soup", 95, false));
        table.setInput(Collections.singletonList(again));
        untilRows("Hot", "Soup");
        assertEquals(95, table.getSelection().price);
        assertEquals("Soup", evaluate("document.querySelector('.selected .text').textContent"));
        table.setInput(Collections.singletonList(cold));
        untilRows("Cold");
        assertNull(table.getSelection());
        assertTrue(heard.isEmpty());
    }

    @Test
    void aTitleSortsUnderTheParents() {
        table.expandAll();
        untilRows("Hot", "Soup", "Borsch", "Cold", "Salad");
        evaluate("document.querySelectorAll('.title')[0].click()");
        untilRows("Cold", "Salad", "Hot", "Borsch", "Soup");
        evaluate("document.querySelectorAll('.title')[0].click()");
        untilRows("Hot", "Soup", "Borsch", "Cold", "Salad");
        assertEquals("true", evaluate("document.querySelectorAll('.title')[0].className === 'title sorted down'"));
        table.sort(price, true);
        untilRows("Hot", "Borsch", "Soup", "Cold", "Salad");
    }

    @Test
    void aPriceIsEditedInItsPlace() {
        table.setExpanded(hot, true);
        untilRows("Hot", "Soup", "Borsch", "Cold");
        assertEquals("false", evaluate(row("Hot") + ".querySelector('.editable') !== null"));
        click("Soup", ".editable");
        type("abc");
        untilTrue("document.querySelector('input.wrong') !== null");
        assertEquals("Not a number", evaluate("document.getElementById('wrong').textContent"));
        assertEquals(90, soup.price);
        type("99");
        untilTrue("document.querySelector('input') === null");
        assertEquals(99, soup.price);
        assertEquals("99", evaluate(row("Soup") + ".querySelector('.right .text').textContent"));
        assertEquals("none", evaluate("document.getElementById('wrong').style.display"));
        click("Soup", ".editable");
        evaluate("document.querySelector('input').value = '1'");
        evaluate("document.querySelector('input').onkeydown(new KeyboardEvent('keydown', {key: 'Escape'}))");
        assertEquals("99", evaluate(row("Soup") + ".querySelector('.right .text').textContent"));
        assertEquals(99, soup.price);
    }

    private void type(String text) {
        evaluate("document.querySelector('input').value = '" + text + "'");
        evaluate("document.querySelector('input').onkeydown(new KeyboardEvent('keydown', {key: 'Enter'}))");
    }

    @Test
    void aTickIsStored() {
        table.setExpanded(hot, true);
        untilRows("Hot", "Soup", "Borsch", "Cold");
        assertEquals("true", evaluate(row("Hot") + ".querySelector('.box') === null"));
        click("Soup", ".box");
        until("the tick", () -> soup.stopped);
        untilTrue(row("Soup") + ".querySelector('.box.on') !== null");
        click("Soup", ".box");
        until("no tick", () -> !soup.stopped);
    }

    /** The arrow itself is thin. */
    @Test
    void aFingerBesideTheArrowHitsIt() {
        evaluate("document.elementFromPoint(3, document.getElementById('head').offsetHeight + 5).click()");
        untilRows("Hot", "Soup", "Borsch", "Cold");
        assertTrue(heard.isEmpty());
    }

    @Test
    void aDoubleTapOpens() {
        evaluate(row("Hot") + ".querySelector('.text').dispatchEvent(new MouseEvent('dblclick', {bubbles: true}))");
        untilRows("Hot", "Soup", "Borsch", "Cold");
        evaluate(row("Soup") + ".querySelector('.text').dispatchEvent(new MouseEvent('dblclick', {bubbles: true}))");
        until("the opening", () -> heard.contains("opened Soup"));
    }

    @Test
    void keysWalkOverTheRows() {
        for (String key : new String[]{"ArrowDown", "ArrowRight", "ArrowDown", "Enter"}) {
            int rows = Integer.parseInt(evaluate("document.querySelectorAll('.row').length"));
            evaluate("document.getElementById('scroll').dispatchEvent(new KeyboardEvent('keydown', {key: '" + key + "'}))");
            if (key.equals("ArrowRight")) {
                untilTrue("document.querySelectorAll('.row').length > " + rows);
            }
        }
        until("the opening", () -> heard.contains("opened Soup"));
        assertEquals(Arrays.asList("chose Hot", "chose Soup", "opened Soup"), heard);
    }

    @Test
    void ofManyRowsOnlyTheSeenOnesAreInThePage() {
        List<Item> many = new ArrayList<>();
        for (int i = 1; i <= 10_000; i++) {
            many.add(new Item("Dish " + i, i, false));
        }
        table.setInput(many);
        until("the pages", () -> table.getPageCount() > 500);
        assertEquals(1, table.getPage());
        assertTrue(Integer.parseInt(evaluate("document.querySelectorAll('.row').length")) < 40);
        int perPage = (int) Math.ceil(10_000.0 / table.getPageCount());
        table.showPage(3);
        until("the third page", () -> table.getPage() == 3);
        assertEquals("Dish " + (2 * perPage + 1), evaluate("document.elementFromPoint(300, document.getElementById('head').offsetHeight + 20).closest('.row').querySelector('.text').textContent"));
        table.setSelection(many.get(9_999));
        until("the last page", () -> table.getPage() == table.getPageCount());
        assertEquals("Dish 10000", evaluate("document.querySelector('.selected .text').textContent"));
    }

    /** The program sends only what is near, the rest comes when it is scrolled to. */
    @Test
    void rowsComeAsTheyAreNeeded() {
        AtomicInteger read = new AtomicInteger();
        name.style(item -> {
            read.incrementAndGet();
            return null;
        });
        hot.inside.clear();
        for (int i = 1; i <= 5000; i++) {
            hot.inside.add(new Item("Dish " + i, i, false));
        }
        table.expandAll();
        until("the pages", () -> table.getPageCount() > 200);
        for (int page : new int[]{100, 200, 2, 150}) {
            table.showPage(page);
            until("page " + page, () -> table.getPage() == page);
            untilTrue("(function () { var s = document.getElementById('scroll'), h = document.querySelector('.row').offsetHeight;"
                    + "return Array.from(document.querySelectorAll('.row')).filter(function (r) { return r.offsetTop + h > s.scrollTop && r.offsetTop < s.scrollTop + s.clientHeight - h; }).length"
                    + " >= Math.floor(s.clientHeight / h) - 1; })()");
        }
        assertTrue(read.get() < 1500, read + " rows were read");
        table.setSelection(hot.inside.get(2500));
        for (String key : new String[]{"ArrowDown", "End", "ArrowUp", "Home"}) {
            evaluate("document.getElementById('scroll').dispatchEvent(new KeyboardEvent('keydown', {key: '" + key + "'}))");
        }
        until("the first", () -> heard.contains("chose Hot"));
        assertEquals(Arrays.asList("chose Dish 2502", "chose Salad", "chose Cold", "chose Hot"), heard);
        table.setExpanded(hot, false);
        untilRows("Hot", "Cold", "Salad");
    }

    /** The rows of a far place are not in the page yet: till they come, those before them are seen, not a white page. */
    @Test
    void aFarJumpLeavesNoHole() {
        List<Item> many = new ArrayList<>();
        for (int i = 1; i <= 10_000; i++) {
            many.add(new Item("Dish " + i, i, false));
        }
        table.setInput(many);
        until("the pages", () -> table.getPageCount() > 500);
        String middle = "((document.elementFromPoint(300, 400).closest('.row') || {}).textContent || 'a hole')";
        String before = evaluate(middle);
        assertEquals(before, evaluate("(function () { var s = document.getElementById('scroll'); s.scrollTop = s.scrollHeight / 2;"
                + " s.dispatchEvent(new Event('scroll')); return " + middle + " })()"));
        untilTrue("/Dish 50\\d\\d/.test(" + middle + ")");
    }

    @Test
    void anOptionalColumnGivesWay() {
        table.addColumn("Remark", item -> "-").width(10).optional();
        untilTrue("document.querySelectorAll('.title').length === 4");
        shell.setSize(700, 800);
        untilTrue("document.querySelectorAll('.title').length === 3");
        shell.setSize(1200, 800);
        untilTrue("document.querySelectorAll('.title').length === 4");
    }

    @Test
    void theNextTableTakesThePageOver() {
        WebViewComposite browser = table.getBrowser();
        table.dispose();
        WebTable<String> next = new WebTable<>(shell);
        assertSame(browser, next.getBrowser());
        next.addColumn("Only", text -> text);
        next.setInput(Collections.singletonList("<b>one</b>"));
        shell.layout();
        String[] text = {null};
        until("the other rows", () -> {
            browser.evaluate("document.querySelectorAll('.title').length + document.getElementById('body').textContent", value -> text[0] = value);
            return "1<b>one</b>".equals(text[0]);
        });
        next.dispose();
    }

    /** The page is loaded again by a restarted engine, or by hand. */
    @Test
    void aReloadedPageShowsTheSame() {
        table.setExpanded(hot, true);
        table.setSelection(soup);
        table.sort(name, false);
        untilRows("Cold", "Hot", "Borsch", "Soup");
        evaluate("window.old = true");
        table.getBrowser().reload();
        untilTrue("window.old === undefined");
        untilRows("Cold", "Hot", "Borsch", "Soup");
        assertEquals("Soup", evaluate("document.querySelector('.selected .text').textContent"));
    }

    @Test
    void theLookIsOfTheTheme() {
        table.setSelection(hot);
        untilTrue("document.querySelector('.selected') !== null");
        assertEquals("true", evaluate("getComputedStyle(document.querySelector('.selected')).boxShadow.indexOf('rgb(18, 52, 86)') === 0"));
        assertEquals(Styles.pixels("row") + "px", evaluate("getComputedStyle(document.querySelector('.row')).height"));
        assertFalse(Pattern.compile("#[0-9A-Fa-f]{6}|\\b([2-9]|\\d{2,})px").matcher(WebViewPopup.readResource("table.html")).find());
    }
}
