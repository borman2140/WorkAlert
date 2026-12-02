package sk.workalert

import android.content.Context

object WorkAlertLanguage {
    private const val PREFS = "workalert_settings"
    private const val KEY_LANGUAGE = "language"

    fun language(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, "sk")
            ?.takeIf { it == "sk" || it == "ru" || it == "en" } ?: "sk"

    fun isRussian(context: Context): Boolean = language(context) == "ru"

    fun nextLanguage(context: Context): String = when (language(context)) {
        "sk" -> "ru"
        "ru" -> "en"
        else -> "sk"
    }

    fun languageButtonDescription(context: Context): String = when (language(context)) {
        "ru" -> "Текущий язык — русский. Нажмите, чтобы переключить на английский."
        "en" -> "Current language is English. Tap to switch to Slovak."
        else -> "Aktuálny jazyk je slovenčina. Ťuknutím prepnúť na ruštinu."
    }

    fun text(context: Context, slovak: String, russian: String): String = when (language(context)) {
        "ru" -> russian
        "en" -> english(slovak)
        else -> slovak
    }

    fun text(context: Context, slovak: String, russian: String, english: String): String = when (language(context)) {
        "ru" -> russian
        "en" -> english
        else -> slovak
    }

    fun set(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, if (language == "ru" || language == "en") language else "sk").apply()
    }

    private fun english(s: String): String {
        englishExact[s]?.let { return it }
        if (s.startsWith("Pípnutie ")) return "Beep " + s.removePrefix("Pípnutie ")
        if (s.startsWith("Morse ")) return s
        if (s.startsWith("Skupiny: ")) return "Groups: " + s.removePrefix("Skupiny: ")
        if (s.startsWith("Zvuk signálu: ")) return "Signal sound: " + s.removePrefix("Zvuk signálu: ")
        if (s.startsWith("KÓD: ")) return "CODE: " + s.removePrefix("KÓD: ")
        if (s.startsWith("Odosielam signál: ")) return "Sending signal: " + s.removePrefix("Odosielam signál: ")
        if (s.startsWith("Signál bol odoslaný skupine „")) {
            val name = s.removePrefix("Signál bol odoslaný skupine „").removeSuffix("“.")
            return "Signal sent to group \"" + name + "\"."
        }
        if (s.startsWith("Opustiť skupinu „")) {
            val name = s.removePrefix("Opustiť skupinu „").removeSuffix("“?")
            return "Leave group \"" + name + "\"?"
        }
        if (s.startsWith("Odstrániť skupinu „")) {
            val name = s.removePrefix("Odstrániť skupinu „").removeSuffix("“?")
            return "Delete group \"" + name + "\"?"
        }
        if (s.startsWith("Pripojili ste sa ku skupine „")) {
            val name = s.removePrefix("Pripojili ste sa ku skupine „").removeSuffix("“.")
            return "You joined group \"" + name + "\"."
        }
        if (s.startsWith("Skupina: ") && s.contains("\nPozývací kód: ")) {
            val parts = s.split("\n")
            val name = parts[0].removePrefix("Skupina: ")
            val code = parts.getOrNull(1)?.removePrefix("Pozývací kód: ") ?: ""
            return "Group: " + name + "\nConnection code: " + code + "\n\nYou can reuse this code until the administrator changes it."
        }
        if (s.startsWith("Čaká sa na odpoveď · skupina „")) return "Waiting for a response · group \"" + s.removePrefix("Čaká sa na odpoveď · skupina „").removeSuffix("“") + "\""
        if (s.startsWith("Odpoveď: áno · skupina „")) return "Response: yes · group \"" + s.removePrefix("Odpoveď: áno · skupina „").removeSuffix("“") + "\""
        if (s.startsWith("Odpoveď: nie · skupina „")) return "Response: no · group \"" + s.removePrefix("Odpoveď: nie · skupina „").removeSuffix("“") + "\""
        if (s.startsWith("Signál pre skupinu „")) return "Signal for group \"" + s.removePrefix("Signál pre skupinu „").removeSuffix("“") + "\""
        return s
    }

    private val englishExact = mapOf(
        "Používateľská príručka nie je dostupná." to "The user guide is unavailable.",
        "WorkAlert — pomocník" to "WorkAlert — Help",
        "Ukladám zvuk skupiny…" to "Saving group sound…",
        "Zvuk skupiny bol zmenený." to "Group sound updated.",
        "ZRUŠIŤ" to "CANCEL",
        "Jazyk Slovenčina. Ťuknutím zmeniť na ruštinu." to "Language: Slovak. Tap to switch to Russian.",
        "Pomocník" to "Help",
        "Pripájam sa k serveru…" to "Connecting to server…",
        "＋ VYTVORIŤ SKUPINU" to "＋ CREATE GROUP",
        "VSTÚPIŤ POMOCOU KÓDU" to "JOIN WITH CODE",
        "MOJE SKUPINY" to "MY GROUPS",
        "Oznámenia všetkých skupín boli zatvorené." to "All group notifications have been dismissed.",
        "Zatvoriť oznámenia všetkých skupín" to "Dismiss all group notifications",
        "TEST ZVUKU" to "TEST SOUND",
        "Nepodarilo sa načítať skupiny." to "Could not load groups.",
        "Zatiaľ tu nie sú žiadne skupiny." to "No groups yet.",
        "Správa skupiny" to "Group menu",
        "Správca" to "Administrator",
        "Člen" to "Member",
        "Oznámenie skupiny bolo zatvorené." to "Group notification dismissed.",
        "Zatvoriť oznámenie" to "Dismiss notification",
        "NIE" to "NO",
        "ÁNO" to "YES",
        "Odpovedám: áno…" to "Sending response: yes…",
        "Odpovedám: nie…" to "Sending response: no…",
        "Odpoveď: áno." to "Response: yes.",
        "Odpoveď: nie." to "Response: no.",
        "SPRÁVA SKUPINY" to "GROUP MENU",
        "OPUSTIŤ SKUPINU" to "LEAVE GROUP",
        "Oznámenie tejto skupiny bude odstránené." to "This group's notification will be removed.",
        "Názov skupiny" to "Group name",
        "Nová skupina" to "New group",
        "VYTVORIŤ" to "CREATE",
        "Zadajte názov s dĺžkou najviac 40 znakov" to "Enter a name of up to 40 characters.",
        "Vytváram skupinu…" to "Creating group…",
        "Skupina bola vytvorená" to "Group created",
        "4 číslice" to "4 digits",
        "Vstúpiť do skupiny" to "Join a group",
        "PRIPOJIŤ SA" to "JOIN",
        "Zadajte presne 4 číslice" to "Enter exactly 4 digits.",
        "Pripájam sa ku skupine…" to "Joining group…",
        "Premenovať skupinu" to "Rename group",
        "Zmeniť pozývací kód" to "Change invitation code",
        "Odstrániť skupinu" to "Delete group",
        "KÓD: …" to "CODE: …",
        "Pripájací kód skupiny" to "Group connection code",
        "Nový názov" to "New name",
        "ULOŽIŤ" to "SAVE",
        "Názov musí mať 1 až 40 znakov." to "The name must contain 1 to 40 characters.",
        "Zmeniť pozývací kód?" to "Change invitation code?",
        "Starý kód prestane platiť. Zobrazí sa nový kód." to "The old code will stop working. A new code will be shown.",
        "Nový kód" to "New code",
        "Všetci členovia budú odpojení a pozývací kód prestane platiť." to "All members will be disconnected and the invitation code will stop working.",
        "POTVRDIŤ" to "CONFIRM",
        "Chyba spojenia. Skús to znova." to "Connection error. Please try again.",
        "WorkAlert" to "WorkAlert",
        "Pôvodný zvuk WorkAlert" to "Original WorkAlert sound",
        "WorkAlert — skupinové upozornenia" to "WorkAlert — group notifications",
        "Samostatné upozornenie a tlačidlo signálu pre každú skupinu" to "A separate persistent notification and signal button for each group"
    )
}
