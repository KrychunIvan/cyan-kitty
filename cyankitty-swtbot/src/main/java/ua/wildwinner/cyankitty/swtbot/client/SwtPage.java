package ua.wildwinner.cyankitty.swtbot.client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Playwright-style driver of a live app through the SWTBot control bridge
 * ({@code ua.wildwinner.cyankitty.swtbot.server.SwtBotControlServer}):
 * <pre>
 *   SwtPage page = SwtPage.connect();
 *   page.locator("Text").first().fill("1234");
 *   page.getByText("OK").click();
 *   assertThat(page.shell("Замовлення")).isActive();
 * </pre>
 * Locators are lazy and re-resolved on every use. Nothing waits implicitly: where the UI needs
 * time, say so - {@code locator.waitFor(3000)} or {@link #waitUntil}.
 */
public final class SwtPage {

    public static final String URL_PROPERTY = "swtbot.url";
    public static final String DEFAULT_URL = "http://127.0.0.1:7077";

    private static final int CONNECT_TIMEOUT_MS = 2_000;
    /** Longer than the bridge's own UI-thread timeout, so its "UI thread busy" answer arrives. */
    private static final int READ_TIMEOUT_MS = 35_000;
    private static final long POLL_MS = 100;

    private final String baseUrl;

    private SwtPage(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    /** Bridge at {@code -Dswtbot.url}, default {@value #DEFAULT_URL}. */
    public static SwtPage connect() {
        return connect(System.getProperty(URL_PROPERTY, DEFAULT_URL));
    }

    public static SwtPage connect(String baseUrl) {
        return new SwtPage(baseUrl);
    }

    public String url() {
        return baseUrl;
    }

    // ---- locators ----------------------------------------------------------------------------------

    /** Controls whose class, or any superclass, has this simple name ({@code "Button"}, {@code "BaseSquareButton"}). */
    public Locator locator(String type) {
        return new Locator(this).ofType(type);
    }

    /** Any control whose text equals {@code text} (trimmed). */
    public Locator getByText(String text) {
        return new Locator(this).withText(text);
    }

    /** The shell with this title. */
    public Locator shell(String title) {
        return locator("Shell").withText(title);
    }

    // ---- page-level actions ------------------------------------------------------------------------

    /**
     * Waits until the app's UI thread is free and nothing was painted, laid out, typed or changed for
     * {@code quietMs}. Blind to background threads that will post results later - for those wait on
     * the result itself ({@link Locator#waitFor}).
     */
    public void waitForIdle(long quietMs, long timeoutMs) {
        get("/idle?quiet=" + quietMs + "&timeout=" + timeoutMs, timeoutMs + READ_TIMEOUT_MS);
    }

    /** Polls {@code condition} until true; fails after {@code timeoutMs} naming {@code what}. */
    public void waitUntil(String what, BooleanSupplier condition, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                throw new SwtBridgeException("timed out after " + timeoutMs + "ms waiting for " + what);
            }
            sleep();
        }
    }

    /** Every control of every shell, depth-first, as the bridge sees it right now. */
    public List<SwtNode> snapshot() {
        List<SwtNode> nodes = new ArrayList<>();
        for (String line : get("/widgets?format=tsv").split("\n")) {
            if (!line.isEmpty()) {
                nodes.add(SwtNode.parse(line));
            }
        }
        return nodes;
    }

    /** Human-readable widget tree - what to look at when writing a locator. */
    public String widgets() {
        return get("/widgets");
    }

    /** Key to the focus control: {@code press("F5")}, {@code press("F9", "CTRL+ALT")}. */
    public void press(String key, String mask) {
        get("/key?value=" + encode(key) + (mask == null ? "" : "&mask=" + encode(mask)));
    }

    public void press(String key) {
        press(key, null);
    }

    public void activateShell(String title) {
        get("/activate-shell?title=" + encode(title));
    }

    /** PNG of the active shell; the bridge writes it, so the path is on the app's machine. */
    public void screenshot(Path file) {
        get("/screenshot?path=" + encode(file.toAbsolutePath().toString()));
    }

    /** Presses {@code button} on the native MessageBox, waiting for it to show; answers its text. */
    public String answerMessageBox(String button) {
        return get("/message-box?button=" + encode(button));
    }

    /** UI-thread freezes since the last reset ({@code /lag}); {@code reset} drains the buffer. */
    public String lag(boolean reset) {
        return get("/lag" + (reset ? "?reset" : ""));
    }

    // ---- transport ---------------------------------------------------------------------------------

    /** GET a bridge endpoint; the trailing {@code -- ms total=N} line is dropped. */
    String get(String pathAndQuery) {
        return get(pathAndQuery, READ_TIMEOUT_MS);
    }

    private String get(String pathAndQuery, long readTimeoutMs) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(baseUrl + pathAndQuery).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout((int) readTimeoutMs);
            int code = connection.getResponseCode();
            String body = read(code < 400 ? connection.getInputStream() : connection.getErrorStream());
            int timing = body.lastIndexOf("-- ms total=");
            if (timing >= 0) {
                body = body.substring(0, timing);
            }
            if (code != 200) {
                throw new SwtBridgeException(pathAndQuery + " -> " + body.trim());
            }
            return body;
        } catch (IOException e) {
            throw new SwtBridgeException("bridge not reachable at " + baseUrl
                    + " - start the app with SWTBOT_CONTROL=true (" + e.getMessage() + ")", e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = stream.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(POLL_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SwtBridgeException("interrupted", e);
        }
    }
}
