package com.gjh02439.simportfolio;

/** 费率与汇率假设，全部可在 APP 内修改并保存。纯数据类，不依赖 Android。 */
public class FeeSettings {
    public double aCommissionWan = 2.5;   // A股佣金：万分之2.5
    public double aCommissionMin = 5.0;   // A股佣金最低（元）
    public double aTransferWan = 0.1;     // A股过户费：万分之0.1
    public double aStampWan = 5.0;        // A股卖出印花税：万分之5
    public double usCommissionUsd = 1.0;  // 美股/N股每笔佣金（美元）
    public double goldSpreadPct = 0.3;    // 黄金买卖点差（%）
    public double buyFx = 7.0;            // 美股/N股买入汇率（占位默认值，可在设置里改）
    public double currentFx = 7.0;        // 当前美元汇率（占位默认值，刷新行情时自动更新）
    // 港股费用假设（买卖都收）：佣金因券商而异，默认按传统券商口径，可在设置里改；
    // 印花税/证监会征费/交易费/会财局征费为港交所现行法定费率。
    public double hkCommissionPct = 0.25;   // 港股佣金（%）
    public double hkCommissionMinHkd = 100; // 港股佣金最低（港币）
    public double hkStampPct = 0.1;         // 港股印花税（%，买卖各收，不足1港币按1港币）
    public double hkSfcPct = 0.0027;        // 港股证监会交易征费（%）
    public double hkTradingPct = 0.00565;   // 港股交易费（%）
    public double hkAfrcPct = 0.00015;      // 港股会财局交易征费（%）
    public double hkBuyFx = 0.85;           // 港股买入汇率（占位默认值，可在设置里改）
    public double hkCurrentFx = 0.85;       // 当前港币汇率（占位默认值，刷新行情时自动更新）
    public boolean buyFxManual = false;     // true 表示用户手动改过美元买入汇率，查行情时不再自动同步
    public boolean hkBuyFxManual = false;   // true 表示用户手动改过港币买入汇率，查行情时不再自动同步

    public FeeSettings copy() {
        FeeSettings s = new FeeSettings();
        s.aCommissionWan = aCommissionWan;
        s.aCommissionMin = aCommissionMin;
        s.aTransferWan = aTransferWan;
        s.aStampWan = aStampWan;
        s.usCommissionUsd = usCommissionUsd;
        s.goldSpreadPct = goldSpreadPct;
        s.buyFx = buyFx;
        s.currentFx = currentFx;
        s.hkCommissionPct = hkCommissionPct;
        s.hkCommissionMinHkd = hkCommissionMinHkd;
        s.hkStampPct = hkStampPct;
        s.hkSfcPct = hkSfcPct;
        s.hkTradingPct = hkTradingPct;
        s.hkAfrcPct = hkAfrcPct;
        s.hkBuyFx = hkBuyFx;
        s.hkCurrentFx = hkCurrentFx;
        s.buyFxManual = buyFxManual;
        s.hkBuyFxManual = hkBuyFxManual;
        return s;
    }
}
