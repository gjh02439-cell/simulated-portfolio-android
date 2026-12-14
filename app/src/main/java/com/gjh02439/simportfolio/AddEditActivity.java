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

        TextView title = Ui.text(this, editing != null ? "编辑模拟持仓" : "添加股票模拟",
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
        card1.addView(Ui.text(this, "① 选择市场和股票", 15, Ui.TEXT, true));
        card1.addView(buildMarketSelector());
        LinearLayout codeRow = new LinearLayout(this);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        codeInput = new EditText(this);
        codeInput.setHint("股票代码");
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
        queryBtn = Ui.button(this, "查询行情", Ui.ACCENT, Color.WHITE);
        queryBtn.setOnClickListener(v -> queryQuote(QUERY_PLAIN));
        codeRow.addView(queryBtn);
        card1.addView(codeRow);
        // 一键键：查当前行情 → 算最低买入 → 自动填好数量与买入价 → 出预演
        queryMinBtn = Ui.button(this, "查询最低买入价（一键查价并自动填好）",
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
                "选好市场、输完代码，点上面这个键：自动拉当前行情、算最低买入"
                        + "（含费用）、填好数量和买入价，你只需选长期/短期后确认加入。",
                11, Ui.MUTED, false));
        // 港股每手股数（接口查不到，用户填写）
        lotRow = new LinearLayout(this);
        lotRow.setOrientation(LinearLayout.VERTICAL);
        lotRow.setVisibility(View.GONE);
        lotSizeInput = labeledInput(lotRow,
                "每手股数（港股每手因股票而异，请核对该股每手股数）", "如 100");
        lotSizeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        lotSizeInput.setText("100");
        watch(lotSizeInput);
        lotRow.addView(Ui.text(this,
                "⚠ 港股每手股数每只股票都可能不同（如100/200/500/1000股），"
                        + "行情接口查不到，请按该股实际每手股数填写，填错最低买入金额会算错。",
                11, Color.rgb(217, 119, 6), true));
        card1.addView(lotRow);
        quoteInfo = Ui.text(this, "还没查询。查到行情后会显示名称、现价和最低买入金额。",
                13, Ui.MUTED, false);
        card1.addView(quoteInfo);
        nameInput = labeledInput(card1, "名称（查到行情自动填，也可手动改）", "公司名称");
        root.addView(card1);

        // 2. 最低买入 + 规则要点
        LinearLayout card2 = Ui.card(this);
        card2.addView(Ui.text(this, "② 最低买入与规则", 15, Ui.TEXT, true));
        minBuyInfo = Ui.text(this, "先查询行情，这里会告诉你最低买多少、要多少钱、涨多少才回本。",
                13, Ui.TEXT, false);
        card2.addView(minBuyInfo);
        ruleInfo = Ui.text(this, "", 12, Ui.MUTED, false);
        card2.addView(ruleInfo);
        root.addView(card2);

        // 3. 数量/价格/分组/预算
        LinearLayout card3 = Ui.card(this);
        card3.addView(Ui.text(this, "③ 选择数量、买入价、分组", 15, Ui.TEXT, true));
        minBuyBtn = Ui.button(this, "最低买入（先查询行情）",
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
                "点「最低买入」按当前现价一键填好最低可买单位，下面预演随即更新；"
                        + "也可以手动改数量和买入价。",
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
        TextView qtyLabel = Ui.text(this, "买入数量", 13, Ui.MUTED, false);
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
                "数量可直接输入：A股/港股填手数，美股/N股填股数，"
                        + "黄金填克数（可填小数如2.5克，本APP假设最低1克）。",
                11, Ui.MUTED, false));

        buyPriceInput = labeledInput(card3, "买入价（默认现价，可改）", "如 10.00");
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

        card3.addView(Ui.text(this, "分组", 13, Ui.MUTED, false));
        groupRadio = new RadioGroup(this);
        groupRadio.setOrientation(RadioGroup.HORIZONTAL);
        String[] groups = {"长期", "短期", "例外（不计入）"};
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

        budgetInput = labeledInput(card3, "预算小工具：你打算投入多少钱（元）？", "如 500");
        budgetInput.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        watch(budgetInput);
        budgetInfo = Ui.text(this, "", 13, Ui.TEXT, false);
        card3.addView(budgetInfo);
        root.addView(card3);

        // 4. 模拟预演
        LinearLayout card4 = Ui.card(this);
        card4.addView(Ui.text(this, "④ 模拟结果预演（改上面任何一项，这里实时重算）",
                15, Ui.TEXT, true));
        previewBox = new LinearLayout(this);
        previewBox.setOrientation(LinearLayout.VERTICAL);
        card4.addView(previewBox);
        root.addView(card4);

        oneClickBtn = Ui.button(this, "一键添加（按最新价）", Ui.ACCENT, Color.WHITE);
        oneClickBtn.setTextSize(16);
        LinearLayout.LayoutParams ocLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        ocLp.setMargins(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), 0);
        oneClickBtn.setLayoutParams(ocLp);
        oneClickBtn.setOnClickListener(v -> oneClickAdd());
        if (editing == null) root.addView(oneClickBtn);
        if (editing == null) root.addView(Ui.text(this,
                "一键添加：数量填好后点它，自动查最新价、填买入价并直接加入"
                        + "（分组用上面选的，默认长期；没开盘时会先弹确认框）。",
                11, Ui.MUTED, false));
        confirmBtn = Ui.button(this, editing != null ? "确认保存" : "确认加入模拟",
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
                    + "\n没开盘时真实下单买不了；模拟添加会先弹确认框。");
        } else {
            marketStatusText.setText(TradingCalendar.statusLine(m, now)
                    + (m == Position.Market.GOLD
                            ? "（黄金9999按上金所交易日，近似用A股日历）" : "")
                    + "\n没开盘时真实下单买不了；模拟添加会先弹确认框。");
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
        return Position.currencySymbol(m) + Ui.price(foreignPrice) + "/股 ≈ ¥"
                + Ui.price(foreignPrice * fx) + "/股（"
                + (manualFx ? "买入汇率" : "汇率")
                + String.format(Locale.CHINA, "%.4f", fx)
                + (manualFx ? "，手动设置"
                        : fxIsPlaceholder(m) ? "，占位汇率，查行情后自动更新" : "")
                + "）";
    }

    private String marketHintText() {
        if (selectedMarket == null) {
            return "先选市场，或直接输代码自动识别：A股6位数字、港股5位数字、"
                    + "美股字母代码、黄金 AU9999；N股请先点「N股」再输代码。";
        }
        switch (selectedMarket) {
            case A_SHARE: return "A股：填6位代码（如600000；ETF如510300也可按A股添加）。";
            case HK: return "港股：填5位代码（不足5位自动补0，也可填 hk 开头），"
                    + "港币计价，每手股数请核对后填写。";
            case US: return "美股：填字母代码，美元计价，整股1股起。";
            case N_SHARE: return "N股：中国公司在美国上市的股票，填字母代码，"
                    + "规矩和美股一样（美元计价、整股1股起）。";
            default: return "黄金9999：代码 AU9999，按克买。";
        }
    }

    private String codeHintText() {
        if (selectedMarket == null) return "股票代码";
        switch (selectedMarket) {
            case A_SHARE: return "A股6位代码";
            case HK: return "港股5位代码";
            case US: return "美股字母代码";
            case N_SHARE: return "N股字母代码";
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
        quoteInfo.setText("现价 " + Position.currencySymbol(market) + Ui.price(quote.price)
                + (quote.date == null || quote.date.isEmpty() ? "" : "（" + quote.date + "）")
                + (manualMode ? "，手动价格未刷新" : "")
                + "。可点「查询行情」更新。");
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
                quoteInfo.setText("代码和所选市场对不上：" + marketHintText());
                quoteInfo.setTextColor(Ui.UP);
                return;
            }
            detected = selectedMarket;
        } else {
            detected = Position.detectMarket(raw);
            if (detected == null) {
                quoteInfo.setText("代码看不懂：A股6位数字、港股5位数字、"
                        + "美股字母代码、黄金填 AU9999；N股请先点「N股」再输代码。");
                quoteInfo.setTextColor(Ui.UP);
                return;
            }
        }
        market = detected;
        refreshMarketSelector();
        String code = Position.normalizeCode(raw, market);
        codeInput.setText(code);
        quoteInfo.setTextColor(Ui.MUTED);
        quoteInfo.setText("正在查询 " + code + " 行情…");
        queryBtn.setEnabled(false);
        queryMinBtn.setEnabled(false);
        queryMinBtn.setText("查询中…");
        if (oneClickBtn != null) {
            oneClickBtn.setEnabled(false);
            oneClickBtn.setText("查询最新价中…");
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
                queryMinBtn.setText("查询最低买入价（一键查价并自动填好）");
                if (oneClickBtn != null) {
                    oneClickBtn.setEnabled(true);
                    oneClickBtn.setText("一键添加（按最新价）");
                }
                if (result == null || result.price <= 0) {
                    quote = null;
                    manualMode = true;
                    minBuySelected = false;
                    quoteInfo.setTextColor(Ui.UP);
                    quoteInfo.setText("没查到 " + code + " 的行情"
                            + (err != null ? "（" + err + "）" : "（代码可能有误或停牌）")
                            + "。你可以手动填名称和买入价添加，现价先按买入价算并标注未刷新；"
                            + "价格为0的持仓不允许添加。");
                } else {
                    quote = result;
                    manualMode = false;
                    quoteInfo.setTextColor(Ui.TEXT);
                    String sym = Position.currencySymbol(market);
                    StringBuilder qi = new StringBuilder();
                    qi.append(result.name).append(" ").append(code)
                            .append("  现价 ").append(sym).append(Ui.price(result.price))
                            .append("  ").append(Ui.pct(result.changePct));
                    if ((market == Position.Market.A_SHARE || market == Position.Market.HK)
                            && result.prevClose > 0) {
                        qi.append("\n昨收 ").append(Ui.price(result.prevClose));
                        if (result.open > 0) {
                            qi.append(" · 今开 ").append(Ui.price(result.open));
                            String ol = Rules.openLabel(result.open, result.prevClose);
                            if (!ol.isEmpty()) qi.append("（").append(ol).append("）");
                        }
                        if (result.high > 0 && result.low > 0) {
                            qi.append(" · 最高 ").append(Ui.price(result.high))
                                    .append(" · 最低 ").append(Ui.price(result.low));
                        }
                    }
                    String fxText = fxApproxText(market, result.price);
                    if (!fxText.isEmpty()) qi.append("\n现价约合人民币：").append(fxText);
                    qi.append(result.date.isEmpty() ? "" : "\n行情日期 " + result.date)
                            .append("（公开接口，可能延迟/非实时）");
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
                                "没查到最新价，一键添加取消；可手动填价后点「确认加入模拟」",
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
            Toast.makeText(this, "先选市场并填对代码，再一键添加", Toast.LENGTH_LONG).show();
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
            return "黄金数量请填克数，至少1克（可填小数如2.5克）";
        }
        return "数量请填正整数（A股/港股填手数，美股/N股填股数）";
    }

    private void updateMinBuyInfo() {
        Position.Market m = currentMarket();
        if (m == null) return;
        String code = Position.normalizeCode(codeInput.getText().toString(), m);
        ruleInfo.setText(Rules.rulePoints(m, code, settings));
        double refPrice = quote != null ? quote.price : parseInput(buyPriceInput, 0);
        if (refPrice <= 0) {
            minBuyInfo.setText("查到行情（或填好买入价）后，这里显示最低买入金额。"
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
                sb.append("最低买入 1 手 = 100 股，约需 ").append(Ui.money(r.principal))
                        .append("（成交 ").append(Ui.money(r.tradeAmount))
                        .append(" + 买入费用 ").append(Ui.money(r.buyFeeTotal)).append("）。\n");
                if (quote != null && quote.prevClose > 0) {
                    sb.append(Rules.boardName(code)).append("今日涨停 ")
                            .append(Ui.price(Rules.limitUpPrice(code, quote.prevClose)))
                            .append(" / 跌停 ")
                            .append(Ui.price(Rules.limitDownPrice(code, quote.prevClose)))
                            .append("（±").append((int) Rules.limitPct(code)).append("%）。\n");
                }
                break;
            case HK:
                sb.append("最低买入 1 手 = ").append(lotSize()).append(" 股，约需 HK$")
                        .append(Ui.price(refPrice * lotSize()
                                + (r.buyFeeTotal / draftBuyFx(m))))
                        .append("（成交 HK$").append(Ui.price(refPrice * lotSize()))
                        .append(" + 买入费用约 HK$")
                        .append(Ui.price(r.buyFeeTotal / draftBuyFx(m)))
                        .append("），按港币买入汇率 ")
                        .append(String.format(Locale.CHINA, "%.4f", draftBuyFx(m)))
                        .append(" 折合 ").append(Ui.money(r.principal)).append("。\n");
                sb.append("⚠ 每手股数请核对：填的是 ").append(lotSize())
                        .append(" 股/手，填错金额会算错。\n");
                sb.append("T+0 当日可卖、无涨跌停。\n");
                break;
            case N_SHARE:
            case US:
                sb.append("最低买入 1 股，约需 $").append(Ui.price(refPrice + settings.usCommissionUsd))
                        .append("（股价 $").append(Ui.price(refPrice)).append(" + 佣金 $")
                        .append(Rules.trim(settings.usCommissionUsd)).append("），按买入汇率 ")
                        .append(String.format(Locale.CHINA, "%.4f", draftBuyFx(m)))
                        .append(buyFxIsManual(m) ? "（手动设置）" : "")
                        .append(" 折合 ").append(Ui.money(r.principal)).append("。\n");
                sb.append(m == Position.Market.N_SHARE
                        ? "N股规矩和美股一样：美元计价、T+0、无涨跌停。\n"
                        : "部分券商支持碎股，本APP按整股模拟。\n");
                break;
            case GOLD:
                sb.append("最低买入 1 克，约需 ").append(Ui.money(r.principal))
                        .append("（克价 ").append(Ui.money(refPrice)).append(" + ")
                        .append(Rules.trim(settings.goldSpreadPct)).append("% 点差）。\n");
                break;
        }
        if (m == Position.Market.A_SHARE && Rules.needsPermission(code)) {
            sb.append(Rules.qualificationNote(code)).append("\n");
        }
        sb.append("回本价 ").append(sym).append(Ui.price(breakeven))
                .append("：股价需涨约 ").append(String.format(Locale.CHINA, "%.2f%%", risePct))
                .append(" 卖出才不亏（买卖费用都算进去了）。");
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
            Toast.makeText(this, "先查询行情，查到现价后才能一键最低买入",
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
            minBuyBtn.setText("最低买入（先查询行情）");
            minBuyBtn.setTextColor(Ui.MUTED);
            setBtnBg(minBuyBtn, Color.rgb(238, 242, 248));
            return;
        }
        minBuyBtn.setEnabled(true);
        double principal = Calc.minBuyPrincipal(market, quote.price, settings, lotSize());
        String unitDesc;
        switch (market) {
            case A_SHARE: unitDesc = "1手（100股）"; break;
            case HK: unitDesc = "1手（" + lotSize() + "股）"; break;
            case US:
            case N_SHARE: unitDesc = "1股"; break;
            default: unitDesc = "1克"; break;
        }
        minBuyBtn.setText((minBuySelected ? "✓ 已选最低买入：" : "最低买入：")
                + unitDesc + " @ " + Position.currencySymbol(market)
                + Ui.price(quote.price) + "，含费用约 " + Ui.money(principal));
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
                    : "买入价约合人民币：" + fxText);
            buyPriceFxHint.setVisibility(fxText.isEmpty() ? View.GONE : View.VISIBLE);
        }
        updateBudget(m);
        previewBox.removeAllViews();
        Position p = draftPosition();
        if (p == null) {
            updateMinBuyInfo(); // 代码已能识别时，先把规则与资格提示显示出来
            previewBox.addView(Ui.text(this,
                    "先查到行情（或手动填好名称和买入价），这里会预演投入、立刻卖出、回本价和涨跌情景。",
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
        formula.append(" + 买入费用 ").append(Ui.money(r.buyFeeTotal))
                .append(" = 本金 ").append(Ui.money(r.principal));
        previewBox.addView(Ui.text(this, formula.toString(), 13, Ui.ACCENT, true));
        previewBox.addView(Ui.row(this, "成交金额", Ui.money(r.tradeAmount), Ui.TEXT));
        for (Calc.FeeItem f : r.buyFees) {
            previewBox.addView(Ui.row(this, "买入费用 · " + f.label,
                    Ui.money(f.amount), Ui.MUTED));
        }
        previewBox.addView(Ui.row(this, "投入本金", Ui.money(r.principal), Ui.TEXT));
        String sellLabel = Rules.isTPlus1Locked(p)
                ? "按现价卖出到手（预估，T+1 " + Rules.tPlus1SellLabel(p) + "才可卖）"
                : "按现价立刻卖出到手";
        previewBox.addView(Ui.row(this, sellLabel, Ui.money(r.proceeds), Ui.TEXT));
        for (Calc.FeeItem f : r.sellFees) {
            previewBox.addView(Ui.row(this, "卖出费用 · " + f.label,
                    Ui.money(f.amount), Ui.MUTED));
        }
        previewBox.addView(Ui.row(this, "立刻卖出净盈亏",
                Ui.signedMoney(r.netPnl) + "（" + Ui.pct(r.netPct) + "）",
                Ui.pnlColor(r.netPnl)));
        if (r.netPnl < 0) {
            previewBox.addView(Ui.text(this,
                    "刚买入就先亏，主要是买卖费用——股价先涨过费用才开始赚钱。",
                    11, Ui.MUTED, false));
        }
        double breakeven = Calc.breakevenPrice(p, settings);
        double risePct = (breakeven / p.buyPrice - 1) * 100;
        previewBox.addView(Ui.row(this, "回本价（涨到此价卖出不亏）",
                sym + Ui.price(breakeven) + "，需涨 "
                        + String.format(Locale.CHINA, "%.2f%%", risePct), Ui.ACCENT));

        previewBox.addView(Ui.spacer(this, 6));
        previewBox.addView(Ui.text(this, "情景表（以买入价为基准）", 13, Ui.TEXT, true));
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
            previewBox.addView(Ui.text(this, "该持仓为例外，不计入首页汇总。",
                    11, Ui.MUTED, false));
        }
        // 委托≠成交：真实交易是挂委托撮合，本模拟按填的价格直接算成交
        previewBox.addView(Ui.spacer(this, 6));
        previewBox.addView(Ui.text(this,
                "委托≠成交：真实买入是挂委托，有人按你的价格卖才成交；"
                        + "没人卖，收盘后委托作废。本模拟按你填的价格直接算成交。",
                11, Ui.MUTED, false));
        if (quote != null && quote.price > 0 && p.buyPrice < quote.price - 0.005) {
            previewBox.addView(Ui.text(this,
                    "⚠ 你填的买入价低于现价 " + sym + Ui.price(quote.price)
                            + "，真实委托可能买不到——要等股价跌到你的价格、"
                            + "并且有人愿意卖才成交。",
                    12, Color.rgb(217, 119, 6), true));
        }
        if (p.market == Position.Market.A_SHARE && quote != null
                && quote.prevClose > 0
                && (Rules.isAtLimitUp(p.code, quote.prevClose, quote.price)
                || Rules.isAtLimitUp(p.code, quote.prevClose, p.buyPrice))) {
            previewBox.addView(Ui.text(this,
                    "⚠ 价格已在涨停价附近，真实买入可能要排队，不一定买得到。",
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
            budgetInfo.setText("先查到行情或填买入价，再算预算够不够。");
            return;
        }
        Calc.BudgetResult b = Calc.budget(m, refPrice, budget, settings, lotSize());
        String unit = Position.unitName(m);
        if (b.units == 0) {
            budgetInfo.setTextColor(Ui.UP);
            budgetInfo.setText("预算 " + Ui.money(budget) + " 不够最低买入 1 " + unit
                    + "，还差 " + Ui.money(b.shortfall) + "。");
        } else {
            budgetInfo.setTextColor(Ui.TEXT);
            budgetInfo.setText("预算 " + Ui.money(budget) + " 能买 " + b.units + " " + unit
                    + "（投入 " + Ui.money(b.cost) + "，还剩 " + Ui.money(b.remaining) + "）。");
        }
    }

    private View scenarioHeader() {
        return scenarioRowText("涨跌", "股价", "市值", "卖出到手", "净盈亏", Ui.MUTED, true);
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
                            : "信息不全：请先查询行情，或手动填名称和大于0的买入价",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (p.buyPrice <= 0 || p.currentPrice <= 0) {
            Toast.makeText(this, "价格不能为0，不能添加", Toast.LENGTH_LONG).show();
            return;
        }
        long now = System.currentTimeMillis();
        if (editing == null && !TradingCalendar.canOrderNow(p.market, now)) {
            TradingCalendar.Status st = TradingCalendar.status(p.market, now);
            String msg = TradingCalendar.notOpenMessage(st)
                    + "\n仍可按现价 " + Position.currencySymbol(p.market)
                    + Ui.price(p.buyPrice) + " 模拟记录（买入日期记今天，"
                    + "并标注为非交易时段记录）。";
            new AlertDialog.Builder(this)
                    .setTitle("现在没开盘，买不了")
                    .setMessage(msg)
                    .setPositiveButton("仍按现价模拟记录", (d, w) -> {
                        p.nonTradingRecord = true;
                        doSave(p, oneClick);
                    })
                    .setNegativeButton("等开盘再说", null)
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
        String toast = "已加入模拟：" + p.name + " " + p.code
                + "，本金 " + Ui.money(r.principal);
        if (p.market == Position.Market.HK || p.market == Position.Market.US
                || p.market == Position.Market.N_SHARE) {
            toast += "（成交 " + sym + Ui.price(p.buyPrice * p.quantity)
                    + " + 买入费用）";
        }
        Toast.makeText(this, toast, Toast.LENGTH_LONG).show();
        finish();
    }
}
