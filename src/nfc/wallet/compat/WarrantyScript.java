package nfc.wallet.compat;

final class WarrantyScript {
    static String render(String imei) {
        if (!WarrantyPolicy.validImei(imei)) throw new IllegalArgumentException("Invalid IMEI");
        return SCRIPT.replace("__DEVICE_IMEI__", imei);
    }

    // shortcut: this fallback uses the verified official Vue page methods; recheck when that page changes.
    private static final String SCRIPT = """
        (function () {
          if (location.origin !== 'https://rinsurance.finzfin.com' || location.hash ||
              (location.pathname !== '/insurance/screenSecurity/electronicCard/' &&
               location.pathname !== '/insurance/screenSecurity/screenProduct/')) return;
          var imei = '__DEVICE_IMEI__', tries = 0, href = location.href;
          function refreshDeviceCache() {
            try {
              var bridge = window.RainbowBridge;
              if (!bridge || typeof bridge.getCache !== 'function' ||
                  typeof bridge.removeMemoryCache !== 'function' || typeof bridge.removeStorageCache !== 'function') return;
              ['getDeviceInfo', 'getBaseDeviceInfo', 'getHeader'].forEach(function (method) {
                var data = bridge.getCache(method);
                if (data && (data.imei !== imei || (method === 'getHeader' && data.id !== imei))) {
                  bridge.removeMemoryCache(method);
                  bridge.removeStorageCache(method);
                }
              });
            } catch (ignored) { }
          }
          refreshDeviceCache();
          if (location.pathname !== '/insurance/screenSecurity/electronicCard/') return;
          // Only pending discovery is global. A remounted Vue page needs its own wrapper.
          var pendingKey = '__nfcWalletWarrantyPending';
          if (window[pendingKey] && window[pendingKey].href === href) return;
          var job = window[pendingKey] = {href: href};
          function attempt() {
            if (window[pendingKey] !== job) return;
            try {
              if (location.href === href && !install() && ++tries < 50) {
                setTimeout(attempt, 100);
                return;
              }
            } catch (ignored) { }
            delete window[pendingKey];
          }
          function install() {
            var pending = window.$nuxt ? [window.$nuxt] : [], seen = new Set(), page;
            while (pending.length && seen.size < 1000) {
              var node = pending.pop();
              if (!node || node._isDestroyed || node._isBeingDestroyed || seen.has(node)) continue;
              seen.add(node);
              if (typeof node.getSecurity === 'function' && typeof node.popupImei === 'function' &&
                  typeof node.dataIMEI === 'function' && typeof node.applySecurityData === 'function' &&
                  node.$options && node.$options.methods && typeof node.$options.methods.getSecurity === 'function' &&
                  typeof node.$options.methods.applySecurityData === 'function' &&
                  typeof node.isShowInputImei === 'boolean' &&
                  node.dataImei && typeof node.dataImei === 'object') { page = node; break; }
              if (Array.isArray(node.$children)) pending.push.apply(pending, node.$children);
            }
            if (!page) return false;
            var previous = page.__nfcWalletWarrantyCompat;
            if (previous && previous.href === href) return true;
            if (previous) previous.restore();
            var lookup = page.$options.methods.getSecurity, popup = page.popupImei, apply = page.$options.methods.applySecurityData;
            var originalLookup = page.getSecurity, originalApply = page.applySecurityData;
            var sequence = 0, recoveryLeft = 1;
            function restore() {
              if (page.__nfcWalletWarrantyCompat !== state) return;
              sequence++;
              page.getSecurity = originalLookup;
              page.applySecurityData = originalApply;
              page.popupImei = popup;
              delete page.__nfcWalletWarrantyCompat;
            }
            function current(request) {
              if (location.href !== href || page._isDestroyed || page._isBeingDestroyed) restore();
              return page.__nfcWalletWarrantyCompat === state && request === sequence;
            }
            var state = page.__nfcWalletWarrantyCompat = {href: href, restore: restore};
            // Only callbacks from the current request may update this page or open its error dialog.
            page.applySecurityData = function () { return Promise.resolve(false); };
            page.popupImei = function () {};
            page.getSecurity = function () {
              if (!current(sequence)) return originalLookup.apply(page, arguments);
              var args = Array.prototype.slice.call(arguments);
              if (!args[0] || /^0+$/.test(String(args[0]))) args[0] = imei;
              var request = ++sequence, accepted = false;
              refreshDeviceCache();
              var context = new Proxy(page, {
                get: function (target, name) {
                  if (name === 'applySecurityData') return function (data) {
                    if (!current(request)) return Promise.resolve(false);
                    var id = data && data.mobileInfoRespVO && data.mobileInfoRespVO.deviceId;
                    if (data && data.modelMatch && id !== args[0]) {
                      if (accepted) return Promise.resolve(false);
                      if (args[0] === imei && recoveryLeft > 0) {
                        recoveryLeft--;
                        Promise.resolve().then(function () { if (current(request) && !accepted) page.getSecurity(imei).catch(function () {}); });
                      } else popup.call(page);
                      return Promise.resolve(false);
                    }
                    accepted = !!(data && data.modelMatch && id === args[0]);
                    if (accepted) page.isShowInputImei = false;
                    return apply.call(context, data);
                  };
                  if (name === 'popupImei') return function () { if (current(request) && !accepted) popup.apply(page, arguments); };
                  return Reflect.get(target, name, target);
                },
                set: function (target, name, value) {
                  return current(request) ? Reflect.set(target, name, value, target) : true;
                }
              });
              // Use the unbound Vue method so response callbacks retain this request's identity.
              var result;
              try { result = lookup.apply(context, args); }
              catch (error) {
                if (current(request)) {
                  restore();
                  if (!accepted) popup.call(page);
                }
                return Promise.reject(error);
              }
              return Promise.resolve(result).catch(function (error) {
                if (current(request) && !accepted) popup.call(page);
                throw error;
              });
            };
            page.getSecurity(imei).catch(function () {});
            return true;
          }
          attempt();
        })();
        """;
}
