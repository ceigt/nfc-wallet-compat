package nfc.wallet.compat;

import android.os.Build;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import java.util.concurrent.atomic.AtomicBoolean;

public final class WalletModule extends XposedModule {
    private final AtomicBoolean installed = new AtomicBoolean();

    @Override public void onModuleLoaded(ModuleLoadedParam param) {
        log(Log.INFO, "NfcWalletCompat", "0.6.3-rc1 loaded; API=" + getApiVersion()
                + "; process=" + param.getProcessName());
    }

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage() || getApiVersion() < 102
                || !NfcPolicy.supportedNfcDevice(Build.MODEL, Build.VERSION.SDK_INT)) return;
        String pkg = param.getPackageName();
        if (!installed.compareAndSet(false, true)) return;
        try {
            ClassLoader loader = param.getClassLoader();
            switch (pkg) {
                case CompatPolicy.WALLET -> {
                    WalletHooks.install(this, loader);
                    if (WarrantyPolicy.supportedDevice(Build.MODEL, Build.VERSION.SDK_INT))
                        WarrantyCompat.install(this, loader);
                }
                case "com.android.nfc" -> NfcRouteCompat.install(this, loader);
                case "com.android.se" -> SeAccessCompat.install(this, loader);
                case "com.oplus.account" -> AccountCompat.install(this, loader);
                default -> installed.set(false);
            }
        } catch (Throwable error) {
            log(Log.ERROR, "NfcWalletCompat", "Adapter inactive: " + pkg, error);
        }
    }
}
