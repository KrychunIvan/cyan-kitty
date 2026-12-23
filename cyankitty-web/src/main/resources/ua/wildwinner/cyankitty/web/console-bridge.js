/**
 * Forwards the page's console output and uncaught errors to the Java log.
 *
 * Sends [level, text] through the __kit_console binding, which WebViewComposite registers
 * before this script so the binding's own stub is defined by the time console is patched.
 * The original console methods still run, so DevTools sees everything it saw before.
 */
(function () {
  'use strict';

  function text(value) {
    if (value instanceof Error) {
      return value.stack || (value.name + ': ' + value.message);
    }
    if (typeof value === 'string') {
      return value;
    }
    try {
      return JSON.stringify(value);
    } catch (e) {
      return String(value);
    }
  }

  function send(level, args) {
    try {
      var sent = window.__kit_console(level, Array.prototype.map.call(args, text).join(' '));
      if (sent && sent.catch) {
        // Swallowing this matters: an unhandled rejection here would come straight back
        // through the listener below and log itself forever.
        sent.catch(function () {});
      }
    } catch (e) {
      // Binding not up yet (or gone) — the original console still has the message.
    }
  }

  ['debug', 'log', 'info', 'warn', 'error'].forEach(function (level) {
    var original = console[level];
    console[level] = function () {
      send(level, arguments);
      if (original) {
        original.apply(console, arguments);
      }
    };
  });

  var originalAssert = console.assert;
  console.assert = function (condition) {
    if (!condition) {
      send('error', ['Assertion failed:'].concat(Array.prototype.slice.call(arguments, 1)));
    }
    if (originalAssert) {
      originalAssert.apply(console, arguments);
    }
  };

  window.addEventListener('error', function (e) {
    send('error', [(e.message || 'script error')
        + ' @ ' + (e.filename || '?') + ':' + (e.lineno || 0)]);
  });

  window.addEventListener('unhandledrejection', function (e) {
    send('error', ['unhandled rejection:', text(e.reason)]);
  });
})();
