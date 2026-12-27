package ir.arvanping.arvanweather;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

// the morning summary read aloud (optional): uses the phone's own text-to-speech; if there is no Persian voice on the
// phone, nothing is said
public class WxVoice {
    static TextToSpeech tts;

    static void say(Context c, String text, boolean en) {
        try {
            if (tts != null) { tts.shutdown(); tts = null; }
            final Context app = c.getApplicationContext();
            tts = new TextToSpeech(app, st -> {
                if (st != TextToSpeech.SUCCESS || tts == null) return;
                int r = tts.setLanguage(en ? Locale.US : new Locale("fa", "IR"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) { tts.shutdown(); tts = null; return; }
                tts.setSpeechRate(0.95f);
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aw-morning");
            });
        } catch (Exception ignored) {
        }
    }
}
