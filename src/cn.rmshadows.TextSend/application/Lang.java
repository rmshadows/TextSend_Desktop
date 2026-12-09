package application;

/** 界面文案。中文是原文，英文缺了就仍显示中文。 */
public final class Lang {
    private Lang() {
    }

    public static String t(String zh, String en) {
        if (UserConfig.isEnglish() && en != null && !en.isEmpty()) {
            return en;
        }
        return zh;
    }
}
