/**
 * View runtime — state-driven component bridge.
 *
 * Java → JS protocol:
 *   { type: "state",   payload }           → app.setState(payload)
 *   { type: "patch",   payload }           → app.patch(payload)
 *   { type: "command", name, payload }     → app.onCommand(name, payload)
 *
 * JS → Java protocol (via app.dispatch / app.emit):
 *   { type: "action",  name, payload }     → ActionHandler.handle(name, payload)
 *   { type: "event",   name, payload }     → WebEventListener.handle(event)
 */
(function (global) {
  'use strict';

  // ---- Bridge ----

  /** Java → JS entry point. Called by WebViewAdapter via execute(). */
  global.__kit_receive = function (msg) {
    router.handle(msg);
  };

  /** JS → Java. Sends JSON string via webview binding __kit_send. */
  function bridgeSend(msg) {
    var json = JSON.stringify(msg);
    if (global.__kit_send) {
      global.__kit_send(json).catch(function (e) {
        console.error('[view-runtime] bridgeSend error', e);
      });
    } else {
      console.warn('[view-runtime] __kit_send not available');
    }
  }

  // ---- Router ----

  var router = {
    handle: function (msg) {
      switch (msg.type) {
        case 'state':   app.setState(msg.payload);                             break;
        case 'patch':   app.patch(msg.payload);                                break;
        case 'command': if (app.onCommand) app.onCommand(msg.name, msg.payload); break;
        default:        console.warn('[view-runtime] unknown type: ' + msg.type);
      }
    }
  };

  // ---- App ----

  var app = {
    state: {},

    /** Replace full state and re-render. */
    setState: function (s) {
      this.state = s || {};
      this.render();
    },

    /** Merge partial state and re-render (Object.assign semantics). */
    patch: function (diff) {
      Object.assign(this.state, diff || {});
      this.render();
    },

    /**
     * Dispatch an action to Java (button click, form submit).
     * Java routes it to the registered ActionHandler.
     */
    dispatch: function (action, payload) {
      bridgeSend({ type: 'action', name: action, payload: payload || null });
    },

    /**
     * Emit an event to Java (state change notification, selection change).
     * Java routes it to registered WebEventListeners.
     */
    emit: function (event, payload) {
      bridgeSend({ type: 'event', name: event, payload: payload || null });
    },

    /** Override this in the page's <script>. Called after setState/patch. */
    render: function () {
      /* no-op by default — override: app.render = function() { ... } */
    },

    /** Override this to handle commands sent from Java via dispatch(). */
    onCommand: null
  };

  global.app = app;

  console.debug('[view-runtime] loaded, app object created');

})(window);
