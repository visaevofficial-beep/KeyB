package com.example.t12;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class SettingsActivity extends Activity {
    private LinearLayout box;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 32, 32, 32);
        button("1. Включить клавиатуру", () -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        button("2. Выбрать T12", () -> getSystemService(InputMethodManager.class).showInputMethodPicker());
        SharedPreferences prefs = getSharedPreferences("t12", 0);
        EditText[] inputs = new EditText[Config.FIELDS.length];
        for (int i = 0; i < inputs.length; i++) {
            TextView t = new TextView(this);
            t.setText(Config.FIELDS[i][1]);
            box.addView(t);
            inputs[i] = new EditText(this);
            inputs[i].setText(Config.get(this, Config.FIELDS[i][0]));
            box.addView(inputs[i]);
        }
        button("Сохранить", () -> {
            SharedPreferences.Editor ed = prefs.edit();
            for (int i = 0; i < inputs.length; i++)
                ed.putString(Config.FIELDS[i][0], inputs[i].getText().toString());
            ed.apply();
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        });
        button("Сбросить настройки", () -> { prefs.edit().clear().apply(); recreate(); });
        EditText test = new EditText(this);
        test.setHint("Проверить клавиатуру здесь");
        box.addView(test);
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
    }

    private void button(String text, Runnable action) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setOnClickListener(v -> action.run());
        box.addView(btn);
    }
}
