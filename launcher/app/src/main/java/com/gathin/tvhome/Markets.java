package com.gathin.tvhome;

import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Daily Brief's markets row: a few indices and the viewer's own stocks, each with its price, the day's change
 * and the day's line. Prices from Yahoo Finance's public chart service (no account), kept five minutes.
 */
final class Markets {
    private Markets() {
    }

    private static final String TAG = "Markets";
    private static final String PREF = "market_symbols";
    /** Shown until the viewer changes the list: the three US indices and India's Nifty 50. */
    static final String DEFAULTS = "^GSPC,^IXIC,^DJI,^NSEI";
    private static final long FRESH_MS = 5 * 60_000L;

    static final class Quote {
        String symbol = "", name = "", currency = "";
        double price, previous;
        double[] day = new double[0];          // the day's prices, oldest first, for the little line
        long at;

        double change() {
            return previous == 0 ? 0 : (price - previous) / previous * 100.0;
        }
    }

    private static final Map<String, Quote> quotes = new ConcurrentHashMap<>();
    private static volatile boolean busy;

    static List<String> symbols(SharedPreferences p) {
        String s = p.getString(PREF, DEFAULTS);
        List<String> out = new ArrayList<>();
        for (String x : s.split(",")) if (!x.trim().isEmpty() && !out.contains(x.trim())) out.add(x.trim());
        return out;
    }

    static void add(SharedPreferences p, String symbol) {
        List<String> all = symbols(p);
        if (!all.contains(symbol)) all.add(symbol);
        p.edit().putString(PREF, android.text.TextUtils.join(",", all)).apply();
    }

    static void remove(SharedPreferences p, String symbol) {
        List<String> all = symbols(p);
        all.remove(symbol);
        p.edit().putString(PREF, android.text.TextUtils.join(",", all)).apply();
    }

    /** What is known for a symbol now, or null. */
    static Quote get(String symbol) {
        return quotes.get(symbol);
    }

    /** Names for the indices, shorter than Yahoo's ("NASDAQ Composite" is "Nasdaq"). */
    static String label(Quote q) {
        switch (q.symbol) {
            case "^GSPC": return "S&P 500";
            case "^IXIC": return "Nasdaq";
            case "^DJI": return "Dow Jones";
            case "^NSEI": return "Nifty 50";
            case "^BSESN": return "Sensex";
            case "^FTSE": return "FTSE 100";
            default:
                String n = q.name.isEmpty() ? q.symbol : q.name;
                n = n.replaceAll("(?i),? (inc\\.?|corporation|corp\\.?|ltd\\.?|limited|plc|holdings)$", "").trim();
                return n.length() > 18 ? q.symbol : n;
        }
    }

    /** Fetches every symbol whose price is older than five minutes, then runs `done` on the main thread. */
    static void refresh(final SharedPreferences p, final Runnable done) {
        if (busy) return;
        final List<String> want = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (String s : symbols(p)) {
            Quote q = quotes.get(s);
            if (q == null || now - q.at > FRESH_MS) want.add(s);
        }
        if (want.isEmpty()) return;
        busy = true;
        Ui.work(() -> {
            boolean any = false;
            try {
                for (String s : want) {
                    Quote q = fetch(s);
                    if (q != null) {
                        quotes.put(s, q);
                        any = true;
                    }
                }
            } finally {
                busy = false;
            }
            if (any && done != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(done);
        });
    }

    private static Quote fetch(String symbol) {
        try {
            JSONObject r = new JSONObject(Weather.get("https://query1.finance.yahoo.com/v8/finance/chart/"
                    + URLEncoder.encode(symbol, "UTF-8") + "?range=1d&interval=15m"))
                    .getJSONObject("chart").getJSONArray("result").getJSONObject(0);
            JSONObject m = r.getJSONObject("meta");
            Quote q = new Quote();
            q.symbol = symbol;
            q.name = m.optString("shortName", m.optString("longName", symbol));
            q.currency = m.optString("currency", "");
            q.price = m.optDouble("regularMarketPrice", 0);
            q.previous = m.optDouble("chartPreviousClose", m.optDouble("previousClose", 0));
            JSONArray close = r.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0).optJSONArray("close");
            List<Double> pts = new ArrayList<>();
            for (int i = 0; close != null && i < close.length(); i++) if (!close.isNull(i)) pts.add(close.getDouble(i));
            q.day = new double[pts.size()];
            for (int i = 0; i < q.day.length; i++) q.day[i] = pts.get(i);
            q.at = System.currentTimeMillis();
            return q.price > 0 ? q : null;
        } catch (Exception e) {
            Log.w(TAG, "quote failed: " + symbol + " " + e);
            return null;
        }
    }

    /** Companies and funds matching words ("nvidia", "reliance"): {symbol, name, exchange}. Network: off the main thread. */
    static List<String[]> search(String words) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONArray qs = new JSONObject(Weather.get("https://query1.finance.yahoo.com/v1/finance/search?quotesCount=8&newsCount=0&q="
                    + URLEncoder.encode(words, "UTF-8"))).optJSONArray("quotes");
            List<String> kinds = Arrays.asList("EQUITY", "ETF", "INDEX", "CRYPTOCURRENCY", "MUTUALFUND");
            for (int i = 0; qs != null && i < qs.length(); i++) {
                JSONObject q = qs.getJSONObject(i);
                if (!kinds.contains(q.optString("quoteType"))) continue;
                out.add(new String[]{q.optString("symbol"), q.optString("shortname", q.optString("longname", q.optString("symbol"))).replaceAll("\\s+", " ").trim(),
                        q.optString("exchDisp", "")});
            }
        } catch (Exception e) {
            Log.w(TAG, "search failed: " + e);
        }
        return out;
    }

    /** "7,297.49", "25,607", "0.0412": two decimals, none for large numbers, more for small ones. */
    static String price(double v) {
        if (v >= 10_000) return String.format(java.util.Locale.US, "%,.0f", v);
        if (v >= 1) return String.format(java.util.Locale.US, "%,.2f", v);
        return String.format(java.util.Locale.US, "%.4f", v);
    }
}
