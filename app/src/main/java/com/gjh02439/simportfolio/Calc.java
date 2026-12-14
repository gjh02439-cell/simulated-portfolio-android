package com.gjh02439.simportfolio;

import java.util.ArrayList;
import java.util.List;

/**
 * 费用与盈亏计算（纯 Java，可在 JVM 上测试）。
 * 口径：本金 = 成交金额 + 买入费用；到手 = 市值 - 卖出费用；净盈亏 = 到手 - 本金。
 * 全部金额折算为人民币；美股/N股成交按美元买入汇率、市值按当前美元汇率；
 * 港股成交按港币买入汇率、市值按当前港币汇率，港股费用先按港币算再折人民币。
 */
public final class Calc {
    private Calc() {}

    public static class FeeItem {
        public final String label;
        public final double amount; // 人民币
        public FeeItem(String label, double amount) {
            this.label = label;
            this.amount = amount;
        }
    }

    public static class Result {
        public double tradeAmount;      // 成交金额（人民币）
        public List<FeeItem> buyFees = new ArrayList<>();
        public double buyFeeTotal;
        public double principal;        // 本金
        public double marketValue;      // 当前市值（人民币）
        public List<FeeItem> sellFees = new ArrayList<>();
        public double sellFeeTotal;
        public double proceeds;         // 现在卖出到手
        public double netPnl;           // 净盈亏
        public double netPct;           // 净盈亏 / 本金 %
    }

    /**
     * 本只持仓实际用的买入汇率：优先持仓自己记录的买入时汇率（查行情加入时同步为当时汇率），
     * 旧存档没记录（0）才用设置里的买入汇率。人民币市场返回1。
     */
    public static double effectiveBuyFx(Position p, FeeSettings s) {
        switch (p.market) {
            case US:
            case N_SHARE: return p.buyFx > 0 ? p.buyFx : s.buyFx;
            case HK: return p.buyFx > 0 ? p.buyFx : s.hkBuyFx;
            default: return 1.0;
        }
    }

    private static String trimNum(double v) {
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    /** 买入费用明细。tradeCny 为成交金额（人民币）。 */
    public static List<FeeItem> buyFees(Position p, FeeSettings s, double tradeCny) {
        List<FeeItem> fees = new ArrayList<>();
        switch (p.market) {
            case A_SHARE: {
                double commission = Math.max(tradeCny * s.aCommissionWan / 10000.0, s.aCommissionMin);
                fees.add(new FeeItem(Lang.t("佣金（万", "Commission (per 10k: ") + trimNum(s.aCommissionWan) + Lang.t("，最低¥", ", min ¥")
                        + trimNum(s.aCommissionMin) + Lang.t("）", ")"), commission));
                fees.add(new FeeItem(Lang.t("过户费（万", "Transfer fee (per 10k: ") + trimNum(s.aTransferWan) + Lang.t("）", ")"),
                        tradeCny * s.aTransferWan / 10000.0));
                break;
            }
            case US:
            case N_SHARE:
                fees.add(new FeeItem(Lang.t("佣金 $", "Commission $") + trimNum(s.usCommissionUsd),
                        s.usCommissionUsd * effectiveBuyFx(p, s)));
                break;
            case HK:
                fees.addAll(hkFees(s, tradeCny / effectiveBuyFx(p, s),
                        effectiveBuyFx(p, s)));
                break;
            case GOLD:
                fees.add(new FeeItem(Lang.t("买入点差 ", "Buy spread ") + trimNum(s.goldSpreadPct) + "%",
                        tradeCny * s.goldSpreadPct / 100.0));
                break;
        }
        return fees;
    }

    /** 卖出费用明细。marketValueCny 为市值（人民币）。 */
    public static List<FeeItem> sellFees(Position p, FeeSettings s, double marketValueCny) {
        List<FeeItem> fees = new ArrayList<>();
        switch (p.market) {
            case A_SHARE: {
                double commission = Math.max(marketValueCny * s.aCommissionWan / 10000.0, s.aCommissionMin);
                fees.add(new FeeItem(Lang.t("佣金（万", "Commission (per 10k: ") + trimNum(s.aCommissionWan) + Lang.t("，最低¥", ", min ¥")
                        + trimNum(s.aCommissionMin) + Lang.t("）", ")"), commission));
                fees.add(new FeeItem(Lang.t("印花税（万", "Stamp duty (per 10k: ") + trimNum(s.aStampWan) + Lang.t("）", ")"),
                        marketValueCny * s.aStampWan / 10000.0));
                fees.add(new FeeItem(Lang.t("过户费（万", "Transfer fee (per 10k: ") + trimNum(s.aTransferWan) + Lang.t("）", ")"),
                        marketValueCny * s.aTransferWan / 10000.0));
                break;
            }
            case US:
            case N_SHARE:
                fees.add(new FeeItem(Lang.t("佣金 $", "Commission $") + trimNum(s.usCommissionUsd),
                        s.usCommissionUsd * s.currentFx));
                break;
            case HK:
                fees.addAll(hkFees(s, marketValueCny / s.hkCurrentFx, s.hkCurrentFx));
                break;
            case GOLD:
                fees.add(new FeeItem(Lang.t("卖出点差 ", "Sell spread ") + trimNum(s.goldSpreadPct) + "%",
                        marketValueCny * s.goldSpreadPct / 100.0));
                break;
        }
        return fees;
    }

    /**
     * 港股单边费用（买卖都收）：佣金、印花税、证监会征费、交易费、会财局征费。
     * amountHkd 为成交金额（港币），fx 为港币兑人民币汇率，返回人民币金额。
     * 印花税不足1港币按1港币（向上取整），其余征费计至最接近的仙（0.01港币）。
     */
    static List<FeeItem> hkFees(FeeSettings s, double amountHkd, double fx) {
        List<FeeItem> fees = new ArrayList<>();
        double commission = Math.max(amountHkd * s.hkCommissionPct / 100.0,
                s.hkCommissionMinHkd);
        fees.add(new FeeItem(Lang.t("佣金（", "Commission (") + trimNum(s.hkCommissionPct) + Lang.t("%，最低HK$", "%, min HK$")
                + trimNum(s.hkCommissionMinHkd) + Lang.t("）", ")"), commission * fx));
        double stamp = Math.ceil(amountHkd * s.hkStampPct / 100.0);
        fees.add(new FeeItem(Lang.t("印花税（", "Stamp duty (") + trimNum(s.hkStampPct) + Lang.t("%，买卖都收）", "%, both sides)"),
                stamp * fx));
        fees.add(new FeeItem(Lang.t("证监会征费（", "SFC levy (") + trimNum(s.hkSfcPct) + Lang.t("%）", "%)"),
                roundCent(amountHkd * s.hkSfcPct / 100.0) * fx));
        fees.add(new FeeItem(Lang.t("交易费（", "Trading fee (") + trimNum(s.hkTradingPct) + Lang.t("%）", "%)"),
                roundCent(amountHkd * s.hkTradingPct / 100.0) * fx));
        fees.add(new FeeItem(Lang.t("会财局征费（", "AFRC levy (") + trimNum(s.hkAfrcPct) + Lang.t("%）", "%)"),
                roundCent(amountHkd * s.hkAfrcPct / 100.0) * fx));
        return fees;
    }

    private static double roundCent(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double sum(List<FeeItem> fees) {
        double t = 0;
        for (FeeItem f : fees) t += f.amount;
        return t;
    }

    /** 某价格下的市值（人民币）。 */
    public static double marketValueAt(Position p, FeeSettings s, double price) {
        double v = price * p.quantity;
        if (p.market == Position.Market.US || p.market == Position.Market.N_SHARE) {
            v *= s.currentFx;
        } else if (p.market == Position.Market.HK) {
            v *= s.hkCurrentFx;
        }
        return v;
    }

    /** 某价格下卖出的到手金额（人民币）。 */
    public static double proceedsAt(Position p, FeeSettings s, double price) {
        double mv = marketValueAt(p, s, price);
        return mv - sum(sellFees(p, s, mv));
    }

    public static Result compute(Position p, FeeSettings s) {
        Result r = new Result();
        double trade = p.buyPrice * p.quantity * effectiveBuyFx(p, s);
        r.tradeAmount = trade;
        r.buyFees = buyFees(p, s, trade);
        r.buyFeeTotal = sum(r.buyFees);
        r.principal = trade + r.buyFeeTotal;
        r.marketValue = marketValueAt(p, s, p.currentPrice);
        r.sellFees = sellFees(p, s, r.marketValue);
        r.sellFeeTotal = sum(r.sellFees);
        r.proceeds = r.marketValue - r.sellFeeTotal;
        r.netPnl = r.proceeds - r.principal;
        r.netPct = r.principal > 0 ? r.netPnl / r.principal * 100.0 : 0;
        return r;
    }

    /** 回本价：卖出到手刚好等于本金的价格（二分求解，三种市场通用）。 */
    public static double breakevenPrice(Position p, FeeSettings s) {
        double principal = compute(p, s).principal;
        double lo = 0.0, hi = Math.max(p.buyPrice, p.currentPrice) * 4 + 1;
        for (int i = 0; i < 80; i++) {
            double mid = (lo + hi) / 2;
            if (proceedsAt(p, s, mid) < principal) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    /**
     * 新买入默认用的买入汇率：用户手动改过买入汇率就用手动值，
     * 否则同步为当前刷新到的汇率，避免公式约值与本金口径不一致。
     */
    public static double defaultBuyFx(Position.Market market, FeeSettings s) {
        switch (market) {
            case US:
            case N_SHARE: return s.buyFxManual ? s.buyFx : s.currentFx;
            case HK: return s.hkBuyFxManual ? s.hkBuyFx : s.hkCurrentFx;
            default: return 1.0;
        }
    }

    /** 最低买入（1手/1股/1克）在给定价格下的本金（人民币，含买入费用）。 */
    public static double minBuyPrincipal(Position.Market market, double price, FeeSettings s) {
        return minBuyPrincipal(market, price, s, 100);
    }

    /** 同上，港股按每手股数 lotSize 算1手。 */
    public static double minBuyPrincipal(Position.Market market, double price,
                                         FeeSettings s, int lotSize) {
        Position tmp = new Position("", "", market, Position.Group.LONG,
                price, Position.unitQuantity(market, lotSize));
        tmp.lotSize = lotSize;
        tmp.buyFx = defaultBuyFx(market, s);
        return compute(tmp, s).principal;
    }

    public static class BudgetResult {
        public long units;          // 能买几手/股/克
        public double cost;         // 实际投入本金（人民币）
        public double remaining;    // 还剩（人民币）
        public double shortfall;    // 不够最低买入时差多少（人民币），够则为0
    }

    /** 预算工具：预算（人民币）能买几个最低单位、还剩多少；不够时差多少。 */
    public static BudgetResult budget(Position.Market market, double price,
                                      double budgetCny, FeeSettings s) {
        return budget(market, price, budgetCny, s, 100);
    }

    public static BudgetResult budget(Position.Market market, double price,
                                      double budgetCny, FeeSettings s, int lotSize) {
        BudgetResult b = new BudgetResult();
        double unitPrincipal = minBuyPrincipal(market, price, s, lotSize);
        if (unitPrincipal <= 0 || budgetCny <= 0) {
            b.units = 0;
            b.shortfall = Math.max(0, unitPrincipal - budgetCny);
            b.remaining = Math.max(0, budgetCny);
            return b;
        }
        long units = (long) Math.floor(budgetCny / unitPrincipal);
        // 佣金最低收费使本金不是严格线性，上下微调到刚好买得起的最大单位数
        while (units > 0 && principalForUnits(market, price, units, s, lotSize) > budgetCny) units--;
        while (principalForUnits(market, price, units + 1, s, lotSize) <= budgetCny) units++;
        b.units = units;
        b.cost = units > 0 ? principalForUnits(market, price, units, s, lotSize) : 0;
        b.remaining = budgetCny - b.cost;
        b.shortfall = units == 0 ? unitPrincipal - budgetCny : 0;
        return b;
    }

    public static double principalForUnits(Position.Market market, double price,
                                           long units, FeeSettings s) {
        return principalForUnits(market, price, units, s, 100);
    }

    public static double principalForUnits(Position.Market market, double price,
                                           long units, FeeSettings s, int lotSize) {
        Position tmp = new Position("", "", market, Position.Group.LONG,
                price, units * Position.unitQuantity(market, lotSize));
        tmp.lotSize = lotSize;
        tmp.buyFx = defaultBuyFx(market, s);
        return compute(tmp, s).principal;
    }

    public static class Totals {
        public double principal;
        public double marketValue;
        public double proceeds;
        public double netPnl;
        public double returnPct;
        public int count;
    }

    /** 汇总（只计入非例外的持仓）。 */
    public static Totals totals(List<Position> positions, FeeSettings s) {
        Totals t = new Totals();
        for (Position p : positions) {
            if (p.group == Position.Group.EXCLUDED) continue;
            Result r = compute(p, s);
            t.principal += r.principal;
            t.marketValue += r.marketValue;
            t.proceeds += r.proceeds;
            t.count++;
        }
        t.netPnl = t.proceeds - t.principal;
        t.returnPct = t.principal > 0 ? t.netPnl / t.principal * 100.0 : 0;
        return t;
    }
}
