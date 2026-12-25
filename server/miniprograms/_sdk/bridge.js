/*
 * GiftMiniProgram Web SDK
 *
 * Promise-based wrapper around the single `window.GiftNative.call(method, argsJson,
 * callbackId)` JavaScript interface exposed by the Android host. Mini-programs load
 * this file from /api/miniprograms/_sdk/bridge.js and call window.GiftMiniProgram.*.
 *
 * Outside the native host every method rejects with a clear error so the same
 * static files can still be opened in a desktop browser for debugging.
 */
(function (global) {
  'use strict';

  var sequence = 0;
  var pending = Object.create(null);
  var listeners = Object.create(null);

  function parseJson(value) {
    if (value === undefined || value === null || value === '') return undefined;
    if (typeof value !== 'string') return value;
    try {
      return JSON.parse(value);
    } catch (_) {
      return undefined;
    }
  }

  function invoke(method, args) {
    return new Promise(function (resolve, reject) {
      if (!global.GiftNative || typeof global.GiftNative.call !== 'function') {
        reject(new Error('GiftMiniProgram is only available inside the native host'));
        return;
      }
      var callbackId = 'gift_cb_' + (++sequence);
      pending[callbackId] = { resolve: resolve, reject: reject };
      try {
        global.GiftNative.call(method, JSON.stringify(args || {}), callbackId);
      } catch (error) {
        delete pending[callbackId];
        reject(error);
      }
    });
  }

  global.__giftBridgeCallback = function (callbackId, resultJson) {
    var entry = pending[callbackId];
    if (!entry) return;
    delete pending[callbackId];
    var result = parseJson(resultJson);
    if (result && result.ok) {
      entry.resolve(result.data);
    } else {
      entry.reject(new Error((result && result.error) || 'Native bridge call failed'));
    }
  };

  global.__giftBridgeEvent = function (eventName, dataJson) {
    var handlers = listeners[eventName];
    if (!handlers || !handlers.length) return;
    var data = parseJson(dataJson);
    handlers.slice().forEach(function (handler) {
      try {
        handler(data);
      } catch (error) {
        console.error('[GiftMiniProgram] listener error for ' + eventName, error);
      }
    });
  };

  function on(event, handler) {
    if (typeof handler !== 'function') return;
    if (!listeners[event]) listeners[event] = [];
    listeners[event].push(handler);
  }

  // Android WebView's prefers-color-scheme does not follow app-level theme
  // switches, so the host publishes the active theme through `ready` and
  // `themeChange`, and the SDK mirrors it onto <html> for CSS selectors.
  function applyTheme(theme) {
    if (theme !== 'dark' && theme !== 'light') return;
    var root = document.documentElement;
    if (!root) return;
    root.setAttribute('data-gift-theme', theme);
    root.style.colorScheme = theme;
  }

  function off(event, handler) {
    var handlers = listeners[event];
    if (!handlers) return;
    if (!handler) {
      delete listeners[event];
      return;
    }
    listeners[event] = handlers.filter(function (item) {
      return item !== handler;
    });
  }

  var api = {
    on: on,
    off: off,

    // Lifecycle / environment
    getTheme: function () {
      var root = document.documentElement;
      return root ? root.getAttribute('data-gift-theme') || 'light' : 'light';
    },
    getSystemInfo: function () { return invoke('getSystemInfo'); },
    getLaunchOptions: function () { return invoke('getLaunchOptions'); },
    getServerConfig: function () { return invoke('getServerConfig'); },

    // Native UI components
    setNavigationBar: function (options) { return invoke('setNavigationBar', options); },
    setNavigationBarTitle: function (title) {
      return invoke('setNavigationBar', { title: title });
    },
    showNavigationBar: function () { return invoke('setNavigationBar', { visible: true }); },
    hideNavigationBar: function () { return invoke('setNavigationBar', { visible: false }); },
    showToast: function (options) {
      return invoke('showToast', typeof options === 'string' ? { title: options } : options);
    },
    hideToast: function () { return invoke('hideToast'); },
    showLoading: function (options) {
      return invoke('showLoading', typeof options === 'string' ? { title: options } : options);
    },
    hideLoading: function () { return invoke('hideLoading'); },
    showDialog: function (options) { return invoke('showDialog', options); },
    showActionSheet: function (options) { return invoke('showActionSheet', options); },
    setTabBar: function (options) { return invoke('setTabBar', options); },
    selectTabBar: function (options) {
      return invoke('selectTabBar', typeof options === 'number' ? { index: options } : options);
    },
    setPullToRefresh: function (options) {
      return invoke('setPullToRefresh', typeof options === 'boolean' ? { enabled: options } : options);
    },
    stopPullToRefresh: function () { return invoke('stopPullToRefresh'); },

    // Miuix liquid-glass native component layer
    setGlassComponents: function (options) {
      return invoke('setGlassComponents', Array.isArray(options) ? { components: options } : options);
    },
    updateGlassComponent: function (options) { return invoke('updateGlassComponent', options); },
    removeGlassComponent: function (options) {
      return invoke('removeGlassComponent', typeof options === 'string' ? { id: options } : options);
    },
    clearGlassComponents: function () { return invoke('clearGlassComponents'); },
    showGlassBottomSheet: function (options) { return invoke('showGlassBottomSheet', options); },

    // Native features
    navigateTo: function (options) {
      return invoke('navigateTo', typeof options === 'string' ? { id: options } : options);
    },
    navigateBack: function () { return invoke('navigateBack'); },
    reload: function () { return invoke('reload'); },
    setStorage: function (options) { return invoke('setStorage', options); },
    getStorage: function (options) {
      return invoke('getStorage', typeof options === 'string' ? { key: options } : options);
    },
    removeStorage: function (options) {
      return invoke('removeStorage', typeof options === 'string' ? { key: options } : options);
    },
    clearStorage: function () { return invoke('clearStorage'); },
    setClipboard: function (options) {
      return invoke('setClipboard', typeof options === 'string' ? { text: options } : options);
    },
    getClipboard: function () { return invoke('getClipboard'); },
    share: function (options) { return invoke('share', options); },
    openUrl: function (options) {
      return invoke('openUrl', typeof options === 'string' ? { url: options } : options);
    },
    vibrate: function (options) {
      return invoke('vibrate', typeof options === 'number' ? { duration: options } : options);
    },
    downloadFile: function (options) { return invoke('downloadFile', options); },
    request: function (options) { return invoke('request', options); },
    setStar: function (options) {
      return invoke('setStar', typeof options === 'boolean' ? { starred: options } : options);
    },
    getStar: function () { return invoke('getStar'); },
    setBackIntercept: function (options) {
      return invoke('setBackIntercept', typeof options === 'boolean' ? { enabled: options } : options);
    },

    // Native layout APIs
    setLayout: function (options) { return invoke('setLayout', options); },
    getSafeAreaInsets: function () { return invoke('getSafeAreaInsets'); },
    setStatusBarVisible: function (options) {
      return invoke('setStatusBarVisible', typeof options === 'boolean' ? { visible: options } : options);
    },
    setScreenOrientation: function (options) {
      return invoke('setScreenOrientation', typeof options === 'string' ? { orientation: options } : options);
    },
    setSoftInputMode: function (options) {
      return invoke('setSoftInputMode', typeof options === 'string' ? { mode: options } : options);
    }
  };

  // Internal theme synchronization, registered before user listeners.
  on('ready', function (data) {
    if (data && data.theme) applyTheme(data.theme);
    api.getSystemInfo().then(function (info) {
      if (info && info.theme) applyTheme(info.theme);
    }).catch(function () {});
  });
  on('themeChange', function (data) {
    if (data && data.theme) applyTheme(data.theme);
  });

  global.GiftMiniProgram = api;
})(window);
