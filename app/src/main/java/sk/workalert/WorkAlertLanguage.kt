package sk.workalert

import android.content.Context

object WorkAlertLanguage {
    private const val PREFS = "workalert_settings"
    private const val KEY_LANGUAGE = "language"

    fun isRussian(context: Context): Boolean = language(context) == "ru"

    fun language(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, "sk") ?: "sk"

    fun text(context: Context, slovak: String, russian: String): String =
        if (isRussian(context)) russian else slovak

    fun set(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, if (language == "ru") "ru" else "sk").apply()
    }
}
