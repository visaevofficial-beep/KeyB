package com.example.t12;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
import java.util.function.Predicate;

/** Частотный словарь плюс слова, выученные от пользователя. */
class Dict {
    private volatile List<String> ru = new ArrayList<>(), en = new ArrayList<>();
    private SharedPreferences used;

    void load(Context c) {
        used = c.getSharedPreferences("words", 0);
        new Thread(() -> { ru = read(c, "ru.txt"); en = read(c, "en.txt"); }).start();
    }

    private static List<String> read(Context c, String name) {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open(name), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) out.add(l.split(" ")[0]);
        } catch (IOException e) {
            android.util.Log.w("T12", e);
        }
        return out;
    }

    void learn(String word) {
        String w = word.toLowerCase();
        used.edit().putInt(w, used.getInt(w, 0) + 1).apply();
    }

    /** Подсказки по началу слова. */
    List<String> find(String prefix, boolean english) {
        List<String> out = new ArrayList<>();
        if (prefix.isEmpty()) return out;
        String p = prefix.toLowerCase();
        boolean cap = Character.isUpperCase(prefix.charAt(0));
        boolean latin = p.charAt(0) < 128;
        for (String w : search(x -> x.startsWith(p), p.length(), latin, 3))
            out.add(cap ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
        return out;
    }

    /** Слова по последовательности клавиш. */
    List<String> t9(String seq, String[] groups, boolean english, int limit) {
        return search(w -> {
            if (w.length() < seq.length()) return false;
            for (int i = 0; i < seq.length(); i++)
                if (groups[seq.charAt(i) - '0'].indexOf(w.charAt(i)) < 0) return false;
            return true;
        }, seq.length(), english, limit);
    }

    /** Сначала слова нужной длины, внутри — сперва частые у пользователя. */
    private List<String> search(Predicate<String> match, int length, boolean english, int limit) {
        List<Map.Entry<String, ?>> mine = new ArrayList<>(used.getAll().entrySet());
        mine.sort((a, b) -> (Integer) b.getValue() - (Integer) a.getValue());
        Set<String> out = new LinkedHashSet<>();
        for (boolean exact : new boolean[]{true, false}) {
            for (Map.Entry<String, ?> e : mine) {
                String w = e.getKey();
                if ((w.length() == length) == exact && (w.charAt(0) < 128) == english && match.test(w)) out.add(w);
            }
            for (String w : english ? en : ru) {
                if (out.size() >= limit) break;
                if ((w.length() == length) == exact && match.test(w)) out.add(w);
            }
        }
        List<String> list = new ArrayList<>(out);
        return list.subList(0, Math.min(limit, list.size()));
    }
}
