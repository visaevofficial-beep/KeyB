package com.example.t12;

import android.graphics.*;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;

/** Клетки 0..15 — сетка 4x4; 16 — «Читать»; 17..19 — подсказки. */
class KeyboardView extends View {
    private T12Service s;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float dp = getResources().getDisplayMetrics().density;
    private int pressed = -1, pointer, bottom;
    private float x0, y0;
    private long downTime, lastAction;
    private boolean longDone;
    private String choices; // буквы на выбор или null

    KeyboardView(T12Service service) {
        super(service);
        s = service;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        setContentDescription("Клавиатура T12");
        setOnApplyWindowInsetsListener((v, in) -> {
            bottom = in.getSystemWindowInsetBottom();
            requestLayout();
            return in;
        });
    }

    void reload() { cancel(); requestLayout(); }

    void cancel() {
        h.removeCallbacksAndMessages(null);
        pressed = -1;
        longDone = false;
        choices = null;
        invalidate();
    }

    @Override protected void onMeasure(int w, int hs) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (Config.num(s, "height") * dp) + bottom);
    }

    private float bar() { return 56 * dp; }

    private static int digit(int i) {
        return i >= 0 && i < 12 && i % 4 < 3 ? i / 4 * 3 + i % 4 : -1;
    }

    private int cell(float x, float y) {
        float area = getHeight() - bottom;
        if (x < 0 || y < 0 || x >= getWidth() || y >= area) return -1;
        int col = (int) (x * 4 / getWidth());
        return y < bar() ? 16 + col : (int) ((y - bar()) * 4 / (area - bar())) * 4 + col;
    }

    private String label(int i) {
        int d = digit(i);
        if (d >= 0) return s.digits ? String.valueOf(d + 1) : s.groups()[d].toUpperCase();
        if (i > 16) {
            java.util.List<String> w = s.suggestions();
            return i - 17 < w.size() ? w.get(i - 17) : "";
        }
        switch (i) {
            case 3: return "⌫";
            case 7: return s.shift == 2 ? "⇪" : s.shift == 1 ? "⬆" : "⇧";
            case 11: return s.digits ? "АБВ" : "123";
            case 12: return s.english ? "ENG" : "РУС";
            case 13: return s.digits ? "0" : "␣";
            case 14: return s.composing() ? "ЕЩЁ" : s.symbols ? "АБВ" : "*#";
            case 15: return "⏎";
            default: return "ЧИТАТЬ";
        }
    }

    private String spoken(int i) {
        int d = digit(i);
        if (d >= 0) {
            if (s.digits) return "Цифра " + (d + 1);
            StringBuilder b = new StringBuilder("Кнопка " + (d + 1) + ": ");
            for (char ch : s.groups()[d].toCharArray()) b.append(Speaker.name(String.valueOf(ch))).append(", ");
            return b.toString();
        }
        String[] names = {"Удалить", "Заглавные", "Цифры или буквы", "Сменить язык", "Пробел", "Символы", "Ввод"};
        int[] cells = {3, 7, 11, 12, 13, 14, 15};
        if (i == 14 && s.composing()) return "Другие слова";
        for (int k = 0; k < cells.length; k++) if (cells[k] == i) return names[k];
        if (i == 16) return "Прочитать текст";
        return label(i).isEmpty() ? "Нет подсказки" : "Подсказка: " + label(i);
    }

    @Override protected void onDraw(Canvas c) {
        int accent = Config.on(s, "white") ? Color.WHITE : 0xFFFFD700;
        c.drawColor(Color.BLACK);
        if (choices != null) { drawChoices(c, accent); return; }
        float w = getWidth() / 4f, row = (getHeight() - bottom - bar()) / 4f, gap = 2 * dp;
        for (int i = 0; i < 20; i++) {
            float x = i % 4 * w, y = i < 16 ? bar() + i / 4 * row : 0, hh = i < 16 ? row : bar();
            RectF r = new RectF(x + gap, y + gap, x + w - gap, y + hh - gap);
            p.setStyle(i == pressed ? Paint.Style.FILL : Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(accent);
            c.drawRoundRect(r, 6 * dp, 6 * dp, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(i == pressed ? Color.BLACK : accent);
            String text = label(i);
            float size = Math.min(34 * dp, hh * 0.55f);
            p.setTextSize(size);
            float max = w - 6 * gap, width = p.measureText(text);
            if (width > max) p.setTextSize(size * max / width);
            c.drawText(text, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p);
        }
    }

    /** При включённом TalkBack касания приходят как hover-события. */
    @Override public boolean onHoverEvent(MotionEvent e) {
        int a = e.getActionMasked();
        MotionEvent t = MotionEvent.obtain(e);
        t.setAction(a == MotionEvent.ACTION_HOVER_ENTER ? MotionEvent.ACTION_DOWN
                : a == MotionEvent.ACTION_HOVER_EXIT ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE);
        onTouchEvent(t);
        t.recycle();
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (choices != null && !longDone) return choose(e);
        int i = e.getActionIndex();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (pressed >= 0) return true; // случайный второй палец игнорируется
                pointer = e.getPointerId(i);
                x0 = e.getX(i); y0 = e.getY(i);
                downTime = e.getEventTime();
                enter(cell(x0, y0));
                break;
            case MotionEvent.ACTION_MOVE: {
                int n = e.findPointerIndex(pointer);
                if (n < 0 || longDone) break;
                int now = cell(e.getX(n), e.getY(n));
                if (now != pressed) enter(now);
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerId(i) == pointer) release(e.getX(i), e.getY(i), e.getEventTime());
                break;
            case MotionEvent.ACTION_CANCEL:
                cancel();
                break;
        }
        return true;
    }

    /** Палец оказался на клетке: назвать её, но ничего не вводить. */
    private void enter(int i) {
        h.removeCallbacksAndMessages(null);
        pressed = i;
        longDone = false;
        if (i >= 0) {
            boolean action = digit(i) < 0 && i <= 16;
            if ((action || Config.on(s, "letters")) && (i != 16 || !s.speaker.reading()))
                s.speaker.say(spoken(i));
            int hold = i == 3 ? 500 : Config.num(s, "hold"); // удаление повторяется всегда
            if (hold > 0) h.postDelayed(this::longPress, hold);
        }
        invalidate();
    }

    private void longPress() {
        int d = digit(pressed);
        if (d < 0 && pressed != 7 && pressed != 3 && pressed != 12 && pressed != 13) return;
        longDone = true;
        s.speaker.feedback(true);
        if (d >= 0) {
            if (s.digits) s.type(String.valueOf(d + 1));
            else openChoices(d);
        } else if (pressed == 3) repeatDelete();
        else if (pressed == 7) s.toggleT9();
        else if (pressed == 13) s.type("0");
        else s.getSystemService(InputMethodManager.class).showInputMethodPicker();
        invalidate();
    }

    private void repeatDelete() {
        int start = 1100 - 100 * Config.num(s, "speed");
        repeatDelete(start, start, true);
    }

    private void repeatDelete(int delay, int start, boolean first) {
        s.delete(first); // голос только на первом удалении
        int min = Math.max(30, start / 10);
        h.postDelayed(() -> repeatDelete(Math.max(min, delay * 4 / 5), start, false), delay);
    }

    private void openChoices(int d) {
        String g = s.groups()[d], number = String.valueOf(d + 1);
        choices = g.contains(number) ? g : g + number;
        pressed = -1;
        s.speaker.say("Выбор буквы");
    }

    private int columnsRows() { return (choices.length() + 3) / 3; }

    private void drawChoices(Canvas c, int accent) {
        float w = getWidth() / 3f, hh = (getHeight() - bottom) / (float) columnsRows(), gap = 3 * dp;
        for (int i = 0; i <= choices.length(); i++) {
            RectF r = new RectF(i % 3 * w + gap, i / 3 * hh + gap, (i % 3 + 1) * w - gap, (i / 3 + 1) * hh - gap);
            p.setStyle(i == pressed ? Paint.Style.FILL : Paint.Style.STROKE);
            p.setStrokeWidth(2 * dp);
            p.setColor(accent);
            c.drawRoundRect(r, 6 * dp, 6 * dp, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(i == pressed ? Color.BLACK : accent);
            p.setTextSize(Math.min(60 * dp, hh * 0.6f));
            String text = i == choices.length() ? "✕" : String.valueOf(choices.charAt(i)).toUpperCase();
            c.drawText(text, r.centerX(), r.centerY() - (p.ascent() + p.descent()) / 2, p);
        }
    }

    /** Касание в окне выбора: ведём пальцем, вводим при отпускании. */
    private boolean choose(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_CANCEL) { cancel(); return true; }
        int row = (int) (e.getY() * columnsRows() / (getHeight() - bottom));
        int n = row * 3 + Math.max(0, Math.min(2, (int) (e.getX() * 3 / getWidth())));
        if (e.getY() < 0 || n > choices.length()) n = -1;
        if (a == MotionEvent.ACTION_UP) {
            pressed = -1;
            if (n >= 0 && e.getEventTime() - lastAction >= Config.num(s, "debounce")) {
                lastAction = e.getEventTime();
                s.speaker.feedback(n == choices.length());
                if (n < choices.length()) s.pickLetter(String.valueOf(choices.charAt(n)));
                else s.speaker.say("Отмена");
                choices = null;
            }
        } else if (n != pressed) {
            pressed = n;
            if (n == choices.length()) s.speaker.say("Отмена");
            else if (n >= 0 && Config.on(s, "letters"))
                s.speaker.say(Speaker.name(String.valueOf(choices.charAt(n))));
        }
        invalidate();
        return true;
    }

    private void release(float x, float y, long time) {
        h.removeCallbacksAndMessages(null);
        int key = cell(x, y);
        pressed = -1;
        invalidate();
        if (longDone) { longDone = false; return; }
        if (time - lastAction < Config.num(s, "debounce")) return;
        float dx = x - x0, dy = y - y0;
        // быстрый рывок — свайп, медленное ведение — изучение клавиш
        boolean swipe = time - downTime < 300 && Math.hypot(dx, dy) > 56 * dp;
        boolean horizontal = Math.abs(dx) > Math.abs(dy);
        if (swipe && Config.on(s, "swipes")) {
            lastAction = time;
            s.speaker.feedback(true);
            if (horizontal) { if (dx < 0) s.delete(); else s.type(" "); }
            else if (dy < 0) s.language();
            else s.readText();
            return;
        }
        int start = cell(x0, y0);
        if (swipe && start == 13 && horizontal) {
            lastAction = time;
            s.cursor(dx < 0);
            return;
        }
        if (swipe && digit(start) >= 0 && !s.digits) {
            int n = horizontal ? (dx < 0 ? 0 : 2) : (dy < 0 ? 1 : 3);
            String g = s.groups()[digit(start)];
            if (n < g.length()) {
                lastAction = time;
                s.speaker.feedback(false);
                s.type(String.valueOf(g.charAt(n)));
            }
            return;
        }
        if (key < 0) return;
        lastAction = time;
        int d = digit(key);
        s.speaker.feedback(d < 0);
        if (d >= 0) {
            if (s.digits) s.type(String.valueOf(d + 1));
            else s.tap(d, downTime);
        } else if (key == 3) s.delete();
        else if (key == 7) {
            s.shift = (s.shift + 1) % 3;
            s.speaker.say(new String[]{"Строчные", "Одна заглавная", "Все заглавные"}[s.shift]);
        } else if (key == 11) {
            s.finishWord();
            s.digits = !s.digits;
            s.speaker.say(s.digits ? "Цифры" : "Буквы");
        } else if (key == 12) s.language();
        else if (key == 13) s.type(s.digits ? "0" : " ");
        else if (key == 14 && s.composing()) s.more();
        else if (key == 14) {
            s.symbols = !s.symbols; s.digits = false;
            s.speaker.say(s.symbols ? "Символы" : "Буквы");
        } else if (key == 15) s.enter();
        else if (key == 16) s.readText();
        else s.pick(key - 17);
    }
}
