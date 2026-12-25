package com.example.t12;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;

/** Сетка 4x4: три колонки T12 и колонка действий. */
class KeyboardView extends View {
    private final T12Service s;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float dp = getResources().getDisplayMetrics().density;
    private int pressed = -1, bottom;
    private float x0, y0;
    private boolean longDone;

    private final Runnable longPress = () -> {
        longDone = true;
        int k = digit(pressed);
        if (k >= 0) s.type(String.valueOf(k + 1));
        else if (pressed == 3) repeatDelete();
        else if (pressed == 13) s.type("0");
        else if (pressed == 12) s.getSystemService(InputMethodManager.class).showInputMethodPicker();
        buzz();
        invalidate();
    };

    private void repeatDelete() {
        s.delete();
        h.postDelayed(this::repeatDelete, 60);
    }

    KeyboardView(T12Service service) {
        super(service);
        s = service;
        p.setTextAlign(Paint.Align.CENTER);
        setOnApplyWindowInsetsListener((v, in) -> {
            bottom = in.getSystemWindowInsetBottom();
            requestLayout();
            return in;
        });
    }

    void reload() { requestLayout(); invalidate(); }

    @Override protected void onMeasure(int w, int hs) {
        setMeasuredDimension(MeasureSpec.getSize(w),
                (int) (Config.num(s, "height", 180, 450) * dp) + bottom);
    }

    /** Номер клавиши T12 (0..8) или -1. */
    private static int digit(int cell) {
        return cell >= 0 && cell < 12 && cell % 4 < 3 ? cell / 4 * 3 + cell % 4 : -1;
    }

    @Override protected void onDraw(Canvas c) {
        c.drawColor(Config.color(s, "bg"));
        float w = getWidth() / 4f, hh = (getHeight() - bottom) / 4f, gap = 3 * dp;
        String[] g = s.groups();
        String[] side = {"⌫", s.shift == 2 ? "⇪" : s.shift == 1 ? "⬆" : "⇧", s.digits ? "АБВ" : "123", ""};
        String[] last = {s.english ? "EN" : "RU", "␣  0", s.symbols ? "АБВ" : "*#", "⏎"};
        for (int i = 0; i < 16; i++) {
            float x = i % 4 * w, y = i / 4 * hh;
            p.setColor(Config.color(s, "key"));
            p.setAlpha(i == pressed ? 140 : 255);
            c.drawRoundRect(x + gap, y + gap, x + w - gap, y + hh - gap, 8 * dp, 8 * dp, p);
            p.setColor(Config.color(s, "text"));
            int d = digit(i);
            String label = d >= 0 ? (s.digits ? String.valueOf(d + 1) : g[d])
                    : i >= 12 ? last[i % 4] : side[i / 4];
            p.setTextSize(20 * dp);
            float max = w - 4 * gap, tw = p.measureText(label);
            if (tw > max) p.setTextSize(20 * dp * max / tw);
            c.drawText(label, x + w / 2, y + hh / 2 + 7 * dp, p);
            if (d >= 0 && !s.digits) {
                p.setTextSize(11 * dp);
                c.drawText(String.valueOf(d + 1), x + w - 12 * dp, y + 16 * dp, p);
            }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (pressed >= 0) release(x0, y0); // быстрый набор двумя пальцами
                int i = e.getActionIndex();
                x0 = e.getX(i); y0 = e.getY(i);
                if (y0 >= getHeight() - bottom) return true;
                pressed = (int) (y0 * 4 / (getHeight() - bottom)) * 4
                        + Math.min(3, (int) (x0 * 4 / getWidth()));
                longDone = false;
                h.postDelayed(longPress, 400);
                buzz();
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(e.getX() - x0, e.getY() - y0) > 24 * dp) h.removeCallbacksAndMessages(null);
                return true;
            case MotionEvent.ACTION_UP:
                release(e.getX(), e.getY());
                break;
            case MotionEvent.ACTION_CANCEL:
                h.removeCallbacksAndMessages(null);
                pressed = -1;
                break;
        }
        invalidate();
        return true;
    }

    private void release(float x, float y) {
        h.removeCallbacksAndMessages(null);
        int i = pressed;
        pressed = -1;
        if (i < 0 || longDone) return;
        float dx = x - x0, dy = y - y0;
        boolean swipe = Math.hypot(dx, dy) > 24 * dp;
        int d = digit(i);
        if (d >= 0) {
            if (s.digits) s.type(String.valueOf(d + 1));
            else if (!swipe) s.tap(d);
            else {
                // влево — 1-я буква, вверх — 2-я, вправо — 3-я, вниз — 4-я
                int n = Math.abs(dx) > Math.abs(dy) ? (dx < 0 ? 0 : 2) : (dy < 0 ? 1 : 3);
                String g = s.groups()[d];
                if (n < g.length()) s.type(String.valueOf(g.charAt(n)));
            }
        } else if (i == 3) s.delete();
        else if (i == 7) s.shift = (s.shift + 1) % 3;
        else if (i == 11) s.digits = !s.digits;
        else if (i == 12) { s.english = !s.english; s.symbols = false; s.digits = false; }
        else if (i == 13) {
            if (swipe) s.cursor(dx < 0);
            else s.type(s.digits ? "0" : " ");
        } else if (i == 14) { s.symbols = !s.symbols; s.digits = false; }
        else if (i == 15) s.enter();
    }

    private void buzz() {
        int ms = Config.num(s, "vibro", 0, 200);
        if (ms > 0) s.getSystemService(Vibrator.class)
                .vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
    }
}
