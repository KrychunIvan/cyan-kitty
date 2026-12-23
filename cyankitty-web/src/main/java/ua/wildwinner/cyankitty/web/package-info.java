/**
 * Web pages inside an SWT program.
 *
 * <p>This module wraps the native <a href="https://github.com/webview/webview">webview</a>
 * C library (Edge WebView2 on Windows) behind a small Java API so any program can render a
 * web (React / HTML / JS) UI inside an SWT {@link org.eclipse.swt.widgets.Composite}.</p>
 *
 * <h2>Entry points</h2>
 * <ul>
 *   <li>{@link ua.wildwinner.cyankitty.web.WebViewComposite} — the SWT widget. Owns the native webview, the
 *       background event-loop thread and the JS bindings. Hides all JNA / native details.</li>
 *   <li>{@link ua.wildwinner.cyankitty.web.component.WebViewAdapter} — the recommended state-driven bridge
 *       (state / actions / events). See {@code ua.wildwinner.cyankitty.web.component} for the protocol.</li>
 *   <li>{@link ua.wildwinner.cyankitty.web.bridge.Webview} — low-level JNA wrapper. Use only if you need raw
 *       access; prefer {@code WebViewComposite}.</li>
 * </ul>
 *
 * <h2>Loading HTML — the only reliable path</h2>
 * WebView2 (&ge; 114) blocks {@code data:} URIs and {@code webview_set_html} is unreliable, so
 * {@link ua.wildwinner.cyankitty.web.WebViewComposite#setText(String)} writes the HTML to a UTF-8 temp file and
 * navigates via a {@code file://} URL. Consequences for consumers:
 * <ul>
 *   <li>Relative {@code <script src>} does not resolve from a temp file — inject critical JS via
 *       {@code setInitScript()} (read it from the classpath), or bundle companion assets next to
 *       the HTML and load that directory.</li>
 *   <li>{@code execute()} run immediately after {@code setText()} can fire before the page is
 *       ready — push initial data from {@link ua.wildwinner.cyankitty.web.WebViewComposite#addPageLoadedListener}.</li>
 *   <li>The host re-sends widget bounds after every navigation so WebView2 paints (it needs a
 *       {@code WM_SIZE}). This is handled internally.</li>
 * </ul>
 *
 * <h2>Threading</h2>
 * The native webview runs its own blocking event loop on a daemon thread. {@code WebViewComposite}
 * marshals navigation / eval / binding calls onto that thread; {@link ua.wildwinner.cyankitty.web.component.WebViewAdapter}
 * marshals incoming actions / events back onto the SWT {@link org.eclipse.swt.widgets.Display}
 * thread before invoking handlers.
 *
 * <p>The native libraries and the scripts are in this jar.</p>
 */
package ua.wildwinner.cyankitty.web;
