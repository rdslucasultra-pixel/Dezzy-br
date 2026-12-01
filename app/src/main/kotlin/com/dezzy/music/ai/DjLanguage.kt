package com.dezzy.music.ai

import java.util.Locale

/**
 * Idioma del DJ. La preferencia puede ser `auto` (el de la canción / el del sistema),
 * `es`, `en` o `pt`; aquí se resuelve a un código concreto para los motores de voz
 * y para los prompts de la IA.
 */
object DjLanguage {
    const val AUTO = "auto"
    const val SPANISH = "es"
    const val ENGLISH = "en"
    const val PORTUGUESE = "pt"

    /** Código BCP-47 para TTS y reconocimiento de voz. */
    fun bcp47(preference: String, system: Locale = Locale.getDefault()): String = when (preference) {
        PORTUGUESE -> "pt-BR"
        ENGLISH -> "en-US"
        SPANISH -> "es-MX"
        else -> when (system.language) {
            PORTUGUESE -> "pt-BR"
            ENGLISH -> "en-US"
            else -> "es-MX"
        }
    }

    /** Código concreto para escribir las instrucciones de los prompts (nunca `auto`). */
    fun promptCode(preference: String, system: Locale = Locale.getDefault()): String = when (preference) {
        SPANISH, ENGLISH, PORTUGUESE -> preference
        else -> when (system.language) {
            PORTUGUESE -> PORTUGUESE
            ENGLISH -> ENGLISH
            else -> SPANISH
        }
    }
}
