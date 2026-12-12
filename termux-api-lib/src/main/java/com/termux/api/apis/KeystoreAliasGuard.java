package com.termux.api.apis;

/**
 * VictorSuite: AndroidKeyStore aliases that {@code termux-keystore} must not touch. All code in this
 * app's UID shares one Keystore, so without this any shell script could list, delete or sign with the
 * My PC pairing keys ({@code victorpc.<profileId>.victorsuite}, docs/specs/VICTORPC_PAIRING.md).
 */
public final class KeystoreAliasGuard {

    public static final String RESERVED_PREFIX = "victorpc.";

    public static final String REFUSAL =
            "Refused: aliases starting with \"" + RESERVED_PREFIX + "\" are reserved by VictorSuite.";

    private KeystoreAliasGuard() {}

    /** Keystore aliases are case-sensitive, so the match is exact. */
    public static boolean isReserved(String alias) {
        return alias != null && alias.startsWith(RESERVED_PREFIX);
    }
}
