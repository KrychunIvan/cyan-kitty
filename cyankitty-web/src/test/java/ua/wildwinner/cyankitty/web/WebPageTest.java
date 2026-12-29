package ua.wildwinner.cyankitty.web;

import com.google.gson.JsonElement;
import com.sun.jna.platform.win32.Kernel32;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.web.bridge.Webview;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import ua.wildwinner.cyankitty.web.component.WebViewAdapter;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** On the real engine, off the desktop. */
class WebPageTest {

    private static final int DEADLINE_MS = 20_000;

    private static Display display;
    private static Shell shell;
    private static WebViewComposite web;
    private static final List<String[]> early = Collections.synchronizedList(new ArrayList<>());

    @BeforeAll
    static void start() {
        // not the folder of the other test classes, their engines may still be ending
        Kernel32.INSTANCE.SetEnvironmentVariable("WEBVIEW2_USER_DATA_FOLDER", System.getenv("WEBVIEW2_USER_DATA_FOLDER") + "/page");
        display = Display.getDefault();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).external(":root { --color-accent: #123456; }").build());
        shell = new Shell(display);
        shell.setBounds(-20_000, -20_000, 600, 600);
        web = new WebViewComposite(shell, SWT.NONE);
        web.setSize(500, 500);
        shell.setVisible(true);
        display.readAndDispatch();
        display.timerExec(20, () -> web.onEvent("whileStarting", early::add));
        until("the engine", web::isReady);
        load("");
    }

    @AfterAll
    static void stop() {
        shell.dispose();
    }

    private static void until(String what, BooleanSupplier condition) {
        long deadline = System.currentTimeMillis() + DEADLINE_MS;
        while (!condition.getAsBoolean()) {
            assertTrue(System.currentTimeMillis() < deadline, "waited in vain for " + what);
            if (!display.readAndDispatch()) {
                LockSupport.parkNanos(5_000_000);
            }
        }
    }

    private static void load(String body) {
        loadPage("<html><body>" + body + "</body></html>");
    }

    private static void loadPage(String html) {
        boolean[] loaded = {false};
        web.addPageLoadedListener(() -> loaded[0] = true);
        web.setText(html);
        until("the page", () -> loaded[0]);
    }

    private String evaluate(String script) {
        String[] result = {null};
        web.evaluate(script, value -> result[0] = value);
        until(script, () -> result[0] != null);

        return result[0];
    }

    @Test
    void textsComeBackAsTheyAre() {
        load("<p id='p'>first</p>");
        assertEquals("first", evaluate("document.getElementById('p').textContent"));
        assertEquals("a \"b\", c\n\\d Ґ", evaluate("'a \"b\", c\\n\\\\d \\u0490'"));
        assertEquals("[1,2]", evaluate("JSON.stringify([1,2])"));
        assertEquals("", evaluate("''"));
        assertTrue(evaluate("nothing.here").startsWith("ERROR:"));
    }

    @Test
    void aFunctionAddedWhileTheEngineStartsIsHeard() {
        early.clear();
        web.execute("window.whileStarting && window.whileStarting('a, \"b\"', '', 42, null, {c: 'd'})");
        until("the call", () -> !early.isEmpty());
        assertArrayEquals(new String[]{"a, \"b\"", "", "42", "null", "{\"c\":\"d\"}"}, early.get(0));
    }

    /** The page used to open in the middle of the adding, without the scripts that connect it to Java. */
    @Test
    void aPageLoadedRightAfterAddingAFunctionIsConnected() {
        for (int i = 0; i < 20; i++) {
            web.onEvent("function" + i, args -> { });
            load("");
        }
    }

    @Test
    void aBrowserFunctionAnswersThePage() {
        BrowserFunction greet = new BrowserFunction(web, "greet") {
            @Override
            public Object function(Object[] args) {
                return "\"" + args[0] + "\"\n" + args.length;
            }
        };
        load("<p>second</p>");
        web.execute("greet('Ї', '').then(function (answer) { window.answer = answer; })");
        until("the answer", () -> !"undefined".equals(evaluate("typeof window.answer")));
        assertEquals("\"Ї\"\n2", evaluate("window.answer"));
        greet.dispose();
    }

    @Test
    void stateGoesToThePageAndActionsComeBack() {
        WebViewAdapter<String> adapter = new WebViewAdapter<>(web, name -> Collections.singletonMap("name", name), display);
        List<String> heard = new ArrayList<>();
        adapter.onAction("pay", (name, payload) -> heard.add(name + ((JsonElement) payload).getAsInt() + Display.getCurrent().equals(display)));
        load("<p id='name'></p><script>app.render = function () { document.getElementById('name').textContent = app.state.name; };</script>");
        adapter.setState("O'Neil \"&\" </script>");
        assertEquals("O'Neil \"&\" </script>", evaluate("document.getElementById('name').textContent"));
        web.execute("app.dispatch('pay', 5)");
        until("the action", () -> !heard.isEmpty());
        assertEquals("pay5true", heard.get(0));
    }

    @Test
    void theDatePickerSpeaksTheLanguageAndSendsTheDay() {
        String[] picked = {null};
        web.onEvent("onDateSelected", args -> picked[0] = args[0]);
        loadPage(WebViewPopup.datePickerHtml());
        web.pushData("date", "\"2024-02-29\"");
        String month = evaluate("new Intl.DateTimeFormat('" + Locale.getDefault().toLanguageTag() + "', {month: 'long'}).format(new Date(2024, 1, 1))");
        assertEquals((month + " 2024").toLowerCase(), evaluate("document.getElementById('title').textContent").toLowerCase());
        assertEquals("7", evaluate("document.querySelectorAll('.weekday').length"));
        assertEquals("29", evaluate("document.querySelector('.selected').textContent"));
        assertEquals("29", evaluate("document.querySelectorAll('.day:not(.adjacent)').length"));
        assertEquals("rgb(18, 52, 86)", evaluate("getComputedStyle(document.querySelector('.selected span')).backgroundColor"));
        web.execute("document.querySelector('.selected').nextSibling.click()");
        until("the day", () -> picked[0] != null);
        assertEquals("2024-03-01", picked[0]);
        web.execute("document.getElementById('todayBtn').click()");
        until("today", () -> LocalDate.now().toString().equals(picked[0]));
        web.execute("document.getElementById('todayBtn').click()");
        assertEquals("1", evaluate("document.querySelectorAll('.today.selected').length"));
    }

    /** The engine keeps the text of every script for good, so data must not be sent as one. */
    @Test
    void dataComesAsAMessage() {
        load("<script>window.__kit_data = function (channel, data) { window.got = [event && event.type, channel, data]; };</script>");
        web.pushData("Ї", "{\"a\":\"</script>\\u2028 'Ґ'\"}");
        until("the data", () -> !"undefined".equals(evaluate("typeof window.got")));
        assertEquals("[\"message\",\"Ї\",{\"a\":\"</script>\u2028 'Ґ'\"}]", evaluate("JSON.stringify(window.got)"));
    }

    /** On a busy machine the answer may be there before the sending is over, the engine was taken for dead then. */
    @Test
    void anAnswerThatComesAtOnceCounts() {
        AtomicInteger engines = new AtomicInteger();
        AtomicBoolean slow = new AtomicBoolean();
        WebViewComposite other = new WebViewComposite(shell, SWT.NONE) {
            @Override
            Webview createWebview(long hwnd) {
                engines.incrementAndGet();
                return new Webview(false, hwnd) {
                    @Override
                    public void dispatch(Runnable handler) {
                        super.dispatch(handler);
                        if (slow.get()) {
                            LockSupport.parkNanos(300_000_000);
                        }
                    }
                };
            }
        };
        until("the second engine", other::isReady);
        slow.set(true);
        other.pushData("nothing", "1");
        slow.set(false);
        long end = System.currentTimeMillis() + 3000;
        until("the check", () -> System.currentTimeMillis() > end);
        assertEquals(1, engines.get());
        other.dispose();
    }

    /** It used to stay on the day of the last opening. */
    @Test
    void theDatePickerOpensOnTodayWithoutADate() {
        loadPage(WebViewPopup.datePickerHtml());
        web.pushData("date", "\"2024-02-29\"");
        assertEquals("0", evaluate("document.querySelectorAll('.today').length"));
        web.pushData("date", "null");
        assertEquals("1", evaluate("document.querySelectorAll('.today.selected').length"));
    }

    /** Colours and sizes are the theme's. */
    @Test
    void theDatePickerHasNoLookOfItsOwn() {
        assertFalse(Pattern.compile("#[0-9A-Fa-f]{6}|\\b([2-9]|\\d{2,})px|\\$\\{").matcher(WebViewPopup.datePickerHtml()).find());
    }

    @Test
    void thePageHasTheColoursAndSizesOfTheTheme() {
        load("<style>:root { --color-accent: red } p { color: var(--color-accent); height: var(--button); font-size: var(--text-body); font-family: var(--font) }</style><p>third</p>");
        String style = "getComputedStyle(document.querySelector('p')).";
        assertEquals("rgb(18, 52, 86)", evaluate(style + "color"));
        assertEquals(Styles.pixels("button") + "px", evaluate(style + "height"));
        assertEquals(Styles.pixels("text.body") + "px", evaluate(style + "fontSize"));
        assertEquals("\"Segoe UI\"", evaluate(style + "fontFamily"));
    }
}
