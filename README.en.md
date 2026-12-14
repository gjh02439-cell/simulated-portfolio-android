# Simulated Portfolio （模拟持仓）

[简体中文](README.md) | **English**

An open-source Android paper-trading app for stock-market beginners.
It starts with an empty portfolio — **anyone can add their own stocks**
(China A-shares / Hong Kong stocks / US stocks / N-shares / gold AU9999),
see the minimum buy amount, total cost including fees, and how much the
price must rise to break even, then simulate a purchase and track profit/loss.
Trading rules are simulated as realistically as possible: fees, T+1/T+0,
daily price limits, and trading calendars are all included.

> Learning tool only: no orders are placed, no brokerage account is connected,
> no real money is involved, and nothing here is investment advice.

## In one sentence

**Simulated Portfolio** is an Android app for beginners who want to understand
"how much do I need to buy at minimum, what fees will I pay, how much must it
rise to break even, and can I even buy when the market is closed" — before
risking real money. Data is stored only on the phone.

## Who it is for

- Beginners learning minimum lot sizes, commissions, T+1/T+0, price limits,
  and trading hours.
- People with a small budget who want to check whether they can afford a stock.
- Anyone tracking A-shares, Hong Kong, US, N-shares, or gold in long-term /
  short-term simulated groups.
- Developers interested in a pure-Java Android project with no third-party
  libraries.

## Quick start

1. Open the app — the portfolio starts empty, with no preset stocks.
2. Tap "＋添加股票" (Add stock), choose a market, and enter a code.
3. Tap "查询最低买入价" (Check minimum buy) to see the minimum quantity,
   total cost including fees, and breakeven rise.
4. Choose quantity, buy price, and long-term/short-term group; review the
   simulation preview.
5. Confirm to add it to the simulated portfolio, then refresh quotes to track
   market value, sell proceeds, and net profit/loss.

Current version: **v0.5.0**. Download the APK from
[Releases](https://github.com/gjh02439-cell/simulated-portfolio-android/releases).
Note: the APK is a debug-signed trial build.

## Features

- **Dashboard**: total principal, market value, sell-everything proceeds,
  net P/L and return (red = up, green = down, following Chinese convention),
  plus live market status for A-shares/Hong Kong/US (trading, lunch break,
  call auction, closed, weekend, holiday with name) and the next opening time
  (US sessions shown in both Beijing and US Eastern time).
- **Markets**: A-shares (incl. ETFs), Hong Kong stocks (HKD, lot size entered
  by the user), US stocks, N-shares (Chinese companies listed in the US,
  traded under US rules), and gold AU9999 (CNY/gram).
- **Minimum-buy guidance**: before buying, the app tells you the minimum
  quantity, total cost including fees, and breakeven rise; one tap fills in
  the minimum buyable unit at the current price. A budget tool checks whether
  your budget is enough and how many lots/shares you can buy.
- **Simulation preview**: principal with itemized fees, immediate-sell
  proceeds and net P/L, breakeven price, and a −10% to +10% scenario table —
  shown before you confirm.
- **Trading-calendar checks**: built-in 2026–2027 calendars for A-shares,
  Hong Kong, and US/N-shares (holidays, Hong Kong half days, US early
  closes). Adding a position while the market is closed warns that a real
  order would not fill, and shows the next opening time.
- **Realistic rules, explained**: A-share T+1, price limits (±10% main board,
  ±20% ChiNext/STAR, ±30% Beijing), board-permission warnings, order-vs-fill
  warnings, Hong Kong stamp duty and levies, FX conversion for USD/HKD, and a
  built-in rules page. Fee rates and FX rates are editable in the app.
- **Trend chart**: roughly the last 20 trading days of closing prices per
  position, with weekly change, range high/low, and a buy-price line. If
  history cannot be fetched, it says so instead of drawing fake data.
- **Privacy**: positions are stored only on the device. No account, no server.
- **Chinese / English UI**: switch language in Settings (gear icon on the home
  screen). Defaults to the system language (Chinese system → Chinese, otherwise
  English); manual choice is remembered. Stock names stay as quoted.
- **Update check**: on launch the app checks GitHub Releases in the background
  and prompts once per new version (ignored versions stay quiet); manual check
  is in Settings. Failures are silent for auto-checks and never block quotes;
  "Download" opens the Release page in the browser.

## Market data

Quotes come from public Sina Finance endpoints; history from Sina, Tencent,
and Eastmoney. These are public interfaces, may be delayed, and are not
exchange-authorized real-time data. The app works in mainland China without a
VPN, registration, or API key.

## Build

Pure Java + Android SDK, **no AndroidX, no third-party libraries**,
minSdk 26, targetSdk 34.

- Open the project in Android Studio (JDK 17), or
- Build from the command line:

```bash
JAVA_HOME=/path/to/jdk17 ANDROID_SDK=/path/to/android-sdk ./build-apk.sh
# Output: dist/simulated-portfolio-v0.5.0-debug.apk (debug-signed, trial only)
```

See the [Chinese README](README.md) for the full rule table and project layout.

## Feedback

- Questions and chat: [Discussions](https://github.com/gjh02439-cell/simulated-portfolio-android/discussions)
- Bugs and feature requests: [Issues](https://github.com/gjh02439-cell/simulated-portfolio-android/issues)

## License

[MIT](LICENSE) © 2026 gjh02439-cell
