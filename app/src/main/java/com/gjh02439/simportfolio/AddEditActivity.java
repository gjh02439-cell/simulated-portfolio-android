package com.gjh02439.simportfolio;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 添加/编辑股票：输入代码查行情 → 最低买入告知（可一键按最低单位填好）→ 选数量/买入价/分组（+预算工具）
 * → 模拟预演（本金、立刻卖出、回本价、情景表）→ 确认加入。
 */
public class AddEditActivity extends Activity {
    private FeeSettings settings;
    private int editIndex = -1;
    private Position editing;

    private EditText codeInput, nameInput, buyPriceInput, budgetInput, lotSizeInput, qtyInput;
    private TextView quoteInfo, minBuyInfo, ruleInfo, budgetInfo, qtyUnitText, subText;
    private TextView marketStatusText, buyPriceFxHint;
    private LinearLayout previewBox, lotRow;
    private RadioGroup groupRadio;
    private Button confirmBtn, queryBtn, minBuyBtn, queryMinBtn, oneClickBtn;
    private final List<Button> qtyChips = new ArrayList<>();
    private final List<Button> marketBtns = new ArrayList<>();

    private Position.Market market;
    private Position.Market selectedMarket; // 用户在市场选择里选的市场，null=按代码自动识别
    private QuoteClient.Quote quote;   // 查询到的行情，null 表示未查到/手动
    private double units = 1;          // 手/股/克（黄金克数可为小数，如2.5克）
    private boolean fxRefreshed = false; // 本次是否已刷新到美元/港币汇率
    private static final int QUERY_PLAIN = 0;      // 只查行情
    private static final int QUERY_MIN_BUY = 1;    // 查价后按最低买入填好
    private static final int QUERY_ONE_CLICK = 2;  // 查最新价后直接一键添加
    private boolean manualMode = false;
    private boolean minBuySelected = false;  // 是否选中「最低买入」一键选项
    private boolean programmaticChange = false; // 程序填价时不取消最低买入选中

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Lang.init(Store.loadLanguage(this));
        settings = Store.loadSettings(this);
        editIndex = getIntent().getIntExtra("index", -1);
        if (editIndex >= 0) {
            List<Position> all = Store.loadPositions(this);
            if (editIndex < all.size()) editing = all.get(editIndex);
        }
        buildUi();
        if (editing != null) prefillFromEditing();
        updatePreview();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24));
        scroll.addView(root);

        TextView title = Ui.text(this, editing != null ? Lang.t("编辑模拟持仓", "Edit position") : Lang.t("添加股票模拟", "Add stock (simulation)"),
                20, Ui.TEXT, true);
        title.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 4));
        root.addView(title);
        subText = Ui.text(this, marketHintText(), 12, Ui.MUTED, false);
        subText.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(subText);
        marketStatusText = Ui.text(this, "", 11, Ui.MUTED, false);
        marketStatusText.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(marketStatusText);
        updateMarketStatus();

        // 1. 查行情
        LinearLayout card1 = Ui.card(this);
        card1.addView(Ui.text(this, Lang.t("① 选择市场和股票", "1. Choose market and stock"), 15, Ui.TEXT, true));
        card1.addView(buildMarketSelector());
        LinearLayout codeRow = new LinearLayout(this);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        codeInput = new EditText(this);
        codeInput.setHint(Lang.t("股票代码", "Stock code"));
        codeInput.setSingleLine(true);
        codeInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        codeInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                // 输代码即按识别出的市场更新数量单位/chips/状态行
                if (selectedMarket == null) {
                    market = Position.detectMarket(s.toString());
                }
                refreshQtyChips();
                updateMarketStatus();
                if (lotRow != null) {
                    lotRow.setVisibility(currentMarket() == Position.Market.HK
                            ? View.VISIBLE : View.GONE);
                }
            }
        });
        codeRow.addView(codeInput, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        queryBtn = Ui.button(this, Lang.t("查询行情", "Quote"), Ui.ACCENT, Color.WHITE);
        queryBtn.setOnClickListener(v -> queryQuote(QUERY_PLAIN));
        codeRow.addView(queryBtn);
        card1.addView(codeRow);
        // 一键键：查当前行情 → 算最低买入 → 自动填好数量与买入价 → 出预演
        queryMinBtn = Ui.button(this, Lang.t("查询最低买入价（一键查价并自动填好）", "Check minimum buy (auto-fill)"),
                Ui.ACCENT, Color.WHITE);
        queryMinBtn.setTextSize(15);
        queryMinBtn.setSingleLine(false);
        LinearLayout.LayoutParams qmLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        queryMinBtn.setMinHeight(Ui.dp(this, 48));
        qmLp.setMargins(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        queryMinBtn.setLayoutParams(qmLp);
        queryMinBtn.setOnClickListener(v -> queryQuote(QUERY_MIN_BUY));
        card1.addView(queryMinBtn);
        card1.addView(Ui.text(this,
                Lang.t("选好市场、输完代码，点上面这个键：自动拉当前行情、算最低买入", "Pick a market, enter the code, then tap the button above: it fetches the quote, works out the minimum buy ")
                        + Lang.t("（含费用）、填好数量和买入价，你只需选长期/短期后确认加入。", "(fees included) and fills quantity and buy price. Just pick Long-term/Short-term and confirm."),
                11, Ui.MUTED, false));
        // 港股每手股数（接口查不到，用户填写）
        lotRow = new LinearLayout(this);
        lotRow.setOrientation(LinearLayout.VERTICAL);
        lotRow.setVisibility(View.GONE);
        lotSizeInput = labeledInput(lotRow,
                Lang.t("每手股数（港股每手因股票而异，请核对该股每手股数）", "Shares per lot (varies by HK stock — please verify)"), Lang.t("如 100", "e.g. 100"));
        lotSizeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        lotSizeInput.setText("100");
        watch(lotSizeInput);
        lotRow.addView(Ui.text(this,
                Lang.t("⚠ 港股每手股数每只股票都可能不同（如100/200/500/1000股），", "⚠ HK lot size differs per stock (e.g. 100/200/500/1000 shares) ")
                        + Lang.t("行情接口查不到，请按该股实际每手股数填写，填错最低买入金额会算错。", "and cannot be fetched. Enter the actual lot size or the minimum-buy amount will be wrong."),
                11, Color.rgb(217, 119, 6), true));
        card1.addView(lotRow);
        quoteInfo = Ui.text(this, Lang.t("还没查询。查到行情后会显示名称、现价和最低买入金额。", "Not checked yet. Name, price and minimum buy will appear here."),
                13, Ui.MUTED, false);
        card1.addView(quoteInfo);
        nameInput = labeledInput(card1, Lang.t("名称（查到行情自动填，也可手动改）", "Name (auto-filled from quote, editable)"), Lang.t("公司名称", "Company name"));
        root.addView(card1);

        // 2. 最低买入 + 规则要点
        LinearLayout card2 = Ui.card(this);
        card2.addView(Ui.text(this, Lang.t("② 最低买入与规则", "2. Minimum buy and rules"), 15, Ui.TEXT, true));
        minBuyInfo = Ui.text(this, Lang.t("先查询行情，这里会告诉你最低买多少、要多少钱、涨多少才回本。", "Check the quote first — minimum quantity, cost and breakeven rise will show here."),
                13, Ui.TEXT, false);
        card2.addView(minBuyInfo);
        ruleInfo = Ui.text(this, "", 12, Ui.MUTED, false);
        card2.addView(ruleInfo);
        root.addView(card2);

        // 3. 数量/价格/分组/预算
        LinearLayout card3 = Ui.card(this);
        card3.addView(Ui.text(this, Lang.t("③ 选择数量、买入价、分组", "3. Quantity, buy price, group"), 15, Ui.TEXT, true));
        minBuyBtn = Ui.button(this, Lang.t("最低买入（先查询行情）", "Minimum buy (check quote first)"),
                Color.rgb(238, 242, 248), Ui.ACCENT);
        minBuyBtn.setTextSize(15);
        minBuyBtn.setSingleLine(false);
        LinearLayout.LayoutParams minLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        minBuyBtn.setMinHeight(Ui.dp(this, 48));
        minLp.setMargins(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        minBuyBtn.setLayoutParams(minLp);
        minBuyBtn.setOnClickListener(v -> applyMinBuy());
        card3.addView(minBuyBtn);
        card3.addView(Ui.text(this,
                Lang.t("点「最低买入」按当前现价一键填好最低可买单位，下面预演随即更新；", "Tap “Minimum buy” to fill the smallest buyable unit at the current price; the preview updates at once. ")
                        + Lang.t("也可以手动改数量和买入价。", "You can also edit quantity and buy price manually."),
                11, Ui.MUTED, false));
        // 数量行：标签 + 减号 + 输入框 + 加号 + 单位，四件同排齐全；
        // 减/加等宽等高（44dp），输入框占剩余宽度，单位只显示一个字不挤压。
        LinearLayout qtyRow = new LinearLayout(this);
        qtyRow.setOrientation(LinearLayout.HORIZONTAL);
        qtyRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams qtyRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        qtyRowLp.setMargins(0, Ui.dp(this, 6), 0, Ui.dp(this, 2));
        qtyRow.setLayoutParams(qtyRowLp);
        TextView qtyLabel = Ui.text(this, Lang.t("买入数量", "Quantity"), 13, Ui.MUTED, false);
        qtyLabel.setSingleLine(true);
        qtyRow.addView(qtyLabel);
        Button minus = Ui.button(this, "−", Color.rgb(238, 242, 248), Ui.TEXT);
        minus.setTextSize(18);
        minus.setPadding(0, 0, 0, 0);
        minus.setOnClickListener(v -> stepUnits(-1));
        LinearLayout.LayoutParams stepLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        stepLp.setMargins(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
        qtyRow.addView(minus, stepLp);
        qtyInput = new EditText(this);
        qtyInput.setSingleLine(true);
        qtyInput.setGravity(Gravity.CENTER);
        qtyInput.setTextSize(16);
        qtyInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        qtyInput.setText("1");
        qtyInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (!programmaticChange) minBuySelected = false;
                updatePreview();
            }
        });
        qtyRow.addView(qtyInput, new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1));
        Button plus = Ui.button(this, "＋", Color.rgb(238, 242, 248), Ui.TEXT);
        plus.setTextSize(18);
        plus.setPadding(0, 0, 0, 0);
        plus.setOnClickListener(v -> stepUnits(1));
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(
                Ui.dp(this, 44), Ui.dp(this, 44));
        plusLp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        qtyRow.addView(plus, plusLp);
        qtyUnitText = Ui.text(this, "", 14, Ui.TEXT, false);
        qtyUnitText.setSingleLine(true);
        qtyUnitText.setGravity(Gravity.CENTER);
        qtyRow.addView(qtyUnitText, new LinearLayout.LayoutParams(
                Ui.dp(this, 28), Ui.dp(this, 44)));
        card3.addView(qtyRow);
        // 快捷数量 chips（等宽等高对齐，文案随市场变化）
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 4; i++) {
            Button chip = Ui.button(this, "", Color.rgb(238, 242, 248), Ui.ACCENT);
            chip.setTextSize(14);
            chip.setPadding(0, 0, 0, 0);
            final int idx = i;
            chip.setOnClickListener(v -> {
                double[] vals = chipValues();
                setUnits(vals[idx]);
                minBuySelected = vals[idx] == 1;
                updatePreview();
            });
            qtyChips.add(chip);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    Ui.dp(this, 40), 1);
            lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 4), Ui.dp(this, 3), Ui.dp(this, 4));
            chipRow.addView(chip, lp);
        }
        card3.addView(chipRow);
        card3.addView(Ui.text(this,
                Lang.t("数量可直接输入：A股/港股填手数，美股/N股填股数，", "Type the quantity directly: lots for A-shares/HK, shares for US/N-shares, ")
                        + Lang.t("黄金填克数（可填小数如2.5克，本APP假设最低1克）。", "grams for gold (decimals OK, e.g. 2.5g; minimum assumed 1g)."),
                11, Ui.MUTED, false));

        buyPriceInput = labeledInput(card3, Lang.t("买入价（默认现价，可改）", "Buy price (defaults to current price)"), Lang.t("如 10.00", "e.g. 10.00"));
        buyPriceInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        watch(buyPriceInput);
        buyPriceFxHint = Ui.text(this, "", 12, Ui.ACCENT, false);
        card3.addView(buyPriceFxHint);
        buyPriceInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (!programmaticChange) minBuySelected = false;
            }
        });

        card3.addView(Ui.text(this, Lang.t("分组", "Group"), 13, Ui.MUTED, false));
        groupRadio = new RadioGroup(this);
        groupRadio.setOrientation(RadioGroup.HORIZONTAL);
        String[] groups = {Lang.t("长期", "Long-term"), Lang.t("短期", "Short-term"), Lang.t("例外（不计入）", "Excluded")};
        for (int i = 0; i < groups.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(groups[i]);
            rb.setTextSize(14);
            rb.setSingleLine(true);
            rb.setId(i + 1);
            groupRadio.addView(rb, new RadioGroup.LayoutParams(0,
                    RadioGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        groupRadio.check(1); // 默认长期
        groupRadio.setOnCheckedChangeListener((g, id) -> updatePreview());
        card3.addView(groupRadio);

        budgetInput = labeledInput(card3, Lang.t("预算小工具：你打算投入多少钱（元）？", "Budget tool: how much will you invest (CNY)?"), Lang.t("如 500", "e.g. 500"));
        budgetInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        watch(budgetInput);
        budgetInfo = Ui.text(this, "", 13, Ui.TEXT, false);
        card3.addView(budgetInfo);
        root.addView(card3);

        // 4. 模拟预演
        LinearLayout card4 = Ui.card(this);
        card4.addView(Ui.text(this, Lang.t("④ 模拟结果预演（改上面任何一项，这里实时重算）", "4. Simulation preview (updates as you edit)"),
                15, Ui.TEXT, true));
        previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        card4.addView(previewBox);
        root.addView(card4);

        oneClickBtn = Ui.button(this, Lang.t("一键添加（按最新价）", "Add now (at latest price)"), Ui.ACCENT, Color.WHITE);
        oneClickBtn.setTextSize(16);
        LinearLayout.LayoutParams ocLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        ocLp.setMargins(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), 0);
        oneClickBtn.setLayoutParams(ocLp);
        oneClickBtn.setOnClickListener(v -> oneClickAdd());
        if (editing == null) root.addView(oneClickBtn);
        if (editing == null) root.addView(Ui.text(this,
                Lang.t("一键添加：数量填好后点它，自动查最新价、填买入价并直接加入", "Add now: with quantity filled, it fetches the latest price and adds the position ")
                        + Lang.t("（分组用上面选的，默认长期；没开盘时会先弹确认框）。", "(group as selected above, default Long-term; a confirmation appears if the market is closed)."),
                11, Ui.MUTED, false));
        confirmBtn = Ui.button(this, editing != null ? Lang.t("确认保存", "Save") : Lang.t("确认加入模拟", "Confirm simulation"),
                Ui.ACCENT, Color.WHITE);
        confirmBtn.setTextSize(16);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        lp.setMargins(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), 0);
        confirmBtn.setLayoutParams(lp);
        confirmBtn.setOnClickListener(v -> confirm());
        root.addView(confirmBtn);

        setContentView(scroll);
    }

    /** 市场选择：A股/港股/美股 一行，N股/黄金 一行，等宽等高对齐；再点一次取消选择回到自动识别。 */
    private LinearLayout buildMarketSelector() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        Position.Market[][] rows = {
                {Position.Market.A_SHARE, Position.Market.HK, Position.Market.US},
                {Position.Market.N_SHARE, Position.Market.GOLD}};
        for (Position.Market[] rowMarkets : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (Position.Market m : rowMarkets) {
                Button b = Ui.button(this, Position.marketLabel(m),
                        Color.rgb(238, 242, 248), Ui.TEXT);
                b.setPadding(0, 0, 0, 0);
                b.setTag(m);
                b.setOnClickListener(v -> {
                    selectedMarket = selectedMarket == m ? null : m;
                    market = selectedMarket;
                    refreshMarketSelector();
                    updatePreview();
                });
                marketBtns.add(b);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        Ui.dp(this, 44), 1);
                lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                row.addView(b, lp);
            }
            // 第二行补一个等宽空位，保证与第一行按钮同宽对齐
            if (rowMarkets.length < 3) {
                View spacer = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        Ui.dp(this, 44), 1);
                lp.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                row.addView(spacer, lp);
            }
            box.addView(row);
        }
        return box;
    }

    private void refreshMarketSelector() {
        for (Button b : marketBtns) {
            boolean sel = b.getTag() == selectedMarket;
            b.setTextColor(sel ? Color.WHITE : Ui.TEXT);
            setBtnBg(b, sel ? Ui.ACCENT : Color.rgb(238, 242, 248));
        }
        if (subText != null) subText.setText(marketHintText());
        if (codeInput != null) codeInput.setHint(codeHintText());
        if (lotRow != null) {
            lotRow.setVisibility(currentMarket() == Position.Market.HK
                    ? View.VISIBLE : View.GONE);
        }
        updateMarketStatus();
        refreshQtyChips();
    }

    /** 添加页状态行：选了市场只显示该市场（含下一开盘日），没选显示 A股/港股/美股三行。 */
    private void updateMarketStatus() {
        if (marketStatusText == null) return;
        long now = System.currentTimeMillis();
        Position.Market m = selectedMarket != null ? selectedMarket : market;
        if (m == null) {
            marketStatusText.setText(TradingCalendar.homeStatusLines(now)
                    + Lang.t("\n没开盘时真实下单买不了；模拟添加会先弹确认框。", "\nReal orders cannot fill while closed; adding will ask for confirmation first."));
        } else {
            marketStatusText.setText(TradingCalendar.statusLine(m, now)
                    + (m == Position.Market.GOLD
                            ? Lang.t("（黄金9999按上金所交易日，近似用A股日历）", " (Gold AU9999 follows SGE trading days, approximated with the A-share calendar)") : "")
                    + Lang.t("\n没开盘时真实下单买不了；模拟添加会先弹确认框。", "\nReal orders cannot fill while closed; adding will ask for confirmation first."));
        }
    }

    /** 快捷数量档位：黄金1/2/5/10克，A股港股1/2/5/10手，美股N股1/5/10/50股。 */
    private double[] chipValues() {
        Position.Market m = currentMarket();
        if (m == Position.Market.US || m == Position.Market.N_SHARE) {
            return new double[]{1, 5, 10, 50};
        }
        return new double[]{1, 2, 5, 10};
    }

    private void refreshQtyChips() {
        Position.Market m = currentMarket();
        double[] vals = chipValues();
        // 单位按市场只显示一个字（手/股/克）；还没选市场/输代码时只显示数字，不挤成一串
        String unit = m != null ? Position.unitName(m) : "";
        for (int i = 0; i < qtyChips.size() && i < vals.length; i++) {
            Button chip = qtyChips.get(i);
            chip.setText(Ui.qty(vals[i]) + unit);
            boolean sel = Math.abs(units - vals[i]) < 1e-9;
            chip.setTextColor(sel ? Color.WHITE : Ui.ACCENT);
            setBtnBg(chip, sel ? Ui.ACCENT : Color.rgb(238, 242, 248));
        }
        if (qtyUnitText != null) {
            qtyUnitText.setText(unit);
        }
    }

    /** 程序填数量（步进/chips/最低买入/编辑预填），不误触手动改动逻辑。 */
    private void setUnits(double v) {
        units = v;
        if (qtyInput != null) {
            programmaticChange = true;
            qtyInput.setText(Ui.qty(v));
            programmaticChange = false;
        }
    }

    /** 步进：手/股每次±1，黄金每次±1克；减号不低于最低单位（1手/1股/1克）。 */
    private void stepUnits(int delta) {
        double cur = parseInput(qtyInput, units);
        double v = currentMarket() == Position.Market.GOLD
                ? cur + delta
                : Math.round(cur) + delta;
        setUnits(Math.max(1, v));
        minBuySelected = false;
        updatePreview();
    }

    /** 当前外币汇率（美股/N股美元、港股港币）；人民币市场返回1。 */
    private double fxRate(Position.Market m) {
        if (m == Position.Market.HK) return settings.hkCurrentFx;
        if (m == Position.Market.US || m == Position.Market.N_SHARE) {
            return settings.currentFx;
        }
        return 1.0;
    }

    private boolean fxIsPlaceholder(Position.Market m) {
        if (fxRefreshed) return false;
        if (m == Position.Market.HK) return Math.abs(settings.hkCurrentFx - 0.85) < 1e-9;
        if (m == Position.Market.US || m == Position.Market.N_SHARE) {
            return Math.abs(settings.currentFx - 7.0) < 1e-9;
        }
        return false;
    }

    /**
     * 本次买入实际用的买入汇率：编辑已有持仓保留其买入时汇率；
     * 新添加时用户手动改过买入汇率则用手动值，否则同步当前刷新到的汇率，
     * 保证公式约值、成交金额、本金同一口径。
     */
    private double draftBuyFx(Position.Market m) {
        if (m == null) return 1.0;
        if (editing != null && editing.buyFx > 0) return editing.buyFx;
        return Calc.defaultBuyFx(m, settings);
    }

    private boolean buyFxIsManual(Position.Market m) {
        if (editing != null && editing.buyFx > 0) return false;
        if (m == Position.Market.HK) return settings.hkBuyFxManual;
        if (m == Position.Market.US || m == Position.Market.N_SHARE) {
            return settings.buyFxManual;
        }
        return false;
    }

    /** 外币价的人民币约值文案，如「$127.53/股 ≈ ¥853.51/股（汇率6.6926）」。 */
    private String fxApproxText(Position.Market m, double foreignPrice) {
        return fxApproxText(m, foreignPrice, fxRate(m), false);
    }

    private String fxApproxText(Position.Market m, double foreignPrice,
                                double fx, boolean manualFx) {
        if (m == null || foreignPrice <= 0
                || m == Position.Market.A_SHARE || m == Position.Market.GOLD) {
            return "";
        }
        return Position.currencySymbol(m) + Ui.price(foreignPrice) + Lang.t("/股 ≈ ¥", "/sh ≈ ¥")
                + Ui.price(foreignPrice * fx) + Lang.t("/股（", "/sh (")
                + (manualFx ? Lang.t("买入汇率", "buy FX ") : Lang.t("汇率", "FX "))
                + String.format(Locale.CHINA, "%.4f", fx)
                + (manualFx ? Lang.t("，手动设置", ", manual")
                        : fxIsPlaceholder(m) ? Lang.t("，占位汇率，查行情后自动更新", ", placeholder FX, auto-updates after quote check") : "")
                + "）";
    }

    private String marketHintText() {
        if (selectedMarket == null) {
            return Lang.t("先选市场，或直接输代码自动识别：A股6位数字、港股5位数字、", "Pick a market first, or enter a code to auto-detect: A-shares 6 digits, HK 5 digits, ")
                    + Lang.t("美股字母代码、黄金 AU9999；N股请先点「N股」再输代码。", "US ticker letters, gold AU9999. For N-shares, tap “N-shares” first.");
        }
        switch (selectedMarket) {
            case A_SHARE: return Lang.t("A股：填6位代码（如600000；ETF如510300也可按A股添加）。", "A-shares: 6-digit code (e.g. 600000; ETFs like 510300 also work).");
            case HK: return Lang.t("港股：填5位代码（不足5位自动补0，也可填 hk 开头），", "HK: 5-digit code (zero-padded, hk prefix OK), ")
                    + Lang.t("港币计价，每手股数请核对后填写。", "priced in HKD. Verify shares per lot.");
            case US: return Lang.t("美股：填字母代码，美元计价，整股1股起。", "US: ticker letters, USD, whole shares from 1 share.");
            case N_SHARE: return Lang.t("N股：中国公司在美国上市的股票，填字母代码，", "N-shares: Chinese companies listed in the US. Ticker letters, ")
                    + Lang.t("规矩和美股一样（美元计价、整股1股起）。", "same rules as US stocks (USD, whole shares from 1).");
            default: return Lang.t("黄金9999：代码 AU9999，按克买。", "Gold AU9999: code AU9999, bought by the gram.");
        }
    }

    private String codeHintText() {
        if (selectedMarket == null) return Lang.t("股票代码", "Stock code");
        switch (selectedMarket) {
            case A_SHARE: return Lang.t("A股6位代码", "A-share 6-digit code");
            case HK: return Lang.t("港股5位代码", "HK 5-digit code");
            case US: return Lang.t("美股字母代码", "US ticker");
            case N_SHARE: return Lang.t("N股字母代码", "N-share ticker");
            default: return "AU9999";
        }
    }

    /** 当前市场：用户选了以选择为准，没选按代码自动识别。 */
    private Position.Market currentMarket() {
        if (selectedMarket != null) return selectedMarket;
        if (market != null) return market;
        return codeInput == null ? null
                : Position.detectMarket(codeInput.getText().toString());
    }

    /** 港股每手股数（用户填写，默认100）。 */
    private int lotSize() {
        if (lotSizeInput == null) return 100;
        try {
            int v = Integer.parseInt(lotSizeInput.getText().toString().trim());
            return v > 0 ? v : 100;
        } catch (Exception e) {
            return 100;
        }
    }

    private EditText labeledInput(LinearLayout parent, String label, String hint) {
        parent.addView(Ui.text(this, label, 13, Ui.MUTED, false));
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        parent.addView(e);
        return e;
    }

    private void watch(EditText e) {
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { updatePreview(); }
        });
    }

    private void prefillFromEditing() {
        market = editing.market;
        selectedMarket = editing.market;
        lotSizeInput.setText(String.valueOf(editing.lotSize > 0 ? editing.lotSize : 100));
        refreshMarketSelector();
        codeInput.setText(editing.code);
        nameInput.setText(editing.name);
        programmaticChange = true;
        buyPriceInput.setText(String.valueOf(editing.buyPrice));
        programmaticChange = false;
        setUnits(Math.max(1, editing.quantity
                / Position.unitQuantity(editing.market, editing.lotSize)));
        groupRadio.check(editing.group == Position.Group.LONG ? 1
                : editing.group == Position.Group.SHORT ? 2 : 3);
        quote = new QuoteClient.Quote();
        quote.name = editing.name;
        quote.price = editing.currentPrice;
        quote.prevClose = editing.prevClose;
        quote.date = editing.quoteDate;
        manualMode = editing.manual;
        quoteInfo.setText(Lang.t("现价 ", "Price ") + Position.currencySymbol(market) + Ui.price(quote.price)
                + (quote.date == null || quote.date.isEmpty() ? "" : "（" + quote.date + "）")
                + (manualMode ? Lang.t("，手动价格未刷新", ", manual price, not refreshed") : "")
                + Lang.t("。可点「查询行情」更新。", ". Tap “Quote” to update."));
        updateMinBuyInfo();
    }

    /**
     * 查询行情。QUERY_MIN_BUY（「查询最低买入价」一键键）查到后自动按最低买入
     * 填好数量与买入价并呈现预演；QUERY_ONE_CLICK（「一键添加」）查到最新价后
     * 按已填数量直接加入（休市仍弹确认框）；查询失败明确提示且不乱填。
     */
    private void queryQuote(int mode) {
        String raw = codeInput.getText().toString().trim();
        Position.Market detected;
        if (selectedMarket != null) {
            if (!Position.isValidCode(raw, selectedMarket)) {
                quoteInfo.setText(Lang.t("代码和所选市场对不上：", "Code does not match the selected market: ") + marketHintText());
                quoteInfo.setTextColor(Ui.UP);
                return;
            }
            detected = selectedMarket;
        } else {
            detected = Position.detectMarket(raw);
            if (detected == null) {
                quoteInfo.setText(Lang.t("代码看不懂：A股6位数字、港股5位数字、", "Unrecognized code: A-shares 6 digits, HK 5 digits, ")
                        + Lang.t("美股字母代码、黄金填 AU9999；N股请先点「N股」再输代码。", "US ticker letters, gold AU9999. For N-shares, tap “N-shares” first."));
                quoteInfo.setTextColor(Ui.UP);
                return;
            }
        }
        market = detected;
        refreshMarketSelector();
        String code = Position.normalizeCode(raw, market);
        codeInput.setText(code);
        quoteInfo.setTextColor(Ui.MUTED);
        quoteInfo.setText(Lang.t("正在查询 ", "Checking ") + code + Lang.t(" 行情…", " quote…"));
        queryBtn.setEnabled(false);
        queryMinBtn.setEnabled(false);
        queryMinBtn.setText(Lang.t("查询中…", "Checking…"));
        if (oneClickBtn != null) {
            oneClickBtn.setEnabled(false);
            oneClickBtn.setText(Lang.t("查询最新价中…", "Fetching latest price…"));
        }
        Position probe = new Position(code, "", market, Position.Group.SHORT, 1, 1);
        new Thread(() -> {
            QuoteClient.Quote q = null;
            String error = null;
            try {
                Map<String, QuoteClient.Quote> map =
                        QuoteClient.fetchQuotes(java.util.Collections.singletonList(
                                probe.sinaSymbol()));
                q = map.get(probe.sinaSymbol());
                QuoteClient.Quote fx = map.get("fx_susdcny");
                if (fx != null && fx.price > 5 && fx.price < 9) {
                    settings.currentFx = fx.price;
                    // 买入汇率同步为当前汇率（用户手动改过则尊重手动值）
                    if (!settings.buyFxManual) settings.buyFx = fx.price;
                    fxRefreshed = true;
                }
                QuoteClient.Quote hkFx = map.get("fx_shkdcny");
                if (hkFx != null && hkFx.price > 0.5 && hkFx.price < 1.2) {
                    settings.hkCurrentFx = hkFx.price;
                    if (!settings.hkBuyFxManual) settings.hkBuyFx = hkFx.price;
                    fxRefreshed = true;
                }
                Store.saveSettings(this, settings);
            } catch (Exception e) {
                error = e.getMessage();
            }
            final QuoteClient.Quote result = q;
            final String err = error;
            runOnUiThread(() -> {
                queryBtn.setEnabled(true);
                queryMinBtn.setEnabled(true);
                queryMinBtn.setText(Lang.t("查询最低买入价（一键查价并自动填好）", "Check minimum buy (auto-fill)"));
                if (oneClickBtn != null) {
                    oneClickBtn.setEnabled(true);
                    oneClickBtn.setText(Lang.t("一键添加（按最新价）", "Add now (at latest price)"));
                }
                if (result == null || result.price <= 0) {
                    quote = null;
                    manualMode = true;
                    minBuySelected = false;
                    quoteInfo.setTextColor(Ui.UP);
                    quoteInfo.setText(Lang.t("没查到 ", "No quote found for ") + code + Lang.t(" 的行情", "")
                            + (err != null ? "（" + err + "）" : Lang.t("（代码可能有误或停牌）", "(code may be wrong or suspended)"))
                            + Lang.t("。你可以手动填名称和买入价添加，现价先按买入价算并标注未刷新；", ". You can enter name and buy price manually; current price will equal buy price and be marked not refreshed. ")
                            + Lang.t("价格为0的持仓不允许添加。", "Positions with price 0 cannot be added."));
                } else {
                    quote = result;
                    manualMode = false;
                    quoteInfo.setTextColor(Ui.TEXT);
                    String sym = Position.currencySymbol(market);
                    StringBuilder qi = new StringBuilder();
                    qi.append(result.name).append(" ").append(code)
                            .append(Lang.t("  现价 ", "  Price ")).append(sym).append(Ui.price(result.price))
                            .append("  ").append(Ui.pct(result.changePct));
                    if ((market == Position.Market.A_SHARE || market == Position.Market.HK)
                            && result.prevClose > 0) {
                        qi.append(Lang.t("\n昨收 ", "\nPrev close ")).append(Ui.price(result.prevClose));
                        if (result.open > 0) {
                            qi.append(Lang.t(" · 今开 ", " · Open ")).append(Ui.price(result.open));
                            String ol = Rules.openLabel(result.open, result.prevClose);
                            if (!ol.isEmpty()) qi.append("（").append(ol).append("）");
                        }
                        if (result.high > 0 && result.low > 0) {
                            qi.append(Lang.t(" · 最高 ", " · High ")).append(Ui.price(result.high))
                                    .append(Lang.t(" · 最低 ", " · Low ")).append(Ui.price(result.low));
                        }
                    }
                    String fxText = fxApproxText(market, result.price);
                    if (!fxText.isEmpty()) qi.append(Lang.t("\n现价约合人民币：", "\nPrice in CNY approx.: ")).append(fxText);
                    qi.append(result.date.isEmpty() ? "" : Lang.t("\n行情日期 ", "\nQuote date ") + result.date)
                            .append(Lang.t("（公开接口，可能延迟/非实时）", " (public source, may be delayed)"));
                    quoteInfo.setText(qi.toString());
                    if (nameInput.getText().toString().trim().isEmpty()
                            || editing == null) {
                        nameInput.setText(result.name);
                    }
                    programmaticChange = true;
                    buyPriceInput.setText(String.valueOf(result.price));
                    programmaticChange = false;
                    minBuySelected = false;
                    if (mode == QUERY_MIN_BUY) {
                        // 一键最低买入：数量=最低单位，买入价=现价，预演随即呈现
                        setUnits(1);
                        minBuySelected = true;
                    }
                }
                updateMinBuyInfo();
                updatePreview();
                if (mode == QUERY_ONE_CLICK) {
                    if (result != null && result.price > 0) {
                        // 按最新价直接加入（休市确认框在 confirmFlow 里，不绕过）
                        confirmFlow(true);
                    } else {
                        Toast.makeText(this,
                                Lang.t("没查到最新价，一键添加取消；可手动填价后点「确认加入模拟」", "No latest price found; add cancelled. Enter a price manually and confirm."),
                                Toast.LENGTH_LONG).show();
                    }
                }
            });
        }).start();
    }

    /**
     * 一键添加：数量已填好时点它，先查最新价，再按最新价自动填买入价并直接加入持仓
     * （长期/短期用当前选择，默认长期；非交易时段仍走休市确认框）。
     */
    private void oneClickAdd() {
        String raw = codeInput.getText().toString().trim();
        Position.Market m = selectedMarket != null ? selectedMarket
                : Position.detectMarket(raw);
        if (m == null || !Position.isValidCode(raw, m)) {
            Toast.makeText(this, Lang.t("先选市场并填对代码，再一键添加", "Pick a market and enter a valid code first."), Toast.LENGTH_LONG).show();
            return;
        }
        if (!quantityValid(m)) {
            Toast.makeText(this, quantityErrorText(m), Toast.LENGTH_LONG).show();
            return;
        }
        queryQuote(QUERY_ONE_CLICK);
    }

    /** 数量是否合法：黄金至少1克（可小数），其余为正整数手/股。 */
    private boolean quantityValid(Position.Market m) {
        double v = parseInput(qtyInput, 0);
        if (v <= 0) return false;
        if (m == Position.Market.GOLD) return v >= 1;
        return Math.abs(v - Math.round(v)) < 1e-9;
    }

    private String quantityErrorText(Position.Market m) {
        if (m == Position.Market.GOLD) {
            return Lang.t("黄金数量请填克数，至少1克（可填小数如2.5克）", "Gold quantity is in grams, minimum 1g (decimals OK, e.g. 2.5g).");
        }
        return Lang.t("数量请填正整数（A股/港股填手数，美股/N股填股数）", "Quantity must be a positive whole number (lots for A-shares/HK, shares for US/N-shares).");
    }

    private void updateMinBuyInfo() {
        Position.Market m = currentMarket();
        if (m == null) return;
        String code = Position.normalizeCode(codeInput.getText().toString(), m);
        ruleInfo.setText(Rules.rulePoints(m, code, settings));
        double refPrice = quote != null ? quote.price : parseInput(buyPriceInput, 0);
        if (refPrice <= 0) {
            minBuyInfo.setText(Lang.t("查到行情（或填好买入价）后，这里显示最低买入金额。", "Minimum-buy amount will show here after a quote check (or buy price entry).")
                    + (m == Position.Market.A_SHARE && Rules.needsPermission(code)
                    ? "\n" + Rules.qualificationNote(code) : ""));
            return;
        }
        Position tmp = new Position(code, "", m, Position.Group.SHORT,
                refPrice, Position.unitQuantity(m, lotSize()));
        tmp.lotSize = lotSize();
        tmp.buyFx = draftBuyFx(m);
        tmp.currentPrice = refPrice;
        Calc.Result r = Calc.compute(tmp, settings);
        double breakeven = Calc.breakevenPrice(tmp, settings);
        double risePct = (breakeven / refPrice - 1) * 100;
        String sym = Position.currencySymbol(m);
        StringBuilder sb = new StringBuilder();
        switch (m) {
            case A_SHARE:
                sb.append(Lang.t("最低买入 1 手 = 100 股，约需 ", "Minimum buy 1 lot = 100 shares, about ")).append(Ui.money(r.principal))
                        .append(Lang.t("（成交 ", " (trade ")).append(Ui.money(r.tradeAmount))
                        .append(Lang.t(" + 买入费用 ", " + buy fees ")).append(Ui.money(r.buyFeeTotal)).append(Lang.t("）。\n", ").\n"));
                if (quote != null && quote.prevClose > 0) {
                    sb.append(Rules.boardName(code)).append(Lang.t("今日涨停 ", " limit up today "))
                            .append(Ui.price(Rules.limitUpPrice(code, quote.prevClose)))
                            .append(Lang.t(" / 跌停 ", " / limit down "))
                            .append(Ui.price(Rules.limitDownPrice(code, quote.prevClose)))
                            .append("（±").append((int) Rules.limitPct(code)).append("%）。\n");
                }
                break;
            case HK:
                sb.append(Lang.t("最低买入 1 手 = ", "Minimum buy 1 lot = ")).append(lotSize()).append(Lang.t(" 股，约需 HK$", " shares, about HK$"))
                        .append(Ui.price(refPrice * lotSize()
                                + (r.buyFeeTotal / draftBuyFx(m))))
                        .append(Lang.t("（成交 HK$", " (trade HK$")).append(Ui.price(refPrice * lotSize()))
                        .append(Lang.t(" + 买入费用约 HK$", " + buy fees about HK$"))
                        .append(Ui.price(r.buyFeeTotal / draftBuyFx(m)))
                        .append(Lang.t("），按港币买入汇率 ", ", at HKD buy FX "))
                        .append(String.format(Locale.CHINA, "%.4f", draftBuyFx(m)))
                        .append(Lang.t(" 折合 ", " = ")).append(Ui.money(r.principal)).append("。\n");
                sb.append(Lang.t("⚠ 每手股数请核对：填的是 ", "⚠ Verify lot size: you entered ")).append(lotSize())
                        .append(Lang.t(" 股/手，填错金额会算错。\n", " shares/lot; a wrong value makes the amount wrong.\n"));
                sb.append(Lang.t("T+0 当日可卖、无涨跌停。\n", "T+0 same-day selling, no daily price limit.\n"));
                break;
            case N_SHARE:
            case US:
                sb.append(Lang.t("最低买入 1 股，约需 $", "Minimum buy 1 share, about $")).append(Ui.price(refPrice + settings.usCommissionUsd))
                        .append(Lang.t("（股价 $", " (price $")).append(Ui.price(refPrice)).append(Lang.t(" + 佣金 $", " + commission $"))
                        .append(Rules.trim(settings.usCommissionUsd)).append(Lang.t("），按买入汇率 ", ", at buy FX "))
                        .append(String.format(Locale.CHINA, "%.4f", draftBuyFx(m)))
                        .append(buyFxIsManual(m) ? Lang.t("（手动设置）", " (manual)") : "")
                        .append(Lang.t(" 折合 ", " = ")).append(Ui.money(r.principal)).append("。\n");
                sb.append(m == Position.Market.N_SHARE
                        ? Lang.t("N股规矩和美股一样：美元计价、T+0、无涨跌停。\n", "N-shares follow US rules: USD, T+0, no daily price limit.\n")
                        : Lang.t("部分券商支持碎股，本APP按整股模拟。\n", "Some brokers allow fractional shares; this app simulates whole shares.\n"));
                break;
            case GOLD:
                sb.append(Lang.t("最低买入 1 克，约需 ", "Minimum buy 1g, about ")).append(Ui.money(r.principal))
                        .append(Lang.t("（克价 ", " (per gram ")).append(Ui.money(refPrice)).append(" + ")
                        .append(Rules.trim(settings.goldSpreadPct)).append(Lang.t("% 点差）。\n", "% spread).\n"));
                break;
        }
        if (m == Position.Market.A_SHARE && Rules.needsPermission(code)) {
            sb.append(Rules.qualificationNote(code)).append("\n");
        }
        sb.append(Lang.t("回本价 ", "Breakeven ")).append(sym).append(Ui.price(breakeven))
                .append(Lang.t("：股价需涨约 ", ": price must rise about ")).append(String.format(Locale.CHINA, "%.2f%%", risePct))
                .append(Lang.t(" 卖出才不亏（买卖费用都算进去了）。", " to sell without a loss (buy and sell fees included)."));
        minBuyInfo.setText(sb.toString());
    }

    private double parseInput(EditText e, double fallback) {
        try {
            return Double.parseDouble(e.getText().toString().trim());
        } catch (Exception ex) {
            return fallback;
        }
    }

    private Position.Group selectedGroup() {
        int id = groupRadio.getCheckedRadioButtonId();
        return id == 1 ? Position.Group.LONG
                : id == 3 ? Position.Group.EXCLUDED : Position.Group.SHORT;
    }

    /** 当前表单对应的待模拟持仓；信息不全返回 null。 */
    private Position draftPosition() {
        String raw = codeInput.getText().toString().trim();
        Position.Market m = currentMarket();
        if (m == null || !Position.isValidCode(raw, m)) return null;
        double buyPrice = parseInput(buyPriceInput, 0);
        if (buyPrice <= 0) return null;
        double qtyUnits = parseInput(qtyInput, 0);
        if (!quantityValid(m)) return null;
        units = qtyUnits;
        String code = Position.normalizeCode(raw, m);
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) name = code;
        Position p = new Position(code, name, m, selectedGroup(), buyPrice,
                units * Position.unitQuantity(m, lotSize()));
        p.lotSize = lotSize();
        p.buyFx = draftBuyFx(m);
        p.currentPrice = quote != null ? quote.price : buyPrice;
        p.quoteDate = quote != null ? quote.date : "";
        p.prevClose = quote != null ? quote.prevClose : 0;
        p.manual = manualMode || quote == null;
        p.buyDate = editing != null ? editing.buyDate : Rules.todayShanghai();
        p.nonTradingRecord = editing != null && editing.nonTradingRecord;
        return p;
    }

    /** 「最低买入」一键选项：按当前现价填最低可买单位（A股1手/港股1手/美股与N股1股/黄金1克）。 */
    private void applyMinBuy() {
        if (market == null || quote == null || quote.price <= 0) {
            Toast.makeText(this, Lang.t("先查询行情，查到现价后才能一键最低买入", "Check the quote first to use one-tap minimum buy."),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        setUnits(1);
        programmaticChange = true;
        buyPriceInput.setText(String.valueOf(quote.price));
        programmaticChange = false;
        minBuySelected = true;
        updatePreview();
    }

    private void updateMinBuyButton() {
        if (minBuyBtn == null) return;
        if (market == null || quote == null || quote.price <= 0) {
            minBuyBtn.setEnabled(false);
            minBuyBtn.setText(Lang.t("最低买入（先查询行情）", "Minimum buy (check quote first)"));
            minBuyBtn.setTextColor(Ui.MUTED);
            setBtnBg(minBuyBtn, Color.rgb(238, 242, 248));
            return;
        }
        minBuyBtn.setEnabled(true);
        double principal = Calc.minBuyPrincipal(market, quote.price, settings, lotSize());
        String unitDesc;
        switch (market) {
            case A_SHARE: unitDesc = Lang.t("1手（100股）", "1 lot (100 shares)"); break;
            case HK: unitDesc = Lang.t("1手（", "1 lot (") + lotSize() + Lang.t("股）", " shares)"); break;
            case US:
            case N_SHARE: unitDesc = Lang.t("1股", "1 share"); break;
            default: unitDesc = Lang.t("1克", "1g"); break;
        }
        minBuyBtn.setText((minBuySelected ? Lang.t("✓ 已选最低买入：", "✓ Minimum buy selected: ") : Lang.t("最低买入：", "Minimum buy: "))
                + unitDesc + " @ " + Position.currencySymbol(market)
                + Ui.price(quote.price) + Lang.t("，含费用约 ", ", incl. fees about ") + Ui.money(principal));
        if (minBuySelected) {
            minBuyBtn.setTextColor(Color.WHITE);
            setBtnBg(minBuyBtn, Ui.ACCENT);
        } else {
            minBuyBtn.setTextColor(Ui.ACCENT);
            setBtnBg(minBuyBtn, Color.rgb(224, 235, 252));
        }
    }

    private void setBtnBg(Button b, int color) {
        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Ui.dp(this, 10));
        b.setBackground(bg);
    }

    private void updatePreview() {
        updateMinBuyButton();
        Position.Market m = currentMarket();
        if (lotRow != null) {
            lotRow.setVisibility(m == Position.Market.HK ? View.VISIBLE : View.GONE);
        }
        double qtyUnits = parseInput(qtyInput, 0);
        if (qtyUnits > 0) units = qtyUnits;
        refreshQtyChips();
        updateMarketStatus();
        if (buyPriceFxHint != null) {
            double bp = parseInput(buyPriceInput, 0);
            String fxText = fxApproxText(m, bp, draftBuyFx(m), buyFxIsManual(m));
            buyPriceFxHint.setText(fxText.isEmpty() ? ""
                    : Lang.t("买入价约合人民币：", "Buy price in CNY approx.: ") + fxText);
            buyPriceFxHint.setVisibility(fxText.isEmpty() ? View.GONE : View.VISIBLE);
        }
        updateBudget(m);
        previewBox.removeAllViews();
        Position p = draftPosition();
        if (p == null) {
            updateMinBuyInfo(); // 代码已能识别时，先把规则与资格提示显示出来
            previewBox.addView(Ui.text(this,
                    Lang.t("先查到行情（或手动填好名称和买入价），这里会预演投入、立刻卖出、回本价和涨跌情景。", "Check a quote (or enter name and buy price) to preview cost, immediate sell, breakeven and scenarios."),
                    13, Ui.MUTED, false));
            return;
        }
        updateMinBuyInfo();
        Calc.Result r = Calc.compute(p, settings);
        String sym = Position.currencySymbol(p.market);

        // 本金公式：数量 × 最新/买入价 + 买入费用 = 本金（外币同时给人民币）
        StringBuilder formula = new StringBuilder();
        formula.append(Ui.qty(p.quantity)).append(Position.quantityUnit(p.market))
                .append(" × ").append(sym).append(Ui.price(p.buyPrice));
        String fxText2 = fxApproxText(p.market, p.buyPrice,
                Calc.effectiveBuyFx(p, settings), buyFxIsManual(p.market));
        if (!fxText2.isEmpty()) formula.append("（").append(fxText2).append("）");
        formula.append(Lang.t(" + 买入费用 ", " + buy fees ")).append(Ui.money(r.buyFeeTotal))
                .append(Lang.t(" = 本金 ", " = principal ")).append(Ui.money(r.principal));
        previewBox.addView(Ui.text(this, formula.toString(), 13, Ui.ACCENT, true));
        previewBox.addView(Ui.row(this, Lang.t("成交金额", "Trade amount"), Ui.money(r.tradeAmount), Ui.TEXT));
        for (Calc.FeeItem f : r.buyFees) {
            previewBox.addView(Ui.row(this, Lang.t("买入费用 · ", "Buy fee · ") + f.label,
                    Ui.money(f.amount), Ui.MUTED));
        }
        previewBox.addView(Ui.row(this, Lang.t("投入本金", "Principal"), Ui.money(r.principal), Ui.TEXT));
        String sellLabel = Rules.isTPlus1Locked(p)
                ? Lang.t("按现价卖出到手（预估，T+1 ", "Sell at current price (est., T+1 ") + Rules.tPlus1SellLabel(p) + Lang.t("才可卖）", " sellable)")
                : Lang.t("按现价立刻卖出到手", "Sell now at current price");
        previewBox.addView(Ui.row(this, sellLabel, Ui.money(r.proceeds), Ui.TEXT));
        for (Calc.FeeItem f : r.sellFees) {
            previewBox.addView(Ui.row(this, Lang.t("卖出费用 · ", "Sell fee · ") + f.label,
                    Ui.money(f.amount), Ui.MUTED));
        }
        previewBox.addView(Ui.row(this, Lang.t("立刻卖出净盈亏", "Net P/L if sold now"),
                Ui.signedMoney(r.netPnl) + "（" + Ui.pct(r.netPct) + "）",
                Ui.pnlColor(r.netPnl)));
        if (r.netPnl < 0) {
            previewBox.addView(Ui.text(this,
                    Lang.t("刚买入就先亏，主要是买卖费用——股价先涨过费用才开始赚钱。", "A small loss right after buying is mostly fees — price must rise past fees to profit."),
                    11, Ui.MUTED, false));
        }
        double breakeven = Calc.breakevenPrice(p, settings);
        double risePct = (breakeven / p.buyPrice - 1) * 100;
        previewBox.addView(Ui.row(this, Lang.t("回本价（涨到此价卖出不亏）", "Breakeven price"),
                sym + Ui.price(breakeven) + Lang.t("，需涨 ", ", rise ")
                        + String.format(Locale.CHINA, "%.2f%%", risePct), Ui.ACCENT));

        previewBox.addView(Ui.spacer(this, 6));
        previewBox.addView(Ui.text(this, Lang.t("情景表（以买入价为基准）", "Scenarios (vs buy price)"), 13, Ui.TEXT, true));
        previewBox.addView(scenarioHeader());
        double[] pcts = {-10, -5, 0, 5, 10};
        for (double pct : pcts) {
            double price = p.buyPrice * (1 + pct / 100.0);
            double mv = Calc.marketValueAt(p, settings, price);
            double proceeds = Calc.proceedsAt(p, settings, price);
            double pnl = proceeds - r.principal;
            previewBox.addView(scenarioRow(pct, sym + Ui.price(price),
                    Ui.money(mv), Ui.money(proceeds),
                    Ui.signedMoney(pnl), Ui.pnlColor(pnl)));
        }
        if (p.group == Position.Group.EXCLUDED) {
            previewBox.addView(Ui.text(this, Lang.t("该持仓为例外，不计入首页汇总。", "Excluded position: not counted in home totals."),
                    11, Ui.MUTED, false));
        }
        // 委托≠成交：真实交易是挂委托撮合，本模拟按填的价格直接算成交
        previewBox.addView(Ui.spacer(this, 6));
        previewBox.addView(Ui.text(this,
                Lang.t("委托≠成交：真实买入是挂委托，有人按你的价格卖才成交；", "Order ≠ fill: a real buy is an order that fills only if someone sells at your price; ")
                        + Lang.t("没人卖，收盘后委托作废。本模拟按你填的价格直接算成交。", "otherwise it expires at close. This simulation assumes your price fills."),
                11, Ui.MUTED, false));
        if (quote != null && quote.price > 0 && p.buyPrice < quote.price - 0.005) {
            previewBox.addView(Ui.text(this,
                    Lang.t("⚠ 你填的买入价低于现价 ", "⚠ Your buy price is below the current price ") + sym + Ui.price(quote.price)
                            + Lang.t("，真实委托可能买不到——要等股价跌到你的价格、", ". A real order may not fill — price must fall to your level ")
                            + Lang.t("并且有人愿意卖才成交。", "and someone must be willing to sell."),
                    12, Color.rgb(217, 119, 6), true));
        }
        if (p.market == Position.Market.A_SHARE && quote != null
                && quote.prevClose > 0
                && (Rules.isAtLimitUp(p.code, quote.prevClose, quote.price)
                || Rules.isAtLimitUp(p.code, quote.prevClose, p.buyPrice))) {
            previewBox.addView(Ui.text(this,
                    Lang.t("⚠ 价格已在涨停价附近，真实买入可能要排队，不一定买得到。", "⚠ Price is near limit up; a real buy may queue and may not fill."),
                    12, Color.rgb(217, 119, 6), true));
        }
    }

    private void updateBudget(Position.Market m) {
        double budget = parseInput(budgetInput, 0);
        if (m == null || budget <= 0) {
            budgetInfo.setText("");
            return;
        }
        double refPrice = parseInput(buyPriceInput, quote != null ? quote.price : 0);
        if (refPrice <= 0) {
            budgetInfo.setText(Lang.t("先查到行情或填买入价，再算预算够不够。", "Check a quote or enter a buy price first."));
            return;
        }
        Calc.BudgetResult b = Calc.budget(m, refPrice, budget, settings, lotSize());
        String unit = Position.unitName(m);
        if (b.units == 0) {
            budgetInfo.setTextColor(Ui.UP);
            budgetInfo.setText(Lang.t("预算 ", "Budget ") + Ui.money(budget) + Lang.t(" 不够最低买入 1 ", " is below the minimum buy of 1 ") + unit
                    + Lang.t("，还差 ", ", short by ") + Ui.money(b.shortfall) + "。");
        } else {
            budgetInfo.setTextColor(Ui.TEXT);
            budgetInfo.setText(Lang.t("预算 ", "Budget ") + Ui.money(budget) + Lang.t(" 能买 ", " can buy ") + b.units + " " + unit
                    + Lang.t("（投入 ", " (cost ") + Ui.money(b.cost) + Lang.t("，还剩 ", ", left ") + Ui.money(b.remaining) + "）。");
        }
    }

    private View scenarioHeader() {
        return scenarioRowText(Lang.t("涨跌", "Change"), Lang.t("股价", "Price"), Lang.t("市值", "Value"), Lang.t("卖出到手", "Proceeds"), Lang.t("净盈亏", "Net P/L"), Ui.MUTED, true);
    }

    private View scenarioRow(double pct, String price, String mv, String proceeds,
                             String pnl, int color) {
        return scenarioRowText(String.format(Locale.CHINA, "%+.0f%%", pct),
                price, mv, proceeds, pnl, color, false);
    }

    private View scenarioRowText(String c1, String c2, String c3, String c4, String c5,
                                 int color, boolean header) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        String[] cells = {c1, c2, c3, c4, c5};
        float[] weights = {0.8f, 1.1f, 1.2f, 1.2f, 1.3f};
        for (int i = 0; i < cells.length; i++) {
            TextView t = Ui.text(this, cells[i], 12,
                    header ? Ui.MUTED : (i == 0 || i == 4 ? color : Ui.TEXT), header);
            t.setGravity(i == 0 ? Gravity.START : Gravity.END);
            row.addView(t, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, weights[i]));
        }
        row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        return row;
    }

    private void confirm() {
        confirmFlow(false);
    }

    /**
     * 确认加入/保存。新增持仓时若该市场当前没开盘（休市/午休/收盘后），
     * 先弹确认框明说真实下单不会成交；编辑已有持仓不拦截。
     * 集合竞价/竞价时段可挂单，不拦截。
     */
    private void confirmFlow(boolean oneClick) {
        Position p = draftPosition();
        if (p == null) {
            Position.Market m = currentMarket();
            Toast.makeText(this, m != null && !quantityValid(m)
                            ? quantityErrorText(m)
                            : Lang.t("信息不全：请先查询行情，或手动填名称和大于0的买入价", "Incomplete: check a quote, or enter a name and a buy price above 0."),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (p.buyPrice <= 0 || p.currentPrice <= 0) {
            Toast.makeText(this, Lang.t("价格不能为0，不能添加", "Price cannot be 0."), Toast.LENGTH_LONG).show();
            return;
        }
        long now = System.currentTimeMillis();
        if (editing == null && !TradingCalendar.canOrderNow(p.market, now)) {
            TradingCalendar.Status st = TradingCalendar.status(p.market, now);
            String msg = TradingCalendar.notOpenMessage(st)
                    + Lang.t("\n仍可按现价 ", "\nYou can still record it at the current price ") + Position.currencySymbol(p.market)
                    + Ui.price(p.buyPrice) + Lang.t(" 模拟记录（买入日期记今天，", " for simulation (buy date = today, ")
                    + Lang.t("并标注为非交易时段记录）。", "marked as a non-trading-hours record).");
            new AlertDialog.Builder(this)
                    .setTitle(Lang.t("现在没开盘，买不了", "Market closed — cannot buy now"))
                    .setMessage(msg)
                    .setPositiveButton(Lang.t("仍按现价模拟记录", "Record at current price anyway"), (d, w) -> {
                        p.nonTradingRecord = true;
                        doSave(p, oneClick);
                    })
                    .setNegativeButton(Lang.t("等开盘再说", "Wait for open"), null)
                    .show();
            return;
        }
        doSave(p, oneClick);
    }

    private void doSave(Position p, boolean oneClick) {
        List<Position> all = Store.loadPositions(this);
        if (editing != null && editIndex >= 0 && editIndex < all.size()) {
            all.set(editIndex, p);
        } else {
            all.add(p);
        }
        Store.savePositions(this, all);
        Calc.Result r = Calc.compute(p, settings);
        String sym = Position.currencySymbol(p.market);
        String toast = Lang.t("已加入模拟：", "Added: ") + p.name + " " + p.code
                + Lang.t("，本金 ", ", principal ") + Ui.money(r.principal);
        if (p.market == Position.Market.HK || p.market == Position.Market.US
                || p.market == Position.Market.N_SHARE) {
            toast += Lang.t("（成交 ", " (trade ") + sym + Ui.price(p.buyPrice * p.quantity)
                    + Lang.t(" + 买入费用）", " + buy fees)");
        }
        Toast.makeText(this, toast, Toast.LENGTH_LONG).show();
        finish();
    }
}
