package com.example.t12;

import android.content.res.AssetManager;
import java.io.*;
import java.util.*;

/** Частотные словари: строки «слово частота», самые частые сверху. */
class Dict {
    private volatile List<String> ru = new ArrayList<>(), en = new ArrayList<>();

    void load(AssetManager a) {
        new Thread(() -> { ru = read(a, "ru.txt"); en = read(a, "en.txt"); }).start();
    }

    private static List<String> read(AssetManager a, String name) {
        List<String> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(a.open(name), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) out.add(l.split(" ")[0]);
        } catch (IOException e) {
            android.util.Log.w("T12", e);
        }
        return out;
    }

    List<String> find(String prefix, boolean english) {
        List<String> out = new ArrayList<>();
        if (prefix.isEmpty()) return out;
        String p = prefix.toLowerCase();
        boolean cap = Character.isUpperCase(prefix.charAt(0));
        for (String w : english ? en : ru) {
            if (!w.startsWith(p)) continue;
            out.add(cap ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w);
            if (out.size() == 3) break;
        }
        return out;
    }
}
