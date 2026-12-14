package com.gjh02439.simportfolio;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地保存（SharedPreferences + JSON）。数据只存手机本地，不上传任何服务器。 */
public final class Store {
    private static final String PREF = "simulated_portfolio";
    private Store() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static List<Position> loadPositions(Context ctx) {
        String json = prefs(ctx).getString("positions", null);
        if (json == null) {
            // 首次打开：空仓起步，不预置任何股票，用户手动添加。
            return new ArrayList<>();
        }
        List<Position> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Position p = new Position(
                        o.getString("code"), o.getString("name"),
                        Position.Market.valueOf(o.getString("market")),
                        Position.Group.valueOf(o.getString("group")),
                        o.getDouble("buyPrice"), o.getDouble("quantity"));
                p.currentPrice = o.optDouble("currentPrice", p.buyPrice);
                p.quoteDate = o.optString("quoteDate", "");
                p.manual = o.optBoolean("manual", false);
                p.buyDate = o.optString("buyDate", "");
                p.prevClose = o.optDouble("prevClose", 0);
                p.lotSize = o.optInt("lotSize", 100); // 旧存档无此字段，默认100
                p.nonTradingRecord = o.optBoolean("nonTradingRecord", false);
                p.buyFx = o.optDouble("buyFx", 0);
                if (p.buyFx <= 0) {
                    // 旧存档没记买入汇率：按设置里的买入汇率定格，避免之后同步汇率改动旧本金
                    FeeSettings fs = loadSettings(ctx);
                    p.buyFx = p.market == Position.Market.HK ? fs.hkBuyFx
                            : (p.market == Position.Market.US
                                    || p.market == Position.Market.N_SHARE)
                                    ? fs.buyFx : 0;
                }
                out.add(p);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return out;
    }

    public static void savePositions(Context ctx, List<Position> positions) {
        try {
            JSONArray arr = new JSONArray();
            for (Position p : positions) {
                JSONObject o = new JSONObject();
                o.put("code", p.code);
                o.put("name", p.name);
                o.put("market", p.market.name());
                o.put("group", p.group.name());
                o.put("buyPrice", p.buyPrice);
                o.put("quantity", p.quantity);
                o.put("currentPrice", p.currentPrice);
                o.put("quoteDate", p.quoteDate);
                o.put("manual", p.manual);
                o.put("buyDate", p.buyDate);
                o.put("prevClose", p.prevClose);
                o.put("lotSize", p.lotSize);
                o.put("nonTradingRecord", p.nonTradingRecord);
                o.put("buyFx", p.buyFx);
                arr.put(o);
            }
            prefs(ctx).edit().putString("positions", arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /**
     * 界面语言：用户手动选过以手动为准（"zh"/"en"），
     * 没选过跟随系统语言（系统中文→中文，否则英文）。返回 true 表示英文。
     */
    public static boolean loadLanguage(Context ctx) {
        String saved = prefs(ctx).getString("language", null);
        if ("en".equals(saved)) return true;
        if ("zh".equals(saved)) return false;
        return !"zh".equals(java.util.Locale.getDefault().getLanguage());
    }

    public static void saveLanguage(Context ctx, boolean english) {
        prefs(ctx).edit().putString("language", english ? "en" : "zh").apply();
    }

    public static FeeSettings loadSettings(Context ctx) {
        FeeSettings s = new FeeSettings();
        String json = prefs(ctx).getString("settings", null);
        if (json == null) return s;
        try {
            JSONObject o = new JSONObject(json);
            s.aCommissionWan = o.optDouble("aCommissionWan", s.aCommissionWan);
            s.aCommissionMin = o.optDouble("aCommissionMin", s.aCommissionMin);
            s.aTransferWan = o.optDouble("aTransferWan", s.aTransferWan);
            s.aStampWan = o.optDouble("aStampWan", s.aStampWan);
            s.usCommissionUsd = o.optDouble("usCommissionUsd", s.usCommissionUsd);
            s.goldSpreadPct = o.optDouble("goldSpreadPct", s.goldSpreadPct);
            s.buyFx = o.optDouble("buyFx", s.buyFx);
            s.currentFx = o.optDouble("currentFx", s.currentFx);
            s.hkCommissionPct = o.optDouble("hkCommissionPct", s.hkCommissionPct);
            s.hkCommissionMinHkd = o.optDouble("hkCommissionMinHkd", s.hkCommissionMinHkd);
            s.hkStampPct = o.optDouble("hkStampPct", s.hkStampPct);
            s.hkSfcPct = o.optDouble("hkSfcPct", s.hkSfcPct);
            s.hkTradingPct = o.optDouble("hkTradingPct", s.hkTradingPct);
            s.hkAfrcPct = o.optDouble("hkAfrcPct", s.hkAfrcPct);
            s.hkBuyFx = o.optDouble("hkBuyFx", s.hkBuyFx);
            s.hkCurrentFx = o.optDouble("hkCurrentFx", s.hkCurrentFx);
            s.buyFxManual = o.optBoolean("buyFxManual", false);
            s.hkBuyFxManual = o.optBoolean("hkBuyFxManual", false);
        } catch (Exception ignored) {
        }
        return s;
    }

    public static void saveSettings(Context ctx, FeeSettings s) {
        try {
            JSONObject o = new JSONObject();
            o.put("aCommissionWan", s.aCommissionWan);
            o.put("aCommissionMin", s.aCommissionMin);
            o.put("aTransferWan", s.aTransferWan);
            o.put("aStampWan", s.aStampWan);
            o.put("usCommissionUsd", s.usCommissionUsd);
            o.put("goldSpreadPct", s.goldSpreadPct);
            o.put("buyFx", s.buyFx);
            o.put("currentFx", s.currentFx);
            o.put("hkCommissionPct", s.hkCommissionPct);
            o.put("hkCommissionMinHkd", s.hkCommissionMinHkd);
            o.put("hkStampPct", s.hkStampPct);
            o.put("hkSfcPct", s.hkSfcPct);
            o.put("hkTradingPct", s.hkTradingPct);
            o.put("hkAfrcPct", s.hkAfrcPct);
            o.put("hkBuyFx", s.hkBuyFx);
            o.put("hkCurrentFx", s.hkCurrentFx);
            o.put("buyFxManual", s.buyFxManual);
            o.put("hkBuyFxManual", s.hkBuyFxManual);
            prefs(ctx).edit().putString("settings", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

}
