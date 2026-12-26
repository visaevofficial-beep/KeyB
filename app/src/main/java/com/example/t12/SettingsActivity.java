package com.example.t12;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class SettingsActivity extends Activity {
    private LinearLayout box;
    private final EditText[] inputs = new EditText[Config.TEXTS.length];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 32, 32, 32);
        button("1. Включить клавиатуру", () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button("2. Выбрать T12", () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        for (String[] f : Config.SWITCHES) {
            Switch sw = new Switch(this);
            sw.setText(f[1]);
            sw.setTextSize(22);
            sw.setPadding(0, 24, 0, 24);
            sw.setChecked(Config.on(this, f[0]));
            sw.setOnCheckedChangeListener((v, on) -> Config.set(this, f[0], on ? "1" : "0"));
            box.addView(sw);
        }
        for (String[] f : Config.SLIDERS) {
            TextView t = label(f[1] + ": " + Config.num(this, f[0]));
            int min = Integer.parseInt(f[3]);
            SeekBar bar = new SeekBar(this);
            bar.setMin(min);
            bar.setMax(Integer.parseInt(f[4]));
            bar.setProgress(Config.num(this, f[0]));
            bar.setContentDescription(f[1]);
            bar.setPadding(32, 32, 32, 32);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int value, boolean user) {
                    t.setText(f[1] + ": " + value);
                    Config.set(SettingsActivity.this, f[0], String.valueOf(value));
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            box.addView(bar);
        }
        for (int i = 0; i < inputs.length; i++) {
            label(Config.TEXTS[i][1]);
            inputs[i] = new EditText(this);
            inputs[i].setText(Config.get(this, Config.TEXTS[i][0]));
            box.addView(inputs[i]);
        }
        button("Сбросить настройки и выученные слова", () -> {
            getSharedPreferences("words", 0).edit().clear().apply();
            getSharedPreferences("t12", 0).edit().clear().apply();
            for (int i = 0; i < inputs.length; i++) inputs[i].setText(Config.TEXTS[i][2]);
            recreate();
        });
        EditText test = new EditText(this);
        test.setHint("Проверить клавиатуру здесь");
        test.setTextSize(24);
        box.addView(test);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
    }

    @Override protected void onPause() {
        for (int i = 0; i < inputs.length; i++)
            Config.set(this, Config.TEXTS[i][0], inputs[i].getText().toString());
        super.onPause();
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(20);
        box.addView(t);
        return t;
    }

    private void button(String text, Runnable action) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(20);
        btn.setOnClickListener(v -> action.run());
        box.addView(btn);
    }
}
