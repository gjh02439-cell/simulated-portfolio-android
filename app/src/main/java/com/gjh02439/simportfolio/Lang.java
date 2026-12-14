package com.gjh02439.simportfolio;

import java.util.HashMap;
import java.util.Map;

/**
 * 界面语言：中文 / English。
 * 默认跟随系统语言（系统中文→中文，否则英文）；用户在首页手动切换后
 * 以手动选择为准，保存在 SharedPreferences。只做显示层翻译，
 * 不改任何已存持仓数据（分组/市场等内部值不变）。
 * 未调用 init 前默认中文（JVM 单元测试直接跑中文文案）。
 */
public final class Lang {
    private Lang() {}

    private static boolean english = false;

    /** 启动时由 Store.loadLanguage 决定（手动选择优先，否则跟随系统）。 */
    public static void init(boolean en) {
        english = en;
    }

    public static boolean isEn() {
        return english;
    }

    /** 手动切换（保存由 Store.saveLanguage 负责）；调用方随后 recreate 界面。 */
    public static void setEnglish(boolean en) {
        english = en;
    }

    /** 显示文案：中文模式原样返回中文，英文模式返回英文。 */
    public static String t(String zh, String en) {
        return english ? en : zh;
    }

    // ---------- 节日名（日历数据里存中文名，显示时翻译） ----------

    private static final Map<String, String> HOLIDAYS_EN = new HashMap<>();

    static {
        HOLIDAYS_EN.put("元旦", "New Year's Day");
        HOLIDAYS_EN.put("春节", "Spring Festival");
        HOLIDAYS_EN.put("清明节", "Qingming Festival");
        HOLIDAYS_EN.put("劳动节", "Labour Day");
        HOLIDAYS_EN.put("端午节", "Dragon Boat Festival");
        HOLIDAYS_EN.put("中秋节", "Mid-Autumn Festival");
        HOLIDAYS_EN.put("国庆节", "National Day");
        HOLIDAYS_EN.put("农历新年", "Lunar New Year");
        HOLIDAYS_EN.put("耶稣受难节", "Good Friday");
        HOLIDAYS_EN.put("耶稣受难日", "Good Friday");
        HOLIDAYS_EN.put("清明节翌日", "Day after Qingming Festival");
        HOLIDAYS_EN.put("复活节星期一翌日", "Day after Easter Monday");
        HOLIDAYS_EN.put("复活节星期一", "Easter Monday");
        HOLIDAYS_EN.put("佛诞翌日", "Day after Buddha's Birthday");
        HOLIDAYS_EN.put("佛诞", "Buddha's Birthday");
        HOLIDAYS_EN.put("香港特别行政区成立纪念日", "HKSAR Establishment Day");
        HOLIDAYS_EN.put("国庆日", "National Day");
        HOLIDAYS_EN.put("重阳节翌日", "Day after Chung Yeung Festival");
        HOLIDAYS_EN.put("重阳节", "Chung Yeung Festival");
        HOLIDAYS_EN.put("圣诞节", "Christmas Day");
        HOLIDAYS_EN.put("农历新年前夕", "Lunar New Year's Eve");
        HOLIDAYS_EN.put("平安夜", "Christmas Eve");
        HOLIDAYS_EN.put("新年前夕", "New Year's Eve");
        HOLIDAYS_EN.put("中秋节翌日", "Day after Mid-Autumn Festival");
        HOLIDAYS_EN.put("圣诞节后首个工作日", "First weekday after Christmas");
        HOLIDAYS_EN.put("马丁·路德·金纪念日", "Martin Luther King Jr. Day");
        HOLIDAYS_EN.put("华盛顿诞辰", "Washington's Birthday");
        HOLIDAYS_EN.put("阵亡将士纪念日", "Memorial Day");
        HOLIDAYS_EN.put("六月节", "Juneteenth");
        HOLIDAYS_EN.put("六月节（补休）", "Juneteenth (observed)");
        HOLIDAYS_EN.put("独立日（补休）", "Independence Day (observed)");
        HOLIDAYS_EN.put("感恩节", "Thanksgiving");
        HOLIDAYS_EN.put("感恩节次日", "Day after Thanksgiving");
        HOLIDAYS_EN.put("圣诞节（补休）", "Christmas Day (observed)");
    }

    /** 节日名显示翻译；中文模式或未收录时原样返回。 */
    public static String holiday(String zhName) {
        if (!english || zhName == null) return zhName;
        String en = HOLIDAYS_EN.get(zhName);
        return en != null ? en : zhName;
    }
}
