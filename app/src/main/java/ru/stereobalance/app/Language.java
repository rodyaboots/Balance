package ru.stereobalance.app;

import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;
import java.util.Locale;

final class Language {
    static final String[] TAGS = {"", "ru", "en"};

    static String selected(Context c) {
        if (Build.VERSION.SDK_INT >= 33) {
            LocaleList locales = c.getSystemService(LocaleManager.class).getApplicationLocales();
            return locales.isEmpty() ? "" : locales.get(0).getLanguage();
        }
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("locale", "");
    }

    static Context localized(Context base) {
        if (Build.VERSION.SDK_INT >= 33) return base;
        String code = selected(base);
        if (code.isEmpty()) return base;
        Configuration custom = new Configuration(base.getResources().getConfiguration());
        custom.setLocale(Locale.forLanguageTag(code));
        return base.createConfigurationContext(custom);
    }

    static void select(Activity activity, int index) {
        String tag = TAGS[index];
        if (selected(activity).equals(tag)) return;
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager.class).setApplicationLocales(LocaleList.forLanguageTags(tag));
        } else {
            activity.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("locale",tag).apply();
            activity.recreate();
        }
    }
}
