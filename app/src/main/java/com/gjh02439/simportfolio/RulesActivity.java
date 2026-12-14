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
        FeeSettings s = Store.loadSettings(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24));
        scroll.addView(root);

        TextView title = Ui.text(this, "模拟规则说明", 20, Ui.TEXT, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
        root.addView(title);
        TextView sub = Ui.text(this, "这个APP尽量按真实交易规则模拟，下面是具体有哪些。",
                12, Ui.MUTED, false);
        sub.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(sub);

        root.addView(section("最低买入单位",
                "· A股：最低 1 手 = 100 股，没有碎股买入。"
                        + "A股ETF（如510300这类代码）也可按A股方式添加。\n"
                        + "· 港股：最低 1 手，但每手股数因股票而异（100/200/500/1000股都有），"
                        + "行情接口查不到每手股数，添加时请核对后填写，填错金额会算错。\n"
                        + "· 美股/N股：按整股模拟，最低 1 股（部分券商支持碎股，本APP未纳入）。\n"
                        + "· 黄金9999：最低 1 克。\n"
                        + "添加股票时会先告诉你最低买入要多少钱、涨多少才回本；"
                        + "点「查询最低买入价」可一键查价并自动填好。"));
        root.addView(section("费用（可在首页「费率/汇率设置」里改）",
                "· A股佣金：万" + Rules.trim(s.aCommissionWan) + "，最低 ¥"
                        + Rules.trim(s.aCommissionMin) + "，买卖都收。\n"
                        + "· A股过户费：万" + Rules.trim(s.aTransferWan) + "，买卖都收。\n"
                        + "· A股印花税：卖出收万" + Rules.trim(s.aStampWan) + "。\n"
                        + "· 美股/N股佣金：$" + Rules.trim(s.usCommissionUsd) + "/笔，买卖都收。\n"
                        + "· 港股佣金：" + Rules.trim(s.hkCommissionPct) + "%，最低 HK$"
                        + Rules.trim(s.hkCommissionMinHkd)
                        + "，买卖都收（佣金因券商而异，默认按传统券商口径假设）。\n"
                        + "· 港股印花税：" + Rules.trim(s.hkStampPct)
                        + "%，买卖双方各收，不足1港币按1港币。\n"
                        + "· 港股证监会征费 " + Rules.trim(s.hkSfcPct) + "%、交易费 "
                        + Rules.trim(s.hkTradingPct) + "%、会财局征费 "
                        + Rules.trim(s.hkAfrcPct) + "%，买卖都收"
                        + "（港交所现行法定费率）。\n"
                        + "· 黄金点差：买卖各 " + Rules.trim(s.goldSpreadPct) + "%。\n"
                        + "口径：本金 = 成交金额 + 买入费用；到手 = 市值 − 卖出费用；"
                        + "净盈亏 = 到手 − 本金。所以刚买入通常先亏费用，股价涨过费用才回本；"
                        + "金额越小，最低佣金占比越高。"));
        root.addView(section("T+1 与涨跌幅限制",
                "· A股 T+1：当日买入，下一交易日才可卖（按交易日历跳过周末节假日，"
                        + "如周五买入要等下周一、春节前买入要等节后首日）；"
                        + "未到可卖日的持仓到手金额标注为预估，卡片上写明具体可卖日期。\n"
                        + "· A股涨跌幅限制：主板 ±10%、创业板/科创板 ±20%、北交所 ±30%"
                        + "（ST股 ±5% 本APP无法自动识别）。添加页和持仓卡会按昨收显示今日涨停/跌停价。\n"
                        + "· 港股 T+0 当日可买卖、无每日涨跌停；单只股票短时间大涨大跌"
                        + "可能触发冷静期暂停交易。\n"
                        + "· 美股/N股 T+0、无每日涨跌幅限制，波动可能很大。"));
        root.addView(section("汇率",
                "美股/N股金额按美元汇率、港股金额按港币汇率折人民币："
                        + "买入成本用买入时汇率（每只持仓单独记录），市值和卖出用当前汇率，"
                        + "所以汇率涨跌也会影响盈亏。查行情/刷新时当前汇率自动更新，"
                        + "新买入的买入汇率同步为当时汇率，公式和本金同一口径；"
                        + "在设置里手动改过买入汇率则尊重手动值，不再自动同步，"
                        + "公式里会注明所用买入汇率。"));
        root.addView(section("行情来源与延迟",
                "行情来自新浪财经公开接口（A股/港股/美股/N股/黄金9999/美元与港币汇率），"
                        + "历史走势来自新浪K线、腾讯港股K线与东方财富公开接口。都是公开接口，可能延迟、"
                        + "非实时，休市时显示最近交易日价格；拉取失败时保留上次价格并提示，不清零。"));
        root.addView(section("交易日历（开盘日期核对）",
                "本APP内置 2026-2027 年交易日历，首页和添加页会按市场显示当前状态"
                        + "（交易中/午休/集合竞价/已收盘/周末休市/节假日休市）"
                        + "与下一开盘时刻（美股同时标注北京时间与美东时间，"
                        + "如12月14日北京时间22:30 / 美东时间09:30，冬令时）；"
                        + "没开盘时添加股票会先弹确认框——真实下单不会成交，"
                        + "你可以选择仍按现价模拟记录（标注为非交易时段记录）或等开盘再说。\n"
                        + "· A股：周一至周五 9:30-11:30、13:00-15:00，9:15-9:25 集合竞价定开盘价，"
                        + "11:30-13:00 午间休市。元旦、春节、清明、劳动节、端午、中秋、国庆休市"
                        + "（2026年按上交所/深交所公告，2027年按国务院节假日安排推导，"
                        + "以交易所公告为准）；调休的周末上班日股市仍休市。"
                        + "现在：" + TradingCalendar.statusLine(Position.Market.A_SHARE) + "\n"
                        + "· 港股：周一至周五 9:30-12:00、13:00-16:00，9:00-9:30 竞价时段，"
                        + "12:00-13:00 午间休市；香港公众假期休市，农历新年前夕、平安夜、"
                        + "新年前夕为半日市（12:00 收市）。日历按港交所证券市场假期表"
                        + "（2026/2027年通告）。现在："
                        + TradingCalendar.statusLine(Position.Market.HK) + "\n"
                        + "· 美股/N股：美东时间 9:30-16:00，换算北京时间夏令时 21:30-04:00、"
                        + "冬令时 22:30-05:00，无午休；美国节假日休市，感恩节次日、平安夜等"
                        + "提前收盘日美东 13:00 收市（日历按 NYSE Group 2026/2027 年假期表，"
                        + "纳斯达克休市日相同）。现在："
                        + TradingCalendar.statusLine(Position.Market.US) + "\n"
                        + "· 黄金9999：按上海黄金交易所交易日，本APP近似用 A股日历。\n"
                        + "· 日历只覆盖 2026-2027 年，超出年份回退到周一至周五判断并注明"
                        + "「日历未覆盖该年份，以交易所公告为准」；台风等临时休市不在内置数据内。"
                        + "日历需逐年更新。\n"
                        + "· 模拟与真实成交的区别：模拟任何时候都能记录，但没开盘时记录的"
                        + "只是按当时现价的模拟账，真实委托要等开盘、有人按你的价格卖才成交。"));
        root.addView(section("买入资格（不是每只都能买）",
                "· 主板（60/00 开头）：开户后新手即可买入。\n"
                        + "· 创业板（30 开头）：需先开通创业板权限，有交易经验等门槛。\n"
                        + "· 科创板（688 开头）：需先开通科创板权限，有资金与交易经验门槛。\n"
                        + "· 北交所（4/8 开头）：需先开通北交所权限，有资金与交易经验门槛。\n"
                        + "添加页选到需权限的股票时会明确警告：真实账户没开通权限买不了，"
                        + "模拟可先练。"));
        root.addView(section("委托≠成交",
                "真实买入不是点一下就买到，而是挂委托：你报一个价格，"
                        + "有人愿意按这个价格卖，才成交；没人卖，收盘后委托作废。\n"
                        + "· 买入价填得比现价低，真实委托可能一直买不到。\n"
                        + "· 涨停时买入可能要排队，不一定买得到；"
                        + "跌停时卖出同样可能排队、不一定成交。\n"
                        + "本APP模拟按你填的价格直接算成交，预演区和持仓卡会把这些情况标出来。"));
        root.addView(section("看懂行情（新手三件事）",
                "· 价格是买卖双方喊出来的：买方出价、卖方要价（这叫盘口），"
                        + "两边对上才成交，所以价格一直在跳。\n"
                        + "· 集合竞价：9:15-9:25 大家先报价，系统撮合出一个价格，"
                        + "这就是当天的开盘价；今开高于昨收叫高开，低于叫低开。\n"
                        + "· 分时图看的是一天之内价格怎么走，日K看的是一天一个点、"
                        + "连起来看多日趋势。本APP持仓里的走势图是近20个交易日"
                        + "收盘价折线（日K口径），不是分时图。"));
        root.addView(section("下不了单时查五项",
                "真实交易下不了单，先按顺序查这五项：\n"
                        + "① 账户是否可用（开户完成、账户状态正常）；\n"
                        + "② 资金是否已转入证券账户（钱在银行卡里不算）；\n"
                        + "③ 是否在交易时间（见上「交易时间」）；\n"
                        + "④ 数量是否 100 股的整数倍（A股买入最低 1 手）；\n"
                        + "⑤ 是否有资格买这只（创业板/科创板/北交所需先开通权限）。\n"
                        + "提醒：规矩只能让你下得了单，不能保证赚钱。"));
        root.addView(section("字母股小科普（A股/B股/H股/N股/S股）",
                "中国公司的股票按上市地点和币种分了好几种字母股：\n"
                        + "· A股：在境内（上交所/深交所/北交所）上市、人民币计价。本APP支持。\n"
                        + "· B股：在境内上市、以外币计价（沪市美元/深市港币），规模很小。"
                        + "本版未支持，不要用A股方式添加。\n"
                        + "· H股：内地公司在香港上市、港币计价。本APP归在「港股」市场添加"
                        + "（港股市场里也有香港本地公司，不全是H股）。\n"
                        + "· N股：中国公司在美国纽交所/纳斯达克上市、美元计价，"
                        + "如阿里巴巴BABA、京东JD、拼多多PDD、蔚来NIO这类中概股。"
                        + "规矩和美股一样，本APP单独列了「N股」选项，持仓标签显示N股。\n"
                        + "· S股：中国公司在新加坡上市。本版未支持。\n"
                        + "日股、英股等其他海外市场本版也未支持，后续版本可扩展；"
                        + "没支持的不要硬套其他市场添加，费用和规则会对不上。"));
        root.addView(section("重要说明",
                "· 这是模拟学习工具：不下单、不连接任何券商账户、不动你的钱。\n"
                        + "· 模拟结果不构成投资建议，真实交易还有滑点、停牌、税费差异等本APP未完全覆盖的因素。\n"
                        + "· 首次打开是空仓，没有任何预置股票；持仓全部由你自己手动添加。\n"
                        + "· 数据只保存在手机本地，不上传服务器。"));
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
