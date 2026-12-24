package com.veloster.carplayhub;

/**
 * The OEM navigation's search keypad (com.mnsoft.navi). The navi takes the Korean and English keypad from the
 * Korean IME's IMESettingShared broadcast (two int extras; its manifest receiver asks for no permission), keeps them
 * as strings in its world-readable HKMC_Navi preferences and passes them to the engine. On a Korean unit this is the
 * only path it reads; the stock Settings screen uses a different numbering, so the broadcast goes to the navi only.
 * Values follow the Korean IME and the engine's keypad names: 0 QWERTY (Hangul 2-beolsik), 1 grid in order, 2 Chunjiin.
 */
public final class NaviKeyboard {
    public static final String NAVI = "com.mnsoft.navi";
    public static final String ACTION = "com.android.inputmethod.korean.action.IMESettingShared";
    public static final String KOREAN = "aligned_korean_keyboard", ENGLISH = "aligned_english_keyboard";
    public static final String NAVI_PREFS = "HKMC_Navi";
    public static final int UNKNOWN = -1, QWERTY = 0, ORDER = 1, CHUNJIIN = 2;
    /** Korean display keys; shown through UiText. */
    public static final String[] KOREAN_NAMES = {"쿼티 (2벌식)", "ㄱㄴㄷ 순서", "천지인"};
    public static final String[] ENGLISH_NAMES = {"쿼티", "ABC 순서", "천지인"};

    private NaviKeyboard() {}

    public static boolean valid(int value) { return value >= QWERTY && value <= CHUNJIIN; }

    /** A stored navi value ("0".."2"); anything else is unknown. */
    public static int parse(String stored) {
        if (stored == null) return UNKNOWN;
        try { int value = Integer.parseInt(stored.trim()); return valid(value) ? value : UNKNOWN; }
        catch (NumberFormatException e) { return UNKNOWN; }
    }

    /** The navi's value when readable, else the one this app last sent, else unknown. */
    public static int current(int navi, int lastSent) { return valid(navi) ? navi : valid(lastSent) ? lastSent : UNKNOWN; }

    /** Both settings travel together. Do not silently reset the other language. */
    public static boolean ready(int korean, int english) { return valid(korean) && valid(english); }
}
