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
        noLearn = secret || (info.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
        seq.setLength(0);
        view.reload();
    }

    private final Dict dict = new Dict();
    private boolean secret, noLearn;
    private final StringBuilder seq = new StringBuilder(); // нажатые клавиши T9
    private String word = "";
    private int page, wordShift;

    @Override public void onCreate() {
        super.onCreate();
        dict.load(this);
        speaker = new Speaker(this);
    }

    @Override public void onUpdateSelection(int a, int b, int c, int d, int e, int f) {
        super.onUpdateSelection(a, b, c, d, e, f);
        if (composing() && (c != f || d != f)) finishWord(); // курсор ушёл из слова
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
        if (ch.equals(" ")) speaker.say(prefix + "пробел");
        else if (Config.on(this, "letters")) speaker.say(prefix + (secret ? "символ скрыт" : Speaker.name(ch)));
    }

    void readText() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (speaker.reading()) { speaker.stop(); return; }
        if (secret) { speaker.read("Пароль не читается"); return; }
        ExtractedText e = ic.getExtractedText(new ExtractedTextRequest(), 0);
        CharSequence text = e != null ? e.text : null;
        if (text == null) {
            CharSequence a = ic.getTextBeforeCursor(3000, 0), b = ic.getTextAfterCursor(900, 0);
            text = (a == null ? "" : a.toString()) + (b == null ? "" : b);
        }
        speaker.read(text.length() == 0 ? "Поле пустое" : text.toString());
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
        if (secret || digits || symbols) return new java.util.ArrayList<>();
        if (!composing()) return dict.find(prefix(), english);
        java.util.List<String> all = dict.t9(seq.toString(), groups(), english, page * 3 + 3);
        java.util.List<String> out = new java.util.ArrayList<>();
        for (int i = page * 3; i < all.size(); i++) out.add(styled(all.get(i)));
        return out;
    }

    boolean composing() { return seq.length() > 0; }

    private String styled(String w) {
        if (wordShift == 2) return w.toUpperCase();
        return wordShift == 1 ? Character.toUpperCase(w.charAt(0)) + w.substring(1) : w;
    }

    private void learn(String w) {
        if (!noLearn && w.length() > 1) dict.learn(w);
    }

    void finishWord() {
        if (!composing()) return;
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.finishComposingText();
        seq.setLength(0);
        learn(prefix()); // всё слово, включая выбранные вручную буквы
    }

    private boolean showWord() {
        page = 0;
        java.util.List<String> found = suggestions();
        if (found.isEmpty()) return false;
        word = found.get(0);
        getCurrentInputConnection().setComposingText(word, 1);
        sayWord(word);
        return true;
    }

    /** Следующие три варианта слова. */
    void more() {
        page++;
        if (suggestions().isEmpty()) page = 0;
        java.util.List<String> found = suggestions();
        if (found.isEmpty()) return;
        word = found.get(0);
        getCurrentInputConnection().setComposingText(word, 1);
        sayWord(String.join(", ", found));
    }

    private void sayWord(String text) {
        if (Config.on(this, "letters")) speaker.say(text);
    }

    /** Буква, выбранная после долгого нажатия. */
    void pickLetter(String ch) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing()) { ic.finishComposingText(); seq.setLength(0); }
        if (!Character.isLetter(ch.charAt(0))) learn(prefix());
        if (shift > 0) ch = ch.toUpperCase();
        if (shift == 1) shift = 0;
        ic.commitText(ch, 1);
        lastKey = -1;
        sayChar("", ch);
    }

    void toggleT9() {
        finishWord();
        boolean on = !Config.on(this, "t9");
        Config.set(this, "t9", on ? "1" : "0");
        speaker.say(on ? "Режим T9" : "Ручной набор");
    }

    void pick(int n) {
        java.util.List<String> words = suggestions();
        InputConnection ic = getCurrentInputConnection();
        if (ic == null || n < 0 || n >= words.size()) return;
        ic.beginBatchEdit();
        if (!composing()) ic.deleteSurroundingText(prefix().length(), 0);
        seq.setLength(0);
        ic.commitText(words.get(n) + " ", 1);
        ic.endBatchEdit();
        learn(words.get(n));
        lastKey = -1;
        speaker.say(Config.on(this, "letters") ? "Вставлено: " + words.get(n) : "Вставлено");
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
        if (key > 0 && Config.on(this, "t9") && !secret && !symbols) {
            if (!composing()) { wordShift = shift; if (shift == 1) shift = 0; }
            seq.append(key);
            lastKey = -1;
            if (!showWord()) {
                seq.setLength(seq.length() - 1);
                speaker.say("Нет в словаре");
            }
            return;
        }
        finishWord();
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
        if (composing()) finishWord();
        else if (s.equals(" ")) learn(prefix());
        if (shift > 0) s = s.toUpperCase();
        if (shift == 1) shift = 0;
        ic.commitText(s, 1);
        lastKey = -1;
        sayChar("", s);
    }

    void delete() { delete(true); }

    void delete(boolean announce) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing()) {
            seq.setLength(seq.length() - 1);
            if (!composing() || !showWord()) {
                seq.setLength(0);
                ic.commitText("", 1);
                if (announce) speaker.say("Слово удалено");
            }
            return;
        }
        CharSequence sel = ic.getSelectedText(0), before = ic.getTextBeforeCursor(2, 0);
        lastKey = -1;
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        if (!announce) return;
        if (sel != null && sel.length() > 0) speaker.say("Выделенное удалено");
        else if (before == null || before.length() == 0) speaker.say("Нечего удалять");
        else if (!Config.on(this, "letters")) speaker.say("Удалено");
        else {
            int n = Character.charCount(Character.codePointBefore(before, before.length()));
            sayChar("Удалено: ", before.subSequence(before.length() - n, before.length()).toString());
        }
    }

    void enter() { finishWord(); lastKey = -1; sendKeyChar('\n'); speaker.say("Ввод"); }

    void cursor(boolean left) {
        lastKey = -1;
        sendDownUpKeyEvents(left ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        speaker.say(left ? "Курсор влево" : "Курсор вправо");
    }

    void language() {
        finishWord();
        english = !english; symbols = false; digits = false; lastKey = -1;
        speaker.say(english ? "Английский" : "Русский");
    }
}
