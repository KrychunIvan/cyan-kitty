package ua.wildwinner.cyankitty.web;

import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;
import ua.wildwinner.cyankitty.web.bridge.Webview;

/**
 * Convenience class for registering a named JS→Java callback on a {@link WebViewComposite}.
 *
 * <p>Mirrors the pattern of {@code org.eclipse.swt.browser.BrowserFunction}:
 * subclass and override {@link #function(Object[])} to handle calls from JS.
 *
 * <h3>Usage</h3>
 * <pre>
 *   new BrowserFunction(browser, "onDateSelected") {
 *       public Object function(Object[] args) {
 *           String date = args.length > 0 ? String.valueOf(args[0]) : "";
 *           handleDateSelected(date);
 *           return null;
 *       }
 *   };
 * </pre>
 *
 * <h3>JS side</h3>
 * <pre>
 *   // Calling from JS — returns a Promise:
 *   window.onDateSelected("2024-12-25").then(result =&gt; console.log(result));
 * </pre>
 *
 * <h3>Threading</h3>
 * {@link #function(Object[])} is called on the webview native thread.
 * Use {@code display.asyncExec()} inside the implementation to interact with SWT.
 */
@Slf4j
public abstract class BrowserFunction {

    private final WebViewComposite browser;
    private final String name;
    private volatile boolean disposed = false;

    /**
     * Registers this function on {@code browser} under the given {@code name}.
     * JS can immediately call {@code window.name(...args)}.
     *
     * @param browser the composite to attach to
     * @param name    JS-accessible function name (must be a valid JS identifier)
     */
    public BrowserFunction(WebViewComposite browser, String name) {
        this.browser = browser;
        this.name = name;
        browser.addBrowserFunction(name, req -> {
            if (disposed) {
                log.debug("BrowserFunction '{}' called after dispose — ignored", BrowserFunction.this.name);
                return "null";
            }
            Object result = function(new JsArguments(req).toArray());
            boolean plain = result == null || result instanceof Boolean || result instanceof Number;

            return new Gson().toJson(plain ? result : String.valueOf(result));
        });
        log.debug("BrowserFunction '{}' registered", name);
    }

    /**
     * Called when JS invokes {@code window.<name>(...args)}.
     *
     * @param args arguments from JS, coerced to strings (strings stripped of quotes,
     *             numbers/booleans as their string representation, null as "null")
     * @return value to resolve the JS Promise with (null → resolves with null;
     *         String → resolves with the string value; Number/Boolean → as string)
     */
    public abstract Object function(Object[] args);

    /**
     * Unregisters this function from the browser. Subsequent JS calls are ignored.
     */
    public void dispose() {
        if (!disposed) {
            disposed = true;
            browser.removeBrowserFunction(name);
            log.debug("BrowserFunction '{}' disposed", name);
        }
    }

    /** @return {@code true} if {@link #dispose()} has been called. */
    public boolean isDisposed() {
        return disposed;
    }

    /** @return the JS function name this binding was registered under. */
    public String getName() {
        return name;
    }

    /** @return the {@link WebViewComposite} this function is attached to. */
    public WebViewComposite getBrowser() {
        return browser;
    }
}
