package com.gjh02439.simportfolio;

/** 一只模拟持仓。纯数据类，不依赖 Android，可在 JVM 上直接测试。 */
public class Position {
    public enum Market { A_SHARE, HK, US, N_SHARE, GOLD }
    public enum Group { LONG, SHORT, EXCLUDED }

    public String code;        // 如 600000（A股）/ 00700（港股）/ ABCD（美股/N股）/ AU9999（黄金）
    public String name;        // 股票名称
    public Market market;
    public Group group;
    public double buyPrice;    // 买入价（A股/黄金为人民币，港股为港币，美股/N股为美元）
    public double quantity;    // 股数（A股/港股/美股/N股为股，黄金为克）
    public double currentPrice;// 现价（币种同买入价）
    public String quoteDate;   // 行情日期 yyyy-MM-dd；未刷新时为空
    public boolean manual;     // true 表示手动添加、现价未经行情刷新
    public String buyDate;     // 模拟买入日期 yyyy-MM-dd（A股 T+1 判断用）
    public double prevClose;   // 昨收（算涨跌停价用），0 表示未知
    public int lotSize = 100;  // 港股每手股数（因股票而异，用户填写）；其他市场忽略
    public boolean nonTradingRecord; // true 表示非交易时段记录（没开盘时按现价模拟加入，真实下单不会成交）
    public double buyFx;       // 本只持仓买入时汇率（美股/N股美元、港股港币兑人民币）；0 表示旧存档，用设置里的买入汇率

    public Position(String code, String name, Market market, Group group,
                    double buyPrice, double quantity) {
        this.code = code;
        this.name = name;
        this.market = market;
        this.group = group;
        this.buyPrice = buyPrice;
        this.quantity = quantity;
        this.currentPrice = buyPrice;
        this.quoteDate = "";
        this.manual = false;
        this.buyDate = "";
        this.prevClose = 0;
    }

    /** 最低买入单位对应的数量：A股1手=100股，港股1手=每手股数，美股/N股1股，黄金1克。 */
    public static double unitQuantity(Market market, int lotSize) {
        switch (market) {
            case A_SHARE: return 100.0;
            case HK: return lotSize > 0 ? lotSize : 100.0;
            default: return 1.0;
        }
    }

    public static double unitQuantity(Market market) {
        return unitQuantity(market, 100);
    }

    public double unitQuantity() {
        return unitQuantity(market, lotSize);
    }

    public static String unitName(Market market) {
        switch (market) {
            case A_SHARE:
            case HK: return Lang.t("手", "lot");
            case US:
            case N_SHARE: return Lang.t("股", "sh");
            default: return Lang.t("克", "g");
        }
    }

    public static String quantityUnit(Market market) {
        return market == Market.GOLD ? Lang.t("克", "g") : Lang.t("股", "sh");
    }

    public static String currencySymbol(Market market) {
        switch (market) {
            case US:
            case N_SHARE: return "$";
            case HK: return "HK$";
            default: return "¥";
        }
    }

    public static String marketLabel(Market market) {
        switch (market) {
            case A_SHARE: return Lang.t("A股", "A-shares");
            case HK: return Lang.t("港股", "HK");
            case US: return Lang.t("美股", "US");
            case N_SHARE: return Lang.t("N股", "N-shares");
            default: return Lang.t("黄金", "Gold");
        }
    }

    /**
     * 按代码自动识别市场：6位数字=A股，5位数字或 hk+数字=港股，AU9999=黄金，字母=美股。
     * N股与普通美股代码形式相同，无法自动区分，须在添加页选「N股」；识别不了返回 null。
     */
    public static Market detectMarket(String rawCode) {
        if (rawCode == null) return null;
        String c = rawCode.trim().toUpperCase();
        if (c.equals("AU9999") || c.equals("AU99.99") || c.equals("黄金9999") || c.equals("黄金")) {
            return Market.GOLD;
        }
        if (c.matches("HK\\d{1,5}")) return Market.HK;
        if (c.matches("\\d{5}")) return Market.HK;
        if (c.matches("\\d{6}")) return Market.A_SHARE;
        if (c.matches("[A-Z][A-Z0-9.\\-]{0,9}")) return Market.US;
        return null;
    }

    /** 代码在指定市场下是否合法（用户选了市场时以选择为准，冲突在此拦截）。 */
    public static boolean isValidCode(String rawCode, Market market) {
        if (rawCode == null || market == null) return false;
        String c = rawCode.trim().toUpperCase();
        switch (market) {
            case A_SHARE: return c.matches("\\d{6}");
            case HK: return c.matches("(HK)?\\d{1,5}");
            case US:
            case N_SHARE: return c.matches("[A-Z][A-Z0-9.\\-]{0,9}");
            case GOLD: return c.isEmpty() || c.equals("AU9999") || c.equals("AU99.99")
                    || c.equals("黄金9999") || c.equals("黄金");
            default: return false;
        }
    }

    public static String normalizeCode(String rawCode, Market market) {
        String c = rawCode == null ? "" : rawCode.trim().toUpperCase();
        switch (market) {
            case GOLD:
                return "AU9999";
            case HK: {
                String digits = c.startsWith("HK") ? c.substring(2) : c;
                try {
                    return String.format(java.util.Locale.US, "%05d",
                            Integer.parseInt(digits));
                } catch (Exception e) {
                    return digits;
                }
            }
            default:
                return c;
        }
    }

    /** 新浪行情代码：A股加 sh/sz/bj 前缀，港股 rt_hk+5位代码，美股/N股 gb_小写，黄金 gds_AU9999。 */
    public String sinaSymbol() {
        switch (market) {
            case A_SHARE: {
                char first = code.charAt(0);
                if (first == '6' || first == '9') return "sh" + code;      // 沪市/科创板
                if (first == '4' || first == '8') return "bj" + code;      // 北交所
                return "sz" + code;                                        // 深市/创业板
            }
            case HK:
                return "rt_hk" + code;
            case US:
            case N_SHARE:
                return "gb_" + code.toLowerCase().replace('.', '$');
            default:
                return "gds_AU9999";
        }
    }

    public String groupLabel() {
        switch (group) {
            case LONG: return Lang.t("长期", "Long-term");
            case SHORT: return Lang.t("短期", "Short-term");
            default: return Lang.t("例外·不计入", "Excluded");
        }
    }
}
