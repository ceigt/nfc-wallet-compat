package nfc.wallet.compat;

import java.util.Locale;

final class SePolicy {
    static boolean matchesDenial(String terminal, boolean noCertificate, Throwable error) {
        return "eSE1".equals(terminal) && noCertificate && error instanceof SecurityException
                && error.getMessage() != null
                && error.getMessage().toLowerCase(Locale.ROOT).contains("no apdu access allowed");
    }
}
