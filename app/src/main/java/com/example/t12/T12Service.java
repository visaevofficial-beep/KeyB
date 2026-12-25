package com.example.t12;

import android.inputmethodservice.InputMethodService;
import android.view.*;
import android.view.inputmethod.*;
import android.text.InputType;

public class T12Service extends InputMethodService {
    private KeyboardView view;
    private int lastKey = -1, index;
    private long lastTime;
    private String lastChar = "";
    boolean english, symbols, digits;
    int shift; // 0 нет, 1 одна буква, 2 caps

    @Override public View onCreateInputView() {
        view = new KeyboardView(this);
        return view;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        int type = info.inputType & InputType.TYPE_MASK_CLASS;
        digits = type == InputType.TYPE_CLASS_NUMBER || type == InputType.TYPE_CLASS_PHONE;
        lastKey = -1;
        view.reload();
    }

    String[] groups() {
        String[] g = Config.get(this, symbols ? "sym" : english ? "en" : "ru").split("\\s+");
        String[] out = new String[9];
        for (int i = 0; i < 9; i++) out[i] = i < g.length ? g[i] : "";
        return out;
    }

    /** Мультитап: повторное нажатие заменяет букву следующей. */
    void tap(int key) {
        String g = groups()[key];
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || g.isEmpty()) return;
        long now = System.currentTimeMillis();
        boolean cycle = key == lastKey && now - lastTime < Config.num(this, "timeout", 200, 3000)
                && lastChar.contentEquals(String.valueOf(ic.getTextBeforeCursor(1, 0)));
        index = cycle ? (index + 1) % g.length() : 0;
        boolean upper = cycle ? !lastChar.equals(lastChar.toLowerCase()) : shift > 0;
        String s = String.valueOf(g.charAt(index));
        if (upper) s = s.toUpperCase();
        ic.beginBatchEdit();
        if (cycle) ic.deleteSurroundingText(1, 0);
        ic.commitText(s, 1);
        ic.endBatchEdit();
        if (shift == 1) shift = 0;
        lastKey = key; lastTime = now; lastChar = s;
    }

    /** Ввод конкретного символа (свайп, цифра, пробел). */
    void type(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (shift > 0) s = s.toUpperCase();
        if (shift == 1) shift = 0;
        ic.commitText(s, 1);
        lastKey = -1;
    }

    void delete() { lastKey = -1; sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); }
    void enter() { lastKey = -1; sendKeyChar('\n'); }
    void cursor(boolean left) {
        lastKey = -1;
        sendDownUpKeyEvents(left ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
    }
}
