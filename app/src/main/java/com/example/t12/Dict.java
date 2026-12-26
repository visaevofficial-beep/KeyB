package com.example.t12;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
import java.util.function.Predicate;

/** Частотный словарь плюс слова, выученные от пользователя. */
class Dict {
    /** Слова по частоте и их номера, разложенные по первой букве. */
    private static class Words {
        final List<String> all = new ArrayList<>();
        final Map<Character, List<Integer>> byFirst = new HashMap<>();
    }

    private final Words ru = new Words(), en = new Words();
    private volatile boolean ruReady, enReady;
    private boolean ruStarted, enStarted;
    private final Map<String, List<String>> cache = new java.util.concurrent.ConcurrentHashMap<>();
    private Context context;
    private SharedPreferences used;

    void load(Context c) {
        context = c;
        used = c.getSharedPreferences("words", 0);
        start(false);
    }

    /** Словарь загружается в фоне, английский — только когда понадобится. */
    private void start(boolean english) {
        if (english ? enStarted : ruStarted) return;
        if (english) enStarted = true; else ruStarted = true;
        new Thread(() -> {
            read(english ? en : ru, english ? "en.txt" : "ru.txt");
            if (english) enReady = true; else ruReady = true;
            cache.clear();
        }).start();
    }

    private void read(Words words, String name) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open(name), "UTF-8"))) {
            for (String w; (w = r.readLine()) != null; ) {
                words.byFirst.computeIfAbsent(w.charAt(0), k -> new ArrayList<>()).add(words.all.size());
                words.all.add(w);
            }
        } catch (IOException e) {
            android.util.Log.w("T12", e);
        }
    }

    void learn(String word) {
        String w = word.toLowerCase();
        if (w.isEmpty()) return;
        used.edit().putInt(w, used.getInt(w, 0) + 1).apply();
        cache.clear();
    }

    /** Подсказки по началу слова. */
    List<String> find(String prefix, boolean english) {
        List<String> out = new ArrayList<>();
        if (prefix.isEmpty()) return out;
        String p = prefix.toLowerCase();
        boolean cap = Character.isUpperCase(prefix.charAt(0));
        boolean latin = p.charAt(0) < 128;
        for (String w : search("p" + p, p.substring(0, 1), x -> x.startsWith(p), p.length(), latin, 3))
            out.add(cap ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
        return out;
    }

    /** Слова по последовательности клавиш. */
    List<String> t9(String seq, String[] groups, boolean english, int limit) {
        return search("t" + seq + String.join(" ", groups), groups[seq.charAt(0) - '0'], w -> {
            if (w.length() < seq.length()) return false;
            for (int i = 0; i < seq.length(); i++)
                if (groups[seq.charAt(i) - '0'].indexOf(w.charAt(i)) < 0) return false;
            return true;
        }, seq.length(), english, limit);
    }

    /** Сначала слова нужной длины, внутри — сперва частые у пользователя. */
    private List<String> search(String id, String first, Predicate<String> match,
                                int length, boolean english, int limit) {
        start(english);
        String key = id + "|" + english + limit;
        List<String> saved = cache.get(key);
        if (saved != null) return saved;
        boolean ready = english ? enReady : ruReady;
        Words words = english ? en : ru;
        List<Map.Entry<String, ?>> mine = new ArrayList<>(used.getAll().entrySet());
        mine.sort((a, b) -> (Integer) b.getValue() - (Integer) a.getValue());
        Set<String> out = new LinkedHashSet<>();
        for (boolean exact : new boolean[]{true, false}) {
            for (Map.Entry<String, ?> e : mine) {
                String w = e.getKey();
                if ((w.length() == length) == exact && (w.charAt(0) < 128) == english && match.test(w)) out.add(w);
            }
            if (!ready || out.size() >= limit) continue;
            List<Integer> found = new ArrayList<>();
            for (char letter : first.toCharArray()) {
                List<Integer> bucket = words.byFirst.get(letter);
                if (bucket == null) continue;
                int count = 0;
                for (int i : bucket) {
                    String w = words.all.get(i);
                    if ((w.length() == length) == exact && match.test(w)) {
                        found.add(i);
                        if (++count == limit) break;
                    }
                }
            }
            Collections.sort(found);
            for (int i : found) {
                if (out.size() >= limit) break;
                out.add(words.all.get(i));
            }
        }
        List<String> list = new ArrayList<>(out);
        list = list.subList(0, Math.min(limit, list.size()));
        if (ready) cache.put(key, list);
        return list;
    }
}
