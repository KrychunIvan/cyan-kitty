/**
 * State-driven bridge protocol between Java and the embedded web UI (React / JS).
 *
 * <p>Modelled on a Flux / React mental model. Instead of JFace content providers and selections,
 * the contract ({@link ua.wildwinner.cyankitty.web.component.WebViewComponent}) exposes three primitives:</p>
 * <ul>
 *   <li><b>State</b> — Java pushes the full or partial model to JS.</li>
 *   <li><b>Actions</b> — JS-initiated operations routed to Java {@link ua.wildwinner.cyankitty.web.component.ActionHandler}s.</li>
 *   <li><b>Events</b> — JS-initiated notifications routed to {@link ua.wildwinner.cyankitty.web.component.WebEventListener}s.</li>
 * </ul>
 *
 * <h2>Wire format</h2>
 * A single JSON envelope crosses the bridge in both directions.
 *
 * <p><b>Java &rarr; JS</b> (delivered to JS as {@code window.__kit_receive(msg)}):</p>
 * <pre>
 *   { "type": "state",   "payload": &lt;model&gt; }          &rarr; app.setState(payload)
 *   { "type": "patch",   "payload": &lt;diff&gt; }           &rarr; app.patch(payload)   // Object.assign
 *   { "type": "command", "name": "...", "payload": ... } &rarr; app.onCommand(name, payload)
 * </pre>
 *
 * <p><b>JS &rarr; Java</b> (sent by JS via the {@code window.__kit_send(jsonString)} binding):</p>
 * <pre>
 *   { "type": "action", "name": "pay_cash", "payload": {...} } &rarr; ActionHandler.handle(name, payload)
 *   { "type": "event",  "name": "selected", "payload": {...} } &rarr; WebEventListener.handle(event)
 * </pre>
 *
 * <p>{@code payload} on the JS&rarr;Java side arrives as a Gson {@link com.google.gson.JsonElement};
 * use {@link ua.wildwinner.cyankitty.web.event.WebEvent#getPayload(Class)} to deserialize.</p>
 *
 * <h2>JS runtime</h2>
 * The companion runtime {@code view-runtime.js} defines
 * {@code window.app} with {@code setState / patch / dispatch(action,payload) / emit(event,payload)}
 * and wires {@code __kit_send / __kit_receive}. A page overrides {@code app.render} (and optionally
 * {@code app.onCommand}). It is there before the scripts of the page.
 *
 * <h2>Usage</h2>
 * <pre>
 *   WebViewComposite web = new WebViewComposite(parent, SWT.NONE);
 *   WebViewAdapter&lt;Order&gt; adapter = new WebViewAdapter&lt;&gt;(web, orderStateProvider, getDisplay());
 *   adapter.onAction("pay_cash", (name, payload) -&gt; pay(payload));
 *   web.addPageLoadedListener(() -&gt; adapter.setState(order)); // push after the page is ready
 * </pre>
 */
package ua.wildwinner.cyankitty.web.component;
