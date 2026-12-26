package com.example.t12;

import android.content.Context;
import android.media.*;
import android.os.*;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

/** Голос, звуковые сигналы и вибрация. */
class Speaker {
    private final Context c;
    private TextToSpeech tts;
    private ToneGenerator tone;
    private boolean ready;

    Speaker(Context context) {
        c = context;
        tts = new TextToSpeech(c, status -> ready = status == TextToSpeech.SUCCESS);
        try { tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 50); }
        catch (RuntimeException e) { tone = null; }
    }

    void say(String text) {
        if (!ready || !Config.on(c, "voice")) return;
        if (text.length() > 3900) text = text.substring(text.length() - 3900);
        boolean russian = text.matches("(?s).*[а-яА-ЯёЁ].*");
        tts.setLanguage(russian ? new Locale("ru", "RU") : Locale.US);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "t12");
    }

    /** Понятное название символа. */
    static String name(String s) {
        switch (s) {
            case " ": return "пробел";
            case "\n": return "новая строка";
            case ".": return "точка";
            case ",": return "запятая";
            case "?": return "вопросительный знак";
            case "!": return "восклицательный знак";
            case "-": return "минус";
            case "ь": case "Ь": return "мягкий знак";
            case "ъ": case "Ъ": return "твёрдый знак";
            case "й": case "Й": return "и краткое";
        }
        boolean upper = !s.equals(s.toLowerCase());
        return upper ? "большая " + s : s;
    }

    void feedback(boolean service) {
        if (tone != null && Config.on(c, "sound"))
            tone.startTone(service ? ToneGenerator.TONE_PROP_ACK : ToneGenerator.TONE_PROP_BEEP, service ? 80 : 30);
        if (Config.on(c, "vibrate"))
            c.getSystemService(Vibrator.class).vibrate(service
                    ? VibrationEffect.createWaveform(new long[]{0, 40, 70, 40}, -1)
                    : VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    void stop() { tts.stop(); }

    void release() {
        tts.shutdown();
        if (tone != null) tone.release();
    }
}
