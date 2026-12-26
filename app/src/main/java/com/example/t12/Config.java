package com.example.t12;

import android.content.Context;

/** Все настройки хранятся строками в SharedPreferences "t12". */
final class Config {
    static final String[][] TEXTS = {
        {"ru", "Русские клавиши 1–9", ".,?!1 абвг дежзё ийкл мноп рсту фхцч шщъы ьэюя"},
        {"en", "Английские клавиши 1–9", ".,?!1 abc def ghi jkl mno pqrs tuv wxyz"},
        {"sym", "Символы", ".,?! @#№ $€₽ %&* ()[] +-=/ :;\"' <>{} _|\\~"},
    };
    // ключ, подпись, по умолчанию, минимум, максимум
    static final String[][] SLIDERS = {
        {"timeout", "Фиксация буквы, мс", "1200", "500", "3000"},
        {"debounce", "Защита от двойных нажатий, мс", "150", "0", "400"},
        {"hold", "Долгое нажатие, мс (0 — выкл.)", "1500", "0", "3000"},
        {"speed", "Скорость удаления (1–10)", "5", "1", "10"},
        {"height", "Высота клавиатуры", "320", "220", "450"},
    };
    static final String[][] SWITCHES = {
        {"voice", "Озвучка", "1"}, {"letters", "Озвучивать также буквы и слова", "0"}, {"t9", "T9: одно нажатие на букву", "1"}, {"sound", "Звуковые сигналы", "1"},
        {"vibrate", "Вибрация", "1"}, {"swipes", "Свайпы по всей клавиатуре", "0"},
        {"white", "Белый текст вместо жёлтого", "0"},
    };

    static String get(Context c, String k) {
        String def = "";
        for (String[][] group : new String[][][]{TEXTS, SLIDERS, SWITCHES})
            for (String[] f : group) if (f[0].equals(k)) def = f[2];
        String v = c.getSharedPreferences("t12", 0).getString(k, def).trim();
        return v.isEmpty() ? def : v;
    }

    static void set(Context c, String k, String v) {
        c.getSharedPreferences("t12", 0).edit().putString(k, v).apply();
    }

    static boolean on(Context c, String k) { return get(c, k).equals("1"); }

    static int num(Context c, String k) {
        for (String[] f : SLIDERS) if (f[0].equals(k)) {
            int min = Integer.parseInt(f[3]), max = Integer.parseInt(f[4]);
            try { return Math.max(min, Math.min(max, Integer.parseInt(get(c, k)))); }
            catch (NumberFormatException e) { return Integer.parseInt(f[2]); }
        }
        return 0;
    }
}
