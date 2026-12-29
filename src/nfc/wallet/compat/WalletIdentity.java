package nfc.wallet.compat;

import android.content.Context;
import android.content.pm.PackageInfo;
import java.security.MessageDigest;

final class WalletIdentity {
    static final String FINSHELL_CERT = "7f68e808c85fc6f97f63197aad345a904242145ef4499310f90f8d0653e855be";

    static boolean matchesCaller(int callerUid, int walletUid, String certificate) {
        return callerUid >= 10000 && callerUid == walletUid && FINSHELL_CERT.equals(certificate);
    }

    static boolean matches(Context context, int callerUid) throws Exception {
        PackageInfo wallet = context.getPackageManager().getPackageInfo(CompatPolicy.WALLET, 64);
        if (wallet.applicationInfo == null || callerUid != wallet.applicationInfo.uid
                || wallet.signatures == null || wallet.signatures.length != 1) return false;
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(wallet.signatures[0].toByteArray());
        StringBuilder hex = new StringBuilder(64);
        for (byte value : digest) {
            hex.append(Character.forDigit((value >>> 4) & 15, 16));
            hex.append(Character.forDigit(value & 15, 16));
        }
        return matchesCaller(callerUid, wallet.applicationInfo.uid, hex.toString());
    }
}
