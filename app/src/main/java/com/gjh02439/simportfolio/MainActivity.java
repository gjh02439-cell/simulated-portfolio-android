package com.gjh02439.simportfolio;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 首页：资产总览 + 持仓列表（全部/长期/短期筛选）+ 刷新 + 添加股票。 */
public class MainActivity extends Activity {
    private List<Position> positions;
    private FeeSettings settings;
    private LinearLayout content;
    private TextView statusText;
    private Button floatRefreshBtn;
    private int filter = 0; // 0全部 1长期 2短期
    private final List<Button> filterBtns = new ArrayList<>();
    private boolean refreshing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Lang.init(Store.loadLanguage(this));
        positions = Store.loadPositions(this);
        settings = Store.loadSettings(this);
        buildUi();
        render();
        refreshQuotes(false); // 打开自动刷新
        checkUpdate(false); // 打开后台查更新，失败静默，同一新版只提示一次
    }

    @Override
    protected void onResume() {
        super.onResume();
        positions = Store.loadPositions(this);
        settings = Store.loadSettings(this);
        render();
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, Ui.dp(this, 156)); // 底部留白，避免悬浮按钮遮挡
        scroll.addView(content);
        root.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        Button addBtn = Ui.button(this, Lang.t("＋ 添加股票", "＋ Add stock"), Ui.ACCENT, Color.WHITE);
        addBtn.setTextSize(16);
        addBtn.setElevation(Ui.dp(this, 4));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 52));
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.setMargins(0, 0, Ui.dp(this, 16), Ui.dp(this, 20));
        addBtn.setOnClickListener(v -> startActivity(
                new Intent(this, AddEditActivity.class)));
        root.addView(addBtn, lp);

        // 悬浮刷新键：一直可见，页面下滑时跟着走（唯一的刷新键）
        floatRefreshBtn = Ui.button(this, Lang.t("⟳ 刷新", "⟳ Refresh"), Color.WHITE, Ui.ACCENT);
        floatRefreshBtn.setTextSize(15);
        floatRefreshBtn.setElevation(Ui.dp(this, 4));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        flp.setMargins(0, 0, Ui.dp(this, 16), Ui.dp(this, 84));
        floatRefreshBtn.setOnClickListener(v -> refreshQuotes(true));
        root.addView(floatRefreshBtn, flp);
        setContentView(root);
    }

    private void render() {
        content.removeAllViews();
        filterBtns.clear();
        content.addView(headerCard());
        content.addView(filterRow());
        boolean any = false;
        for (int i = 0; i < positions.size(); i++) {
            Position p = positions.get(i);
            if (filter == 1 && p.group != Position.Group.LONG
                    && p.group != Position.Group.EXCLUDED) continue;
            if (filter == 2 && p.group != Position.Group.SHORT) continue;
            content.addView(positionCard(p, i));
            any = true;
        }
        if (!any) {
            TextView empty = Ui.text(this, positions.isEmpty()
                            ? Lang.t("还没有添加任何股票。\n\n新手三步：\n", "No stocks yet.\n\nThree steps for beginners:\n")
                            + Lang.t("① 点右下角「＋ 添加股票」，输入代码查行情；\n", "1. Tap “＋ Add stock” and enter a code to check the quote;\n")
                            + Lang.t("② 看最低买入要多少钱、涨多少才回本；\n", "2. See the minimum buy cost and breakeven rise;\n")
                            + Lang.t("③ 看完模拟预演，点「确认加入模拟」。", "3. Review the simulation preview, then confirm.")
                            : Lang.t("这个分组下还没有持仓，点右下角「＋ 添加股票」开始模拟。", "No positions in this group yet. Tap “＋ Add stock” to start."),
                    14, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(Ui.dp(this, 24), Ui.dp(this, 32), Ui.dp(this, 24), 0);
            content.addView(empty);
        }
        TextView foot = Ui.text(this,
                Lang.t("模拟学习工具：不下单、不连券商账户，行情来自公开接口，可能延迟或非实时，", "Learning tool only: no orders, no brokerage account. Quotes come from public sources and may be delayed. ")
                        + Lang.t("不构成投资建议。持仓由你自己手动添加，数据只存本地。", "Not investment advice. Positions are added by you and stored only on this device."),
                11, Ui.MUTED, false);
        foot.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), 0);
        content.addView(foot);
        updateRefreshUi();
    }

    private View headerCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Ui.HEADER);
        bg.setCornerRadius(Ui.dp(this, 14));
        card.setBackground(bg);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 6));
        card.setLayoutParams(lp);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(this, Lang.t("模拟持仓", "Simulated Portfolio"), 20, Color.WHITE, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button gearBtn = Ui.button(this, "⚙", Color.WHITE, Ui.HEADER);
        gearBtn.setTextSize(20);
        gearBtn.setPadding(0, 0, 0, 0);
        gearBtn.setContentDescription(Lang.t("设置", "Settings"));
        gearBtn.setOnClickListener(v -> showAppSettings());
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        gearLp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        titleRow.addView(gearBtn, gearLp);
        card.addView(titleRow);

        Calc.Totals t = Calc.totals(positions, settings);
        card.addView(Ui.spacer(this, 8));
        TextView pnlLabel = Ui.text(this, Lang.t("净盈亏（全卖到手 − 本金，含全部费用）", "Net P/L (sell-all proceeds − principal, all fees included)"),
                12, Color.rgb(180, 195, 220), false);
        card.addView(pnlLabel);
        int pnlCol = t.netPnl > 0.005 ? Color.rgb(255, 120, 120)
                : t.netPnl < -0.005 ? Color.rgb(110, 231, 160) : Color.WHITE;
        TextView pnl = Ui.text(this,
                Ui.signedMoney(t.netPnl) + "   " + Ui.pct(t.returnPct), 26, pnlCol, true);
        card.addView(pnl);
        card.addView(Ui.spacer(this, 6));

        LinearLayout grid1 = new LinearLayout(this);
        grid1.setOrientation(LinearLayout.HORIZONTAL);
        grid1.addView(summaryCell(Lang.t("总本金", "Principal"), Ui.money(t.principal)));
        grid1.addView(summaryCell(Lang.t("当前总市值", "Market value"), Ui.money(t.marketValue)));
        card.addView(grid1);
        LinearLayout grid2 = new LinearLayout(this);
        grid2.setOrientation(LinearLayout.HORIZONTAL);
        grid2.addView(summaryCell(Lang.t("全卖到手", "Sell-all proceeds"), Ui.money(t.proceeds)));
        grid2.addView(summaryCell(Lang.t("计入持仓", "Positions"), t.count + Lang.t(" 只", "")
                + (hasExcluded() ? Lang.t("（例外不计入）", " (excluded not counted)") : "")));
        card.addView(grid2);

        statusText = Ui.text(this, statusLine(), 11, Color.rgb(180, 195, 220), false);
        card.addView(Ui.spacer(this, 6));
        card.addView(statusText);
        TextView marketStatus = Ui.text(this,
                TradingCalendar.homeStatusLines(System.currentTimeMillis()),
                11, Color.rgb(180, 195, 220), false);
        card.addView(Ui.spacer(this, 4));
        card.addView(marketStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        Button rulesBtn = Ui.button(this, Lang.t("规则说明", "Rules"), Color.rgb(35, 62, 110), Color.WHITE);
        rulesBtn.setOnClickListener(v -> startActivity(new Intent(this, RulesActivity.class)));
        Button settingsBtn = Ui.button(this, Lang.t("费率设置", "Fees"), Color.rgb(35, 62, 110), Color.WHITE);
        settingsBtn.setOnClickListener(v -> showSettingsDialog());
        btnRow.addView(rulesBtn, weightParams(44));
        btnRow.addView(settingsBtn, weightParams(44));
        card.addView(btnRow);
        return card;
    }

    private LinearLayout.LayoutParams weightParams() {
        return weightParams(0);
    }

    /** 等宽按钮排：heightDp>0 时固定高度，保证整排等高对齐。 */
    private LinearLayout.LayoutParams weightParams(int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                heightDp > 0 ? Ui.dp(this, heightDp)
                        : LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        return lp;
    }

    /** 悬浮刷新键状态：刷新中禁用并显示「刷新中…」。 */
    private void updateRefreshUi() {
        if (floatRefreshBtn != null) {
            floatRefreshBtn.setText(refreshing ? Lang.t("⟳ 刷新中…", "⟳ Refreshing…") : Lang.t("⟳ 刷新", "⟳ Refresh"));
            floatRefreshBtn.setEnabled(!refreshing);
        }
    }

    private boolean hasExcluded() {
        for (Position p : positions) if (p.group == Position.Group.EXCLUDED) return true;
        return false;
    }

    private String statusLine() {
        String latest = "";
        for (Position p : positions) {
            if (p.quoteDate != null && p.quoteDate.compareTo(latest) > 0) latest = p.quoteDate;
        }
        return Lang.t("美元汇率 ", "USD/CNY ") + String.format(java.util.Locale.CHINA, "%.4f", settings.currentFx)
                + Lang.t(" · 港币汇率 ", " · HKD/CNY ") + String.format(java.util.Locale.CHINA, "%.4f",
                        settings.hkCurrentFx)
                + (latest.isEmpty() ? "" : Lang.t(" · 行情日期 ", " · Quote date ") + latest)
                + Lang.t(" · 非实时，仅供模拟", " · Delayed, simulation only");
    }

    private View summaryCell(String label, String value) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        cell.addView(Ui.text(this, label, 11, Color.rgb(180, 195, 220), false));
        cell.addView(Ui.text(this, value, 16, Color.WHITE, true));
        cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return cell;
    }

    private View filterRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 2));
        String[] labels = {Lang.t("全部", "All"), Lang.t("长期", "Long-term"), Lang.t("短期", "Short-term")};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean selected = filter == i;
            Button b = Ui.button(this, labels[i],
                    selected ? Ui.ACCENT : Color.WHITE,
                    selected ? Color.WHITE : Ui.TEXT);
            b.setOnClickListener(v -> { filter = idx; render(); });
            filterBtns.add(b);
            row.addView(b, weightParams(44));
        }
        return row;
    }

    private View positionCard(Position p, int index) {
        Calc.Result r = Calc.compute(p, settings);
        LinearLayout card = Ui.card(this);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout nameBox = new LinearLayout(this);
        nameBox.setOrientation(LinearLayout.VERTICAL);
        nameBox.addView(Ui.text(this, p.name, 16, Ui.TEXT, true));
        String sub = p.code + " · " + marketLabel(p);
        if (p.market == Position.Market.HK) {
            sub += Lang.t(" · 每手", " · ") + p.lotSize + Lang.t("股", " sh/lot");
        }
        if (p.buyDate != null && !p.buyDate.isEmpty()) sub += " · " + p.buyDate + Lang.t(" 买入", " bought");
        nameBox.addView(Ui.text(this, sub, 11, Ui.MUTED, false));
        top.addView(nameBox, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        int tagColor = p.group == Position.Group.LONG ? Ui.ACCENT
                : p.group == Position.Group.SHORT ? Color.rgb(217, 119, 6)
                : Color.rgb(120, 128, 138);
        top.addView(Ui.tag(this, p.groupLabel(), tagColor));
        TextView pnl = Ui.text(this, Ui.signedMoney(r.netPnl) + "\n" + Ui.pct(r.netPct),
                15, Ui.pnlColor(r.netPnl), true);
        pnl.setGravity(Gravity.END);
        pnl.setPadding(Ui.dp(this, 10), 0, 0, 0);
        top.addView(pnl);
        card.addView(top);
        card.addView(Ui.spacer(this, 6));

        String sym = Position.currencySymbol(p.market);
        card.addView(Ui.row(this, Lang.t("买入", "Bought"),
                sym + Ui.price(p.buyPrice) + " × " + Ui.qty(p.quantity)
                        + Position.quantityUnit(p.market), Ui.TEXT));
        String curLabel = Lang.t("现价", "Price") + (p.manual ? Lang.t("（手动，未刷新）", " (manual, not refreshed)")
                : p.quoteDate == null || p.quoteDate.isEmpty() ? ""
                : "（" + p.quoteDate + "）");
        card.addView(Ui.row(this, curLabel, sym + Ui.price(p.currentPrice),
                Ui.pnlColor(p.currentPrice - p.buyPrice)));
        card.addView(Ui.row(this, Lang.t("本金（成交+买入费 ", "Principal (trade + buy fees ") + Ui.money(r.buyFeeTotal) + "）",
                Ui.money(r.principal), Ui.TEXT));
        if (p.market == Position.Market.HK) {
            card.addView(Ui.row(this, Lang.t("市值（港币→人民币）", "Value (HKD→CNY)"),
                    "HK$" + Ui.price(p.currentPrice * p.quantity)
                            + " ≈ " + Ui.money(r.marketValue), Ui.TEXT));
        } else {
            card.addView(Ui.row(this, Lang.t("市值", "Market value"), Ui.money(r.marketValue), Ui.TEXT));
        }
        String sellLabel = Rules.isTPlus1Locked(p)
                ? Lang.t("现在卖到手（预估，T+1 ", "Sell now (est., T+1 ") + Rules.tPlus1SellLabel(p) + Lang.t("才可卖）", " sellable)")
                : Lang.t("现在卖到手（扣卖出费 ", "Sell now (after sell fees ") + Ui.money(r.sellFeeTotal) + "）";
        card.addView(Ui.row(this, sellLabel, Ui.money(r.proceeds), Ui.TEXT));
        if (Rules.isTPlus1Locked(p)) {
            card.addView(Ui.text(this, "T+1：" + p.buyDate + Lang.t(" 买入，", " bought, ")
                    + Rules.tPlus1SellLabel(p) + Lang.t("才可卖出，到手金额为预估。", " sellable; proceeds are an estimate."),
                    11, Color.rgb(217, 119, 6), false));
        }
        if (p.nonTradingRecord) {
            card.addView(Ui.text(this,
                    Lang.t("非交易时段记录：加入时该市场没开盘，真实下单不会成交，", "Non-trading-hours record: the market was closed when added, so a real order would not have filled. ")
                            + Lang.t("本条按当时现价模拟记录。", "Recorded at the then-current price for simulation."),
                    11, Color.rgb(217, 119, 6), false));
        }
        if (p.market == Position.Market.A_SHARE && p.prevClose > 0) {
            card.addView(Ui.row(this, Rules.boardName(p.code) + Lang.t("今日涨停/跌停", " limit up/down today"),
                    Ui.price(Rules.limitUpPrice(p.code, p.prevClose)) + " / "
                            + Ui.price(Rules.limitDownPrice(p.code, p.prevClose)), Ui.MUTED));
            if (Rules.isAtLimitDown(p.code, p.prevClose, p.currentPrice)) {
                card.addView(Ui.text(this,
                        Lang.t("现价已触及跌停：真实卖出可能要排队、不一定成交，", "Price is at the daily limit down: a real sell may queue and may not fill. ")
                                + Lang.t("上面的到手金额只是预估。", "Proceeds above are only an estimate."),
                        11, Color.rgb(217, 119, 6), false));
            }
        }

        // 走势图区（点「走势」展开）
        LinearLayout chartBox = new LinearLayout(this);
        chartBox.setOrientation(LinearLayout.VERTICAL);
        chartBox.setVisibility(View.GONE);
        card.addView(chartBox);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, Ui.dp(this, 8), 0, 0);
        Button chartBtn = Ui.button(this, Lang.t("走势", "Chart"), Color.rgb(238, 242, 248), Ui.ACCENT);
        chartBtn.setOnClickListener(v -> toggleChart(p, chartBox, chartBtn));
        Button editBtn = Ui.button(this, Lang.t("编辑", "Edit"), Color.rgb(238, 242, 248), Ui.TEXT);
        editBtn.setOnClickListener(v -> {
            Intent it = new Intent(this, AddEditActivity.class);
            it.putExtra("index", index);
            startActivity(it);
        });
        Button delBtn = Ui.button(this, Lang.t("删除", "Delete"), Color.rgb(253, 238, 238), Ui.UP);
        delBtn.setOnClickListener(v -> confirmDelete(p, index));
        btnRow.addView(chartBtn, weightParams(42));
        btnRow.addView(editBtn, weightParams(42));
        btnRow.addView(delBtn, weightParams(42));
        card.addView(btnRow);
        return card;
    }

    private String marketLabel(Position p) {
        switch (p.market) {
            case A_SHARE: return Rules.boardName(p.code);
            case HK: return Lang.t("港股", "HK");
            case US: return Lang.t("美股", "US");
            case N_SHARE: return Lang.t("N股", "N-shares");
            default: return Lang.t("黄金9999", "Gold AU9999");
        }
    }

    private void toggleChart(Position p, LinearLayout chartBox, Button btn) {
        if (chartBox.getVisibility() == View.VISIBLE) {
            chartBox.setVisibility(View.GONE);
            btn.setText(Lang.t("走势", "Chart"));
            return;
        }
        chartBox.setVisibility(View.VISIBLE);
        btn.setText(Lang.t("收起走势", "Hide chart"));
        chartBox.removeAllViews();
        chartBox.addView(Ui.text(this, Lang.t("正在加载近20个交易日走势…", "Loading last 20 trading days…"), 12, Ui.MUTED, false));
        new Thread(() -> {
            List<QuoteClient.DayBar> bars = QuoteClient.fetchHistory(p, 20);
            runOnUiThread(() -> {
                chartBox.removeAllViews();
                if (bars.size() < 2) {
                    chartBox.addView(Ui.text(this,
                            Lang.t("走势暂不可用（历史行情拉取失败，不画假线）。", "Chart unavailable (history fetch failed; no fake line drawn)."), 12, Ui.MUTED, false));
                    return;
                }
                double first = bars.get(0).close;
                double last = bars.get(bars.size() - 1).close;
                double weekBase = bars.size() > 5 ? bars.get(bars.size() - 6).close : first;
                double hi = -Double.MAX_VALUE, lo = Double.MAX_VALUE;
                for (QuoteClient.DayBar b : bars) {
                    hi = Math.max(hi, b.high > 0 ? b.high : b.close);
                    lo = Math.min(lo, b.low > 0 ? b.low : b.close);
                }
                double weekPct = weekBase > 0 ? (last - weekBase) / weekBase * 100 : 0;
                double rangePct = first > 0 ? (last - first) / first * 100 : 0;
                TextView info = Ui.text(this,
                        Lang.t("近", "Last ") + bars.size() + Lang.t("个交易日 ", " trading days ") + Ui.pct(rangePct)
                                + Lang.t(" · 本周（近5日）", " · Week (5d) ") + Ui.pct(weekPct)
                                + Lang.t(" · 区间高 ", " · High ") + Ui.price(hi) + Lang.t(" / 低 ", " / Low ") + Ui.price(lo),
                        12, Ui.pnlColor(rangePct), true);
                chartBox.addView(info);
                ChartView chart = new ChartView(this);
                chart.setData(bars, p.buyPrice);
                chartBox.addView(chart, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
                chartBox.addView(Ui.text(this,
                        Lang.t("收盘价折线，虚线为买入价；历史行情来自公开接口，可能延迟。", "Closing-price line; dashed line = buy price. History from public sources, may be delayed."),
                        11, Ui.MUTED, false));
            });
        }).start();
    }

    private void confirmDelete(Position p, int index) {
        new AlertDialog.Builder(this)
                .setTitle(Lang.t("删除持仓", "Delete position"))
                .setMessage(Lang.t("确定删除「", "Delete “") + p.name + " " + p.code + Lang.t("」这条模拟持仓吗？", "” from the simulated portfolio?"))
                .setPositiveButton(Lang.t("删除", "Delete"), (d, w) -> {
                    positions.remove(index);
                    Store.savePositions(this, positions);
                    render();
                })
                .setNegativeButton(Lang.t("取消", "Cancel"), null)
                .show();
    }

    private void showSettingsDialog() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        scroll.addView(form);
        EditText aComm = addField(form, Lang.t("A股佣金（万分之）", "A-share commission (per 10k)"), settings.aCommissionWan);
        EditText aMin = addField(form, Lang.t("A股佣金最低（元）", "A-share min commission (CNY)"), settings.aCommissionMin);
        EditText aTransfer = addField(form, Lang.t("A股过户费（万分之）", "A-share transfer fee (per 10k)"), settings.aTransferWan);
        EditText aStamp = addField(form, Lang.t("A股卖出印花税（万分之）", "A-share sell stamp duty (per 10k)"), settings.aStampWan);
        EditText usComm = addField(form, Lang.t("美股每笔佣金（美元）", "US commission per trade (USD)"), settings.usCommissionUsd);
        EditText goldSpread = addField(form, Lang.t("黄金点差（%）", "Gold spread (%)"), settings.goldSpreadPct);
        EditText buyFx = addField(form, Lang.t("美股/N股买入汇率（手动改后查行情不再自动同步）", "US/N-share buy FX (manual value stops auto-sync)"), settings.buyFx);
        EditText curFx = addField(form, Lang.t("当前美元汇率（刷新行情会自动更新）", "Current USD/CNY (auto-updated on refresh)"), settings.currentFx);
        EditText hkComm = addField(form, Lang.t("港股佣金（%，因券商而异）", "HK commission (%, varies by broker)"), settings.hkCommissionPct);
        EditText hkMin = addField(form, Lang.t("港股佣金最低（港币）", "HK min commission (HKD)"), settings.hkCommissionMinHkd);
        EditText hkStamp = addField(form, Lang.t("港股印花税（%，买卖各收）", "HK stamp duty (%, both sides)"), settings.hkStampPct);
        EditText hkSfc = addField(form, Lang.t("港股证监会征费（%）", "HK SFC levy (%)"), settings.hkSfcPct);
        EditText hkTrading = addField(form, Lang.t("港股交易费（%）", "HK trading fee (%)"), settings.hkTradingPct);
        EditText hkAfrc = addField(form, Lang.t("港股会财局征费（%）", "HK AFRC levy (%)"), settings.hkAfrcPct);
        EditText hkBuyFx = addField(form, Lang.t("港股买入汇率（手动改后查行情不再自动同步）", "HK buy FX (manual value stops auto-sync)"), settings.hkBuyFx);
        EditText hkCurFx = addField(form, Lang.t("当前港币汇率（刷新行情会自动更新）", "Current HKD/CNY (auto-updated on refresh)"),
                settings.hkCurrentFx);
        new AlertDialog.Builder(this)
                .setTitle(Lang.t("费率 / 汇率设置", "Fees / FX settings"))
                .setView(scroll)
                .setPositiveButton(Lang.t("保存", "Save"), (d, w) -> {
                    settings.aCommissionWan = parseOr(aComm, settings.aCommissionWan);
                    settings.aCommissionMin = parseOr(aMin, settings.aCommissionMin);
                    settings.aTransferWan = parseOr(aTransfer, settings.aTransferWan);
                    settings.aStampWan = parseOr(aStamp, settings.aStampWan);
                    settings.usCommissionUsd = parseOr(usComm, settings.usCommissionUsd);
                    settings.goldSpreadPct = parseOr(goldSpread, settings.goldSpreadPct);
                    double newBuyFx = parseOr(buyFx, settings.buyFx);
                    if (Math.abs(newBuyFx - settings.buyFx) > 1e-9) {
                        settings.buyFxManual = true;
                    }
                    settings.buyFx = newBuyFx;
                    settings.currentFx = parseOr(curFx, settings.currentFx);
                    settings.hkCommissionPct = parseOr(hkComm, settings.hkCommissionPct);
                    settings.hkCommissionMinHkd = parseOr(hkMin, settings.hkCommissionMinHkd);
                    settings.hkStampPct = parseOr(hkStamp, settings.hkStampPct);
                    settings.hkSfcPct = parseOr(hkSfc, settings.hkSfcPct);
                    settings.hkTradingPct = parseOr(hkTrading, settings.hkTradingPct);
                    settings.hkAfrcPct = parseOr(hkAfrc, settings.hkAfrcPct);
                    double newHkBuyFx = parseOr(hkBuyFx, settings.hkBuyFx);
                    if (Math.abs(newHkBuyFx - settings.hkBuyFx) > 1e-9) {
                        settings.hkBuyFxManual = true;
                    }
                    settings.hkBuyFx = newHkBuyFx;
                    settings.hkCurrentFx = parseOr(hkCurFx, settings.hkCurrentFx);
                    Store.saveSettings(this, settings);
                    render();
                    Toast.makeText(this, Lang.t("已保存，全部持仓按新费率重算", "Saved. All positions recalculated."), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(Lang.t("取消", "Cancel"), null)
                .show();
    }

    private EditText addField(LinearLayout form, String label, double value) {
        form.addView(Ui.text(this, label, 13, Ui.MUTED, false));
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setText(String.valueOf(value));
        e.setSelectAllOnFocus(true);
        form.addView(e);
        return e;
    }

    static double parseOr(EditText e, double fallback) {
        try {
            double v = Double.parseDouble(e.getText().toString().trim());
            return v > 0 ? v : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }


    /** 齿轮设置面板：语言切换、检查更新、费率/汇率设置入口。 */
    private void showAppSettings() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));

        form.addView(Ui.text(this, Lang.t("语言 Language", "Language 语言"), 13, Ui.MUTED, false));
        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        Button zhBtn = Ui.button(this, "中文",
                !Lang.isEn() ? Ui.ACCENT : Color.rgb(238, 242, 248),
                !Lang.isEn() ? Color.WHITE : Ui.TEXT);
        Button enBtn = Ui.button(this, "EN",
                Lang.isEn() ? Ui.ACCENT : Color.rgb(238, 242, 248),
                Lang.isEn() ? Color.WHITE : Ui.TEXT);
        langRow.addView(zhBtn, weightParams(44));
        langRow.addView(enBtn, weightParams(44));
        form.addView(langRow);

        form.addView(Ui.spacer(this, 12));
        form.addView(Ui.text(this, Lang.t("当前版本 v", "Current version v") + currentVersion(),
                13, Ui.MUTED, false));
        Button updateBtn = Ui.button(this, Lang.t("检查更新", "Check for updates"),
                Color.rgb(238, 242, 248), Ui.ACCENT);
        LinearLayout.LayoutParams upLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        upLp.setMargins(0, Ui.dp(this, 6), 0, 0);
        form.addView(updateBtn, upLp);

        Button feesBtn = Ui.button(this, Lang.t("费率 / 汇率设置", "Fees / FX settings"),
                Color.rgb(238, 242, 248), Ui.ACCENT);
        LinearLayout.LayoutParams feeLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        feeLp.setMargins(0, Ui.dp(this, 8), 0, 0);
        form.addView(feesBtn, feeLp);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(Lang.t("设置", "Settings"))
                .setView(form)
                .setNegativeButton(Lang.t("关闭", "Close"), null)
                .create();
        zhBtn.setOnClickListener(v -> {
            if (Lang.isEn()) {
                Lang.setEnglish(false);
                Store.saveLanguage(this, false);
                dialog.dismiss();
                recreate();
            }
        });
        enBtn.setOnClickListener(v -> {
            if (!Lang.isEn()) {
                Lang.setEnglish(true);
                Store.saveLanguage(this, true);
                dialog.dismiss();
                recreate();
            }
        });
        updateBtn.setOnClickListener(v -> {
            dialog.dismiss();
            checkUpdate(true);
        });
        feesBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showSettingsDialog();
        });
        dialog.show();
    }

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0.5.0";
        }
    }

    /**
     * 检查更新（GitHub Releases）。自动检查：后台查、失败静默、
     * 同一新版只提示一次（忽略后记住该版本）；手动检查明确反馈结果。
     */
    private void checkUpdate(boolean manual) {
        if (manual) {
            Toast.makeText(this, Lang.t("正在检查更新…", "Checking for updates…"),
                    Toast.LENGTH_SHORT).show();
        }
        new Thread(() -> {
            UpdateChecker.Release release = null;
            try {
                release = UpdateChecker.fetchLatest();
            } catch (Exception ignored) {
                // 自动检查失败静默跳过，绝不打扰、不影响行情刷新
            }
            final UpdateChecker.Release result = release;
            runOnUiThread(() -> {
                if (result == null) {
                    if (manual) {
                        Toast.makeText(this,
                                Lang.t("检查失败，请稍后再试", "Check failed, please try again later"),
                                Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                if (!UpdateChecker.isNewer(result.tag, currentVersion())) {
                    if (manual) {
                        Toast.makeText(this,
                                Lang.t("已是最新版本 v", "Already up to date (v")
                                        + currentVersion() + Lang.t("）", ")"),
                                Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                if (!manual) {
                    String ignored = getSharedPreferences("simulated_portfolio", MODE_PRIVATE)
                            .getString("ignored_update_version", "");
                    if (result.tag.equals(ignored)) return; // 同一新版只提示一次
                }
                showUpdateDialog(result);
            });
        }).start();
    }

    private void showUpdateDialog(UpdateChecker.Release release) {
        Runnable ignore = () -> getSharedPreferences("simulated_portfolio", MODE_PRIVATE)
                .edit().putString("ignored_update_version", release.tag).apply();
        new AlertDialog.Builder(this)
                .setTitle(Lang.t("发现新版本", "New version available"))
                .setMessage(Lang.t("当前版本 v", "Current version v") + currentVersion()
                        + Lang.t("，最新版本 ", ", latest version ") + release.tag
                        + Lang.t("。去下载新版安装包？", ". Download the new APK?"))
                .setPositiveButton(Lang.t("去下载", "Download"), (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)));
                    } catch (Exception e) {
                        Toast.makeText(this,
                                Lang.t("打不开浏览器，请稍后再试", "Could not open browser, please try again later"),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(Lang.t("以后再说", "Later"), (d, w) -> ignore.run())
                .setOnCancelListener(d -> ignore.run())
                .show();
    }

    private void refreshQuotes(boolean fromUser) {
        if (refreshing) return;
        if (positions.isEmpty()) {
            if (fromUser) {
                Toast.makeText(this, Lang.t("还没有持仓，先添加股票再刷新", "No positions yet. Add a stock first."),
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        refreshing = true;
        updateRefreshUi();
        List<String> symbols = new ArrayList<>();
        for (Position p : positions) {
            String s = p.sinaSymbol();
            if (!symbols.contains(s)) symbols.add(s);
        }
        new Thread(() -> {
            String error = null;
            Map<String, QuoteClient.Quote> quotes = null;
            try {
                quotes = QuoteClient.fetchQuotes(symbols);
            } catch (Exception e) {
                error = e.getMessage();
            }
            final Map<String, QuoteClient.Quote> result = quotes;
            final String err = error;
            runOnUiThread(() -> {
                refreshing = false;
                int updated = 0, failed = 0;
                if (result != null) {
                    QuoteClient.Quote fx = result.get("fx_susdcny");
                    if (fx != null && fx.price > 5 && fx.price < 9) {
                        settings.currentFx = fx.price;
                    }
                    QuoteClient.Quote hkFx = result.get("fx_shkdcny");
                    if (hkFx != null && hkFx.price > 0.5 && hkFx.price < 1.2) {
                        settings.hkCurrentFx = hkFx.price;
                    }
                    Store.saveSettings(this, settings);
                    for (Position p : positions) {
                        QuoteClient.Quote q = result.get(p.sinaSymbol());
                        if (q != null && q.price > 0) {
                            p.currentPrice = q.price;
                            p.quoteDate = q.date;
                            p.prevClose = q.prevClose;
                            p.manual = false;
                            updated++;
                        } else {
                            failed++; // 保留旧价，不清零
                        }
                    }
                    Store.savePositions(this, positions);
                }
                render();
                if (statusText != null) {
                    if (result == null) {
                        statusText.setText(Lang.t("行情刷新失败（", "Quote refresh failed (") + err + Lang.t("），已保留上次价格 · ", "). Keeping last prices · ")
                                + statusLine());
                    } else if (failed > 0) {
                        statusText.setText(Lang.t("已刷新 ", "Refreshed ") + updated + Lang.t(" 只，", " positions, ") + failed
                                + Lang.t(" 只拉取失败保留旧价 · ", " failed, keeping old prices · ") + statusLine());
                    } else {
                        statusText.setText(Lang.t("行情已刷新 · ", "Quotes refreshed · ") + statusLine());
                    }
                }
            });
        }).start();
    }
}
