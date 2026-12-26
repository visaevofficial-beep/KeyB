package com.example.t12;

import android.inputmethodservice.InputMethodService;
import android.view.*;
import android.view.inputmethod.*;
import android.text.InputType;

public class T12Service extends InputMethodService {
    private KeyboardView view;
    Speaker speaker;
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
        int v = info.inputType & InputType.TYPE_MASK_VARIATION;
        secret = type == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD
                || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD);
        lastKey = -1;
        view.reload();
    }

    private final Dict dict = new Dict();
    private boolean secret;

    @Override public void onCreate() {
        super.onCreate();
        dict.load(getAssets());
        speaker = new Speaker(this);
    }

    @Override public void onUpdateSelection(int a, int b, int c, int d, int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        if (view != null) view.invalidate();
    }

    @Override public void onDestroy() {
        speaker.release();
        super.onDestroy();
    }

    @Override public void onFinishInputView(boolean finishing) {
        if (view != null) view.cancel();
        speaker.stop();
        super.onFinishInputView(finishing);
    }

    /** В паролях символы вслух не называются. */
    private void sayChar(String prefix, String ch) {
        speaker.say(prefix + (secret ? "символ скрыт" : Speaker.name(ch)));
    }

    void readText() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (secret) { speaker.say("Пароль не читается"); return; }
        ExtractedText e = ic.getExtractedText(new ExtractedTextRequest(), 0);
        CharSequence text = e != null ? e.text : null;
        if (text == null) {
            CharSequence a = ic.getTextBeforeCursor(3000, 0), b = ic.getTextAfterCursor(900, 0);
            text = (a == null ? "" : a.toString()) + (b == null ? "" : b);
        }
        speaker.say(text.length() == 0 ? "Поле пустое" : text.toString());
    }

    /** Часть слова перед курсором. */
    private String prefix() {
        InputConnection ic = getCurrentInputConnection();
        CharSequence t = ic == null ? null : ic.getTextBeforeCursor(30, 0);
        if (t == null) return "";
        int i = t.length();
        while (i > 0 && Character.isLetter(t.charAt(i - 1))) i--;
        return t.subSequence(i, t.length()).toString();
    }

    java.util.List<String> suggestions() {
        return dict.find(secret || digits || symbols ? "" : prefix(), english);
    }

    void pick(int n) {
        java.util.List<String> words = suggestions();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || n < 0 || n >= words.size()) return;
        String old = prefix();
        ic.beginBatchEdit();
        ic.deleteSurroundingText(old.length(), 0);
        ic.commitText(words.get(n) + " ", 1);
        ic.endBatchEdit();
        lastKey = -1;
        speaker.say("Вставлено: " + words.get(n));
    }

    String[] groups() {
        String[] g = Config.get(this, symbols ? "sym" : english ? "en" : "ru").split("\\s+");
        String[] out = new String[9];
        for (int i = 0; i < 9; i++) out[i] = i < g.length ? g[i] : "";
        return out;
    }

    /** Мультитап. downTime — момент касания, чтобы поиск клавиши не съедал паузу. */
    void tap(int key, long downTime) {
        String g = groups()[key];
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || g.isEmpty()) return;
        boolean cycle = key == lastKey && downTime - lastTime < Config.num(this, "timeout")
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
        lastKey = key; lastTime = android.os.SystemClock.uptimeMillis(); lastChar = s;
        sayChar("", s);
    }

    void type(String s) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (shift > 0) s = s.toUpperCase();
        if (shift == 1) shift = 0;
        ic.commitText(s, 1);
        lastKey = -1;
        sayChar("", s);
    }

    void delete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0), before = ic.getTextBeforeCursor(2, 0);
        lastKey = -1;
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        if (sel != null && sel.length() > 0) speaker.say("Выделенное удалено");
        else if (before == null || before.length() == 0) speaker.say("Нечего удалять");
        else {
            int n = Character.charCount(Character.codePointBefore(before, before.length()));
            sayChar("Удалено: ", before.subSequence(before.length() - n, before.length()).toString());
        }
    }

    void enter() { lastKey = -1; sendKeyChar('\n'); speaker.say("Ввод"); }

    void cursor(boolean left) {
        lastKey = -1;
        sendDownUpKeyEvents(left ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        speaker.say(left ? "Курсор влево" : "Курсор вправо");
    }

    void language() {
        english = !english; symbols = false; digits = false; lastKey = -1;
        speaker.say(english ? "Английский" : "Русский");
    }
}
