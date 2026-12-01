/*
 * Dezzy Project Original (2026)
 * Licensed Under GPL-3.0 | see git history for contributors
 */

package com.dezzy.music.ui.screens.settings

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.dezzy.music.ui.component.glass.DezzyButton as Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.dezzy.music.ui.component.glass.DezzyTextButton as TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.dezzy.music.LocalPlayerAwareWindowInsets
import com.dezzy.music.R
import com.dezzy.music.ai.DjVoice
import com.dezzy.music.constants.DjGeminiKeyKey
import com.dezzy.music.constants.DjLanguageKey
import com.dezzy.music.constants.DjNameKey
import com.dezzy.music.constants.DjStyleKey
import com.dezzy.music.constants.DjTalkKey
import com.dezzy.music.constants.DjTtsApiKeyKey
import com.dezzy.music.constants.DjTtsProviderKey
import com.dezzy.music.constants.DjVoiceNameKey
import com.dezzy.music.ui.component.EditTextPreference
import com.dezzy.music.ui.component.IconButton
import com.dezzy.music.ui.component.InfoLabel
import com.dezzy.music.ui.component.ListPreference
import com.dezzy.music.ui.component.PreferenceEntry
import com.dezzy.music.ui.component.PreferenceGroupTitle
import com.dezzy.music.ui.utils.backToMain
import com.dezzy.music.utils.rememberPreference
import kotlinx.coroutines.launch
import java.io.File

/**
 * Ajustes › DJ (boceto B): una lista corta. Lo difícil —clave de Gemini, proveedor de voz, su
 * clave y la voz— vive en el asistente de 4 pasos [DjVoiceSetup] (ruta `settings/dj/setup`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DjSettings(
    navController: NavController,
    scrollBehavior: TopAppBarScrollBehavior,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val (provider, _) = rememberPreference(DjTtsProviderKey, DjVoice.FREE)
    val (encKey, _) = rememberPreference(DjTtsApiKeyKey, "")
    val (voiceName, _) = rememberPreference(DjVoiceNameKey, "")
    val (encGemini, _) = rememberPreference(DjGeminiKeyKey, "")
    val (djName, onDjNameChange) = rememberPreference(DjNameKey, "")
    val (language, onLanguageChange) = rememberPreference(DjLanguageKey, "auto")
    val (style, onStyleChange) = rememberPreference(DjStyleKey, "radio")
    val (talk, onTalkChange) = rememberPreference(DjTalkKey, "blocks")

    val hasPaidVoice = provider != DjVoice.FREE && encKey.isNotBlank()
    val hasBrain = encGemini.isNotBlank()
    val player = rememberDjPreviewPlayer()
    var testing by remember { mutableStateOf(false) }
    var confirmForget by remember { mutableStateOf(false) }
    var confirmForgetBrain by remember { mutableStateOf(false) }

    Column(
        Modifier
            .windowInsetsPadding(
                LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            )
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top)))

        if (!hasPaidVoice || !hasBrain) {
            SetupBanner(
                brainMissing = !hasBrain,
                voiceMissing = !hasPaidVoice,
                onClick = { navController.navigate("settings/dj/setup") },
            )
        }

        PreferenceGroupTitle(title = stringResource(R.string.dj_settings_title))

        PreferenceEntry(
            title = { Text(stringResource(R.string.dj_settings_brain)) },
            description = stringResource(
                if (hasBrain) R.string.dj_settings_brain_saved else R.string.dj_settings_brain_missing,
            ),
            icon = { Icon(painterResource(R.drawable.auto_awesome), null) },
            trailingContent = {
                if (hasBrain) {
                    Icon(painterResource(R.drawable.check), null, tint = MaterialTheme.colorScheme.primary)
                } else {
                    Text(
                        stringResource(R.string.dj_settings_connect),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            onClick = { navController.navigate("settings/dj/setup") },
        )

        PreferenceEntry(
            title = { Text(stringResource(R.string.dj_settings_voice)) },
            description = if (hasPaidVoice) {
                listOf(providerLabel(provider), voiceName).filter { it.isNotBlank() }.joinToString(" · ")
            } else {
                stringResource(R.string.dj_settings_voice_free)
            },
            icon = { Icon(painterResource(R.drawable.mic), null) },
            trailingContent = {
                Text(
                    stringResource(if (hasPaidVoice) R.string.dj_settings_change else R.string.dj_settings_configure),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
            onClick = { navController.navigate("settings/dj/setup") },
        )

        if (hasPaidVoice) {
            PreferenceEntry(
                title = { Text(stringResource(R.string.dj_settings_key_of, providerLabel(provider))) },
                description = stringResource(R.string.dj_settings_key_saved),
                icon = { Icon(painterResource(R.drawable.key), null) },
                trailingContent = {
                    Icon(
                        painterResource(R.drawable.check),
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            )
        }

        PreferenceEntry(
            title = { Text(stringResource(R.string.dj_settings_test_voice)) },
            description = stringResource(
                if (hasPaidVoice) R.string.dj_settings_test_voice_desc else R.string.dj_settings_test_voice_configure,
            ),
            icon = {
                if (testing) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    Icon(painterResource(R.drawable.play), null)
                }
            },
            isEnabled = hasPaidVoice && !testing,
            onClick = {
                testing = true
                scope.launch {
                    val out = File(context.cacheDir, "dj_test_voice.mp3")
                    val name = djName.ifBlank { "Dezzy" }
                    DjVoice.synthesize(context, sampleLine(name, language), out)
                        .onSuccess { player.play(out.absolutePath) }
                        .onFailure {
                            Toast.makeText(
                                context,
                                context.getString(R.string.dj_settings_test_failed, it.message),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    testing = false
                }
            },
        )

        if (hasPaidVoice) {
            PreferenceEntry(
                title = {
                    Text(
                        stringResource(R.string.dj_settings_delete_voice),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                description = stringResource(R.string.dj_settings_delete_voice_desc),
                icon = { Icon(painterResource(R.drawable.delete), null, tint = MaterialTheme.colorScheme.error) },
                onClick = { confirmForget = true },
            )
        }

        if (hasBrain) {
            PreferenceEntry(
                title = {
                    Text(
                        stringResource(R.string.dj_settings_delete_gemini),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                description = stringResource(R.string.dj_settings_delete_gemini_desc),
                icon = { Icon(painterResource(R.drawable.delete), null, tint = MaterialTheme.colorScheme.error) },
                onClick = { confirmForgetBrain = true },
            )
        }

        PreferenceGroupTitle(title = stringResource(R.string.dj_settings_personality))

        EditTextPreference(
            title = { Text(stringResource(R.string.dj_settings_name)) },
            icon = { Icon(painterResource(R.drawable.person), null) },
            value = djName,
            onValueChange = { onDjNameChange(it.trim().take(24)) },
            isInputValid = { true },
        )

        ListPreference(
            title = { Text(stringResource(R.string.dj_settings_language)) },
            icon = { Icon(painterResource(R.drawable.translate), null) },
            selectedValue = language,
            values = listOf("auto", "es", "en", "pt"),
            valueText = {
                when (it) {
                    "es" -> stringResource(R.string.dj_settings_lang_es)
                    "en" -> stringResource(R.string.dj_settings_lang_en)
                    "pt" -> stringResource(R.string.dj_settings_lang_pt)
                    else -> stringResource(R.string.dj_settings_lang_auto)
                }
            },
            onValueSelected = onLanguageChange,
        )

        ListPreference(
            title = { Text(stringResource(R.string.dj_settings_style)) },
            icon = { Icon(painterResource(R.drawable.mood), null) },
            selectedValue = style,
            values = listOf("radio", "party", "chill"),
            valueText = {
                when (it) {
                    "party" -> stringResource(R.string.dj_settings_style_party)
                    "chill" -> stringResource(R.string.dj_settings_style_chill)
                    else -> stringResource(R.string.dj_settings_style_radio)
                }
            },
            onValueSelected = onStyleChange,
        )

        ListPreference(
            title = { Text(stringResource(R.string.dj_settings_talk)) },
            icon = { Icon(painterResource(R.drawable.timer), null) },
            selectedValue = talk,
            values = listOf("start", "blocks", "often"),
            valueText = {
                when (it) {
                    "start" -> stringResource(R.string.dj_settings_talk_start)
                    "often" -> stringResource(R.string.dj_settings_talk_often)
                    else -> stringResource(R.string.dj_settings_talk_blocks)
                }
            },
            onValueSelected = onTalkChange,
        )

        Spacer(Modifier.height(8.dp))
        InfoLabel(text = stringResource(R.string.dj_settings_privacy))
        Spacer(Modifier.height(16.dp))
    }

    TopAppBar(
        title = { Text(stringResource(R.string.dj_dezzy_title)) },
        navigationIcon = {
            IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
                Icon(painterResource(R.drawable.arrow_back), contentDescription = null)
            }
        },
        scrollBehavior = scrollBehavior,
    )

    if (confirmForgetBrain) {
        AlertDialog(
            onDismissRequest = { confirmForgetBrain = false },
            icon = { Icon(painterResource(R.drawable.key), null) },
            title = { Text(stringResource(R.string.dj_settings_confirm_gemini_title)) },
            text = { Text(stringResource(R.string.dj_settings_confirm_gemini_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForgetBrain = false
                    scope.launch { DjVoice.saveGeminiKey(context, "") }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmForgetBrain = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            icon = { Icon(painterResource(R.drawable.key), null) },
            title = { Text(stringResource(R.string.dj_settings_confirm_voice_title)) },
            text = { Text(stringResource(R.string.dj_settings_confirm_voice_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    scope.launch { DjVoice.forget(context) }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SetupBanner(brainMissing: Boolean, voiceMissing: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painterResource(R.drawable.headphones),
                null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(8.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        brainMissing && voiceMissing -> stringResource(R.string.dj_settings_setup_missing_both_title)
                        brainMissing -> stringResource(R.string.dj_settings_setup_missing_brain_title)
                        else -> stringResource(R.string.dj_settings_setup_missing_voice_title)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    when {
                        brainMissing && voiceMissing -> stringResource(R.string.dj_settings_setup_missing_both_desc)
                        brainMissing -> stringResource(R.string.dj_settings_setup_missing_brain_desc)
                        else -> stringResource(R.string.dj_settings_setup_missing_voice_desc)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = onClick) { Text(stringResource(R.string.dj_settings_configure)) }
        }
    }
}

/** Etiqueta visible del proveedor de voz (la marca no se traduce). */
@Composable
internal fun providerLabel(provider: String): String = when (provider) {
    DjVoice.ELEVENLABS -> "ElevenLabs"
    DjVoice.OPENAI -> "OpenAI"
    else -> stringResource(R.string.dj_provider_free)
}

/** Frase corta para «Probar» y «Escuchar», en el idioma del DJ. */
internal fun sampleLine(djName: String, language: String): String = when (language) {
    "en" -> "Hey! I'm DJ $djName. Turn it up, because this next one is a gem."
    "pt" -> "Oi! Eu sou o DJ $djName. Aumente o volume, porque a próxima é uma joia."
    else -> "¡Hola! Soy DJ $djName. Sube el volumen, que lo que viene ahora es una joya."
}

/** Un MediaPlayer para las muestras de voz; se libera al salir de la pantalla. */
internal class DjPreviewPlayer(private val context: Context) {
    private var mp: MediaPlayer? = null
    var playingId by mutableStateOf<String?>(null)
        private set

    /** `source`: ruta local o URL (las muestras de ElevenLabs). `id` marca qué fila suena. */
    fun play(source: String, id: String = source, onError: () -> Unit = {}) {
        stop()
        playingId = id
        val p = MediaPlayer()
        mp = p
        p.apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stop() }
            setOnErrorListener { _, _, _ ->
                stop()
                onError()
                true
            }
            runCatching {
                setDataSource(source)
                prepareAsync()
            }.onFailure {
                stop()
                onError()
            }
        }
    }

    fun stop() {
        mp?.let { runCatching { it.stop() }; it.release() }
        mp = null
        playingId = null
    }
}

@Composable
internal fun rememberDjPreviewPlayer(): DjPreviewPlayer {
    val context = LocalContext.current
    val player = remember { DjPreviewPlayer(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    return player
}
