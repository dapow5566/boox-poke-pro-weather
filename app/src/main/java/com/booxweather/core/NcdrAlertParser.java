package com.booxweather.core;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import java.io.StringReader;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

/**
 * NCDR 台灣民生示警公開資料（免 API Key）解析與篩選模組。
 */
public final class NcdrAlertParser {

    public static final String NCDR_JSON_FEED_URL = "https://alerts.ncdr.nat.gov.tw/JSONAtomFeed.ashx";

    private static final String[] WEATHER_ALERT_TERMS = {
            "颱風", "降雨", "大雨", "豪雨", "雷雨", "強風", "低溫", "高溫",
            "濃霧", "淹水", "土石流", "地震", "停班", "停課", "氣象"
    };

    private static final Map<String, Integer> SEVERITY_ORDER = new HashMap<>();

    static {
        SEVERITY_ORDER.put("Extreme", 0);
        SEVERITY_ORDER.put("Severe", 1);
        SEVERITY_ORDER.put("Moderate", 2);
        SEVERITY_ORDER.put("Minor", 3);
        SEVERITY_ORDER.put("Unknown", 4);
    }

    private NcdrAlertParser() {}

    /**
     * 從 NCDR JSONAtomFeed 抽出與氣象相關的 CAP XML 網址清單（最多 maxLinks 筆）。
     */
    public static List<String> extractWeatherCapLinks(String feedJson, int maxLinks) {
        List<String> links = new ArrayList<>();
        if (feedJson == null || feedJson.trim().isEmpty()) return links;
        try {
            JSONObject root = new JSONObject(feedJson);
            JSONArray entries = root.optJSONArray("entry");
            if (entries == null) return links;

            Set<String> seen = new HashSet<>();
            for (int i = 0; i < entries.length() && links.size() < maxLinks; i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry == null) continue;
                String title = entry.optString("title", "");
                String summary = extractTextField(entry, "summary");
                String combined = title + " " + summary;
                if (!containsWeatherTerm(combined)) continue;

                String href = extractCapHref(entry);
                if (href != null && !href.isEmpty() && seen.add(href)) {
                    links.add(href);
                }
            }
        } catch (JSONException ignored) {
        }
        return links;
    }

    private static String extractTextField(JSONObject obj, String key) {
        Object val = obj.opt(key);
        if (val instanceof String) return (String) val;
        if (val instanceof JSONObject) return ((JSONObject) val).optString("#text", "");
        return "";
    }

    private static String extractCapHref(JSONObject entry) {
        Object linkObj = entry.opt("link");
        if (linkObj instanceof JSONObject) {
            return ((JSONObject) linkObj).optString("@href", "");
        }
        if (linkObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) linkObj;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item != null) {
                    String href = item.optString("@href", "");
                    if (!href.isEmpty()) return href;
                }
            }
        }
        return "";
    }

    private static boolean containsWeatherTerm(String text) {
        if (text == null) return false;
        for (String term : WEATHER_ALERT_TERMS) {
            if (text.contains(term)) return true;
        }
        return false;
    }

    public static boolean matchesKeywords(String text, List<String> keywords) {
        if (text == null || text.isEmpty() || keywords == null || keywords.isEmpty()) {
            return false;
        }
        String norm = text.replace("台", "臺");
        for (String kw : keywords) {
            if (kw == null || kw.trim().isEmpty()) continue;
            if (norm.contains(kw.trim().replace("台", "臺"))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 解析單筆 CAP XML；若未過期且符合任一關鍵字則回傳 WeatherAlert，否則回傳 null。
     */
    public static WeatherModels.WeatherAlert parseCapXml(
            String xmlText,
            List<String> keywords,
            long nowMillis
    ) {
        if (xmlText == null || xmlText.trim().isEmpty() || keywords == null || keywords.isEmpty()) {
            return null;
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xmlText)));
            Element root = doc.getDocumentElement();
            if (root == null) return null;

            NodeList children = root.getChildNodes();
            for (int i = 0; i < children.getLength(); i++) {
                Node node = children.item(i);
                if (node.getNodeType() != Node.ELEMENT_NODE) continue;
                if (!"info".equals(localName(node))) continue;

                String event = "";
                String headline = "";
                String severity = "Unknown";
                String expires = "";
                String description = "";
                List<String> areaDescs = new ArrayList<>();

                NodeList infoChildren = node.getChildNodes();
                for (int j = 0; j < infoChildren.getLength(); j++) {
                    Node sub = infoChildren.item(j);
                    if (sub.getNodeType() != Node.ELEMENT_NODE) continue;
                    String name = localName(sub);
                    String val = sub.getTextContent() == null ? "" : sub.getTextContent().trim();
                    if ("event".equals(name)) event = val;
                    else if ("headline".equals(name)) headline = val;
                    else if ("severity".equals(name)) severity = val.isEmpty() ? "Unknown" : val;
                    else if ("expires".equals(name)) expires = val;
                    else if ("description".equals(name)) description = val;
                    else if ("area".equals(name)) {
                        NodeList areaNodes = sub.getChildNodes();
                        for (int k = 0; k < areaNodes.getLength(); k++) {
                            Node an = areaNodes.item(k);
                            if (an.getNodeType() == Node.ELEMENT_NODE && "areaDesc".equals(localName(an))) {
                                String ad = an.getTextContent() == null ? "" : an.getTextContent().trim();
                                if (!ad.isEmpty()) areaDescs.add(ad);
                            }
                        }
                    }
                }

                // 檢查是否已過期
                Long expMillis = parseIsoMillis(expires);
                if (expMillis != null && expMillis < nowMillis) {
                    continue;
                }

                // 區域關鍵字比對
                String matchedArea = null;
                for (String area : areaDescs) {
                    if (matchesKeywords(area, keywords)) {
                        matchedArea = area;
                        break;
                    }
                }
                if (matchedArea == null && (matchesKeywords(headline, keywords) || matchesKeywords(description, keywords))) {
                    matchedArea = findFirstMatchedKeyword(headline + " " + description, keywords);
                }
                if (matchedArea == null) {
                    continue;
                }

                String title = !headline.isEmpty() ? headline : event;
                if (title.isEmpty()) title = "氣象警特報";
                return new WeatherModels.WeatherAlert(title, event, severity, matchedArea, expires);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static List<WeatherModels.WeatherAlert> sortAndDeduplicate(List<WeatherModels.WeatherAlert> raw) {
        if (raw == null || raw.isEmpty()) return Collections.emptyList();
        List<WeatherModels.WeatherAlert> unique = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (WeatherModels.WeatherAlert a : raw) {
            if (a == null) continue;
            String key = (a.event + "|" + a.area).replace("台", "臺");
            if (keys.add(key)) {
                unique.add(a);
            }
        }
        Collections.sort(unique, new Comparator<WeatherModels.WeatherAlert>() {
            @Override
            public int compare(WeatherModels.WeatherAlert o1, WeatherModels.WeatherAlert o2) {
                int p1 = SEVERITY_ORDER.containsKey(o1.severity) ? SEVERITY_ORDER.get(o1.severity) : 4;
                int p2 = SEVERITY_ORDER.containsKey(o2.severity) ? SEVERITY_ORDER.get(o2.severity) : 4;
                return Integer.compare(p1, p2);
            }
        });
        return unique;
    }

    private static String findFirstMatchedKeyword(String text, List<String> keywords) {
        String norm = text.replace("台", "臺");
        for (String kw : keywords) {
            if (kw != null && !kw.trim().isEmpty() && norm.contains(kw.trim().replace("台", "臺"))) {
                return kw.trim();
            }
        }
        return "";
    }

    private static String localName(Node node) {
        String local = node.getLocalName();
        if (local != null) return local;
        String name = node.getNodeName();
        int idx = name.indexOf(':');
        return idx >= 0 ? name.substring(idx + 1) : name;
    }

    static Long parseIsoMillis(String iso) {
        if (iso == null || iso.trim().isEmpty()) return null;
        String clean = iso.trim();
        if (clean.endsWith("Z")) {
            clean = clean.substring(0, clean.length() - 1) + "+0000";
        } else if (clean.length() >= 6 && (clean.charAt(clean.length() - 6) == '+' || clean.charAt(clean.length() - 6) == '-')
                && clean.charAt(clean.length() - 3) == ':') {
            clean = clean.substring(0, clean.length() - 3) + clean.substring(clean.length() - 2);
        }
        String[] patterns = {
                "yyyy-MM-dd'T'HH:mm:ssZ",
                "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                "yyyy-MM-dd'T'HH:mm:ss"
        };
        for (String p : patterns) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat(p, Locale.US);
                sdf.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));
                Date d = sdf.parse(clean);
                if (d != null) return d.getTime();
            } catch (ParseException ignored) {
            }
        }
        return null;
    }
}
