package com.gjh02439.simportfolio;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** 真实交易约束的呈现：涨跌幅限制、T+1、板块识别、交易时段、买入资格。纯 Java，可测试。 */
public final class Rules {
    private Rules() {}

    /** A股板块名称。 */
    public static String boardName(String code) {
        if (code.startsWith("688") || code.startsWith("689")) return "科创板";
        if (code.startsWith("300") || code.startsWith("301")) return "创业板";
        if (code.startsWith("4") || code.startsWith("8")) return "北交所";
        if (code.startsWith("6") || code.startsWith("9")) return "沪市主板";
        return "深市主板";
    }

    /** 每日涨跌幅限制（%）：主板±10、创业板/科创板±20、北交所±30。ST股±5本APP无法自动识别。 */
    public static double limitPct(String code) {
        if (code.startsWith("688") || code.startsWith("689")) return 20;
        if (code.startsWith("300") || code.startsWith("301")) return 20;
        if (code.startsWith("4") || code.startsWith("8")) return 30;
        return 10;
    }

    /** 涨停/跌停价：昨收×(1±限制)，按0.01元四舍五入。 */
    public static double limitUpPrice(String code, double prevClose) {
        return Math.round(prevClose * (1 + limitPct(code) / 100.0) * 100.0) / 100.0;
    }

    public static double limitDownPrice(String code, double prevClose) {
        return Math.round(prevClose * (1 - limitPct(code) / 100.0) * 100.0) / 100.0;
    }

    /** 现价是否触及涨停/跌停价（容忍半分钱的四舍五入）。 */
    public static boolean isAtLimitUp(String code, double prevClose, double price) {
        return prevClose > 0 && price >= limitUpPrice(code, prevClose) - 0.005;
    }

    public static boolean isAtLimitDown(String code, double prevClose, double price) {
        return prevClose > 0 && price <= limitDownPrice(code, prevClose) + 0.005;
    }

    // ---------- 交易时段（A股，北京时间） ----------

    public enum AShareStatus {
        AUCTION,      // 9:15-9:25 集合竞价
        PRE_OPEN,     // 9:25-9:30 集合竞价结束，等待开盘
        TRADING,      // 9:30-11:30 / 13:00-15:00 交易中
        LUNCH,        // 11:30-13:00 午间休市
        CLOSED,       // 15:00 后已收盘（或 9:15 前未开盘）
        WEEKEND,      // 周末休市
        HOLIDAY       // 节假日休市（内置交易日历）
    }

    /** 按北京时间判断 A股当前状态（含内置交易日历的节假日）。入参须为 Asia/Shanghai 时区的 Calendar。 */
    public static AShareStatus aShareStatus(Calendar shanghaiNow) {
        switch (TradingCalendar.status(Position.Market.A_SHARE,
                shanghaiNow.getTimeInMillis()).phase) {
            case AUCTION: return AShareStatus.AUCTION;
            case PRE_OPEN: return AShareStatus.PRE_OPEN;
            case TRADING: return AShareStatus.TRADING;
            case LUNCH: return AShareStatus.LUNCH;
            case WEEKEND: return AShareStatus.WEEKEND;
            case HOLIDAY: return AShareStatus.HOLIDAY;
            default: return AShareStatus.CLOSED;
        }
    }

    public static String aShareStatusLabel(AShareStatus s) {
        switch (s) {
            case AUCTION: return "集合竞价时段（9:15-9:25，定开盘价）";
            case PRE_OPEN: return "集合竞价结束，等待 9:30 开盘";
            case TRADING: return "交易中（9:30-11:30 / 13:00-15:00）";
            case LUNCH: return "午间休市（11:30-13:00）";
            case WEEKEND: return "周末休市";
            case HOLIDAY: return "节假日休市";
            default: return "已收盘 / 未开盘";
        }
    }

    /** 首页/添加页展示的 A股状态一行（当前时刻，北京时间）。 */
    public static String aShareStatusLine() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        return aShareStatusLine(now);
    }

    public static String aShareStatusLine(Calendar shanghaiNow) {
        return TradingCalendar.statusLine(Position.Market.A_SHARE,
                shanghaiNow.getTimeInMillis())
                + "。模拟不受交易时间限制，但真实下单没开盘买不了。";
    }

    // ---------- 交易时段（港股，北京时间） ----------

    public enum HkStatus {
        AUCTION,      // 9:00-9:30 竞价时段
        TRADING,      // 9:30-12:00 / 13:00-16:00 交易中
        LUNCH,        // 12:00-13:00 午间休市
        CLOSED,       // 16:00 后已收盘（或 9:00 前未开盘，含半日市下午）
        WEEKEND,      // 周末休市
        HOLIDAY       // 香港公众假期休市（内置交易日历）
    }

    /** 按北京时间判断港股当前状态（含内置交易日历的公众假期与半日市）。入参须为 Asia/Shanghai 时区的 Calendar。 */
    public static HkStatus hkStatus(Calendar shanghaiNow) {
        switch (TradingCalendar.status(Position.Market.HK,
                shanghaiNow.getTimeInMillis()).phase) {
            case AUCTION: return HkStatus.AUCTION;
            case TRADING: return HkStatus.TRADING;
            case LUNCH: return HkStatus.LUNCH;
            case WEEKEND: return HkStatus.WEEKEND;
            case HOLIDAY: return HkStatus.HOLIDAY;
            default: return HkStatus.CLOSED;
        }
    }

    public static String hkStatusLabel(HkStatus s) {
        switch (s) {
            case AUCTION: return "竞价时段（9:00-9:30）";
            case TRADING: return "交易中（9:30-12:00 / 13:00-16:00）";
            case LUNCH: return "午间休市（12:00-13:00）";
            case WEEKEND: return "周末休市";
            case HOLIDAY: return "公众假期休市";
            default: return "已收盘 / 未开盘";
        }
    }

    /** 首页/添加页展示的港股状态一行（当前时刻，北京时间）。 */
    public static String hkStatusLine() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        return hkStatusLine(now);
    }

    public static String hkStatusLine(Calendar shanghaiNow) {
        return TradingCalendar.statusLine(Position.Market.HK,
                shanghaiNow.getTimeInMillis());
    }

    /** 美股/N股时段说明（状态判断按美东时间，含夏令时换算与内置休市日历）。 */
    public static final String US_SESSION_NOTE =
            "美股/N股交易时段为美东 9:30-16:00，换算北京时间夏令时 21:30-04:00、"
            + "冬令时 22:30-05:00；感恩节次日、平安夜等提前收盘日美东 13:00 收市。";

    // ---------- 买入资格（按代码段） ----------

    /** 该板块真实账户是否需要先开通权限才能买。 */
    public static boolean needsPermission(String code) {
        return code.startsWith("300") || code.startsWith("301")   // 创业板
                || code.startsWith("688") || code.startsWith("689") // 科创板
                || code.startsWith("4") || code.startsWith("8");    // 北交所
    }

    /** 买入资格提示：主板新手可买；创业板/科创板/北交所需开通权限。 */
    public static String qualificationNote(String code) {
        if (code.startsWith("688") || code.startsWith("689")) {
            return "⚠ 科创板需先开通权限（有资金与交易经验门槛），"
                    + "真实账户没开通权限买不了，模拟可先练。";
        }
        if (code.startsWith("300") || code.startsWith("301")) {
            return "⚠ 创业板需先开通权限（有交易经验等门槛），"
                    + "真实账户没开通权限买不了，模拟可先练。";
        }
        if (code.startsWith("4") || code.startsWith("8")) {
            return "⚠ 北交所需先开通权限（有资金与交易经验门槛），"
                    + "真实账户没开通权限买不了，模拟可先练。";
        }
        return "主板股票，开户后新手即可买入（60/00 开头）。";
    }

    /** 今开相对昨收：高开/低开/平开。数据缺失返回空串。 */
    public static String openLabel(double open, double prevClose) {
        if (open <= 0 || prevClose <= 0) return "";
        double pct = (open - prevClose) / prevClose * 100.0;
        if (Math.abs(pct) < 0.005) return "平开";
        return (pct > 0 ? "高开 " : "低开 ")
                + String.format(Locale.CHINA, "%+.2f%%", pct);
    }

    public static String todayShanghai() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        return f.format(new Date());
    }

    /**
     * A股 T+1：买入后到下一个交易日才可卖（按内置交易日历跳过周末节假日）。
     * 买入日当天及之后的休市日都算锁定，到可卖日当天解锁。
     */
    public static boolean isTPlus1Locked(Position p) {
        if (p.market != Position.Market.A_SHARE) return false;
        Calendar sell = TradingCalendar.tPlus1SellDate(p.buyDate);
        if (sell == null) return false;
        return todayShanghai().compareTo(isoDate(sell)) < 0;
    }

    /** T+1 最早可卖日文案，如「2月24日（周二）」；无买入日期返回「下一交易日」。 */
    public static String tPlus1SellLabel(Position p) {
        Calendar sell = TradingCalendar.tPlus1SellDate(p.buyDate);
        return sell == null ? "下一交易日" : TradingCalendar.dateLabel(sell);
    }

    private static String isoDate(Calendar c) {
        return String.format(Locale.CHINA, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                c.get(Calendar.DAY_OF_MONTH));
    }

    /** 某只股票适用的规则要点（添加页/详情同步展示）。 */
    public static String rulePoints(Position.Market market, String code, FeeSettings s) {
        StringBuilder sb = new StringBuilder();
        switch (market) {
            case A_SHARE:
                sb.append("· 最低买入 1 手 = 100 股，无碎股买入\n");
                sb.append("· ").append(boardName(code)).append("每日涨跌幅限制 ±")
                        .append((int) limitPct(code)).append("%\n");
                sb.append("· T+1：当日买入，下一交易日才可卖出（跳过周末节假日）\n");
                sb.append("· 佣金万").append(trim(s.aCommissionWan)).append("（最低¥")
                        .append(trim(s.aCommissionMin)).append("）、过户费万")
                        .append(trim(s.aTransferWan)).append("、卖出印花税万")
                        .append(trim(s.aStampWan)).append("\n");
                sb.append("· ").append(qualificationNote(code)).append("\n");
                sb.append("· A股ETF（如510300这类代码）也可按A股方式添加");
                break;
            case HK:
                sb.append("· 港币计价，按港币汇率折人民币汇总\n");
                sb.append("· 每手股数因股票而异（不像A股固定100股），最低买入 1 手；"
                        + "请核对该股每手股数再填\n");
                sb.append("· T+0：当日可买卖；无每日涨跌停"
                        + "（单只股票短时间大涨大跌可能触发冷静期暂停交易）\n");
                sb.append("· 交易时间 9:30-12:00、13:00-16:00\n");
                sb.append("· 费用买卖都收：佣金").append(trim(s.hkCommissionPct))
                        .append("%（最低HK$").append(trim(s.hkCommissionMinHkd))
                        .append("，因券商而异）、印花税").append(trim(s.hkStampPct))
                        .append("%、证监会征费").append(trim(s.hkSfcPct))
                        .append("%、交易费").append(trim(s.hkTradingPct))
                        .append("%、会财局征费").append(trim(s.hkAfrcPct)).append("%");
                break;
            case N_SHARE:
                sb.append("· N股：中国公司在美国纽交所/纳斯达克上市的股票，"
                        + "交易规矩和美股一样\n");
                sb.append("· 美元计价，按整股模拟，最低 1 股\n");
                sb.append("· 无每日涨跌幅限制，波动可能很大；T+0 当日可买卖\n");
                sb.append("· 佣金 $").append(trim(s.usCommissionUsd))
                        .append("/笔，金额按美元汇率折人民币，汇率变动也影响盈亏");
                break;
            case US:
                sb.append("· 本APP按整股模拟，最低 1 股（部分券商支持碎股，未纳入）\n");
                sb.append("· 无每日涨跌幅限制，波动可能很大\n");
                sb.append("· T+0：当日可买卖\n");
                sb.append("· 佣金 $").append(trim(s.usCommissionUsd))
                        .append("/笔，金额按美元汇率折人民币，汇率变动也影响盈亏");
                break;
            case GOLD:
                sb.append("· 最低买入 1 克（黄金9999，元/克）\n");
                sb.append("· 买卖各收 ").append(trim(s.goldSpreadPct)).append("% 点差\n");
                sb.append("· 无每日涨跌幅限制（上海金交所现货口径）");
                break;
        }
        return sb.toString();
    }

    static String trim(double v) {
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }
}
