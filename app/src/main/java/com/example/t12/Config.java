package com.example.t12;

/** Ключи настроек и значения по умолчанию: {ключ, подпись, значение}. */
final class Config {
    static final String[][] FIELDS = {
        {"ru", "Русские клавиши 1–9 (через пробел)", ".,?!1 абвг дежзё ийкл мноп рсту фхцч шщъы ьэюя"},
        {"en", "Английские клавиши 1–9", ".,?!1 abc def ghi jkl mno pqrs tuv wxyz"},
        {"sym", "Символы (режим *#)", ".,?! @#№ $€₽ %&* ()[] +-=/ :;\"' <>{} _|\\~"},
        {"height", "Высота, dp", "260"},
        {"timeout", "Пауза мультитапа, мс", "700"},
        {"vibro", "Вибрация, мс (0 — выкл.)", "20"},
        {"bg", "Цвет фона", "#202124"},
        {"key", "Цвет клавиш", "#3C4043"},
        {"text", "Цвет текста", "#FFFFFF"},
    };

    static String get(android.content.Context c, String k) {
        String def = "";
        for (String[] f : FIELDS) if (f[0].equals(k)) def = f[2];
        String v = c.getSharedPreferences("t12", 0).getString(k, def).trim();
        return v.isEmpty() ? def : v;
    }

    static int num(android.content.Context c, String k, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(get(c, k)))); }
        catch (NumberFormatException e) { return min; }
    }

    static int color(android.content.Context c, String k) {
        try { return android.graphics.Color.parseColor(get(c, k)); }
        catch (IllegalArgumentException e) { return 0xFF808080; }
    }
}
