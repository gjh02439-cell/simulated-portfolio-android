package com.gjh02439.simportfolio;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * 内置交易日历：各市场休市日、半日市/提前收盘、当前状态、下一开盘、T+1 可卖日。
 * 纯 Java，可在 JVM 上直接测试。
 *
 * 数据来源与覆盖年份（2026-2027，超出覆盖年份回退到周一至周五判断并在界面注明）：
 * - A股：上交所/深交所休市安排（2026 年按交易所公告；2027 年按国务院办公厅
 *   2027 年节假日安排通知推导，交易所公告发布后以公告为准）。
 *   调休的周末上班日股市仍休市（周六周日一律休市）。
 * - 港股：港交所证券市场假期表（2026 年通告 CT/075/25、2027 年通告 CT/077/26）。
 * - 美股/N股：NYSE Group 2026/2027/2028 假期与提前收盘日历（2025-12-23 发布），
 *   纳斯达克休市日与纽交所一致。时段按美东时间 9:30-16:00，提前收盘日 13:00 收市；
 *   换算北京时间：夏令时 21:30-04:00、冬令时 22:30-05:00（由时区库自动处理夏令时）。
 * - 黄金9999：按上海黄金交易所交易日，近似用 A股日历。
 * 日历需逐年更新；临时休市（台风、特殊事件等）不在内置数据内，以交易所公告为准。
 */
public final class TradingCalendar {
    private TradingCalendar() {}

    public static final int FIRST_YEAR = 2026;
    public static final int LAST_YEAR = 2027;

    public enum Phase {
        AUCTION,    // 集合竞价/竞价时段（可挂单）
        PRE_OPEN,   // 竞价结束等待开盘（可挂单）
        TRADING,    // 交易中
        LUNCH,      // 午间休市
        CLOSED,     // 已收盘 / 未开盘 / 半日市下午
        WEEKEND,    // 周末休市
        HOLIDAY     // 节假日休市
    }

    /** 某市场在某时刻的状态。 */
    public static final class Status {
        public Position.Market market;
        public Phase phase;
        public String holidayName;      // 节假日休市/半日市的节日名，否则为空
        public boolean earlyCloseToday; // 今天是半日市/提前收盘日
        public Calendar nextOpen;       // 下一开盘时刻（市场当地时区）；交易中为 null
        public boolean calendarCovered; // 当前年份在内置日历覆盖范围内
        public boolean beforeOpen;      // 今天是交易日但还没到开盘/竞价时段
        public long nowMillis;          // 判断状态的时刻（用于「今晚开盘」等文案）
    }

    // ---------- 休市数据 ----------
    // 键为 yyyyMMdd；A股/黄金用区间展开，港股/美股逐日列出。

    private static final Map<Integer, String> A_HOLIDAYS = new HashMap<>();
    private static final Map<Integer, String> HK_HOLIDAYS = new HashMap<>();
    private static final Map<Integer, String> HK_HALF_DAYS = new HashMap<>();
    private static final Map<Integer, String> US_HOLIDAYS = new HashMap<>();
    private static final Map<Integer, String> US_EARLY_CLOSE = new HashMap<>();

    static {
        // A股 2026（上交所/深交所公告）
        range(A_HOLIDAYS, 20260101, 20260103, "元旦");
        range(A_HOLIDAYS, 20260215, 20260223, "春节");
        range(A_HOLIDAYS, 20260404, 20260406, "清明节");
        range(A_HOLIDAYS, 20260501, 20260505, "劳动节");
        range(A_HOLIDAYS, 20260619, 20260621, "端午节");
        range(A_HOLIDAYS, 20260925, 20260927, "中秋节");
        range(A_HOLIDAYS, 20261001, 20261007, "国庆节");
        // A股 2027（国务院节假日安排推导，以交易所公告为准）
        range(A_HOLIDAYS, 20270101, 20270103, "元旦");
        range(A_HOLIDAYS, 20270205, 20270213, "春节");
        range(A_HOLIDAYS, 20270403, 20270405, "清明节");
        range(A_HOLIDAYS, 20270501, 20270505, "劳动节");
        range(A_HOLIDAYS, 20270609, 20270609, "端午节");
        range(A_HOLIDAYS, 20270915, 20270915, "中秋节");
        range(A_HOLIDAYS, 20271001, 20271007, "国庆节");

        // 港股 2026（港交所通告 CT/075/25）
        put(HK_HOLIDAYS, 20260101, "元旦");
        range(HK_HOLIDAYS, 20260217, 20260219, "农历新年");
        put(HK_HOLIDAYS, 20260403, "耶稣受难节");
        put(HK_HOLIDAYS, 20260406, "清明节翌日");
        put(HK_HOLIDAYS, 20260407, "复活节星期一翌日");
        put(HK_HOLIDAYS, 20260501, "劳动节");
        put(HK_HOLIDAYS, 20260525, "佛诞翌日");
        put(HK_HOLIDAYS, 20260619, "端午节");
        put(HK_HOLIDAYS, 20260701, "香港特别行政区成立纪念日");
        put(HK_HOLIDAYS, 20261001, "国庆日");
        put(HK_HOLIDAYS, 20261019, "重阳节翌日");
        put(HK_HOLIDAYS, 20261225, "圣诞节");
        put(HK_HALF_DAYS, 20260216, "农历新年前夕");
        put(HK_HALF_DAYS, 20261224, "平安夜");
        put(HK_HALF_DAYS, 20261231, "新年前夕");
        // 港股 2027（港交所通告 CT/077/26）
        put(HK_HOLIDAYS, 20270101, "元旦");
        range(HK_HOLIDAYS, 20270208, 20270209, "农历新年");
        put(HK_HOLIDAYS, 20270326, "耶稣受难节");
        put(HK_HOLIDAYS, 20270329, "复活节星期一");
        put(HK_HOLIDAYS, 20270405, "清明节");
        put(HK_HOLIDAYS, 20270513, "佛诞");
        put(HK_HOLIDAYS, 20270609, "端午节");
        put(HK_HOLIDAYS, 20270701, "香港特别行政区成立纪念日");
        put(HK_HOLIDAYS, 20270916, "中秋节翌日");
        put(HK_HOLIDAYS, 20271001, "国庆日");
        put(HK_HOLIDAYS, 20271008, "重阳节");
        put(HK_HOLIDAYS, 20271227, "圣诞节后首个工作日");
        put(HK_HALF_DAYS, 20270205, "农历新年前夕");
        put(HK_HALF_DAYS, 20271224, "平安夜");
        put(HK_HALF_DAYS, 20271231, "新年前夕");

        // 美股/N股 2026（NYSE Group 日历）
        put(US_HOLIDAYS, 20260101, "元旦");
        put(US_HOLIDAYS, 20260119, "马丁·路德·金纪念日");
        put(US_HOLIDAYS, 20260216, "华盛顿诞辰");
        put(US_HOLIDAYS, 20260403, "耶稣受难日");
        put(US_HOLIDAYS, 20260525, "阵亡将士纪念日");
        put(US_HOLIDAYS, 20260619, "六月节");
        put(US_HOLIDAYS, 20260703, "独立日（补休）");
        put(US_HOLIDAYS, 20260907, "劳动节");
        put(US_HOLIDAYS, 20261126, "感恩节");
        put(US_HOLIDAYS, 20261225, "圣诞节");
        put(US_EARLY_CLOSE, 20261127, "感恩节次日");
        put(US_EARLY_CLOSE, 20261224, "平安夜");
        // 美股/N股 2027（NYSE Group 日历）
        put(US_HOLIDAYS, 20270101, "元旦");
        put(US_HOLIDAYS, 20270118, "马丁·路德·金纪念日");
        put(US_HOLIDAYS, 20270215, "华盛顿诞辰");
        put(US_HOLIDAYS, 20270326, "耶稣受难日");
        put(US_HOLIDAYS, 20270531, "阵亡将士纪念日");
        put(US_HOLIDAYS, 20270618, "六月节（补休）");
        put(US_HOLIDAYS, 20270705, "独立日（补休）");
        put(US_HOLIDAYS, 20270906, "劳动节");
        put(US_HOLIDAYS, 20271125, "感恩节");
        put(US_HOLIDAYS, 20271224, "圣诞节（补休）");
        put(US_EARLY_CLOSE, 20271126, "感恩节次日");
    }

    private static void put(Map<Integer, String> map, int yyyymmdd, String name) {
        map.put(yyyymmdd, name);
    }

    private static void range(Map<Integer, String> map, int from, int to, String name) {
        Calendar c = dateOf(from);
        Calendar end = dateOf(to);
        while (!c.after(end)) {
            map.put(key(c), name);
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private static Calendar dateOf(int yyyymmdd) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        c.clear();
        c.set(yyyymmdd / 10000, (yyyymmdd / 100) % 100 - 1, yyyymmdd % 100);
        return c;
    }

    private static int key(Calendar c) {
        return c.get(Calendar.YEAR) * 10000
                + (c.get(Calendar.MONTH) + 1) * 100
                + c.get(Calendar.DAY_OF_MONTH);
    }

    private static Map<Integer, String> holidaysOf(Position.Market market) {
        switch (market) {
            case HK: return HK_HOLIDAYS;
            case US:
            case N_SHARE: return US_HOLIDAYS;
            default: return A_HOLIDAYS; // A股与黄金9999（上金所近似用A股日历）
        }
    }

    private static Map<Integer, String> earlyCloseOf(Position.Market market) {
        switch (market) {
            case HK: return HK_HALF_DAYS;
            case US:
            case N_SHARE: return US_EARLY_CLOSE;
            default: return null;
        }
    }

    public static TimeZone zoneOf(Position.Market market) {
        return (market == Position.Market.US || market == Position.Market.N_SHARE)
                ? TimeZone.getTimeZone("America/New_York")
                : TimeZone.getTimeZone("Asia/Shanghai");
    }

    public static boolean isCoveredYear(int year) {
        return year >= FIRST_YEAR && year <= LAST_YEAR;
    }

    /** 节日名（市场当地日期）；不是节假日返回 null。覆盖年份外一律返回 null。 */
    public static String holidayName(Position.Market market, Calendar marketDate) {
        if (!isCoveredYear(marketDate.get(Calendar.YEAR))) return null;
        return holidaysOf(market).get(key(marketDate));
    }

    /** 半日市/提前收盘的节日名；不是返回 null。 */
    public static String earlyCloseName(Position.Market market, Calendar marketDate) {
        Map<Integer, String> map = earlyCloseOf(market);
        if (map == null || !isCoveredYear(marketDate.get(Calendar.YEAR))) return null;
        return map.get(key(marketDate));
    }

    /** 是否交易日（市场当地日期）：周一至周五且不在休市表内。调休上班的周末仍休市。 */
    public static boolean isTradingDay(Position.Market market, Calendar marketDate) {
        int day = marketDate.get(Calendar.DAY_OF_WEEK);
        if (day == Calendar.SATURDAY || day == Calendar.SUNDAY) return false;
        return holidayName(market, marketDate) == null;
    }

    /** 某日之后（不含当日）的下一个交易日（市场当地日期，时分秒清零）。 */
    public static Calendar nextTradingDay(Position.Market market, Calendar marketDate) {
        Calendar c = (Calendar) marketDate.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        do {
            c.add(Calendar.DAY_OF_MONTH, 1);
        } while (!isTradingDay(market, c));
        return c;
    }

    // ---------- 时段 ----------

    /** 当日开盘分钟数（市场当地时间）。 */
    private static int openMinute(Position.Market market) {
        return 9 * 60 + 30; // A股/港股/美股/N股/黄金(近似A股) 均为 9:30
    }

    /** 当日收盘分钟数（市场当地时间），半日市/提前收盘日相应提前。 */
    private static int closeMinute(Position.Market market, Calendar marketDate) {
        boolean early = earlyCloseName(market, marketDate) != null;
        switch (market) {
            case HK: return early ? 12 * 60 : 16 * 60;
            case US:
            case N_SHARE: return early ? 13 * 60 : 16 * 60;
            default: return 15 * 60; // A股/黄金
        }
    }

    /**
     * 某市场在某时刻的状态。nowMillis 为当前时刻（任意时区的时间戳），
     * 内部换算到市场当地时间判断（美股夏令时由时区库处理）。
     */
    public static Status status(Position.Market market, long nowMillis) {
        Calendar now = Calendar.getInstance(zoneOf(market));
        now.setTimeInMillis(nowMillis);
        Status st = new Status();
        st.market = market;
        st.nowMillis = nowMillis;
        st.calendarCovered = isCoveredYear(now.get(Calendar.YEAR));
        st.earlyCloseToday = earlyCloseName(market, now) != null;
        String holiday = holidayName(market, now);
        int day = now.get(Calendar.DAY_OF_WEEK);
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);

        if (holiday != null && day != Calendar.SATURDAY && day != Calendar.SUNDAY) {
            st.phase = Phase.HOLIDAY;
            st.holidayName = holiday;
        } else if (day == Calendar.SATURDAY || day == Calendar.SUNDAY) {
            st.phase = Phase.WEEKEND;
            st.holidayName = holiday; // 春节等假期内的周末也标节日名
        } else if (market == Position.Market.A_SHARE || market == Position.Market.GOLD) {
            if (m >= 9 * 60 + 15 && m < 9 * 60 + 25) st.phase = Phase.AUCTION;
            else if (m >= 9 * 60 + 25 && m < 9 * 60 + 30) st.phase = Phase.PRE_OPEN;
            else if ((m >= 9 * 60 + 30 && m < 11 * 60 + 30)
                    || (m >= 13 * 60 && m < 15 * 60)) st.phase = Phase.TRADING;
            else if (m >= 11 * 60 + 30 && m < 13 * 60) st.phase = Phase.LUNCH;
            else st.phase = Phase.CLOSED;
        } else if (market == Position.Market.HK) {
            if (m >= 9 * 60 && m < 9 * 60 + 30) st.phase = Phase.AUCTION;
            else if (m >= 9 * 60 + 30 && m < 12 * 60) st.phase = Phase.TRADING;
            else if (!st.earlyCloseToday && m >= 12 * 60 && m < 13 * 60) st.phase = Phase.LUNCH;
            else if (!st.earlyCloseToday && m >= 13 * 60 && m < 16 * 60) st.phase = Phase.TRADING;
            else st.phase = Phase.CLOSED;
            if (st.earlyCloseToday) st.holidayName = earlyCloseName(market, now);
        } else { // 美股/N股：美东 9:30-16:00，提前收盘日 13:00 收市，无午休
            if (m >= 9 * 60 + 30 && m < closeMinute(market, now)) st.phase = Phase.TRADING;
            else st.phase = Phase.CLOSED;
            if (st.earlyCloseToday) st.holidayName = earlyCloseName(market, now);
        }
        if (st.phase != Phase.TRADING) {
            st.nextOpen = nextOpen(market, now);
        }
        // 交易日还没到竞价/开盘时段（如美股北京时间周一19:45、A股9:00前）：
        // 文案要说清是「还没到时间」，不能只写日期让人误会。
        if (st.phase == Phase.CLOSED && isTradingDay(market, now)) {
            int auctionStart = market == Position.Market.HK ? 9 * 60
                    : (market == Position.Market.A_SHARE || market == Position.Market.GOLD)
                            ? 9 * 60 + 15 : openMinute(market);
            st.beforeOpen = m < auctionStart;
        }
        return st;
    }

    /** 下一开盘时刻（市场当地时区）：今天还没开盘/午休则为今天，否则为下一交易日开盘。 */
    public static Calendar nextOpen(Position.Market market, Calendar marketNow) {
        int m = marketNow.get(Calendar.HOUR_OF_DAY) * 60 + marketNow.get(Calendar.MINUTE);
        if (isTradingDay(market, marketNow)) {
            if (m < openMinute(market)) {
                return atMinute(marketNow, openMinute(market));
            }
            boolean hasLunch = market == Position.Market.A_SHARE
                    || market == Position.Market.GOLD
                    || (market == Position.Market.HK
                            && earlyCloseName(market, marketNow) == null);
            if (hasLunch && m >= (market == Position.Market.HK ? 12 * 60 : 11 * 60 + 30)
                    && m < 13 * 60) {
                return atMinute(marketNow, 13 * 60);
            }
        }
        Calendar next = nextTradingDay(market, marketNow);
        return atMinute(next, openMinute(market));
    }

    private static Calendar atMinute(Calendar date, int minuteOfDay) {
        Calendar c = (Calendar) date.clone();
        c.set(Calendar.HOUR_OF_DAY, minuteOfDay / 60);
        c.set(Calendar.MINUTE, minuteOfDay % 60);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c;
    }

    /** 现在是否可真实下单成交（交易中，或集合竞价/竞价时段可挂单）。 */
    public static boolean canOrderNow(Position.Market market, long nowMillis) {
        Phase p = status(market, nowMillis).phase;
        return p == Phase.TRADING || p == Phase.AUCTION || p == Phase.PRE_OPEN;
    }

    // ---------- 文案 ----------

    private static final String[] WEEKDAYS = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
    private static final String[] WEEKDAYS_EN = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    private static final String[] MONTHS_EN = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

    /** 「2月24日（周二）」 */
    public static String dateLabel(Calendar c) {
        if (Lang.isEn()) {
            return MONTHS_EN[c.get(Calendar.MONTH)] + " " + c.get(Calendar.DAY_OF_MONTH)
                    + " (" + WEEKDAYS_EN[c.get(Calendar.DAY_OF_WEEK) - 1] + ")";
        }
        return (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日（"
                + WEEKDAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + "）";
    }

    /** 状态短标签，如「交易中」「节假日休市（春节）」「午间休市」。 */
    public static String phaseLabel(Status st) {
        switch (st.phase) {
            case AUCTION:
                return st.market == Position.Market.HK
                        ? Lang.t("竞价时段（9:00-9:30）", "Pre-open auction (9:00-9:30)") : Lang.t("集合竞价时段（9:15-9:25，定开盘价）", "Call auction (9:15-9:25, sets open)");
            case PRE_OPEN: return Lang.t("集合竞价结束，等待 9:30 开盘", "Call auction ended, waiting for 9:30 open");
            case TRADING: {
                String base;
                switch (st.market) {
                    case HK: base = st.earlyCloseToday
                            ? Lang.t("交易中（今日半日市，12:00 收市）", "Trading (half day today, closes 12:00)")
                            : Lang.t("交易中（9:30-12:00 / 13:00-16:00）", "Trading (9:30-12:00 / 13:00-16:00)"); break;
                    case US:
                    case N_SHARE: base = st.earlyCloseToday
                            ? Lang.t("交易中（今日提前收盘，美东 13:00 收市）", "Trading (early close today, 13:00 ET)")
                            : Lang.t("交易中（美东 9:30-16:00）", "Trading (9:30-16:00 ET)"); break;
                    default: base = Lang.t("交易中（9:30-11:30 / 13:00-15:00）", "Trading (9:30-11:30 / 13:00-15:00)"); break;
                }
                return base;
            }
            case LUNCH:
                return st.market == Position.Market.HK
                        ? Lang.t("午间休市（12:00-13:00）", "Lunch break (12:00-13:00)") : Lang.t("午间休市（11:30-13:00）", "Lunch break (11:30-13:00)");
            case WEEKEND:
                return st.holidayName != null
                        ? Lang.t("节假日休市（", "Holiday — closed (") + Lang.holiday(st.holidayName) + Lang.t("）", ")") : Lang.t("周末休市", "Weekend — closed");
            case HOLIDAY:
                return Lang.t("节假日休市（", "Holiday — closed (") + Lang.holiday(st.holidayName) + Lang.t("）", ")");
            default:
                if (st.earlyCloseToday && st.holidayName != null) {
                    return Lang.t("已收盘（今日半日市，", "Closed (half day today, ") + Lang.holiday(st.holidayName) + Lang.t("）", ")");
                }
                if (st.beforeOpen) {
                    // 交易日还没到时间：说清几点开盘，不能只给日期让人误会
                    switch (st.market) {
                        case US:
                        case N_SHARE: {
                            Calendar bj = beijingOf(st.nextOpen);
                            Calendar bjNow = beijingOfMillis(st.nowMillis);
                            boolean tonight = bj.get(Calendar.YEAR) == bjNow.get(Calendar.YEAR)
                                    && bj.get(Calendar.DAY_OF_YEAR)
                                            == bjNow.get(Calendar.DAY_OF_YEAR);
                            return Lang.t("未开盘（北京时间", "Not open yet (opens ") + (tonight ? Lang.t("今晚", "tonight ") : "")
                                    + timeLabel(bj) + Lang.t("开盘）", " Beijing)");
                        }
                        case HK:
                            return Lang.t("未开盘（9:00竞价，9:30开盘）", "Not open yet (auction 9:00, opens 9:30)");
                        default:
                            return Lang.t("未开盘（9:15集合竞价，9:30开盘）", "Not open yet (call auction 9:15, opens 9:30)");
                    }
                }
                return Lang.t("已收盘", "Closed");
        }
    }

    private static Calendar beijingOf(Calendar c) {
        Calendar bj = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        bj.setTimeInMillis(c.getTimeInMillis());
        return bj;
    }

    private static Calendar beijingOfMillis(long millis) {
        Calendar bj = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        bj.setTimeInMillis(millis);
        return bj;
    }

    private static String timeLabel(Calendar c) {
        return String.format(Locale.CHINA, "%02d:%02d",
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** 美东当时是夏令时还是冬令时。 */
    public static String usDstLabel(Calendar nextOpenNy) {
        return TimeZone.getTimeZone("America/New_York")
                .inDaylightTime(nextOpenNy.getTime()) ? Lang.t("夏令时", "daylight time") : Lang.t("冬令时", "standard time");
    }

    /**
     * 下一开盘的精确时刻（带时区）：
     * 美股/N股「12月14日（周一）北京时间22:30 / 美东时间09:30（冬令时）」；
     * A股/黄金「12月15日（周二）北京时间09:30」；
     * 港股「12月15日（周二）香港时间09:30（与北京时间相同）」；
     * 午休「今天13:00继续交易（北京时间）」。
     */
    public static String nextOpenLabel(Status st) {
        if (st == null || st.nextOpen == null) return "";
        if (st.phase == Phase.LUNCH) {
            return Lang.t("今天", "Resumes today ") + timeLabel(st.nextOpen) + Lang.t("继续交易（北京时间）", " (Beijing)");
        }
        switch (st.market) {
            case US:
            case N_SHARE: {
                Calendar bj = beijingOf(st.nextOpen);
                return dateLabel(bj) + Lang.t("北京时间", " Beijing ") + timeLabel(bj)
                        + Lang.t(" / 美东时间", " / ET ") + timeLabel(st.nextOpen)
                        + Lang.t("（", " (") + usDstLabel(st.nextOpen) + Lang.t("）", ")");
            }
            case HK:
                return dateLabel(st.nextOpen) + Lang.t("香港时间", " Hong Kong ") + timeLabel(st.nextOpen)
                        + Lang.t("（与北京时间相同）", " (same as Beijing)");
            default:
                return dateLabel(st.nextOpen) + Lang.t("北京时间", " Beijing ") + timeLabel(st.nextOpen);
        }
    }

    /**
     * 没开盘时给用户看的具体说明（弹框用）：说清是还没到时间、午休、已收盘还是休市，
     * 以及下一开盘的双时区时刻。
     */
    public static String notOpenMessage(Status st) {
        String label = st.market == Position.Market.US ? Lang.t("美股/N股", "US/N-shares")
                : Position.marketLabel(st.market);
        String next = st.nextOpen != null ? Lang.t("下一开盘：", "Next open: ") + nextOpenLabel(st) + Lang.t("。", ".") : "";
        switch (st.phase) {
            case LUNCH:
                return label + Lang.t("现在午间休市，真实下单不会成交。", " is on lunch break; real orders will not fill. ") + next;
            case HOLIDAY:
            case WEEKEND:
                return label + Lang.t("现在", ": ") + phaseLabel(st) + Lang.t("，没开盘，真实下单不会成交。", ". Real orders will not fill. ") + next;
            case CLOSED:
            default:
                if (st.beforeOpen) {
                    if (st.market == Position.Market.US
                            || st.market == Position.Market.N_SHARE) {
                        Calendar bj = beijingOf(st.nextOpen);
                        Calendar bjNow = beijingOfMillis(st.nowMillis);
                        boolean tonight = bj.get(Calendar.YEAR) == bjNow.get(Calendar.YEAR)
                                && bj.get(Calendar.DAY_OF_YEAR)
                                        == bjNow.get(Calendar.DAY_OF_YEAR);
                        return label + (tonight ? Lang.t("今晚", " tonight") : "")
                                + Lang.t("还没开盘：北京时间", " has not opened yet: opens Beijing ") + timeLabel(bj) + Lang.t(" / 美东时间", " / ET ")
                                + timeLabel(st.nextOpen) + Lang.t("（", " (") + usDstLabel(st.nextOpen)
                                + Lang.t("）才开盘，现在还没到时间，真实下单不会成交。", "). It is not time yet; real orders will not fill.");
                    }
                    if (st.market == Position.Market.HK) {
                        return label + Lang.t("今天还没开盘：香港时间9:00竞价、9:30开盘", " has not opened yet today: auction 9:00, opens 9:30 Hong Kong time")
                                + Lang.t("（与北京时间相同），现在还没到时间，真实下单不会成交。", " (same as Beijing). It is not time yet; real orders will not fill.");
                    }
                    return label + Lang.t("今天还没开盘：北京时间9:15-9:25集合竞价可挂单、", " has not opened yet today: call auction 9:15-9:25 Beijing time, ")
                            + Lang.t("9:30正式开盘，现在还没到时间，真实下单不会成交。", "opens 9:30. It is not time yet; real orders will not fill.");
                }
                return label + Lang.t("今天已收盘，真实下单不会成交。", " has closed today; real orders will not fill. ") + next;
        }
    }

    /**
     * 一行状态，如「美股/N股：未开盘（北京时间今晚22:30开盘）· 下一开盘：
     * 12月14日（周一）北京时间22:30 / 美东时间09:30（冬令时）」。
     */
    public static String statusLine(Position.Market market, long nowMillis) {
        Status st = status(market, nowMillis);
        StringBuilder sb = new StringBuilder();
        sb.append(market == Position.Market.US ? Lang.t("美股/N股", "US/N-shares") : Position.marketLabel(market))
                .append(Lang.t("：", ": ")).append(phaseLabel(st));
        if (st.nextOpen != null) {
            sb.append(st.phase == Phase.LUNCH ? " · " : Lang.t(" · 下一开盘：", " · Next open: "))
                    .append(nextOpenLabel(st));
        }
        if (!st.calendarCovered
                || (st.nextOpen != null && !isCoveredYear(st.nextOpen.get(Calendar.YEAR)))) {
            sb.append(Lang.t("（日历未覆盖该年份，以交易所公告为准）", " (calendar does not cover this year; exchange announcements prevail)"));
        }
        return sb.toString();
    }

    public static String statusLine(Position.Market market) {
        return statusLine(market, System.currentTimeMillis());
    }

    /** 首页三行：A股 / 港股 / 美股（含N股）。 */
    public static String homeStatusLines(long nowMillis) {
        return statusLine(Position.Market.A_SHARE, nowMillis) + "\n"
                + statusLine(Position.Market.HK, nowMillis) + "\n"
                + statusLine(Position.Market.US, nowMillis);
    }

    // ---------- T+1 可卖日 ----------

    /**
     * A股 T+1 最早可卖日：买入日之后（不含当日）的下一个 A股交易日。
     * buyDate 为 yyyy-MM-dd；解析失败返回 null。
     */
    public static Calendar tPlus1SellDate(String buyDate) {
        if (buyDate == null) return null;
        try {
            String[] parts = buyDate.trim().split("-");
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
            c.clear();
            c.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1,
                    Integer.parseInt(parts[2]));
            return nextTradingDay(Position.Market.A_SHARE, c);
        } catch (Exception e) {
            return null;
        }
    }
}
