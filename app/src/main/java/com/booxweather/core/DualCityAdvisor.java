package com.booxweather.core;

import java.util.Locale;

/**
 * 針對兩地當日天氣差異、降雨機率、溫差、紫外線與空氣品質產生精簡生活建議。
 */
public final class DualCityAdvisor {

    private DualCityAdvisor() {}

    public static String buildAdvice(WeatherModels.CityWeather c1, WeatherModels.CityWeather c2) {
        if (c1 == null && c2 == null) {
            return "尚無天氣資料，請確認 Wi-Fi 連線後點右上角重新同步。";
        }
        String a1 = summarizeCity(c1);
        String a2 = summarizeCity(c2);
        if (a1.isEmpty()) return a2;
        if (a2.isEmpty()) return a1;
        return a1 + "  ｜  " + a2;
    }

    private static String summarizeCity(WeatherModels.CityWeather c) {
        if (c == null) return "";
        String shortName = shortenCityName(c.locationName);
        StringBuilder tip = new StringBuilder();
        tip.append(shortName).append("：");

        boolean hasSpecific = false;
        int maxRain = maxPrecipNext24h(c);
        if (maxRain >= 60) {
            tip.append(String.format(Locale.US, "降雨機率 %d%% 請務必帶傘", maxRain));
            hasSpecific = true;
        } else if (maxRain >= 35) {
            tip.append(String.format(Locale.US, "午後有雨(%d%%)建議備折傘", maxRain));
            hasSpecific = true;
        }

        double spread = c.todayMax - c.todayMin;
        if (c.todayMin <= 13.0) {
            appendSep(tip, hasSpecific);
            tip.append("偏冷注意保暖");
            hasSpecific = true;
        } else if (spread >= 8.0) {
            appendSep(tip, hasSpecific);
            tip.append(String.format(Locale.US, "溫差%.0f°洋蔥穿搭", spread));
            hasSpecific = true;
        } else if (c.todayMax >= 32.0) {
            appendSep(tip, hasSpecific);
            tip.append("高溫多補水");
            hasSpecific = true;
        }

        if ((c.usAqi != null && c.usAqi > 100) || (c.pm25 != null && c.pm25 > 35.4)) {
            appendSep(tip, hasSpecific);
            tip.append("空品偏弱建議戴口罩");
            hasSpecific = true;
        } else if (c.uvIndexMax >= 8.0 && maxRain < 50) {
            appendSep(tip, hasSpecific);
            tip.append("紫外線強注意防曬");
            hasSpecific = true;
        }

        if (!hasSpecific) {
            tip.append(String.format(Locale.US, "天氣舒適 (%d°~%d°)", Math.round(c.todayMin), Math.round(c.todayMax)));
        }
        return tip.toString();
    }

    private static void appendSep(StringBuilder sb, boolean need) {
        if (need) sb.append("、");
    }

    private static int maxPrecipNext24h(WeatherModels.CityWeather c) {
        int m = c.todayPrecipProb;
        for (WeatherModels.HourlyPoint hp : c.hourly) {
            if (hp.precipProb > m) m = hp.precipProb;
        }
        return m;
    }

    static String shortenCityName(String name) {
        if (name == null) return "";
        String t = name.trim();
        if (t.length() <= 4) return t;
        // 例如「台中市南屯區」->「南屯區」，「苗栗縣三義鄉」->「三義鄉」
        int idx = Math.max(t.indexOf('市'), t.indexOf('縣'));
        if (idx >= 0 && idx < t.length() - 1) {
            return t.substring(idx + 1);
        }
        return t;
    }
}
