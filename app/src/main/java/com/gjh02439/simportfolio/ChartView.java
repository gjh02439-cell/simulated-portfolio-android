package com.gjh02439.simportfolio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import java.util.List;
import java.util.Locale;

/** 近20个交易日收盘价折线图（自定义 View，无第三方库）。红涨绿跌，虚线标买入价。 */
public class ChartView extends View {
    private List<QuoteClient.DayBar> bars;
    private double buyPrice;

    public ChartView(Context ctx) {
        super(ctx);
    }

    public void setData(List<QuoteClient.DayBar> bars, double buyPrice) {
        this.bars = bars;
        this.buyPrice = buyPrice;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, Ui.dp(getContext(), 150));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bars == null || bars.size() < 2) return;
        float padL = Ui.dp(getContext(), 6), padR = Ui.dp(getContext(), 52);
        float padT = Ui.dp(getContext(), 14), padB = Ui.dp(getContext(), 20);
        float w = getWidth() - padL - padR;
        float h = getHeight() - padT - padB;

        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (QuoteClient.DayBar b : bars) {
            min = Math.min(min, b.close);
            max = Math.max(max, b.close);
        }
        if (buyPrice > 0) {
            min = Math.min(min, buyPrice);
            max = Math.max(max, buyPrice);
        }
        double range = max - min;
        if (range <= 0) range = max * 0.01 + 0.01;
        min -= range * 0.08;
        max += range * 0.08;

        boolean up = bars.get(bars.size() - 1).close >= bars.get(0).close;
        int lineColor = up ? Ui.UP : Ui.DOWN;

        Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
        grid.setColor(Color.rgb(232, 235, 240));
        grid.setStrokeWidth(1);
        Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
        label.setColor(Ui.MUTED);
        label.setTextSize(Ui.dp(getContext(), 10));
        for (int i = 0; i <= 2; i++) {
            double v = min + (max - min) * i / 2.0;
            float y = (float) (padT + h - (v - min) / (max - min) * h);
            canvas.drawLine(padL, y, padL + w, y, grid);
            canvas.drawText(String.format(Locale.CHINA, "%.2f", v),
                    padL + w + Ui.dp(getContext(), 4), y + Ui.dp(getContext(), 3), label);
        }

        // 买入价虚线
        if (buyPrice > 0) {
            float y = (float) (padT + h - (buyPrice - min) / (max - min) * h);
            Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
            dash.setColor(Ui.ACCENT);
            dash.setStrokeWidth(Ui.dp(getContext(), 1));
            dash.setPathEffect(new DashPathEffect(
                    new float[]{Ui.dp(getContext(), 5), Ui.dp(getContext(), 4)}, 0));
            canvas.drawLine(padL, y, padL + w, y, dash);
            Paint bl = new Paint(Paint.ANTI_ALIAS_FLAG);
            bl.setColor(Ui.ACCENT);
            bl.setTextSize(Ui.dp(getContext(), 10));
            canvas.drawText(Lang.t("买入 ", "Buy ") + String.format(Locale.CHINA, "%.2f", buyPrice),
                    padL + Ui.dp(getContext(), 2), y - Ui.dp(getContext(), 3), bl);
        }

        Path path = new Path();
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(Color.argb(28, Color.red(lineColor),
                Color.green(lineColor), Color.blue(lineColor)));
        fill.setStyle(Paint.Style.FILL);
        Path fillPath = new Path();
        for (int i = 0; i < bars.size(); i++) {
            float x = padL + w * i / (bars.size() - 1);
            float y = (float) (padT + h - (bars.get(i).close - min) / (max - min) * h);
            if (i == 0) {
                path.moveTo(x, y);
                fillPath.moveTo(x, padT + h);
                fillPath.lineTo(x, y);
            } else {
                path.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            if (i == bars.size() - 1) fillPath.lineTo(x, padT + h);
        }
        fillPath.close();
        canvas.drawPath(fillPath, fill);

        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(lineColor);
        line.setStrokeWidth(Ui.dp(getContext(), 2));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(path, line);

        float lastX = padL + w;
        float lastY = (float) (padT + h
                - (bars.get(bars.size() - 1).close - min) / (max - min) * h);
        Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        dot.setColor(lineColor);
        canvas.drawCircle(lastX, lastY, Ui.dp(getContext(), 3), dot);

        canvas.drawText(shortDate(bars.get(0).date), padL,
                getHeight() - Ui.dp(getContext(), 5), label);
        String lastDate = shortDate(bars.get(bars.size() - 1).date);
        canvas.drawText(lastDate, padL + w - label.measureText(lastDate),
                getHeight() - Ui.dp(getContext(), 5), label);
    }

    private static String shortDate(String d) {
        return d != null && d.length() >= 10 ? d.substring(5) : String.valueOf(d);
    }
}
