package com.liskovsoft.smartyoutubetv2.tv.ui.search.tags;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Search languages: the language defines the layout of the on-screen search keyboard.<br/>
 * The letters are listed in the alphabet order (8 keys per row).
 */
public final class SearchLanguages {
    private static final String PREFS = "search_ui";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_RECENT = "recent";
    private static final int MAX_RECENT = 2;
    private static final String DEFAULT_CODE = "en-US";
    private static final String LATIN = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    public static final class Language {
        public final String code;
        public final String name;
        /** Keys of the letters page (upper case) */
        public final String letters;
        /** Locale to lower-case the typed letters */
        public final Locale locale;

        Language(String code, String name, String letters) {
            this.code = code;
            this.name = name;
            this.letters = letters;
            this.locale = Locale.forLanguageTag(code);
        }
    }

    private static final List<Language> LANGUAGES = new ArrayList<>();

    static {
        LANGUAGES.add(new Language("en-US", "English (US)", LATIN + "'-"));
        LANGUAGES.add(new Language("ru", "Русский", "АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ"));
        LANGUAGES.add(new Language("uk", "Українська", "АБВГҐДЕЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЬЮЯ"));
        LANGUAGES.add(new Language("be", "Беларуская", "АБВГДЕЁЖЗІЙКЛМНОПРСТУЎФХЦЧШЫЬЭЮЯ'"));
        LANGUAGES.add(new Language("da", "Dansk", LATIN + "ÆØÅ"));
        LANGUAGES.add(new Language("de", "Deutsch", LATIN + "ÄÖÜß"));
        LANGUAGES.add(new Language("es-ES", "Español (España)", LATIN + "ÑÁÉÍÓÚÜ"));
        LANGUAGES.add(new Language("es-419", "Español (Latinoamérica)", LATIN + "ÑÁÉÍÓÚÜ"));
        LANGUAGES.add(new Language("fr", "Français", LATIN + "ÀÂÇÉÈÊËÎÏÔÙÛÜŸ"));
        LANGUAGES.add(new Language("it", "Italiano", LATIN + "ÀÈÉÌÒÙ"));
        LANGUAGES.add(new Language("pl", "Polski", LATIN + "ĄĆĘŁŃÓŚŹŻ"));
        LANGUAGES.add(new Language("pt-BR", "Português (Brasil)", LATIN + "ÁÂÃÀÇÉÊÍÓÔÕÚ"));
        LANGUAGES.add(new Language("pt-PT", "Português (Portugal)", LATIN + "ÁÂÃÀÇÉÊÍÓÔÕÚ"));
        LANGUAGES.add(new Language("tr", "Türkçe", "ABCÇDEFGĞHIİJKLMNOÖPRSŞTUÜVYZ"));
        LANGUAGES.add(new Language("cs", "Čeština", LATIN + "ÁČĎÉĚÍŇÓŘŠŤÚŮÝŽ"));
    }

    private SearchLanguages() {
    }

    public static List<Language> getAll() {
        return Collections.unmodifiableList(LANGUAGES);
    }

    /**
     * All languages (except the recent ones) sorted by name
     */
    public static List<Language> getOthers(Context context) {
        List<Language> recent = getRecent(context);
        List<Language> result = new ArrayList<>();

        for (Language language : LANGUAGES) {
            if (!recent.contains(language)) {
                result.add(language);
            }
        }

        Collections.sort(result, new Comparator<Language>() {
            @Override
            public int compare(Language a, Language b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });

        return result;
    }

    public static Language getCurrent(Context context) {
        Language language = find(prefs(context).getString(KEY_LANGUAGE, null));

        return language != null ? language : getDefault();
    }

    /**
     * Last used languages, the most recent first
     */
    public static List<Language> getRecent(Context context) {
        List<Language> result = new ArrayList<>();

        String saved = prefs(context).getString(KEY_RECENT, null);

        if (!TextUtils.isEmpty(saved)) {
            for (String code : saved.split(",")) {
                Language language = find(code);
                if (language != null && !result.contains(language)) {
                    result.add(language);
                }
            }
        }

        Language current = getCurrent(context);
        Language english = find(DEFAULT_CODE);

        // First start: the English language and the current one
        if (result.isEmpty()) {
            if (english != null && !english.equals(current)) {
                result.add(english);
            }
            result.add(current);
        } else if (!result.contains(current)) {
            result.add(0, current);
        }

        while (result.size() > MAX_RECENT) {
            result.remove(result.size() - 1);
        }

        return result;
    }

    public static void select(Context context, Language language) {
        List<Language> recent = getRecent(context);

        recent.remove(language);
        recent.add(0, language);

        while (recent.size() > MAX_RECENT) {
            recent.remove(recent.size() - 1);
        }

        StringBuilder codes = new StringBuilder();
        for (Language item : recent) {
            if (codes.length() > 0) {
                codes.append(",");
            }
            codes.append(item.code);
        }

        prefs(context).edit()
                .putString(KEY_LANGUAGE, language.code)
                .putString(KEY_RECENT, codes.toString())
                .apply();
    }

    private static Language getDefault() {
        String lang = Locale.getDefault().getLanguage();

        for (Language language : LANGUAGES) {
            if (language.locale.getLanguage().equals(lang)) {
                return language;
            }
        }

        return find(DEFAULT_CODE);
    }

    private static Language find(String code) {
        if (code == null) {
            return null;
        }

        for (Language language : LANGUAGES) {
            if (language.code.equals(code)) {
                return language;
            }
        }

        return null;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
