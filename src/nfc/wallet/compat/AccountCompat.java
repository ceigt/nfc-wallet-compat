package nfc.wallet.compat;

import android.content.Context;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicBoolean;

final class AccountCompat {
    private static final String OWNER = "com.platform.usercenter.utils.AcBootGuideUtils";
    private static final AtomicBoolean loggedFallback = new AtomicBoolean();

    static void install(XposedInterface api, ClassLoader loader) throws ClassNotFoundException {
        Class<?> owner = Class.forName(OWNER, false, loader);
        // These two boolean decisions call OplusBuild in CN_8.44.10. The Window setter does not.
        for (String name : new String[]{"needHideNavigationBar", "needHideReturnButton"}) {
            try {
                Method target = owner.getDeclaredMethod(name, Context.class);
                if (target.getReturnType() != boolean.class || !Modifier.isStatic(target.getModifiers()))
                    throw new NoSuchMethodException(name);
                api.hook(target).setId("account." + name).intercept(chain -> decision(api, chain));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                WalletHooks.log(api, "Account layout method unavailable: " + name);
            }
        }
    }

    static Object decision(XposedInterface api, XposedInterface.Chain chain) throws Throwable {
        try { return chain.proceed(); }
        catch (NoClassDefFoundError error) {
            String message = error.getMessage();
            if (!"Failed resolution of: Lcom/oplus/os/OplusBuild;".equals(message)
                    && !"com/oplus/os/OplusBuild".equals(message)
                    && !"com.oplus.os.OplusBuild".equals(message)) throw error;
            if (loggedFallback.compareAndSet(false, true))
                WalletHooks.log(api, "OplusBuild absent; keeping account navigation visible");
            return false;
        }
    }
}
