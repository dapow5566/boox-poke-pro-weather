package com.booxweather.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 內建台灣各縣市熱門行政區與鄉鎮清單（離線即可在 App 設定頁快速點選）。
 */
public final class TaiwanLocationsCatalog {

    private static final List<LocationConfig> ITEMS;

    static {
        List<LocationConfig> list = new ArrayList<>();
        // 預設雙地點置於最前方
        list.add(LocationConfig.defaultCityOne());
        list.add(LocationConfig.defaultCityTwo());

        // 台中市
        list.add(tw("台中市西屯區", 24.1649, 120.6406, "臺中市", "台中市", "西屯區"));
        list.add(tw("台中市北屯區", 24.1820, 120.6860, "臺中市", "台中市", "北屯區"));
        list.add(tw("台中市西區", 24.1422, 120.6660, "臺中市", "台中市", "西區"));
        list.add(tw("台中市豐原區", 24.2521, 120.7226, "臺中市", "台中市", "豐原區"));
        list.add(tw("台中市大里區", 24.0994, 120.6775, "臺中市", "台中市", "大里區"));
        list.add(tw("台中市清水區", 24.2686, 120.5594, "臺中市", "台中市", "清水區"));
        list.add(tw("台中市后里區", 24.3049, 120.7107, "臺中市", "台中市", "后里區"));

        // 苗栗縣
        list.add(tw("苗栗縣苗栗市", 24.5602, 120.8214, "苗栗縣", "苗栗市"));
        list.add(tw("苗栗縣頭份市", 24.6879, 120.9114, "苗栗縣", "頭份市"));
        list.add(tw("苗栗縣竹南鎮", 24.6857, 120.8780, "苗栗縣", "竹南鎮"));
        list.add(tw("苗栗縣苑裡鎮", 24.4413, 120.6540, "苗栗縣", "苑裡鎮"));
        list.add(tw("苗栗縣通霄鎮", 24.4892, 120.6762, "苗栗縣", "通霄鎮"));
        list.add(tw("苗栗縣銅鑼鄉", 24.4847, 120.7885, "苗栗縣", "銅鑼鄉"));
        list.add(tw("苗栗縣大湖鄉", 24.4227, 120.8669, "苗栗縣", "大湖鄉"));
        list.add(tw("苗栗縣南庄鄉", 24.5997, 120.9994, "苗栗縣", "南庄鄉"));
        list.add(tw("苗栗縣卓蘭鎮", 24.3125, 120.8240, "苗栗縣", "卓蘭鎮"));

        // 北部
        list.add(tw("台北市中正區", 25.0324, 121.5180, "臺北市", "台北市", "中正區"));
        list.add(tw("台北市信義區", 25.0330, 121.5654, "臺北市", "台北市", "信義區"));
        list.add(tw("台北市內湖區", 25.0697, 121.5889, "臺北市", "台北市", "內湖區"));
        list.add(tw("新北市板橋區", 25.0124, 121.4628, "新北市", "板橋區"));
        list.add(tw("新北市淡水區", 25.1719, 121.4433, "新北市", "淡水區"));
        list.add(tw("基隆市仁愛區", 25.1282, 121.7419, "基隆市", "仁愛區"));
        list.add(tw("桃園市桃園區", 24.9936, 121.3010, "桃園市", "桃園區"));
        list.add(tw("桃園市中壢區", 24.9650, 121.2248, "桃園市", "中壢區"));
        list.add(tw("新竹市東區", 24.8039, 120.9647, "新竹市", "東區"));
        list.add(tw("新竹縣竹北市", 24.8387, 121.0177, "新竹縣", "竹北市"));
        list.add(tw("宜蘭縣宜蘭市", 24.7570, 121.7530, "宜蘭縣", "宜蘭市"));

        // 中部
        list.add(tw("彰化縣彰化市", 24.0757, 120.5446, "彰化縣", "彰化市"));
        list.add(tw("彰化縣員林市", 23.9591, 120.5746, "彰化縣", "員林市"));
        list.add(tw("南投縣南投市", 23.9157, 120.6639, "南投縣", "南投市"));
        list.add(tw("南投縣埔里鎮", 23.9667, 120.9667, "南投縣", "埔里鎮"));
        list.add(tw("雲林縣斗六市", 23.7094, 120.5431, "雲林縣", "斗六市"));

        // 南部
        list.add(tw("嘉義市東區", 23.4801, 120.4491, "嘉義市", "東區"));
        list.add(tw("嘉義縣太保市", 23.4589, 120.3328, "嘉義縣", "太保市"));
        list.add(tw("台南市東區", 22.9804, 120.2263, "臺南市", "台南市", "東區"));
        list.add(tw("台南市安平區", 22.9999, 120.1648, "臺南市", "台南市", "安平區"));
        list.add(tw("高雄市左營區", 22.6873, 120.2932, "高雄市", "左營區"));
        list.add(tw("高雄市苓雅區", 22.6273, 120.3127, "高雄市", "苓雅區"));
        list.add(tw("屏東縣屏東市", 22.6719, 120.4879, "屏東縣", "屏東市"));
        list.add(tw("屏東縣恆春鎮", 22.0044, 120.7438, "屏東縣", "恆春鎮"));

        // 東部與離島
        list.add(tw("花蓮縣花蓮市", 23.9872, 121.6016, "花蓮縣", "花蓮市"));
        list.add(tw("台東縣台東市", 22.7583, 121.1444, "臺東縣", "台東縣", "台東市"));
        list.add(tw("澎湖縣馬公市", 23.5696, 120.5739, "澎湖縣", "馬公市"));
        list.add(tw("金門縣金城鎮", 24.4328, 118.3186, "金門縣", "金城鎮"));
        list.add(tw("連江縣南竿鄉", 26.1583, 119.9398, "連江縣", "南竿鄉"));

        ITEMS = Collections.unmodifiableList(list);
    }

    private TaiwanLocationsCatalog() {}

    private static LocationConfig tw(String name, double lat, double lon, String... keywords) {
        return new LocationConfig(name, lat, lon, "Asia/Taipei", Arrays.asList(keywords));
    }

    public static List<LocationConfig> getAll() {
        return ITEMS;
    }

    public static List<LocationConfig> filterByQuery(String query) {
        if (query == null || query.trim().isEmpty()) {
            return ITEMS;
        }
        String norm = query.trim().replace("台", "臺").toLowerCase();
        List<LocationConfig> out = new ArrayList<>();
        for (LocationConfig item : ITEMS) {
            if (item.name.replace("台", "臺").toLowerCase().contains(norm)) {
                out.add(item);
            }
        }
        return out;
    }
}
