package com.gjh02439.simportfolio;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** 界面小工具：颜色、卡片、文字、金额格式化（红涨绿跌）。 */
public final class Ui {
    private Ui() {}

    public static final int BG = Color.rgb(245, 246, 248);
    public static final int CARD = Color.WHITE;
    public static final int TEXT = Color.rgb(33, 37, 41);
    public static final int MUTED = Color.rgb(120, 128, 138);
    public static final int UP = Color.rgb(214, 40, 40);      // 红涨
    public static final int DOWN = Color.rgb(22, 163, 74);    // 绿跌
    public static final int ACCENT = Color.rgb(25, 90, 200);
    public static final int HEADER = Color.rgb(18, 38, 74);

    public static int dp(Context ctx, float v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static int pnlColor(double v) {
        if (v > 0.005) return UP;
        if (v < -0.005) return DOWN;
        return MUTED;
    }

    public static String money(double v) {
        return String.format(Locale.CHINA, "¥%,.2f", v);
    }

    public static String signedMoney(double v) {
        return (v > 0 ? "+" : v < 0 ? "-" : "") + money(Math.abs(v));
    }

    public static String price(double v) {
        return String.format(Locale.CHINA, "%,.2f", v);
    }

    public static String pct(double v) {
        return String.format(Locale.CHINA, "%+.2f%%", v);
    }

    public static String qty(double v) {
        if (v == Math.floor(v)) return String.format(Locale.CHINA, "%,d", (long) v);
        return String.format(Locale.CHINA, "%,.2f", v);
    }

    public static TextView text(Context ctx, String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static LinearLayout card(Context ctx) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(ctx, 12));
        l.setBackground(bg);
        l.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
        l.setLayoutParams(lp);
        l.setElevation(dp(ctx, 1));
        return l;
    }

    /** 一行「标签 …… 值」，数字右对齐。 */
    public static LinearLayout row(Context ctx, String label, String value, int valueColor) {
        LinearLayout l = new LinearLayout(ctx);
        l.setOrientation(LinearLayout.HORIZONTAL);
        TextView a = text(ctx, label, 13, MUTED, false);
        TextView b = text(ctx, value, 13, valueColor, false);
        b.setGravity(Gravity.END);
        l.addView(a, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        l.addView(b, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        l.setPadding(0, dp(ctx, 2), 0, dp(ctx, 2));
        return l;
    }

    public static Button button(Context ctx, String s, int bgColor, int textColor) {
        Button b = new Button(ctx);
        b.setText(s);
        b.setTextSize(14);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(ctx, 10));
        b.setBackground(bg);
        b.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        return b;
    }

    public static View spacer(Context ctx, int heightDp) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, heightDp)));
        return v;
    }

    public static TextView tag(Context ctx, String s, int bgColor) {
        TextView t = text(ctx, s, 11, Color.WHITE, false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(ctx, 6));
        t.setBackground(bg);
        t.setPadding(dp(ctx, 6), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        return t;
    }
}
