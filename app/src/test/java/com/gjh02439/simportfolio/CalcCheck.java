package com.gjh02439.simportfolio;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 费用与解析校验（无 JUnit 依赖，直接用 java 运行）：
 *   javac -d /tmp/classes app/src/main/java/com/gjh02439/simportfolio/{Position,FeeSettings,Calc,Rules,TradingCalendar,QuoteClient,Lang,UpdateChecker}.java \
 *         app/src/test/java/com/gjh02439/simportfolio/CalcCheck.java
 *   java -cp /tmp/classes com.gjh02439.simportfolio.CalcCheck
 * 全部使用虚构代码与整数价格的手算算例，验证费用公式本身，不含任何真实持仓数据。
 */
public class CalcCheck {
    private static int failures = 0;

    private static void check(String name, double actual, double expected, double tolerance) {
        boolean ok = Math.abs(actual - expected) <= tolerance;
        System.out.printf("%s %-28s 实际=%.2f 期望≈%.2f%n",
                ok ? "PASS" : "FAIL", name, actual, expected);
        if (!ok) failures++;
    }

    private static void checkTrue(String name, boolean ok) {
        System.out.println((ok ? "PASS " : "FAIL ") + name);
        if (!ok) failures++;
    }

    private static java.util.Calendar shanghai(int y, int mo, int d, int h, int mi) {
        java.util.Calendar c = java.util.Calendar.getInstance(
                java.util.TimeZone.getTimeZone("Asia/Shanghai"));
        c.set(y, mo - 1, d, h, mi, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c;
    }

    private static Position pos(String code, String name, Position.Market m,
                                Position.Group g, double buy, double qty, double cur) {
        Position p = new Position(code, name, m, g, buy, qty);
        p.currentPrice = cur;
        return p;
    }

    public static void main(String[] args) {
        FeeSettings s = new FeeSettings();
        s.buyFx = 7.0;
        s.currentFx = 7.0;

        // A股虚构算例：10元买1手，现价不变。
        // 成交1000，买入费=佣金最低5+过户费0.01，本金1005.01；
        // 卖出费=佣金5+印花税0.50+过户费0.01，到手994.49，净亏10.52。
        Position a = pos("600000", "测试股份", Position.Market.A_SHARE,
                Position.Group.SHORT, 10.00, 100, 10.00);
        Calc.Result ra = Calc.compute(a, s);
        check("A股本金", ra.principal, 1005.01, 0.001);
        check("A股到手", ra.proceeds, 994.49, 0.001);
        check("A股净盈亏", ra.netPnl, -10.52, 0.001);

        // A股涨10%：市值1100，卖出费=5+0.55+0.011，到手1094.439，净赚89.429。
        a.currentPrice = 11.00;
        check("A股涨10%净盈亏", Calc.compute(a, s).netPnl, 89.429, 0.001);
        a.currentPrice = 10.00;

        // 美股虚构算例：$100买1股，汇率7.0，现价不变。
        // 成交¥700，买卖佣金各$1=¥7，本金707，到手693，净亏14。
        Position us = pos("ABCD", "测试公司", Position.Market.US,
                Position.Group.LONG, 100.00, 1, 100.00);
        Calc.Result rus = Calc.compute(us, s);
        check("美股本金", rus.principal, 707.00, 0.001);
        check("美股净盈亏", rus.netPnl, -14.00, 0.001);

        // 汇率变动：当前汇率升到7.2，市值¥720，卖出佣金¥7.2，到手712.8，净赚5.8。
        FeeSettings s2 = new FeeSettings();
        s2.buyFx = 7.0;
        s2.currentFx = 7.2;
        check("美股汇率变动净盈亏", Calc.compute(us, s2).netPnl, 5.80, 0.001);

        // 黄金虚构算例：600元/克买1克，买卖点差各0.3%=1.8，本金601.8，到手598.2。
        Position gold = pos("AU9999", "黄金9999", Position.Market.GOLD,
                Position.Group.LONG, 600.00, 1, 600.00);
        Calc.Result rg = Calc.compute(gold, s);
        check("黄金本金", rg.principal, 601.80, 0.001);
        check("黄金净盈亏", rg.netPnl, -3.60, 0.001);

        // N股虚构算例：规矩同美股，$100买1股汇率7.0，本金707，净亏14。
        Position nShare = pos("ABCD", "测试中概", Position.Market.N_SHARE,
                Position.Group.LONG, 100.00, 1, 100.00);
        check("N股本金", Calc.compute(nShare, s).principal, 707.00, 0.001);
        check("N股净盈亏", Calc.compute(nShare, s).netPnl, -14.00, 0.001);
        check("N股最低买入本金", Calc.minBuyPrincipal(
                Position.Market.N_SHARE, 100.00, s), 707.00, 0.001);

        // 港股虚构算例：HK$10、每手500股买1手，港币汇率买入/当前都0.9，现价不变。
        // 成交HK$5000=¥4500；单边费用港币：佣金max(12.5,100)=100、印花税ceil(5)=5、
        // 证监会征费0.135→0.14、交易费0.2825→0.28、会财局征费0.0075→0.01，
        // 合计HK$105.43=¥94.887；本金4594.887，到手4405.113，净亏189.774。
        FeeSettings hs = new FeeSettings();
        hs.hkBuyFx = 0.9;
        hs.hkCurrentFx = 0.9;
        Position hk = pos("00000", "测试港股", Position.Market.HK,
                Position.Group.SHORT, 10.00, 500, 10.00);
        hk.lotSize = 500;
        Calc.Result rhk = Calc.compute(hk, hs);
        check("港股成交折人民币", rhk.tradeAmount, 4500.00, 0.001);
        check("港股买入费用", rhk.buyFeeTotal, 94.887, 0.001);
        check("港股本金", rhk.principal, 4594.887, 0.001);
        check("港股到手", rhk.proceeds, 4405.113, 0.001);
        check("港股净盈亏", rhk.netPnl, -189.774, 0.001);
        checkTrue("港股费用五项", rhk.buyFees.size() == 5 && rhk.sellFees.size() == 5);
        // 港股涨10%：市值HK$5500=¥4950，单边费用：佣金100、印花税ceil(5.5)=6、
        // 证监会0.1485→0.15、交易费0.31075→0.31、会财局0.00825→0.01，
        // 合计HK$106.47=¥95.823，到手4854.177，净赚259.29。
        hk.currentPrice = 11.00;
        check("港股涨10%净盈亏", Calc.compute(hk, hs).netPnl, 259.29, 0.001);
        hk.currentPrice = 10.00;
        // 港股最低买入与预算（每手500股）
        check("港股最低买入本金", Calc.minBuyPrincipal(
                Position.Market.HK, 10.00, hs, 500), 4594.887, 0.001);
        Calc.BudgetResult hb5000 = Calc.budget(Position.Market.HK, 10.00, 5000, hs, 500);
        checkTrue("5000元买港股1手", hb5000.units == 1);
        check("5000元买港股剩余", hb5000.remaining, 405.113, 0.001);
        Calc.BudgetResult hb4000 = Calc.budget(Position.Market.HK, 10.00, 4000, hs, 500);
        checkTrue("4000元不够港股1手", hb4000.units == 0);
        check("4000元买港股差额", hb4000.shortfall, 594.887, 0.001);
        // 港股印花税不足1港币按1港币：HK$1、每手100股，成交HK$100，
        // 印花税ceil(0.1)=1港币，佣金最低100港币。
        Position hkCheap = pos("00000", "测试港股", Position.Market.HK,
                Position.Group.SHORT, 1.00, 100, 1.00);
        hkCheap.lotSize = 100;
        // 买入费用港币=佣金100+印花税1+证监会0.0027→0.00+交易费0.00565→0.01
        // +会财局0.00015→0.00=101.01，折人民币90.909
        check("港股低价印花税进位", Calc.compute(hkCheap, hs).buyFeeTotal, 90.909, 0.001);
        // 港股回本价卖出不亏
        double hkBe = Calc.breakevenPrice(hk, hs);
        checkTrue("港股回本价卖出不亏",
                Math.abs(Calc.proceedsAt(hk, hs, hkBe) - rhk.principal) < 0.01);

        // 汇总与例外：例外持仓不计入。
        Position excluded = pos("688000", "测试科创", Position.Market.A_SHARE,
                Position.Group.EXCLUDED, 50.00, 100, 55.00);
        List<Position> list = new ArrayList<>();
        list.add(a);
        list.add(us);
        list.add(gold);
        list.add(excluded);
        Calc.Totals t = Calc.totals(list, s);
        check("计入只数", t.count, 3, 0);
        check("总本金", t.principal, 2313.81, 0.001);
        check("全卖到手", t.proceeds, 2285.69, 0.001);
        check("总净盈亏", t.netPnl, -28.12, 0.001);
        // 例外单只：成交5000，买入费5.05，本金5005.05；市值5500，
        // 卖出费=5+2.75+0.055，到手5492.195，净赚487.145。
        check("例外单只净盈亏", Calc.compute(excluded, s).netPnl, 487.145, 0.001);

        // 空仓汇总为0（首次打开空仓起步）。
        Calc.Totals empty = Calc.totals(new ArrayList<Position>(), s);
        checkTrue("空仓汇总为0", empty.count == 0 && empty.principal == 0
                && empty.proceeds == 0 && empty.netPnl == 0);

        // 最低买入与预算：A股5元一手，成交500，买入费5.005，本金505.005。
        check("A股最低买入本金", Calc.minBuyPrincipal(
                Position.Market.A_SHARE, 5.00, s), 505.005, 0.001);
        Calc.BudgetResult b500 = Calc.budget(Position.Market.A_SHARE, 5.00, 500, s);
        checkTrue("500元不够一手", b500.units == 0);
        check("500元差额", b500.shortfall, 5.005, 0.001);
        Calc.BudgetResult b600 = Calc.budget(Position.Market.A_SHARE, 5.00, 600, s);
        checkTrue("600元买1手", b600.units == 1);
        check("600元剩余", b600.remaining, 94.995, 0.001);
        // 买2手成交1000，本金1005.01，预算1100还剩94.99。
        Calc.BudgetResult b1100 = Calc.budget(Position.Market.A_SHARE, 5.00, 1100, s);
        checkTrue("1100元买2手", b1100.units == 2);
        check("1100元剩余", b1100.remaining, 94.99, 0.001);
        // 美股最低买入：$100一股含佣金折人民币707，预算1000能买1股。
        check("美股最低买入本金", Calc.minBuyPrincipal(
                Position.Market.US, 100.00, s), 707.00, 0.001);
        checkTrue("1000元买美股1股",
                Calc.budget(Position.Market.US, 100.00, 1000, s).units == 1);
        // 黄金最低买入：600元一克含点差601.8。
        check("黄金最低买入本金", Calc.minBuyPrincipal(
                Position.Market.GOLD, 600.00, s), 601.80, 0.001);

        // 回本价：2元一手成交200，本金205.002，费用占比高，回本价约2.10。
        Position low = pos("600000", "测试股份", Position.Market.A_SHARE,
                Position.Group.SHORT, 2.00, 100, 2.00);
        double be = Calc.breakevenPrice(low, s);
        check("低价股回本价", be, 2.10, 0.01);
        checkTrue("回本价卖出不亏",
                Math.abs(Calc.proceedsAt(low, s, be) - Calc.compute(low, s).principal) < 0.01);

        // 涨跌停（虚构代码段）
        check("主板涨停价", Rules.limitUpPrice("600000", 10.00), 11.00, 0.001);
        check("科创板涨停价", Rules.limitUpPrice("688000", 50.00), 60.00, 0.001);
        check("创业板跌停价", Rules.limitDownPrice("300000", 100.00), 80.00, 0.001);
        check("北交所涨停价", Rules.limitUpPrice("830000", 10.00), 13.00, 0.001);

        // 代码识别
        checkTrue("600000=A股", Position.detectMarket("600000") == Position.Market.A_SHARE);
        checkTrue("ABCD=美股", Position.detectMarket("abcd") == Position.Market.US);
        checkTrue("AU9999=黄金", Position.detectMarket("AU9999") == Position.Market.GOLD);
        checkTrue("乱码识别不了", Position.detectMarket("??") == null);
        checkTrue("00700=港股", Position.detectMarket("00700") == Position.Market.HK);
        checkTrue("hk00700=港股", Position.detectMarket("hk00700") == Position.Market.HK);
        checkTrue("510300=A股ETF", Position.detectMarket("510300") == Position.Market.A_SHARE);
        checkTrue("港股代码补0", "00700".equals(
                Position.normalizeCode("700", Position.Market.HK)));
        checkTrue("港股hk前缀去掉", "00700".equals(
                Position.normalizeCode("hk00700", Position.Market.HK)));
        checkTrue("选港股填6位不合法",
                !Position.isValidCode("600000", Position.Market.HK));
        checkTrue("选N股填字母合法",
                Position.isValidCode("ABCD", Position.Market.N_SHARE));
        checkTrue("选A股填字母不合法",
                !Position.isValidCode("ABCD", Position.Market.A_SHARE));

        // 交易时段判断（北京时间）：2026-01-05 是周一，2026-01-03 是周六
        checkTrue("周一10:00交易中", Rules.aShareStatus(
                shanghai(2026, 1, 5, 10, 0)) == Rules.AShareStatus.TRADING);
        checkTrue("周一9:20集合竞价", Rules.aShareStatus(
                shanghai(2026, 1, 5, 9, 20)) == Rules.AShareStatus.AUCTION);
        checkTrue("周一9:27等待开盘", Rules.aShareStatus(
                shanghai(2026, 1, 5, 9, 27)) == Rules.AShareStatus.PRE_OPEN);
        checkTrue("周一12:00午间休市", Rules.aShareStatus(
                shanghai(2026, 1, 5, 12, 0)) == Rules.AShareStatus.LUNCH);
        checkTrue("周一14:00交易中", Rules.aShareStatus(
                shanghai(2026, 1, 5, 14, 0)) == Rules.AShareStatus.TRADING);
        checkTrue("周一15:30已收盘", Rules.aShareStatus(
                shanghai(2026, 1, 5, 15, 30)) == Rules.AShareStatus.CLOSED);
        checkTrue("周一9:00未开盘", Rules.aShareStatus(
                shanghai(2026, 1, 5, 9, 0)) == Rules.AShareStatus.CLOSED);
        checkTrue("周六10:00周末休市", Rules.aShareStatus(
                shanghai(2026, 1, 3, 10, 0)) == Rules.AShareStatus.WEEKEND);
        checkTrue("状态行含交易中",
                Rules.aShareStatusLine(shanghai(2026, 1, 5, 10, 0))
                        .contains("交易中"));

        // 港股交易时段（北京时间）：2026-01-05 周一
        checkTrue("港股周一9:10竞价", Rules.hkStatus(
                shanghai(2026, 1, 5, 9, 10)) == Rules.HkStatus.AUCTION);
        checkTrue("港股周一10:00交易中", Rules.hkStatus(
                shanghai(2026, 1, 5, 10, 0)) == Rules.HkStatus.TRADING);
        checkTrue("港股周一12:30午间休市", Rules.hkStatus(
                shanghai(2026, 1, 5, 12, 30)) == Rules.HkStatus.LUNCH);
        checkTrue("港股周一15:30交易中", Rules.hkStatus(
                shanghai(2026, 1, 5, 15, 30)) == Rules.HkStatus.TRADING);
        checkTrue("港股周一16:30已收盘", Rules.hkStatus(
                shanghai(2026, 1, 5, 16, 30)) == Rules.HkStatus.CLOSED);
        checkTrue("港股周六周末休市", Rules.hkStatus(
                shanghai(2026, 1, 3, 10, 0)) == Rules.HkStatus.WEEKEND);

        // 买入资格（虚构代码段）
        checkTrue("主板无需权限", !Rules.needsPermission("600000")
                && !Rules.needsPermission("000001"));
        checkTrue("创业板需权限", Rules.needsPermission("300000"));
        checkTrue("科创板需权限", Rules.needsPermission("688000"));
        checkTrue("北交所需权限", Rules.needsPermission("830000"));
        checkTrue("科创板提示含买不了",
                Rules.qualificationNote("688000").contains("买不了"));
        checkTrue("主板提示新手可买",
                Rules.qualificationNote("600000").contains("新手"));

        // 涨跌停触及与高开/低开
        checkTrue("触及涨停", Rules.isAtLimitUp("600000", 10.00, 11.00));
        checkTrue("未触及涨停", !Rules.isAtLimitUp("600000", 10.00, 10.90));
        checkTrue("触及跌停", Rules.isAtLimitDown("600000", 10.00, 9.00));
        checkTrue("未触及跌停", !Rules.isAtLimitDown("600000", 10.00, 9.10));
        checkTrue("高开标注", Rules.openLabel(10.10, 10.00).startsWith("高开"));
        checkTrue("低开标注", Rules.openLabel(9.90, 10.00).startsWith("低开"));
        checkTrue("平开标注", Rules.openLabel(10.00, 10.00).equals("平开"));
        checkTrue("无今开不标注", Rules.openLabel(0, 10.00).isEmpty());

        // 新浪行情解析（虚构样本，字段位置与真实接口一致）
        StringBuilder aFields = new StringBuilder(
                "测试股份,10.100,10.000,10.500,10.600,10.050");
        for (int i = 6; i < 30; i++) aFields.append(",0");
        aFields.append(",2026-01-05,10:00:00,00,");
        StringBuilder usFields = new StringBuilder(
                "测试公司,100.0000,1.00,2026-01-05 10:00:00");
        for (int i = 4; i < 25; i++) usFields.append(",0");
        usFields.append(",Jan 02 04:00PM EST,99.0000,0,0,2026");
        // 港股虚构样本：英文名,中文名,今开,昨收,最高,最低,现价,涨跌额,涨跌幅%,...日期,时间
        StringBuilder hkFields = new StringBuilder(
                "TEST,测试港股,10.100,10.000,10.600,10.050,10.500,0.500,5.000");
        for (int i = 9; i < 17; i++) hkFields.append(",0");
        hkFields.append(",2026/01/05,10:00:00,100|0");
        String sample =
                "var hq_str_rt_hk00000=\"" + hkFields + "\";\n"
                + "var hq_str_fx_shkdcny=\"10:00:00,0.8540,0.8550,0,0,0,0,0,0.8545,"
                + "0,0,0,0,0,0,0,0,2026-01-05\";\n"
                + "var hq_str_sh600000=\"" + aFields + "\";\n"
                + "var hq_str_gb_abcd=\"" + usFields + "\";\n"
                + "var hq_str_gds_AU9999=\"600.00,0,598.00,0,0,0,10:00:00,"
                + "0,0,0,0,0,2026-01-05,沪金99\";\n"
                + "var hq_str_fx_susdcny=\"10:00:00,7.1200,7.1240,0,0,0,0,0,7.1234,"
                + "0,0,0,0,0,0,0,0,2026-01-05\";\n";
        Map<String, QuoteClient.Quote> q = QuoteClient.parseSinaQuotes(sample);
        check("解析A股现价", q.get("sh600000").price, 10.50, 0.001);
        check("解析A股昨收", q.get("sh600000").prevClose, 10.00, 0.001);
        check("解析A股今开", q.get("sh600000").open, 10.10, 0.001);
        check("解析A股最高", q.get("sh600000").high, 10.60, 0.001);
        check("解析A股最低", q.get("sh600000").low, 10.05, 0.001);
        checkTrue("解析A股日期", "2026-01-05".equals(q.get("sh600000").date));
        check("解析美股现价", q.get("gb_abcd").price, 100.00, 0.001);
        checkTrue("解析美股日期", "2026-01-02".equals(q.get("gb_abcd").date));
        check("解析黄金现价", q.get("gds_AU9999").price, 600.00, 0.001);
        check("解析汇率", q.get("fx_susdcny").price, 7.1234, 0.0001);
        check("解析港股现价", q.get("rt_hk00000").price, 10.50, 0.001);
        check("解析港股昨收", q.get("rt_hk00000").prevClose, 10.00, 0.001);
        check("解析港股今开", q.get("rt_hk00000").open, 10.10, 0.001);
        check("解析港股最高", q.get("rt_hk00000").high, 10.60, 0.001);
        check("解析港股最低", q.get("rt_hk00000").low, 10.05, 0.001);
        checkTrue("解析港股名称", "测试港股".equals(q.get("rt_hk00000").name));
        checkTrue("解析港股日期", "2026-01-05".equals(q.get("rt_hk00000").date));
        check("解析港币汇率", q.get("fx_shkdcny").price, 0.8545, 0.0001);

        // 腾讯港股K线解析（虚构样本：日期,开,收,高,低）
        String tencentSample = "{\"data\":{\"hk00000\":{\"qfqday\":"
                + "[[\"2026-01-02\",\"9.900\",\"10.000\",\"10.100\",\"9.800\",\"1000\"],"
                + "[\"2026-01-05\",\"10.100\",\"10.500\",\"10.600\",\"10.050\",\"2000\"]]}}}";
        java.util.List<QuoteClient.DayBar> hkBars =
                QuoteClient.parseTencentHkBars(tencentSample, 20);
        checkTrue("腾讯港股K线两根", hkBars.size() == 2);
        check("腾讯港股K线收盘", hkBars.get(1).close, 10.50, 0.001);
        check("腾讯港股K线最高", hkBars.get(1).high, 10.60, 0.001);

        // ---- 交易日历（2026-2027 内置） ----
        // A股春节休市：2026-02-17 周二 10:00 节假日休市，下一开盘 2月24日（周二）
        TradingCalendar.Status spring = TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2026, 2, 17, 10, 0).getTimeInMillis());
        checkTrue("A股春节休市", spring.phase == TradingCalendar.Phase.HOLIDAY
                && "春节".equals(spring.holidayName));
        checkTrue("春节下一开盘2月24日", spring.nextOpen != null
                && spring.nextOpen.get(java.util.Calendar.MONTH) == 1
                && spring.nextOpen.get(java.util.Calendar.DAY_OF_MONTH) == 24);
        checkTrue("春节状态行含下一开盘",
                TradingCalendar.statusLine(Position.Market.A_SHARE,
                        shanghai(2026, 2, 17, 10, 0).getTimeInMillis())
                        .contains("下一开盘：2月24日（周二）"));
        // 调休上班的周六股市仍休市：2026-02-14 周六
        checkTrue("调休周六仍休市", TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2026, 2, 14, 10, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.WEEKEND);
        // 国庆休市与节后开盘：2026-10-01 休市，下一开盘 10月8日
        TradingCalendar.Status nat = TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2026, 10, 1, 10, 0).getTimeInMillis());
        checkTrue("A股国庆休市", nat.phase == TradingCalendar.Phase.HOLIDAY
                && "国庆节".equals(nat.holidayName)
                && nat.nextOpen.get(java.util.Calendar.DAY_OF_MONTH) == 8);
        // 2027 春节：2月5日（周五）休市，节前最后交易日2月4日的下一交易日是2月15日
        checkTrue("2027春节休市", TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2027, 2, 5, 10, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.HOLIDAY);
        java.util.Calendar afterSpring27 = TradingCalendar.nextTradingDay(
                Position.Market.A_SHARE, shanghai(2027, 2, 4, 0, 0));
        checkTrue("2027节后首日2月15日",
                afterSpring27.get(java.util.Calendar.MONTH) == 1
                        && afterSpring27.get(java.util.Calendar.DAY_OF_MONTH) == 15);
        // 集合竞价可挂单、午休不可
        checkTrue("集合竞价可下单", TradingCalendar.canOrderNow(
                Position.Market.A_SHARE, shanghai(2026, 1, 5, 9, 20).getTimeInMillis()));
        checkTrue("午休不可下单", !TradingCalendar.canOrderNow(
                Position.Market.A_SHARE, shanghai(2026, 1, 5, 12, 0).getTimeInMillis()));
        // T+1 可卖日：周五买入→下周一；春节前买入→节后首日；国庆前买入→节后首日
        checkTrue("T+1周五到周一", "12月14日（周一）".equals(
                TradingCalendar.dateLabel(TradingCalendar.tPlus1SellDate("2026-12-11"))));
        checkTrue("T+1春节前到节后", "2月24日（周二）".equals(
                TradingCalendar.dateLabel(TradingCalendar.tPlus1SellDate("2026-02-13"))));
        checkTrue("T+1国庆前到节后", "10月8日（周四）".equals(
                TradingCalendar.dateLabel(TradingCalendar.tPlus1SellDate("2026-09-30"))));
        // 黄金9999近似用A股日历
        checkTrue("黄金春节休市", TradingCalendar.status(
                Position.Market.GOLD, shanghai(2026, 2, 17, 10, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.HOLIDAY);
        // 港股半日市：2026-12-24 平安夜上午交易、下午已收盘
        TradingCalendar.Status hkHalfAm = TradingCalendar.status(
                Position.Market.HK, shanghai(2026, 12, 24, 10, 0).getTimeInMillis());
        checkTrue("港股平安夜上午交易", hkHalfAm.phase == TradingCalendar.Phase.TRADING
                && hkHalfAm.earlyCloseToday);
        checkTrue("港股平安夜下午收盘", TradingCalendar.status(
                Position.Market.HK, shanghai(2026, 12, 24, 13, 30).getTimeInMillis())
                .phase == TradingCalendar.Phase.CLOSED);
        // 港股公众假期：2026-04-06 清明翌日、04-07 复活节星期一翌日，下一开盘4月8日
        TradingCalendar.Status hkHol = TradingCalendar.status(
                Position.Market.HK, shanghai(2026, 4, 6, 10, 0).getTimeInMillis());
        checkTrue("港股清明翌日休市", hkHol.phase == TradingCalendar.Phase.HOLIDAY
                && hkHol.nextOpen.get(java.util.Calendar.DAY_OF_MONTH) == 8);
        checkTrue("港股2027农历新年休市", TradingCalendar.status(
                Position.Market.HK, shanghai(2027, 2, 8, 10, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.HOLIDAY);
        // 美股夏令时：2026-07-01 周三，北京时间21:45=美东09:45交易中，21:00未开盘
        checkTrue("美股夏令时21:45交易中", TradingCalendar.status(
                Position.Market.US, shanghai(2026, 7, 1, 21, 45).getTimeInMillis())
                .phase == TradingCalendar.Phase.TRADING);
        checkTrue("美股夏令时21:00未开盘", TradingCalendar.status(
                Position.Market.US, shanghai(2026, 7, 1, 21, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.CLOSED);
        // 美股冬令时：2026-12-14 周一，北京时间22:45=美东09:45交易中，21:45未开盘
        checkTrue("美股冬令时22:45交易中", TradingCalendar.status(
                Position.Market.US, shanghai(2026, 12, 14, 22, 45).getTimeInMillis())
                .phase == TradingCalendar.Phase.TRADING);
        checkTrue("美股冬令时21:45未开盘", TradingCalendar.status(
                Position.Market.N_SHARE, shanghai(2026, 12, 14, 21, 45).getTimeInMillis())
                .phase == TradingCalendar.Phase.CLOSED);
        // 美股感恩节休市与次日提前收盘（美东13:00收市=北京时间次日02:00）
        TradingCalendar.Status thanks = TradingCalendar.status(
                Position.Market.US, shanghai(2026, 11, 26, 23, 0).getTimeInMillis());
        checkTrue("美股感恩节休市", thanks.phase == TradingCalendar.Phase.HOLIDAY
                && "感恩节".equals(thanks.holidayName));
        checkTrue("美股感恩节次日上午交易", TradingCalendar.status(
                Position.Market.US, shanghai(2026, 11, 28, 1, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.TRADING);
        checkTrue("美股提前收盘后已收盘", TradingCalendar.status(
                Position.Market.US, shanghai(2026, 11, 28, 2, 30).getTimeInMillis())
                .phase == TradingCalendar.Phase.CLOSED);
        // 美股周末下一开盘注北京时间：北京周六中午→下周一22:30（冬令时）
        checkTrue("美股下一开盘注北京时间",
                TradingCalendar.statusLine(Position.Market.US,
                        shanghai(2026, 12, 12, 12, 0).getTimeInMillis())
                        .contains("12月14日（周一）北京时间22:30 / 美东时间09:30（冬令时）"));
        // 覆盖年份外回退周一至五并注明
        checkTrue("2028年未覆盖注明",
                TradingCalendar.statusLine(Position.Market.A_SHARE,
                        shanghai(2028, 1, 3, 10, 0).getTimeInMillis())
                        .contains("日历未覆盖该年份"));
        checkTrue("2028年周一按交易中", TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2028, 1, 3, 10, 0).getTimeInMillis())
                .phase == TradingCalendar.Phase.TRADING);
        // 黄金数量直填算例：2克×600元/克+0.3%点差，本金1203.60
        Position gold2 = pos("AU9999", "黄金9999", Position.Market.GOLD,
                Position.Group.LONG, 600.00, 2, 600.00);
        check("黄金2克本金", Calc.compute(gold2, s).principal, 1203.60, 0.001);
        Position gold25 = pos("AU9999", "黄金9999", Position.Market.GOLD,
                Position.Group.LONG, 600.00, 2.5, 600.00);
        check("黄金2.5克本金", Calc.compute(gold25, s).principal, 1504.50, 0.001);


        // ---- 双时区开盘时刻（用户截图：周一19:45美股还没开盘） ----
        TradingCalendar.Status usBefore = TradingCalendar.status(
                Position.Market.US, shanghai(2026, 12, 14, 19, 45).getTimeInMillis());
        checkTrue("美股周一19:45未开盘", usBefore.phase == TradingCalendar.Phase.CLOSED
                && usBefore.beforeOpen);
        checkTrue("美股下一开盘双时区冬令时",
                "12月14日（周一）北京时间22:30 / 美东时间09:30（冬令时）"
                        .equals(TradingCalendar.nextOpenLabel(usBefore)));
        checkTrue("美股未开盘文案今晚",
                TradingCalendar.notOpenMessage(usBefore)
                        .contains("今晚还没开盘：北京时间22:30 / 美东时间09:30（冬令时）"));
        checkTrue("美股状态行未开盘今晚",
                TradingCalendar.statusLine(Position.Market.US,
                        shanghai(2026, 12, 14, 19, 45).getTimeInMillis())
                        .contains("未开盘（北京时间今晚22:30开盘）"));
        // 夏令时：2026-07-01 周三北京20:00未开盘，21:30/美东09:30
        TradingCalendar.Status usSummer = TradingCalendar.status(
                Position.Market.US, shanghai(2026, 7, 1, 20, 0).getTimeInMillis());
        checkTrue("美股下一开盘双时区夏令时",
                "7月1日（周三）北京时间21:30 / 美东时间09:30（夏令时）"
                        .equals(TradingCalendar.nextOpenLabel(usSummer)));
        // A股午休与未开盘文案
        TradingCalendar.Status aLunch = TradingCalendar.status(
                Position.Market.A_SHARE, shanghai(2026, 12, 14, 12, 0).getTimeInMillis());
        checkTrue("A股午休13点继续",
                TradingCalendar.nextOpenLabel(aLunch).contains("今天13:00继续交易"));
        checkTrue("A股未开盘集合竞价文案",
                TradingCalendar.notOpenMessage(TradingCalendar.status(
                        Position.Market.A_SHARE,
                        shanghai(2026, 12, 14, 9, 0).getTimeInMillis()))
                        .contains("9:15-9:25集合竞价可挂单、9:30正式开盘"));
        // A股已收盘下一开盘带时刻；港股注明香港时间与北京时间相同
        checkTrue("A股下一开盘带北京时间",
                TradingCalendar.nextOpenLabel(TradingCalendar.status(
                        Position.Market.A_SHARE,
                        shanghai(2026, 12, 14, 19, 45).getTimeInMillis()))
                        .equals("12月15日（周二）北京时间09:30"));
        checkTrue("港股下一开盘注时区相同",
                TradingCalendar.nextOpenLabel(TradingCalendar.status(
                        Position.Market.HK,
                        shanghai(2026, 12, 14, 19, 45).getTimeInMillis()))
                        .equals("12月15日（周二）香港时间09:30（与北京时间相同）"));

        // ---- 汇率口径勾稽（截图算例：$127.53买2股） ----
        // 未手动改买入汇率：默认买入汇率同步当前汇率6.6926，
        // 本金=2×127.53×6.6926+佣金$1×6.6926，与公式约值同口径。
        FeeSettings fxSync = new FeeSettings();
        fxSync.buyFx = 7.0;        // 占位旧值
        fxSync.currentFx = 6.6926; // 查行情刷新到的当前汇率
        check("默认买入汇率同步当前汇率",
                Calc.defaultBuyFx(Position.Market.US, fxSync), 6.6926, 0.0001);
        Position us2 = pos("ABCD", "测试公司", Position.Market.US,
                Position.Group.LONG, 127.53, 2, 127.53);
        us2.buyFx = Calc.defaultBuyFx(Position.Market.US, fxSync);
        Calc.Result rFx = Calc.compute(us2, fxSync);
        check("截图算例成交金额勾稽", rFx.tradeAmount,
                2 * 127.53 * 6.6926, 0.001);
        check("截图算例本金勾稽", rFx.principal,
                2 * 127.53 * 6.6926 + 6.6926, 0.001);
        checkTrue("截图算例公式加得平",
                Math.abs(rFx.tradeAmount + rFx.buyFeeTotal - rFx.principal) < 0.001);
        // 手动改过买入汇率：尊重手动值7.0，本金=2×127.53×7+7=1792.42，
        // 市值仍按当前汇率6.6926。
        FeeSettings fxManual = new FeeSettings();
        fxManual.buyFx = 7.0;
        fxManual.buyFxManual = true;
        fxManual.currentFx = 6.6926;
        check("手动买入汇率不被同步",
                Calc.defaultBuyFx(Position.Market.US, fxManual), 7.0, 0.0001);
        Position us2m = pos("ABCD", "测试公司", Position.Market.US,
                Position.Group.LONG, 127.53, 2, 127.53);
        us2m.buyFx = Calc.defaultBuyFx(Position.Market.US, fxManual);
        check("手动汇率本金", Calc.compute(us2m, fxManual).principal, 1792.42, 0.001);
        check("手动汇率市值按当前汇率", Calc.compute(us2m, fxManual).marketValue,
                2 * 127.53 * 6.6926, 0.001);
        // 持仓自带买入汇率优先于设置：旧持仓本金不被新汇率改动
        FeeSettings fxLater = new FeeSettings();
        fxLater.buyFx = 6.6926;
        fxLater.currentFx = 6.6926;
        check("旧持仓买入汇率定格", Calc.compute(us2m, fxLater).principal, 1792.42, 0.001);
        // 港股同理：未手动时默认买入汇率同步港币当前汇率
        FeeSettings hkSync = new FeeSettings();
        hkSync.hkBuyFx = 0.85;
        hkSync.hkCurrentFx = 0.8545;
        check("港股默认买入汇率同步",
                Calc.defaultBuyFx(Position.Market.HK, hkSync), 0.8545, 0.0001);
        hkSync.hkBuyFxManual = true;
        check("港股手动买入汇率不被同步",
                Calc.defaultBuyFx(Position.Market.HK, hkSync), 0.85, 0.0001);


        // ---- 检查更新：版本比较与 Release 解析 ----
        checkTrue("版本 v0.10.0 > v0.9.0",
                UpdateChecker.compareVersions("v0.10.0", "0.9.0") > 0);
        checkTrue("版本 v0.5.0 == 0.5.0",
                UpdateChecker.compareVersions("v0.5.0", "0.5.0") == 0);
        checkTrue("版本 v0.4.1 < 0.5.0",
                UpdateChecker.compareVersions("v0.4.1", "0.5.0") < 0);
        checkTrue("版本多段 v1.0.1 > v1.0",
                UpdateChecker.isNewer("v1.0.1", "1.0"));
        UpdateChecker.Release rel = UpdateChecker.parseRelease(
                "{\"tag_name\": \"v0.5.0\", \"html_url\": \"https://example.invalid/r\"}");
        checkTrue("Release 解析 tag/url",
                rel != null && "v0.5.0".equals(rel.tag)
                        && "https://example.invalid/r".equals(rel.htmlUrl));
        checkTrue("Release 解析失败返回 null",
                UpdateChecker.parseRelease("{}") == null);

        // ---- 英文文案抽查（切英文后恢复中文） ----
        Lang.setEnglish(true);
        checkTrue("英文市场标签", "A-shares".equals(Position.marketLabel(Position.Market.A_SHARE)));
        checkTrue("英文分组标签", "Long-term".equals(
                pos("600000", "x", Position.Market.A_SHARE,
                        Position.Group.LONG, 10, 100, 10).groupLabel()));
        checkTrue("英文节日名", "Spring Festival".equals(Lang.holiday("春节")));
        checkTrue("英文日期标签",
                TradingCalendar.dateLabel(shanghai(2026, 12, 14, 9, 30))
                        .equals("Dec 14 (Mon)"));
        checkTrue("英文状态行含 Next open",
                TradingCalendar.statusLine(Position.Market.US,
                        shanghai(2026, 12, 14, 19, 45).getTimeInMillis())
                        .contains("Next open:"));
        Lang.setEnglish(false);
        checkTrue("切回中文标签", "A股".equals(Position.marketLabel(Position.Market.A_SHARE)));

        System.out.println(failures == 0 ? "\n全部校验通过" : "\n有 " + failures + " 项失败");
        if (failures > 0) System.exit(1);
    }
}
