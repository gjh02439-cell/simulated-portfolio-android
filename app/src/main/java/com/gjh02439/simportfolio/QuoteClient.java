package com.gjh02439.simportfolio;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 行情客户端：新浪公开接口（GBK 编码，需 Referer）。
 * 字段格式（实测）：
 *  A股 sh600000: [0]名称 [1]今开 [2]昨收 [3]现价 [4]最高 [5]最低 [30]日期 [31]时间
 *  美股/N股 gb_abcd: [0]名称 [1]现价 [2]涨跌幅% [25]行情时间 [26]昨收 [29]年份
 *  港股 rt_hk00700: [0]英文名 [1]中文名 [2]今开 [3]昨收 [4]最高 [5]最低 [6]现价
 *                   [7]涨跌额 [8]涨跌幅% [17]日期(yyyy/MM/dd) [18]时间
 *                   （字段里没有可信的每手股数，每手股数由用户填写）
 *  黄金 gds_AU9999: [0]现价 [2]昨结算参考 [6]时间 [12]日期
 *  汇率 fx_susdcny/fx_shkdcny: [1]买入 [2]卖出 [8]最新 [17]日期
 * 历史K线：A股新浪 CN_MarketData.getKLineData；美股/N股新浪 US_MinKService.getDailyK；
 * 港股腾讯 web.ifzq.gtimg.cn hkfqkline（qfqday: 日期,开,收,高,低）；
 * 黄金东方财富 push2his secid=118.AU9999。拉不到返回空，界面显示「走势暂不可用」，不画假线。
 */
public final class QuoteClient {
    private QuoteClient() {}

    public static class Quote {
        public String name = "";
        public double price;
        public double prevClose;
        public double open;        // 今开（A股字段[1]），0 表示未知/未开盘
        public double high;        // 今日最高（A股字段[4]），0 表示未知
        public double low;         // 今日最低（A股字段[5]），0 表示未知
        public double changePct;   // %
        public String date = "";
        public String time = "";
    }

    public static class DayBar {
        public String date;
        public double close;
        public double high;
        public double low;
        public DayBar(String date, double close, double high, double low) {
            this.date = date; this.close = close; this.high = high; this.low = low;
        }
    }

    private static String httpGet(String url, String referer, String charset, int maxBytes)
            throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("Referer", referer);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) SimulatedPortfolio");
        InputStream in = conn.getInputStream();
        BufferedReader reader = new BufferedReader(
                new InputStreamReader(in, Charset.forName(charset)));
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = reader.read(buf)) > 0) {
            sb.append(buf, 0, n);
            if (sb.length() > maxBytes) break;
        }
        reader.close();
        conn.disconnect();
        return sb.toString();
    }

    private static double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    private static final Pattern LINE =
            Pattern.compile("var hq_str_([A-Za-z0-9_]+)=\"([^\"]*)\"");

    /** 解析新浪批量行情文本，返回 symbol -> Quote。纯函数，可测试。 */
    public static Map<String, Quote> parseSinaQuotes(String text) {
        Map<String, Quote> out = new HashMap<>();
        Matcher m = LINE.matcher(text);
        while (m.find()) {
            String symbol = m.group(1);
            String[] f = m.group(2).split(",", -1);
            Quote q = new Quote();
            try {
                if (symbol.startsWith("sh") || symbol.startsWith("sz") || symbol.startsWith("bj")) {
                    if (f.length < 32 || f[0].isEmpty()) continue;
                    q.name = f[0];
                    q.open = parseDouble(f[1]);
                    q.prevClose = parseDouble(f[2]);
                    q.price = parseDouble(f[3]);
                    q.high = parseDouble(f[4]);
                    q.low = parseDouble(f[5]);
                    // 字段校验：高低价明显不合理（高<低）时丢弃，避免误导
                    if (q.high > 0 && q.low > 0 && q.high < q.low) {
                        q.high = 0;
                        q.low = 0;
                    }
                    if (q.price <= 0) q.price = q.prevClose; // 停牌时以昨收显示
                    q.date = f[30];
                    q.time = f[31];
                } else if (symbol.startsWith("gb_")) {
                    if (f.length < 27 || f[0].isEmpty()) continue;
                    q.name = f[0];
                    q.price = parseDouble(f[1]);
                    q.changePct = parseDouble(f[2]);
                    q.prevClose = parseDouble(f[26]);
                    q.date = parseUsDate(f.length > 25 ? f[25] : "",
                            f.length > 29 ? f[29] : "");
                    if (q.date.isEmpty() && f[3].length() >= 10) q.date = f[3].substring(0, 10);
                } else if (symbol.equals("gds_AU9999")) {
                    if (f.length < 13) continue;
                    q.name = "黄金9999";
                    q.price = parseDouble(f[0]);
                    q.prevClose = parseDouble(f[2]);
                    q.time = f[6];
                    q.date = f[12];
                } else if (symbol.startsWith("rt_hk")) {
                    if (f.length < 19 || f[1].isEmpty()) continue;
                    q.name = f[1];
                    q.open = parseDouble(f[2]);
                    q.prevClose = parseDouble(f[3]);
                    q.high = parseDouble(f[4]);
                    q.low = parseDouble(f[5]);
                    q.price = parseDouble(f[6]);
                    q.changePct = parseDouble(f[8]);
                    if (q.high > 0 && q.low > 0 && q.high < q.low) {
                        q.high = 0;
                        q.low = 0;
                    }
                    if (q.price <= 0) q.price = q.prevClose; // 停牌时以昨收显示
                    q.date = f[17].replace('/', '-');
                    q.time = f[18];
                } else if (symbol.equals("fx_shkdcny")) {
                    if (f.length < 18) continue;
                    q.name = "港元兑人民币";
                    q.price = parseDouble(f[8]);
                    if (q.price < 0.5 || q.price > 1.2) {
                        double buy = parseDouble(f[1]), sell = parseDouble(f[2]);
                        q.price = (buy + sell) / 2.0;
                    }
                    q.date = f[17];
                    q.time = f[0];
                } else if (symbol.equals("fx_susdcny")) {
                    if (f.length < 18) continue;
                    q.name = "在岸人民币";
                    q.price = parseDouble(f[8]);
                    if (q.price < 5 || q.price > 9) {
                        double buy = parseDouble(f[1]), sell = parseDouble(f[2]);
                        q.price = (buy + sell) / 2.0;
                    }
                    q.date = f[17];
                    q.time = f[0];
                } else {
                    continue;
                }
            } catch (Exception e) {
                continue;
            }
            if (q.price > 0) {
                if (q.changePct == 0 && q.prevClose > 0) {
                    q.changePct = (q.price - q.prevClose) / q.prevClose * 100.0;
                }
                out.put(symbol, q);
            }
        }
        return out;
    }

    /** "Dec 11 04:00PM EST" + 年份 -> "yyyy-12-11" */
    static String parseUsDate(String s, String year) {
        String[] months = {"Jan","Feb","Mar","Apr","May","Jun",
                "Jul","Aug","Sep","Oct","Nov","Dec"};
        try {
            String[] parts = s.trim().split("\\s+");
            int month = 0;
            for (int i = 0; i < 12; i++) if (months[i].equals(parts[0])) month = i + 1;
            int day = Integer.parseInt(parts[1]);
            int y = Integer.parseInt(year.trim());
            if (month == 0) return "";
            return String.format(java.util.Locale.US, "%04d-%02d-%02d", y, month, day);
        } catch (Exception e) {
            return "";
        }
    }

    /** 批量拉行情（含美元/港币汇率）。失败抛异常，调用方保留旧价。 */
    public static Map<String, Quote> fetchQuotes(List<String> symbols) throws Exception {
        List<String> all = new ArrayList<>(symbols);
        if (!all.contains("fx_susdcny")) all.add("fx_susdcny");
        if (!all.contains("fx_shkdcny")) all.add("fx_shkdcny");
        StringBuilder sb = new StringBuilder("https://hq.sinajs.cn/list=");
        for (int i = 0; i < all.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(all.get(i));
        }
        String text = httpGet(sb.toString(), "https://finance.sina.com.cn", "GBK", 512 * 1024);
        return parseSinaQuotes(text);
    }

    public static Quote fetchOne(Position p) throws Exception {
        List<String> symbols = new ArrayList<>();
        symbols.add(p.sinaSymbol());
        Map<String, Quote> map = fetchQuotes(symbols);
        return map.get(p.sinaSymbol());
    }

    // ---------- 历史K线 ----------

    private static final Pattern SINA_A_BAR = Pattern.compile(
            "\\{\"day\":\"([0-9-]+)\",\"open\":\"[0-9.]*\",\"high\":\"([0-9.]+)\","
                    + "\"low\":\"([0-9.]+)\",\"close\":\"([0-9.]+)\"");
    private static final Pattern SINA_US_BAR = Pattern.compile(
            "\\{\"d\":\"([0-9-]+)\",\"o\":\"[0-9.]*\",\"h\":\"([0-9.]+)\","
                    + "\"l\":\"([0-9.]+)\",\"c\":\"([0-9.]+)\"");
    private static final Pattern EM_BAR = Pattern.compile(
            "\"([0-9-]+),([0-9.]+),([0-9.]+),([0-9.]+),([0-9.]+)\"");

    /** 近 days 个交易日收盘走势；拉不到返回空列表。 */
    public static List<DayBar> fetchHistory(Position p, int days) {
        try {
            switch (p.market) {
                case A_SHARE: {
                    String url = "https://money.finance.sina.com.cn/quotes_service/api/json_v2.php/"
                            + "CN_MarketData.getKLineData?symbol=" + p.sinaSymbol()
                            + "&scale=240&ma=no&datalen=" + days;
                    String text = httpGet(url, "https://finance.sina.com.cn", "UTF-8", 256 * 1024);
                    return parseBars(text, SINA_A_BAR, days);
                }
                case HK: {
                    String url = "https://web.ifzq.gtimg.cn/appstock/app/hkfqkline/get"
                            + "?param=hk" + p.code + ",day,,," + days + ",qfq";
                    String text = httpGet(url, "https://gu.qq.com",
                            "UTF-8", 512 * 1024);
                    return parseTencentHkBars(text, days);
                }
                case US:
                case N_SHARE: {
                    String url = "https://stock.finance.sina.com.cn/usstock/api/jsonp.php/var/"
                            + "US_MinKService.getDailyK?symbol=" + p.code;
                    String text = httpGet(url, "https://stock.finance.sina.com.cn",
                            "UTF-8", 4 * 1024 * 1024);
                    return parseBars(text, SINA_US_BAR, days);
                }
                default: { // GOLD 东方财富，上金所 AU9999
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -60);
                    String beg = new java.text.SimpleDateFormat("yyyyMMdd",
                            java.util.Locale.US).format(cal.getTime());
                    String url = "https://push2his.eastmoney.com/api/qt/stock/kline/get"
                            + "?secid=118.AU9999&fields1=f1&fields2=f51,f52,f53,f54,f55"
                            + "&klt=101&fqt=0&beg=" + beg + "&end=20500101";
                    for (int attempt = 0; attempt < 2; attempt++) {
                        String text = httpGet(url, "https://quote.eastmoney.com",
                                "UTF-8", 256 * 1024);
                        List<DayBar> bars = parseEmBars(text, days);
                        if (!bars.isEmpty()) return bars;
                    }
                    return new ArrayList<>();
                }
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    static List<DayBar> parseBars(String text, Pattern pattern, int days) {
        List<DayBar> all = new ArrayList<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            double close = parseDouble(m.group(4));
            if (close > 0) {
                all.add(new DayBar(m.group(1), close,
                        parseDouble(m.group(2)), parseDouble(m.group(3))));
            }
        }
        if (all.size() > days) return new ArrayList<>(all.subList(all.size() - days, all.size()));
        return all;
    }

    private static final Pattern TENCENT_HK_BAR = Pattern.compile(
            "\\[\"([0-9-]+)\",\"([0-9.]+)\",\"([0-9.]+)\","
                    + "\"([0-9.]+)\",\"([0-9.]+)\"");

    /** 腾讯港股 qfqday: ["日期","开","收","高","低",...] */
    static List<DayBar> parseTencentHkBars(String text, int days) {
        List<DayBar> all = new ArrayList<>();
        Matcher m = TENCENT_HK_BAR.matcher(text);
        while (m.find()) {
            double close = parseDouble(m.group(3));
            if (close > 0) {
                all.add(new DayBar(m.group(1), close,
                        parseDouble(m.group(4)), parseDouble(m.group(5))));
            }
        }
        if (all.size() > days) return new ArrayList<>(all.subList(all.size() - days, all.size()));
        return all;
    }

    /** 东方财富 klines: "日期,开,收,高,低" */
    static List<DayBar> parseEmBars(String text, int days) {
        List<DayBar> all = new ArrayList<>();
        Matcher m = EM_BAR.matcher(text);
        while (m.find()) {
            double close = parseDouble(m.group(3));
            if (close > 0) {
                all.add(new DayBar(m.group(1), close,
                        parseDouble(m.group(4)), parseDouble(m.group(5))));
            }
        }
        if (all.size() > days) return new ArrayList<>(all.subList(all.size() - days, all.size()));
        return all;
    }
}
