package com.gjh02439.simportfolio;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 「模拟规则说明」页：把模拟里具体有哪些规则条条列清。 */
public class RulesActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Lang.init(Store.loadLanguage(this));
        FeeSettings s = Store.loadSettings(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24));
        scroll.addView(root);

        TextView title = Ui.text(this, Lang.t("模拟规则说明", "Simulation rules"), 20, Ui.TEXT, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
        root.addView(title);
        TextView sub = Ui.text(this, Lang.t("这个APP尽量按真实交易规则模拟，下面是具体有哪些。", "This app simulates real trading rules as closely as possible. Here is what is included."),
                12, Ui.MUTED, false);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(sub);

        root.addView(section(Lang.t("最低买入单位", "Minimum buy units"),
                Lang.t("· A股：最低 1 手 = 100 股，没有碎股买入。", "· A-shares: minimum 1 lot = 100 shares, no fractional shares. ")
                        + Lang.t("A股ETF（如510300这类代码）也可按A股方式添加。\n", "A-share ETFs (e.g. 510300) can be added as A-shares.\n")
                        + Lang.t("· 港股：最低 1 手，但每手股数因股票而异（100/200/500/1000股都有），", "· HK: minimum 1 lot, but shares per lot vary by stock (100/200/500/1000). ")
                        + Lang.t("行情接口查不到每手股数，添加时请核对后填写，填错金额会算错。\n", "Lot size cannot be fetched; verify and enter it, or amounts will be wrong.\n")
                        + Lang.t("· 美股/N股：按整股模拟，最低 1 股（部分券商支持碎股，本APP未纳入）。\n", "· US/N-shares: whole shares, minimum 1 share (fractional shares not included).\n")
                        + Lang.t("· 黄金9999：最低 1 克。\n", "· Gold AU9999: minimum 1 gram.\n")
                        + Lang.t("添加股票时会先告诉你最低买入要多少钱、涨多少才回本；", "When adding, the app first shows the minimum-buy cost and breakeven rise; ")
                        + Lang.t("点「查询最低买入价」可一键查价并自动填好。", "tap “Check minimum buy” to fetch the price and auto-fill.")));
        root.addView(section(Lang.t("费用（可在首页「费率/汇率设置」里改）", "Fees (editable in Settings → Fees / FX)"),
                Lang.t("· A股佣金：万", "· A-share commission: per 10k ") + Rules.trim(s.aCommissionWan) + Lang.t("，最低 ¥", ", min ¥")
                        + Rules.trim(s.aCommissionMin) + Lang.t("，买卖都收。\n", ", both sides.\n")
                        + Lang.t("· A股过户费：万", "· A-share transfer fee: per 10k ") + Rules.trim(s.aTransferWan) + Lang.t("，买卖都收。\n", ", both sides.\n")
                        + Lang.t("· A股印花税：卖出收万", "· A-share stamp duty: per 10k ") + Rules.trim(s.aStampWan) + Lang.t("。\n", ".\n")
                        + Lang.t("· 美股/N股佣金：$", "· US/N-share commission: $") + Rules.trim(s.usCommissionUsd) + Lang.t("/笔，买卖都收。\n", "/trade, both sides.\n")
                        + Lang.t("· 港股佣金：", "· HK commission: ") + Rules.trim(s.hkCommissionPct) + Lang.t("%，最低 HK$", "%, min HK$")
                        + Rules.trim(s.hkCommissionMinHkd)
                        + Lang.t("，买卖都收（佣金因券商而异，默认按传统券商口径假设）。\n", ", both sides (varies by broker; default assumes a traditional broker).\n")
                        + Lang.t("· 港股印花税：", "· HK stamp duty: ") + Rules.trim(s.hkStampPct)
                        + Lang.t("%，买卖双方各收，不足1港币按1港币。\n", "%, charged to both sides, rounded up to HK$1.\n")
                        + Lang.t("· 港股证监会征费 ", "· HK SFC levy ") + Rules.trim(s.hkSfcPct) + Lang.t("%、交易费 ", "%, trading fee ")
                        + Rules.trim(s.hkTradingPct) + Lang.t("%、会财局征费 ", "%, AFRC levy ")
                        + Rules.trim(s.hkAfrcPct) + Lang.t("%，买卖都收", "%, both sides ")
                        + Lang.t("（港交所现行法定费率）。\n", "(current HKEX statutory rates).\n")
                        + Lang.t("· 黄金点差：买卖各 ", "· Gold spread: ") + Rules.trim(s.goldSpreadPct) + Lang.t("%。\n", "% each side.\n")
                        + Lang.t("口径：本金 = 成交金额 + 买入费用；到手 = 市值 − 卖出费用；", "Basis: principal = trade amount + buy fees; proceeds = market value − sell fees; ")
                        + Lang.t("净盈亏 = 到手 − 本金。所以刚买入通常先亏费用，股价涨过费用才回本；", "net P/L = proceeds − principal. So a new buy usually starts slightly down from fees; ")
                        + Lang.t("金额越小，最低佣金占比越高。", "the smaller the amount, the bigger the minimum commission share.")));
        root.addView(section(Lang.t("T+1 与涨跌幅限制", "T+1 and daily price limits"),
                Lang.t("· A股 T+1：当日买入，下一交易日才可卖（按交易日历跳过周末节假日，", "· A-share T+1: bought today, sellable next trading day (skips weekends/holidays, ")
                        + Lang.t("如周五买入要等下周一、春节前买入要等节后首日）；", "e.g. Friday buys wait until Monday). ")
                        + Lang.t("未到可卖日的持仓到手金额标注为预估，卡片上写明具体可卖日期。\n", "Proceeds before the sellable date are marked as estimates, with the date shown on the card.\n")
                        + Lang.t("· A股涨跌幅限制：主板 ±10%、创业板/科创板 ±20%、北交所 ±30%", "· A-share price limits: main board ±10%, ChiNext/STAR ±20%, Beijing SE ±30% ")
                        + Lang.t("（ST股 ±5% 本APP无法自动识别）。添加页和持仓卡会按昨收显示今日涨停/跌停价。\n", "(ST stocks ±5% cannot be auto-detected). Limit up/down prices are shown from prev close.\n")
                        + Lang.t("· 港股 T+0 当日可买卖、无每日涨跌停；单只股票短时间大涨大跌", "· HK T+0 same-day trading, no daily limit; a sharp move ")
                        + Lang.t("可能触发冷静期暂停交易。\n", "may trigger a cooling-off halt.\n")
                        + Lang.t("· 美股/N股 T+0、无每日涨跌幅限制，波动可能很大。", "· US/N-shares T+0, no daily limit, can be very volatile.")));
        root.addView(section(Lang.t("汇率", "Exchange rates (FX)"),
                Lang.t("美股/N股金额按美元汇率、港股金额按港币汇率折人民币：", "US/N-share amounts convert at USD FX and HK amounts at HKD FX into CNY: ")
                        + Lang.t("买入成本用买入时汇率（每只持仓单独记录），市值和卖出用当前汇率，", "buy cost uses the FX at purchase (stored per position); value and proceeds use current FX, ")
                        + Lang.t("所以汇率涨跌也会影响盈亏。查行情/刷新时当前汇率自动更新，", "so FX moves also affect P/L. Current FX auto-updates on quote checks/refresh; ")
                        + Lang.t("新买入的买入汇率同步为当时汇率，公式和本金同一口径；", "new buys sync buy FX to the then-current rate, keeping formula and principal consistent. ")
                        + Lang.t("在设置里手动改过买入汇率则尊重手动值，不再自动同步，", "A manually set buy FX in Settings is respected and no longer auto-synced; ")
                        + Lang.t("公式里会注明所用买入汇率。", "the formula notes the buy FX used.")));
        root.addView(section(Lang.t("行情来源与延迟", "Quote sources and delay"),
                Lang.t("行情来自新浪财经公开接口（A股/港股/美股/N股/黄金9999/美元与港币汇率），", "Quotes come from public Sina Finance endpoints (A-shares/HK/US/N-shares/gold/FX); ")
                        + Lang.t("历史走势来自新浪K线、腾讯港股K线与东方财富公开接口。都是公开接口，可能延迟、", "history from Sina, Tencent HK and Eastmoney public endpoints. All are public, may be delayed ")
                        + Lang.t("非实时，休市时显示最近交易日价格；拉取失败时保留上次价格并提示，不清零。", "and not real-time; when closed, the last trading day price shows. On fetch failure, last prices are kept with a notice.")));
        root.addView(section(Lang.t("交易日历（开盘日期核对）", "Trading calendar (open-date check)"),
                Lang.t("本APP内置 2026-2027 年交易日历，首页和添加页会按市场显示当前状态", "Built-in 2026–2027 trading calendars. Home and Add pages show each market status ")
                        + Lang.t("（交易中/午休/集合竞价/已收盘/周末休市/节假日休市）", "(trading / lunch / call auction / closed / weekend / holiday) ")
                        + Lang.t("与下一开盘时刻（美股同时标注北京时间与美东时间，", "and the next opening time (US shown in both Beijing and US Eastern time, ")
                        + Lang.t("如12月14日北京时间22:30 / 美东时间09:30，冬令时）；", "e.g. Dec 14, 22:30 Beijing / 09:30 ET, standard time). ")
                        + Lang.t("没开盘时添加股票会先弹确认框——真实下单不会成交，", "Adding while closed first asks for confirmation — a real order would not fill. ")
                        + Lang.t("你可以选择仍按现价模拟记录（标注为非交易时段记录）或等开盘再说。\n", "You may record at the current price (marked non-trading-hours) or wait for the open.\n")
                        + Lang.t("· A股：周一至周五 9:30-11:30、13:00-15:00，9:15-9:25 集合竞价定开盘价，", "· A-shares: Mon–Fri 9:30-11:30, 13:00-15:00; call auction 9:15-9:25 sets the open; ")
                        + Lang.t("11:30-13:00 午间休市。元旦、春节、清明、劳动节、端午、中秋、国庆休市", "lunch 11:30-13:00. Closed on New Year, Spring Festival, Qingming, Labour Day, Dragon Boat, Mid-Autumn and National Day holidays ")
                        + Lang.t("（2026年按上交所/深交所公告，2027年按国务院节假日安排推导，", "(2026 per SSE/SZSE announcements; 2027 derived from the State Council holiday schedule, ")
                        + Lang.t("以交易所公告为准）；调休的周末上班日股市仍休市。", "exchange announcements prevail). Makeup-workday weekends remain closed. ")
                        + Lang.t("现在：", "Now: ") + TradingCalendar.statusLine(Position.Market.A_SHARE) + "\n"
                        + Lang.t("· 港股：周一至周五 9:30-12:00、13:00-16:00，9:00-9:30 竞价时段，", "· HK: Mon–Fri 9:30-12:00, 13:00-16:00; pre-open auction 9:00-9:30; ")
                        + Lang.t("12:00-13:00 午间休市；香港公众假期休市，农历新年前夕、平安夜、", "lunch 12:00-13:00. Closed on HK public holidays; Lunar New Year Eve, Christmas Eve and ")
                        + Lang.t("新年前夕为半日市（12:00 收市）。日历按港交所证券市场假期表", "New Year Eve are half days (close 12:00). Calendar per HKEX holiday schedule ")
                        + Lang.t("（2026/2027年通告）。现在：", "(2026/2027 notices). Now: ")
                        + TradingCalendar.statusLine(Position.Market.HK) + "\n"
                        + Lang.t("· 美股/N股：美东时间 9:30-16:00，换算北京时间夏令时 21:30-04:00、", "· US/N-shares: 9:30-16:00 ET = Beijing 21:30-04:00 daylight, ")
                        + Lang.t("冬令时 22:30-05:00，无午休；美国节假日休市，感恩节次日、平安夜等", "22:30-05:00 standard, no lunch break. Closed on US holidays; early-close days such as day after Thanksgiving and Christmas Eve ")
                        + Lang.t("提前收盘日美东 13:00 收市（日历按 NYSE Group 2026/2027 年假期表，", "close 13:00 ET (calendar per NYSE Group 2026/2027; ")
                        + Lang.t("纳斯达克休市日相同）。现在：", "Nasdaq holidays are the same). Now: ")
                        + TradingCalendar.statusLine(Position.Market.US) + "\n"
                        + Lang.t("· 黄金9999：按上海黄金交易所交易日，本APP近似用 A股日历。\n", "· Gold AU9999: SGE trading days, approximated with the A-share calendar.\n")
                        + Lang.t("· 日历只覆盖 2026-2027 年，超出年份回退到周一至周五判断并注明", "· Calendar covers 2026–2027 only; beyond that it falls back to Mon–Fri with a note ")
                        + Lang.t("「日历未覆盖该年份，以交易所公告为准」；台风等临时休市不在内置数据内。", "“calendar does not cover this year”. Temporary closures (e.g. typhoons) are not included. ")
                        + Lang.t("日历需逐年更新。\n", "The calendar needs yearly updates.\n")
                        + Lang.t("· 模拟与真实成交的区别：模拟任何时候都能记录，但没开盘时记录的", "· Simulation vs real fills: simulation can record anytime, but a closed-market record ")
                        + Lang.t("只是按当时现价的模拟账，真实委托要等开盘、有人按你的价格卖才成交。", "is just bookkeeping at that price; a real order waits for the open and a seller at your price.")));
        root.addView(section(Lang.t("买入资格（不是每只都能买）", "Buying permission (not every stock is buyable)"),
                Lang.t("· 主板（60/00 开头）：开户后新手即可买入。\n", "· Main board (60/00): beginners can buy after opening an account.\n")
                        + Lang.t("· 创业板（30 开头）：需先开通创业板权限，有交易经验等门槛。\n", "· ChiNext (30): permission required, with experience thresholds.\n")
                        + Lang.t("· 科创板（688 开头）：需先开通科创板权限，有资金与交易经验门槛。\n", "· STAR Market (688): permission required, with capital and experience thresholds.\n")
                        + Lang.t("· 北交所（4/8 开头）：需先开通北交所权限，有资金与交易经验门槛。\n", "· Beijing SE (4/8): permission required, with capital and experience thresholds.\n")
                        + Lang.t("添加页选到需权限的股票时会明确警告：真实账户没开通权限买不了，", "The Add page warns clearly for permission-only stocks: a real account without permission cannot buy; ")
                        + Lang.t("模拟可先练。", "simulate first.")));
        root.addView(section(Lang.t("委托≠成交", "Order ≠ fill"),
                Lang.t("真实买入不是点一下就买到，而是挂委托：你报一个价格，", "A real buy is not one tap — it is an order at your price. ")
                        + Lang.t("有人愿意按这个价格卖，才成交；没人卖，收盘后委托作废。\n", "It fills only if someone sells at that price; otherwise it expires at close.\n")
                        + Lang.t("· 买入价填得比现价低，真实委托可能一直买不到。\n", "· A buy price below the market may never fill.\n")
                        + Lang.t("· 涨停时买入可能要排队，不一定买得到；", "· Buying at limit up may queue and may not fill; ")
                        + Lang.t("跌停时卖出同样可能排队、不一定成交。\n", "selling at limit down may also queue.\n")
                        + Lang.t("本APP模拟按你填的价格直接算成交，预演区和持仓卡会把这些情况标出来。", "This app assumes your price fills, and flags these cases in the preview and on cards.")));
        root.addView(section(Lang.t("看懂行情（新手三件事）", "Reading quotes (three basics)"),
                Lang.t("· 价格是买卖双方喊出来的：买方出价、卖方要价（这叫盘口），", "· Prices come from bids and asks (the order book); ")
                        + Lang.t("两边对上才成交，所以价格一直在跳。\n", "trades happen when they meet, so prices keep moving.\n")
                        + Lang.t("· 集合竞价：9:15-9:25 大家先报价，系统撮合出一个价格，", "· Call auction: orders gather 9:15-9:25 and match at one price — ")
                        + Lang.t("这就是当天的开盘价；今开高于昨收叫高开，低于叫低开。\n", "the day open. Open above prev close is a gap up, below is a gap down.\n")
                        + Lang.t("· 分时图看的是一天之内价格怎么走，日K看的是一天一个点、", "· Intraday charts show one day; daily K shows one point per day ")
                        + Lang.t("连起来看多日趋势。本APP持仓里的走势图是近20个交易日", "over many days. The chart here is the last 20 trading days of ")
                        + Lang.t("收盘价折线（日K口径），不是分时图。", "closing prices (daily K basis), not intraday.")));
        root.addView(section(Lang.t("下不了单时查五项", "Five checks when an order will not go through"),
                Lang.t("真实交易下不了单，先按顺序查这五项：\n", "If a real order fails, check these five in order:\n")
                        + Lang.t("① 账户是否可用（开户完成、账户状态正常）；\n", "1. Account ready (opened and in good standing);\n")
                        + Lang.t("② 资金是否已转入证券账户（钱在银行卡里不算）；\n", "2. Funds transferred into the securities account (bank balance does not count);\n")
                        + Lang.t("③ 是否在交易时间（见上「交易时间」）；\n", "3. Within trading hours (see calendar above);\n")
                        + Lang.t("④ 数量是否 100 股的整数倍（A股买入最低 1 手）；\n", "4. Quantity a multiple of 100 shares (A-share minimum 1 lot);\n")
                        + Lang.t("⑤ 是否有资格买这只（创业板/科创板/北交所需先开通权限）。\n", "5. Permission for this board (ChiNext/STAR/Beijing SE).\n")
                        + Lang.t("提醒：规矩只能让你下得了单，不能保证赚钱。", "Note: rules only let you place orders; they do not guarantee profit.")));
        root.addView(section(Lang.t("字母股小科普（A股/B股/H股/N股/S股）", "Letter shares (A/B/H/N/S shares)"),
                Lang.t("中国公司的股票按上市地点和币种分了好几种字母股：\n", "Chinese companies list under several letter-share classes:\n")
                        + Lang.t("· A股：在境内（上交所/深交所/北交所）上市、人民币计价。本APP支持。\n", "· A-shares: listed in mainland China (SSE/SZSE/BSE), CNY. Supported.\n")
                        + Lang.t("· B股：在境内上市、以外币计价（沪市美元/深市港币），规模很小。", "· B-shares: listed in mainland China in foreign currency (USD in Shanghai, HKD in Shenzhen), very small. ")
                        + Lang.t("本版未支持，不要用A股方式添加。\n", "Not supported in this version; do not add as A-shares.\n")
                        + Lang.t("· H股：内地公司在香港上市、港币计价。本APP归在「港股」市场添加", "· H-shares: mainland companies listed in Hong Kong, HKD. Add under “HK” here ")
                        + Lang.t("（港股市场里也有香港本地公司，不全是H股）。\n", "(the HK market also includes local HK companies).\n")
                        + Lang.t("· N股：中国公司在美国纽交所/纳斯达克上市、美元计价，", "· N-shares: Chinese companies listed on NYSE/Nasdaq, USD — ")
                        + Lang.t("如阿里巴巴BABA、京东JD、拼多多PDD、蔚来NIO这类中概股。", "e.g. Alibaba (BABA), JD, Pinduoduo (PDD), NIO. ")
                        + Lang.t("规矩和美股一样，本APP单独列了「N股」选项，持仓标签显示N股。\n", "Same rules as US stocks; this app lists “N-shares” separately and tags positions as such.\n")
                        + Lang.t("· S股：中国公司在新加坡上市。本版未支持。\n", "· S-shares: Chinese companies listed in Singapore. Not supported.\n")
                        + Lang.t("日股、英股等其他海外市场本版也未支持，后续版本可扩展；", "Japanese, UK and other overseas markets are not supported yet; ")
                        + Lang.t("没支持的不要硬套其他市场添加，费用和规则会对不上。", "do not force them into another market — fees and rules would not match.")));
        root.addView(section(Lang.t("重要说明", "Important notes"),
                Lang.t("· 这是模拟学习工具：不下单、不连接任何券商账户、不动你的钱。\n", "· Learning tool only: no orders, no brokerage account, no real money.\n")
                        + Lang.t("· 模拟结果不构成投资建议，真实交易还有滑点、停牌、税费差异等本APP未完全覆盖的因素。\n", "· Results are not investment advice. Real trading also involves slippage, suspensions and tax differences not fully covered here.\n")
                        + Lang.t("· 首次打开是空仓，没有任何预置股票；持仓全部由你自己手动添加。\n", "· Starts empty with no preset stocks; all positions are added by you.\n")
                        + Lang.t("· 数据只保存在手机本地，不上传服务器。", "· Data stays on this device; nothing is uploaded.")));
        setContentView(scroll);
    }

    private LinearLayout section(String title, String body) {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, title, 15, Ui.TEXT, true));
        card.addView(Ui.spacer(this, 4));
        TextView t = Ui.text(this, body, 13, Ui.TEXT, false);
        t.setLineSpacing(0, 1.25f);
        card.addView(t);
        return card;
    }
}
