package io.github.gcp007ops.obsync;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import java.util.Locale;

/** Idioma do app: "" = sistema, "en", "pt". Activities seguem o AppCompat; serviço e bloco precisam do contexto localizado. */
final class Lang {
    static final String[] TAGS = {"", "en", "pt"};

    private Lang() {}

    /** Posição em TAGS do idioma vigente (0 = sistema). */
    static int index() {
        LocaleListCompat l = AppCompatDelegate.getApplicationLocales();
        if (l.isEmpty() || l.get(0) == null) return 0;
        String lang = l.get(0).getLanguage();
        for (int i = 1; i < TAGS.length; i++) if (TAGS[i].equals(lang)) return i;
        return 0;
    }

    /** Aplica ao tocar; o AppCompat recria as telas abertas e guarda a escolha (manifest: autoStoreLocales). */
    static void apply(Context c, int index) {
        Prefs.setLang(c, TAGS[index]);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(TAGS[index]));
    }

    /**
     * Contexto no idioma escolhido. No Android 13+ o sistema já aplica o idioma por app a todos os contextos; antes
     * disso só as activities o recebem, então serviço, bloco e erros usam a escolha guardada no Prefs.
     */
    static Context wrap(Context c) {
        if (Build.VERSION.SDK_INT >= 33) return c;
        String tag = Prefs.lang(c);
        if (tag.isEmpty()) return c;
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(Locale.forLanguageTag(tag));
        return c.createConfigurationContext(cfg);
    }

    static String str(Context c, int id, Object... args) { return wrap(c).getString(id, args); }
}
