package com.neon.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Scanner;

/** Current weather from open-meteo.com (no key needed). Call off the main thread. */
class Weather {
    final String place, summary, icon;
    final int temperature;

    private Weather(String place, int temperature, String summary, String icon) {
        this.place = place;
        this.temperature = temperature;
        this.summary = summary;
        this.icon = icon;
    }

    /** Returns null when the town is not found. */
    static Weather fetch(String town) throws Exception {
        JSONArray results = get("https://geocoding-api.open-meteo.com/v1/search?count=1&name="
                + URLEncoder.encode(town, "UTF-8")).optJSONArray("results");
        if (results == null || results.length() == 0) return null;
        JSONObject spot = results.getJSONObject(0);
        JSONObject now = get("https://api.open-meteo.com/v1/forecast?latitude="
                + spot.getDouble("latitude") + "&longitude=" + spot.getDouble("longitude")
                + "&current=temperature_2m,weather_code,is_day").getJSONObject("current");
        int code = now.getInt("weather_code");
        boolean day = now.getInt("is_day") == 1;
        return new Weather(spot.getString("name"),
                (int) Math.round(now.getDouble("temperature_2m")),
                summary(code), icon(code, day));
    }

    private static JSONObject get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream();
                 Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                return new JSONObject(s.next());
            }
        } finally {
            c.disconnect();
        }
    }

    // WMO weather codes
    private static String summary(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Overcast";
        if (code <= 48) return "Fog";
        if (code <= 57) return "Drizzle";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Showers";
        if (code <= 86) return "Snow showers";
        return "Thunderstorm";
    }

    private static String icon(int code, boolean day) {
        if (code == 0) return day ? "☀️" : "🌙";
        if (code <= 2) return day ? "⛅" : "☁️";
        if (code <= 48) return "☁️";
        if (code <= 67 || (code >= 80 && code <= 82)) return "🌧️";
        if (code <= 86) return "❄️";
        return "⛈️";
    }
}
