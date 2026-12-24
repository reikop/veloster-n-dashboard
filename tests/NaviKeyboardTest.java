import com.veloster.carplayhub.NaviKeyboard;

public final class NaviKeyboardTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    public static void main(String[] args) {
        check(NaviKeyboard.parse("0") == NaviKeyboard.QWERTY, "stored 0 is QWERTY");
        check(NaviKeyboard.parse(" 1 ") == NaviKeyboard.ORDER, "stored 1 is the grid in order");
        check(NaviKeyboard.parse("2") == NaviKeyboard.CHUNJIIN, "stored 2 is Chunjiin");
        check(NaviKeyboard.parse("3") == NaviKeyboard.UNKNOWN && NaviKeyboard.parse("x") == NaviKeyboard.UNKNOWN
            && NaviKeyboard.parse(null) == NaviKeyboard.UNKNOWN, "anything else is unknown");
        check(NaviKeyboard.current(1, 0) == 1, "the navi's own value wins");
        check(NaviKeyboard.current(NaviKeyboard.UNKNOWN, 2) == 2, "falls back to the last sent value");
        check(NaviKeyboard.current(NaviKeyboard.UNKNOWN, NaviKeyboard.UNKNOWN) == NaviKeyboard.UNKNOWN, "else unknown");
        check(NaviKeyboard.ready(0,2) && !NaviKeyboard.ready(-1,2) && !NaviKeyboard.ready(0,-1), "both layouts required");
        check(NaviKeyboard.KOREAN_NAMES.length == 3 && NaviKeyboard.ENGLISH_NAMES.length == 3, "three choices each");
        System.out.println("NaviKeyboardTest passed");
    }
}
