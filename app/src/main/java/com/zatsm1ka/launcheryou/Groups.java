package com.zatsm1ka.launcheryou;

/** Which folder an app belongs to: by what the app says about itself and by its package. Counted on the phone. */
final class Groups {
    static final int GAMES = 0, TALK = 1, MONEY = 2, SHOPS = 3, MEDIA = 4, PHOTO = 5, WAYS = 6, NEWS = 7, WORK = 8, COUNT = 9;

    private Groups() {}

    // a word stands between dots or other signs; with a star it may be a part of a longer one
    private static final String[][] WORDS = {
            {},
            {"telegram", "telegyou*", "whatsapp*", "viber*", "signal", "securesms", "discord", "instagram", "barcelona", "facebook", "orca", "twitter", "musically", "trill", "tiktok*", "snapchat", "vkontakte", "reddit", "threads", "skype*", "mastodon", "bluesky", "wechat", "messaging", "imoim", "zenly", "bereal"},
            {"bank*", "*bank", "privat24", "monobank", "ftband", "sense", "abank", "pumb*", "oschad*", "raiffeisen*", "ukrsib*", "wallet*", "walletnfcrel", "paypal", "revolut", "wise", "binance", "bybit", "finance", "pay", "moneyveo", "taxes"},
            {"rozetka", "olx", "aliexpress*", "alibaba*", "temu", "einnovation", "zzkko", "shein", "amazon", "prom", "novaposhta", "ukrposhta", "makeup", "ebay", "etsy", "allo", "epicentr*", "silpo", "atb*", "glovo*", "bolt.food", "comfy", "shop", "store.app"},
            {"spotify", "youtube", "music", "soundcloud", "shazam", "netflix", "twitch", "megogo", "sweet.tv", "vlc", "video", "player", "deezer", "kinopoisk", "tv"},
            {"gallery*", "photos", "camera*", "capcut", "lemon", "snapseed", "lightroom*", "picsart*", "vsco*", "canva", "inshot*", "camerasideas"},
            {"maps", "waze", "uber*", "bolt", "ee.mtakso", "uklon*", "booking", "airbnb", "ukrzaliznytsia", "uz", "eway", "blablacar", "trip", "taxi*", "citymapper"},
            {"news*", "bbc", "ukrpravda", "suspilne", "feedly", "flipboard"},
            {"docs", "sheets", "slides", "drive", "office*", "excel", "word", "outlook", "gm", "calendar", "notion", "trello", "slack", "zoom", "teams", "meetings", "keep", "calculator*", "calculator2", "github", "termux"},
    };

    /** @param category as in ApplicationInfo @return -1 when it is not clear */
    static int of(int category, String name) {
        String p = "." + name.toLowerCase(java.util.Locale.ROOT).replace('_', '.') + ".";
        if (category == 0) return GAMES;
        for (int g = 1; g < COUNT; g++) for (String w : WORDS[g]) if (has(p, w)) return g;
        switch (category) {
            case 1: case 2: return MEDIA;
            case 3: return PHOTO;
            case 4: return TALK;
            case 5: return NEWS;
            case 6: return WAYS;
            case 7: return WORK;
            default: return -1;
        }
    }

    private static boolean has(String p, String w) {
        boolean from = w.startsWith("*"), on = w.endsWith("*");
        String s = w.replace("*", "");
        return p.contains((from ? "" : ".") + s + (on ? "" : "."));
    }
}
