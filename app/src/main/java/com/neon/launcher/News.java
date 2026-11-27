package com.neon.launcher;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Top headlines from the Google News RSS feed. Call off the main thread. */
class News {
    final String title, link;

    private News(String title, String link) {
        this.title = title;
        this.link = link;
    }

    static List<News> fetch(int max) throws Exception {
        Locale l = Locale.getDefault();
        String language = l.getLanguage().isEmpty() ? "en" : l.getLanguage();
        String country = l.getCountry().length() == 2 ? l.getCountry() : "US";
        URL url = new URL("https://news.google.com/rss?hl=" + language + "&gl=" + country
                + "&ceid=" + country + ":" + language);
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            try (InputStream in = c.getInputStream()) {
                XmlPullParser x = Xml.newPullParser();
                x.setInput(in, null);
                List<News> found = new ArrayList<>();
                boolean item = false;
                String title = null, link = null;
                for (int e = x.next(); e != XmlPullParser.END_DOCUMENT && found.size() < max;
                        e = x.next()) {
                    if (e == XmlPullParser.START_TAG) {
                        if (x.getName().equals("item")) item = true;
                        else if (item && x.getName().equals("title")) title = x.nextText();
                        else if (item && x.getName().equals("link")) link = x.nextText();
                    } else if (e == XmlPullParser.END_TAG && x.getName().equals("item")) {
                        if (title != null && link != null) found.add(new News(title, link));
                        item = false;
                        title = link = null;
                    }
                }
                if (found.isEmpty()) throw new IOException("No headlines");
                return found;
            }
        } finally {
            c.disconnect();
        }
    }
}
