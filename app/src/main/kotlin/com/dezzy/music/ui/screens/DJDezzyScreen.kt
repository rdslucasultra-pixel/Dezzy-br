package com.dezzy.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.dezzy.music.ui.component.glass.DezzyButton as Button
import androidx.compose.material3.ExperimentalMaterial3Api
import com.dezzy.music.ui.component.glass.DezzyFilledIconButton as FilledIconButton
import androidx.compose.material3.Icon
import com.dezzy.music.ui.component.glass.DezzyIconButton as IconButton
import com.dezzy.music.ui.component.glass.DezzyIconToggleButton as IconToggleButton
import androidx.compose.material3.MaterialTheme
import com.dezzy.music.ui.component.glass.DezzySuggestionChip as SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.annotation.StringRes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.dezzy.music.LocalDatabase
import com.dezzy.music.LocalPlayerConnection
import com.dezzy.music.R
import com.dezzy.music.extensions.togglePlayPause
import com.dezzy.music.models.MediaMetadata
import com.dezzy.music.playback.PlayerConnection
import com.dezzy.music.ui.utils.rememberReduceMotion
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pantalla del DJ · boceto A «Expresivo» (Material 3 Expressive).
 *
 * En espera: una forma «galleta» grande que respira (toca para empezar), el saludo según la
 * hora en letra grande, «Elige tú» como botón principal y chips de ambiente para empezar con
 * un toque; debajo, lo que has escuchado.
 * En sesión: la forma más chica cambia de color y se deforma mientras el DJ habla, la
 * pastilla de estado (liveRegion), lo que dice el DJ en un globo de diálogo, la canción y
 * los controles. «Pídele algo al DJ» siempre abajo.
 * Con «reducir movimiento» la forma queda quieta.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DJDezzyScreen(
    navController: NavController,
    viewModel: DJDezzyViewModel = hiltViewModel()
) {
    var showBottomSheet by remember { mutableStateOf(false) }

    val playerConnection = LocalPlayerConnection.current
    val database = LocalDatabase.current
    val uiState by viewModel.uiState.collectAsState()
    val statusText by viewModel.statusText.collectAsState()
    val djScript by viewModel.djScript.collectAsState()
    val hasBrain by viewModel.hasBrain.collectAsState()
    val askingTaste by viewModel.askingTaste.collectAsState()
    // Sin clave de Gemini el DJ no puede mezclar: todo lleva al asistente de claves.
    val locked = hasBrain == false
    val openSetup = { navController.navigate("settings/dj/setup") }
    androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.refreshKeys() }
    val mediaMetadata by (playerConnection?.mediaMetadata ?: MutableStateFlow<MediaMetadata?>(null)).collectAsState()
    val isPlaying by (playerConnection?.isPlaying ?: MutableStateFlow(false)).collectAsState()
    val isLiked by (playerConnection?.currentSongLiked ?: MutableStateFlow(false)).collectAsState()
    val recentSongs by remember(database) { database.recentlyPlayedSongs(10) }.collectAsState(initial = emptyList())

    val (customDjName) = com.dezzy.music.utils.rememberPreference(com.dezzy.music.constants.DjNameKey, "")
    val djName = if (customDjName.isNotBlank()) "DJ $customDjName" else "DJ"
    val isDjTalking = mediaMetadata?.artists?.any { it.name == com.dezzy.music.ai.DjMix.ARTIST } == true ||
                      mediaMetadata?.title == djName ||
                      uiState == DJUiState.SPEAKING

    // La sesión empieza al tocar la forma (o al pedir algo); no al entrar.
    var sessionStarted by rememberSaveable { mutableStateOf(false) }
    val sessionActive = !askingTaste && (sessionStarted || uiState != DJUiState.IDLE)
    var showCaptions by rememberSaveable { mutableStateOf(true) }

    fun startSession(connection: PlayerConnection?) {
        if (locked) {
            openSetup()
            return
        }
        if (connection != null) {
            sessionStarted = true
            viewModel.startDjSession(connection)
        }
    }

    fun askDj(text: String) {
        if (locked) {
            openSetup()
            return
        }
        val trimmed = text.trim()
        if (trimmed.isNotBlank() && playerConnection != null) {
            sessionStarted = true
            viewModel.handleUserRequest(trimmed, playerConnection)
        }
    }

    val (djLanguage) = com.dezzy.music.utils.rememberPreference(com.dezzy.music.constants.DjLanguageKey, "auto")
    val startDictation = rememberDjDictation(
        if (customDjName.isNotBlank()) "DJ $customDjName" else "DJ Dezzy",
        djLanguage,
    ) { askDj(it) }
    val daypart = remember { currentDaypart() }
    val pickVibeRequest = stringResource(R.string.dj_pick_vibe_request)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            DjTopBar(
                subtitle = if (sessionActive) stringResource(daypart.sessionLabel) else null,
                onClose = { navController.popBackStack() },
                onSettings = { navController.navigate("settings/dj") },
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (askingTaste) {
                    // ── Primera vez: «No te conozco, cuéntame qué te gusta» ──
                    DjTasteQuestion(
                        question = djScript,
                        talking = isDjTalking,
                        onAnswer = { answer ->
                            if (playerConnection != null) {
                                sessionStarted = true
                                viewModel.answerTaste(answer, playerConnection)
                            }
                        },
                        onCancel = { viewModel.cancelTaste() },
                    )
                } else if (locked && !sessionActive) {
                    // ── Sin claves: no puede mezclar todavía ──
                    DjKeysNeeded(djName = customDjName.ifBlank { "Dezzy" }, onSetup = openSetup)
                } else if (!sessionActive) {
                    // ── En espera ──
                    Spacer(Modifier.size(8.dp))
                    DjBlob(
                        size = 220.dp,
                        color = MaterialTheme.colorScheme.primary,
                        lively = false,
                        actionLabel = stringResource(R.string.dj_start_session_action),
                        onClick = { startSession(playerConnection) },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.play),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(56.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.dj_greeting_line, stringResource(daypart.greeting), djName),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(start = 24.dp, end = 24.dp, top = 18.dp)
                            .semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.dj_tap_shape_hint, stringResource(daypart.pitch)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 6.dp),
                    )
                    Button(
                        onClick = { askDj(pickVibeRequest) },
                        enabled = playerConnection != null,
                        contentPadding = PaddingValues(horizontal = 28.dp),
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .heightIn(min = 56.dp),
                    ) {
                        Icon(painterResource(R.drawable.auto_awesome), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.dj_pick_vibe_button, customDjName.ifBlank { "Dezzy" }),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }

                    SectionLabel(stringResource(R.string.dj_start_with_mood), topPadding = 24.dp)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(DjMoods, key = { it.id }) { mood ->
                            val moodRequest = stringResource(mood.requestRes)
                            MoodChip(
                                mood = mood,
                                suggested = mood.id == daypart.suggestedMood,
                                enabled = playerConnection != null,
                                onClick = { askDj(moodRequest) },
                            )
                        }
                    }

                    if (recentSongs.isNotEmpty()) {
                        SectionLabel(stringResource(R.string.dj_listening_history), topPadding = 24.dp)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(recentSongs, key = { it.song.id }) { song ->
                                val artist = song.artists.firstOrNull()?.name
                                val similarRequest = if (artist != null) {
                                    stringResource(R.string.dj_similar_with_artist, song.song.title, artist)
                                } else {
                                    stringResource(R.string.dj_similar_no_artist, song.song.title)
                                }
                                AsyncImage(
                                    model = song.song.thumbnailUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .clickable(
                                            role = Role.Button,
                                            onClickLabel = stringResource(R.string.dj_ask_similar_label),
                                        ) {
                                            askDj(similarRequest)
                                        }
                                        .semantics {
                                            contentDescription = listOfNotNull(song.song.title, artist).joinToString(", ")
                                        },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.size(16.dp))
                } else {
                    // ── Sesión en marcha ──
                    val generating = uiState == DJUiState.GENERATING
                    val showPlay = !isPlaying && !isDjTalking && !generating
                    Spacer(Modifier.size(4.dp))
                    DjBlob(
                        size = 150.dp,
                        color = when {
                            isDjTalking -> MaterialTheme.colorScheme.primaryContainer
                            generating -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                        lively = isDjTalking || generating,
                        actionLabel = stringResource(if (isPlaying) R.string.dj_pause else R.string.play),
                        onClick = { playerConnection?.player?.togglePlayPause() },
                    ) {
                        val tint = when {
                            isDjTalking -> MaterialTheme.colorScheme.onPrimaryContainer
                            generating -> MaterialTheme.colorScheme.onTertiaryContainer
                            else -> MaterialTheme.colorScheme.onSecondaryContainer
                        }
                        Icon(
                            painter = painterResource(
                                when {
                                    generating -> R.drawable.auto_awesome
                                    showPlay -> R.drawable.play
                                    else -> R.drawable.graphic_eq
                                },
                            ),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Spacer(Modifier.size(12.dp))

                    val (stateLabel, stateDetail) = when {
                        generating -> stringResource(R.string.dj_status_generating) to
                            statusText.takeUnless { it.startsWith("Error", ignoreCase = true) }
                        isDjTalking -> stringResource(R.string.dj_status_talking) to null
                        isPlaying -> stringResource(R.string.dj_status_playing) to null
                        else -> stringResource(R.string.dj_status_paused) to null
                    }
                    DjStatePill(label = stateLabel, active = generating || isDjTalking)
                    if (!stateDetail.isNullOrBlank()) {
                        Text(
                            text = stateDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp),
                        )
                    }

                    AnimatedVisibility(
                        visible = showCaptions && isDjTalking && !djScript.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        DjSpeechBubble(text = djScript.orEmpty())
                    }

                    mediaMetadata?.let { meta ->
                        NowPlayingCard(
                            metadata = meta,
                            isLiked = isLiked,
                            onToggleLike = { playerConnection?.toggleLike() },
                        )
                    }

                    DjControls(
                        isPlaying = isPlaying,
                        showCaptions = showCaptions,
                        onToggleCaptions = { showCaptions = it },
                        onPrevious = { playerConnection?.seekToPrevious() },
                        onPlayPause = { playerConnection?.player?.togglePlayPause() },
                        onNext = { playerConnection?.seekToNext() },
                        onMore = { showBottomSheet = true },
                    )
                    Spacer(Modifier.size(8.dp))
                }
            }

            if (!askingTaste) {
                AskDjBar(
                    enabled = playerConnection != null,
                    onOpen = { if (locked) openSetup() else showBottomSheet = true },
                    onDictate = { if (locked) openSetup() else startDictation() },
                )
            }
        }

        if (showBottomSheet) {
            DJInteractionBottomSheet(
                onDismissRequest = { showBottomSheet = false },
                viewModel = viewModel,
                playerConnection = playerConnection,
                mediaMetadata = mediaMetadata,
                onRequestSent = { sessionStarted = true },
            )
        }
    }
}

/** Sin clave de Gemini: explica que hace falta y lleva al asistente de Ajustes › DJ. */
@Composable
private fun DjKeysNeeded(djName: String, onSetup: () -> Unit) {
    Spacer(Modifier.size(24.dp))
    DjBlob(
        size = 180.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        lively = false,
        actionLabel = stringResource(R.string.dj_setup_action),
        onClick = onSetup,
    ) {
        Icon(
            painter = painterResource(R.drawable.key),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(52.dp),
        )
    }
    Text(
        text = stringResource(R.string.dj_keys_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(start = 24.dp, end = 24.dp, top = 20.dp)
            .semantics { heading() },
    )
    Text(
        text = stringResource(R.string.dj_keys_body, djName),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp),
    )
    Button(
        onClick = onSetup,
        contentPadding = PaddingValues(horizontal = 28.dp),
        modifier = Modifier
            .padding(top = 20.dp)
            .heightIn(min = 56.dp),
    ) {
        Icon(painterResource(R.drawable.key), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.dj_setup_action), style = MaterialTheme.typography.titleMedium)
    }
    Spacer(Modifier.size(16.dp))
}

/** Primera vez: el DJ pregunta qué te gusta y con la respuesta arma tu estación. */
@Composable
private fun DjTasteQuestion(
    question: String?,
    talking: Boolean,
    onAnswer: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var answer by rememberSaveable { mutableStateOf("") }
    val send = { if (answer.isNotBlank()) onAnswer(answer.trim()) }
    Spacer(Modifier.size(8.dp))
    DjBlob(
        size = 160.dp,
        color = MaterialTheme.colorScheme.primaryContainer,
        lively = talking,
        actionLabel = stringResource(R.string.dj_talking_action),
        onClick = {},
    ) {
        Icon(
            painter = painterResource(R.drawable.graphic_eq),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(44.dp),
        )
    }
    DjSpeechBubble(text = question ?: stringResource(R.string.dj_question_fallback))
    androidx.compose.material3.OutlinedTextField(
        value = answer,
        onValueChange = { if (it.length <= 300) answer = it },
        placeholder = { Text(stringResource(R.string.dj_likes_hint)) },
        label = { Text(stringResource(R.string.dj_likes_label)) },
        minLines = 2,
        maxLines = 4,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 12.dp),
    ) {
        androidx.compose.material3.TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.dj_not_now))
        }
        Button(
            onClick = send,
            enabled = answer.isNotBlank(),
            contentPadding = PaddingValues(horizontal = 24.dp),
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Icon(painterResource(R.drawable.auto_awesome), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.dj_create_station), style = MaterialTheme.typography.titleMedium)
        }
    }
    Spacer(Modifier.size(16.dp))
}

/** Momento del día: saludo, frase de contexto, etiqueta de sesión y ambiente sugerido. */
private data class Daypart(
    @StringRes val greeting: Int,
    @StringRes val pitch: Int,
    @StringRes val sessionLabel: Int,
    val suggestedMood: String,
)

private fun currentDaypart(): Daypart = when (LocalTime.now().hour) {
    in 6..11 -> Daypart(
        greeting = R.string.dj_daypart_morning,
        pitch = R.string.dj_daypart_morning_pitch,
        sessionLabel = R.string.dj_daypart_morning_session,
        suggestedMood = "energy",
    )
    in 12..19 -> Daypart(
        greeting = R.string.dj_daypart_afternoon,
        pitch = R.string.dj_daypart_afternoon_pitch,
        sessionLabel = R.string.dj_daypart_afternoon_session,
        suggestedMood = "study",
    )
    else -> Daypart(
        greeting = R.string.dj_daypart_evening,
        pitch = R.string.dj_daypart_evening_pitch,
        sessionLabel = R.string.dj_daypart_evening_session,
        suggestedMood = "chill",
    )
}

private data class DjMood(
    val id: String,
    @StringRes val labelRes: Int,
    val iconRes: Int,
    @StringRes val requestRes: Int,
)

private val DjMoods = listOf(
    DjMood("chill", R.string.dj_mood_chill, R.drawable.ic_mood_relax, R.string.dj_mood_chill_request),
    DjMood("study", R.string.dj_mood_study, R.drawable.ic_mood_focus, R.string.dj_mood_study_request),
    DjMood("party", R.string.dj_mood_party, R.drawable.ic_mood_party, R.string.dj_mood_party_request),
    DjMood("energy", R.string.dj_mood_energy, R.drawable.ic_mood_energy, R.string.dj_mood_energy_request),
    DjMood("sleep", R.string.dj_mood_sleep, R.drawable.bedtime, R.string.dj_mood_sleep_request),
)

@Composable
private fun SectionLabel(text: String, topPadding: Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun MoodChip(
    mood: DjMood,
    suggested: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val suggestedLabel = stringResource(R.string.dj_mood_suggested)
    SuggestionChip(
        onClick = onClick,
        enabled = enabled,
        label = { Text(stringResource(mood.labelRes)) },
        icon = {
            Icon(
                painter = painterResource(mood.iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        },
        colors = if (suggested) {
            SuggestionChipDefaults.suggestionChipColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                iconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        } else {
            SuggestionChipDefaults.suggestionChipColors()
        },
        border = if (suggested) {
            SuggestionChipDefaults.suggestionChipBorder(enabled = enabled, borderColor = Color.Transparent)
        } else {
            SuggestionChipDefaults.suggestionChipBorder(enabled = enabled)
        },
        modifier = Modifier.semantics {
            if (suggested) stateDescription = suggestedLabel
        },
    )
}

@Composable
private fun DjTopBar(
    subtitle: String?,
    onClose: () -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.expand_more), contentDescription = stringResource(R.string.close_dialog))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.dj_label),
                style = if (subtitle == null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelMedium,
                color = if (subtitle == null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onSettings) {
            Icon(painterResource(R.drawable.tune), contentDescription = stringResource(R.string.dj_settings_desc))
        }
    }
}

/**
 * Forma «galleta» de M3 Expressive: un círculo con [DjBlobLobes] ondas suaves. Gira despacio
 * y, si [lively] (el DJ habla o está generando), las ondas «respiran» más hondo. Con
 * «reducir movimiento» queda quieta. Se dibuja en la fase de dibujo (sin recomponer).
 */
@Composable
private fun DjBlob(
    size: Dp,
    color: Color,
    lively: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val djLabel = stringResource(R.string.dj_label)
    val reduceMotion = rememberReduceMotion()
    val fill by animateColorAsState(targetValue = color, animationSpec = tween(450), label = "djBlobColor")

    val rotation: State<Float>
    val depth: State<Float>
    if (reduceMotion) {
        rotation = remember { mutableFloatStateOf(0f) }
        depth = remember { mutableFloatStateOf(DjBlobRestDepth) }
    } else {
        val transition = rememberInfiniteTransition(label = "djBlob")
        rotation = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(if (lively) 9_000 else 18_000, easing = LinearEasing)),
            label = "djBlobRotation",
        )
        depth = transition.animateFloat(
            initialValue = DjBlobRestDepth,
            targetValue = if (lively) 0.16f else 0.10f,
            animationSpec = infiniteRepeatable(tween(if (lively) 650 else 2_400), RepeatMode.Reverse),
            label = "djBlobDepth",
        )
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick)
            .semantics { contentDescription = djLabel },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawPath(blobPath(this.size, rotation.value, depth.value), fill)
        }
        content()
    }
}

private const val DjBlobLobes = 9
private const val DjBlobRestDepth = 0.07f

private fun blobPath(size: Size, rotation: Float, depth: Float): Path {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = min(cx, cy)
    val steps = 144
    val path = Path()
    for (i in 0..steps) {
        val t = (i.toFloat() / steps) * (2 * PI).toFloat()
        // Radio entre radius·(1 − depth) y radius: ondas redondeadas, nunca puntas.
        val r = radius * (1f - depth * (1f - cos(DjBlobLobes * t + rotation)) / 2f)
        val x = cx + r * cos(t)
        val y = cy + r * sin(t)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

@Composable
private fun DjStatePill(label: String, active: Boolean) {
    val statusDescription = stringResource(R.string.dj_status_desc, label)
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
            contentDescription = statusDescription
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Lo que dice el DJ, como globo de diálogo (esquina inferior izquierda casi recta). */
@Composable
private fun DjSpeechBubble(text: String) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomEnd = 28.dp, bottomStart = 8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.dj_your_dj),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun NowPlayingCard(
    metadata: MediaMetadata,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
) {
    val unknownArtist = stringResource(R.string.unknown)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = metadata.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = metadata.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metadata.artists.joinToString { it.name }.ifEmpty { unknownArtist },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconToggleButton(checked = isLiked, onCheckedChange = { onToggleLike() }) {
                Icon(
                    painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
                    contentDescription = stringResource(
                        if (isLiked) R.string.action_remove_like else R.string.action_like,
                    ),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DjControls(
    isPlaying: Boolean,
    showCaptions: Boolean,
    onToggleCaptions: (Boolean) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconToggleButton(checked = showCaptions, onCheckedChange = onToggleCaptions) {
            Icon(
                painter = painterResource(R.drawable.closed_caption),
                contentDescription = stringResource(
                    if (showCaptions) R.string.dj_hide_captions else R.string.dj_show_captions,
                ),
                tint = if (showCaptions) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onPrevious) {
            Icon(
                painterResource(R.drawable.skip_previous),
                contentDescription = stringResource(R.string.dj_previous),
                modifier = Modifier.size(28.dp),
            )
        }
        // Botón principal M3 Expressive: cuadrado redondeado grande en vez de círculo.
        FilledIconButton(
            onClick = onPlayPause,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(72.dp),
        ) {
            Icon(
                painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                contentDescription = stringResource(if (isPlaying) R.string.dj_pause else R.string.play),
                modifier = Modifier.size(32.dp),
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                painterResource(R.drawable.skip_next),
                contentDescription = stringResource(R.string.next),
                modifier = Modifier.size(28.dp),
            )
        }
        IconButton(onClick = onMore) {
            Icon(painterResource(R.drawable.more_vert), contentDescription = stringResource(R.string.dj_more_options))
        }
    }
}

@Composable
private fun AskDjBar(
    enabled: Boolean,
    onOpen: () -> Unit,
    onDictate: () -> Unit,
) {
    Surface(
        onClick = onOpen,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
            .heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dj_ask_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            FilledIconButton(
                onClick = onDictate,
                enabled = enabled,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(painterResource(R.drawable.mic), contentDescription = stringResource(R.string.dj_dictate))
            }
        }
    }
}
