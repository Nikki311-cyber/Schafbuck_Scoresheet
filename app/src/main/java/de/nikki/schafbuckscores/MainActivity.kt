package de.nikki.schafbuckscores

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration

const val SAVE_PREFS_NAME = "schafbuck_save"
const val SAVE_KEY_GAME = "current_game"
const val SAVE_KEY_HISTORY = "history"

const val EURO_PER_TEN_POINTS = 0.5
const val PENALTY_POINTS = -5
const val MAX_HISTORY_ENTRIES = 100

enum class AppScreen {
    Dashboard,
    PlayerSetup,
    ScoreSheet,
    Rules
}

val ROUND_CONFIGS = mapOf(
    4 to listOf(
        "1", "2", "3", "4", "5", "6", "7", "8",
        "O", "U", "R",
        "8", "8", "8", "8",
        "R", "U", "O",
        "8", "7", "6", "5", "4", "3", "2", "1"
    ),
    5 to listOf(
        "1", "2", "3", "4", "5", "6",
        "O", "U", "R",
        "6", "6", "6", "6", "6",
        "R", "U", "O",
        "6", "5", "4", "3", "2", "1"
    ),
    6 to listOf(
        "1", "2", "3", "4", "5", "6",
        "O", "U", "R",
        "6", "6", "6", "6", "6", "6",
        "R", "U", "O",
        "6", "5", "4", "3", "2", "1"
    ),
    7 to listOf(
        "1", "2", "3", "4", "5",
        "O", "U", "R",
        "5", "5", "5", "5", "5", "5", "5",
        "R", "U", "O",
        "5", "4", "3", "2", "1"
    ),
    8 to listOf(
        "1", "2", "3", "4",
        "O", "U", "R",
        "4", "4", "4", "4", "4", "4", "4", "4",
        "R", "U", "O",
        "4", "3", "2", "1"
    )
)

val AppBackgroundDark = Color(0xFF171717)
val AppBackgroundBrown = Color(0xFF2D1F13)
val AppSurface = Color(0xFF202020)
val AppPrimary = Color(0xFFFFD66E)
val AppSecondary = Color(0xFFCCCCCC)
val AppTextMuted = Color(0xFFD6D6D6)
val AppTextDark = Color(0xFF161616)
val AppPenalty = Color(0xFFFF7A6E)

val AppSurfaceSoft = Color.White.copy(alpha = 0.12f)
val AppSurfaceSofter = Color.White.copy(alpha = 0.08f)
val AppPrimarySoft = AppPrimary.copy(alpha = 0.14f)
val AppDisabled = Color.White.copy(alpha = 0.22f)
val AppDisabledText = Color.White.copy(alpha = 0.45f)

// ---------------------------------------------------------------------------
// Datenmodell
// ---------------------------------------------------------------------------

/** −5 Punkte außerhalb der Runde, z. B. für unerlaubtes Abheben. */
data class Penalty(
    val playerIndex: Int,
    val roundIndex: Int,          // Runde, vor der die Strafe vergeben wurde
    val points: Int = PENALTY_POINTS
)

data class GameState(
    val selectedPlayerCount: Int,
    val playerNames: List<String>,
    val roundLabels: List<String>,
    val roundScores: List<List<Int?>>,
    val currentRoundIndex: Int,
    val penalties: List<Penalty> = emptyList()
) {
    val isFinished: Boolean
        get() = currentRoundIndex >= roundLabels.size

    fun penaltyAt(playerIndex: Int, roundIndex: Int): Int =
        penalties
            .filter { it.playerIndex == playerIndex && it.roundIndex == roundIndex }
            .sumOf { it.points }

    fun totalAfterRound(playerIndex: Int, roundIndex: Int): Int {
        val roundPoints = roundScores
            .take(roundIndex + 1)
            .sumOf { round -> round.getOrNull(playerIndex) ?: 0 }

        val penaltyPoints = penalties
            .filter { it.playerIndex == playerIndex && it.roundIndex <= roundIndex }
            .sumOf { it.points }

        return roundPoints + penaltyPoints
    }

    fun playerTotal(playerIndex: Int): Int {
        val roundPoints = roundScores.sumOf { round -> round.getOrNull(playerIndex) ?: 0 }
        val penaltyPoints = penalties
            .filter { it.playerIndex == playerIndex }
            .sumOf { it.points }

        return roundPoints + penaltyPoints
    }
}

/** Ein Eintrag im Verlauf = der Spielstand VOR der beschriebenen Aktion. */
data class HistoryEntry(
    val description: String,
    val timestamp: Long,
    val state: GameState
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SchafbuckApp()
        }
    }
}

// ---------------------------------------------------------------------------
// App / Navigation
// ---------------------------------------------------------------------------

@Composable
fun SchafbuckApp() {
    val context = LocalContext.current

    var game by remember { mutableStateOf(loadGame(context)) }
    var history by remember { mutableStateOf(loadHistory(context)) }

    var currentScreen by remember { mutableStateOf(AppScreen.Dashboard) }
    var pendingPlayerCount by remember { mutableStateOf<Int?>(null) }

    // Namenseingabe: entweder neues Spiel oder nur Namen des laufenden Spiels ändern
    var setupPlayerCount by remember { mutableStateOf(0) }
    var setupNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var setupIsNewGame by remember { mutableStateOf(true) }

    // Hinweis zum Kartenblatt beim Start eines neuen Spiels
    var showDeckHint by remember { mutableStateOf(false) }

    /** Jede Änderung am Spiel läuft hier durch: alter Stand landet im Verlauf. */
    fun commit(newGame: GameState, description: String) {
        val previous = game
        if (previous != null) {
            history = (listOf(HistoryEntry(description, System.currentTimeMillis(), previous)) + history)
                .take(MAX_HISTORY_ENTRIES)
            saveHistory(context, history)
        }
        game = newGame
        saveGame(context, newGame)
    }

    fun restore(entryIndex: Int) {
        val entry = history.getOrNull(entryIndex) ?: return
        val current = game

        if (current != null) {
            val undoEntry = HistoryEntry(
                description = "Wiederhergestellt (Stand vor: ${entry.description})",
                timestamp = System.currentTimeMillis(),
                state = current
            )
            history = (listOf(undoEntry) + history).take(MAX_HISTORY_ENTRIES)
            saveHistory(context, history)
        }

        game = entry.state
        saveGame(context, entry.state)
    }

    fun startNewGameSetup(count: Int) {
        setupPlayerCount = count
        setupNames = List(count) { "" }
        setupIsNewGame = true
        currentScreen = AppScreen.PlayerSetup
    }

    // Abgeschlossene Spiele zählen nicht als „laufend“
    val hasRunningGame = game?.isFinished == false

    // Zurück-Geste: nie die App verlassen, sondern eine Ebene zurück
    BackHandler(enabled = currentScreen != AppScreen.Dashboard) {
        currentScreen = when (currentScreen) {
            AppScreen.PlayerSetup -> if (setupIsNewGame) AppScreen.Dashboard else AppScreen.ScoreSheet
            else -> AppScreen.Dashboard
        }
    }

    when (currentScreen) {
        AppScreen.Rules -> RulesScreen(
            onBack = { currentScreen = AppScreen.Dashboard }
        )

        AppScreen.Dashboard -> DashboardScreen(
            hasSavedGame = hasRunningGame,
            onContinueGame = {
                if (hasRunningGame) currentScreen = AppScreen.ScoreSheet
            },
            onShowRules = { currentScreen = AppScreen.Rules },
            onPlayerCountSelected = { count ->
                if (hasRunningGame) {
                    pendingPlayerCount = count
                } else {
                    startNewGameSetup(count)
                }
            }
        )

        AppScreen.PlayerSetup -> PlayerSetupScreen(
            playerCount = setupPlayerCount,
            playerNames = setupNames,
            isNewGame = setupIsNewGame,
            onNameChanged = { index, name ->
                setupNames = setupNames.toMutableList().also { it[index] = name }
            },
            onBack = {
                currentScreen = if (setupIsNewGame) AppScreen.Dashboard else AppScreen.ScoreSheet
            },
            onContinue = {
                val cleanedNames = setupNames.mapIndexed { index, name ->
                    name.trim().ifEmpty { "Spieler ${index + 1}" }
                }
                val current = game

                if (!setupIsNewGame && current != null && current.playerNames.size == cleanedNames.size) {
                    // Laufendes Spiel: nur Namen ändern, Punkte bleiben erhalten
                    if (cleanedNames != current.playerNames) {
                        commit(current.copy(playerNames = cleanedNames), "Namen geändert")
                    }
                } else {
                    val config = ROUND_CONFIGS[setupPlayerCount] ?: emptyList()
                    commit(
                        GameState(
                            selectedPlayerCount = setupPlayerCount,
                            playerNames = cleanedNames,
                            roundLabels = config,
                            roundScores = config.map { cleanedNames.map { null } },
                            currentRoundIndex = 0
                        ),
                        "Neues Spiel gestartet"
                    )
                    showDeckHint = true
                }

                currentScreen = AppScreen.ScoreSheet
            }
        )

        AppScreen.ScoreSheet -> {
            val g = game

            if (g == null) {
                LaunchedEffect(Unit) { currentScreen = AppScreen.Dashboard }
            } else {
                ScoreSheetScreen(
                    game = g,
                    history = history,
                    onSaveRound = { points ->
                        val newScores = g.roundScores.toMutableList().also {
                            it[g.currentRoundIndex] = points
                        }
                        commit(
                            g.copy(roundScores = newScores, currentRoundIndex = g.currentRoundIndex + 1),
                            "Runde ${g.roundLabels[g.currentRoundIndex]} eingetragen"
                        )
                    },
                    onEditEntry = { roundIndex, playerIndex, newValue ->
                        val oldValue = g.roundScores[roundIndex][playerIndex]
                        val newScores = g.roundScores.toMutableList().also { rounds ->
                            rounds[roundIndex] = rounds[roundIndex].toMutableList().also {
                                it[playerIndex] = newValue
                            }
                        }
                        commit(
                            g.copy(roundScores = newScores),
                            "Korrigiert: ${g.playerNames[playerIndex]}, " +
                                    "Runde ${g.roundLabels[roundIndex]} (${oldValue ?: 0} → $newValue)"
                        )
                    },
                    onPenalty = { playerIndex ->
                        commit(
                            g.copy(penalties = g.penalties + Penalty(playerIndex, g.currentRoundIndex)),
                            "$PENALTY_POINTS Punkte für ${g.playerNames[playerIndex]}"
                        )
                    },
                    onRestore = { entryIndex -> restore(entryIndex) },
                    onBack = {
                        setupPlayerCount = g.selectedPlayerCount
                        setupNames = g.playerNames
                        setupIsNewGame = false
                        currentScreen = AppScreen.PlayerSetup
                    },
                    onDashboard = {
                        currentScreen = AppScreen.Dashboard
                    },
                    onRestartGame = {
                        commit(
                            g.copy(
                                roundScores = g.roundLabels.map { g.playerNames.map { null } },
                                currentRoundIndex = 0,
                                penalties = emptyList()
                            ),
                            "Neues Spiel (gleiche Spieler)"
                        )
                    }
                )
            }
        }
    }

    val count = pendingPlayerCount
    if (count != null) {
        ConfirmDialog(
            title = "Neues Spiel starten?",
            text = "Das laufende Spiel wird ersetzt, sobald du die Namen bestätigst. " +
                    "Über „Verlauf“ im Tabellenblatt kannst du es bei Bedarf zurückholen.",
            confirmText = "Neues Spiel",
            onConfirm = {
                pendingPlayerCount = null
                startNewGameSetup(count)
            },
            onDismiss = { pendingPlayerCount = null }
        )
    }

    if (showDeckHint) {
        AlertDialog(
            onDismissRequest = { showDeckHint = false },
            containerColor = AppSurface,
            titleContentColor = Color.White,
            textContentColor = AppTextMuted,
            title = {
                Text(
                    text = "Kartenblatt",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = deckHintText(game?.playerNames?.size ?: 0),
                    fontSize = 16.sp
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Los geht's",
                    onClick = { showDeckHint = false }
                )
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Bausteine
// ---------------------------------------------------------------------------

@Composable
fun AppBackground(
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        AppBackgroundDark,
                        AppBackgroundBrown
                    )
                )
            )
            .safeDrawingPadding()
            .padding(16.dp),
        contentAlignment = contentAlignment,
        content = content
    )
}

private val ButtonPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppSecondary,
            contentColor = AppTextDark,
            disabledContainerColor = AppDisabled,
            disabledContentColor = AppDisabledText
        )
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppPrimary,
            contentColor = AppTextDark,
            disabledContainerColor = AppDisabled,
            disabledContentColor = AppDisabledText
        )
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(58.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = ButtonPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppSurfaceSoft,
            contentColor = Color.White,
            disabledContainerColor = AppDisabled,
            disabledContentColor = AppDisabledText
        )
    ) {
        Text(
            text = text,
            maxLines = 1
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissText: String = "Abbrechen"
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        titleContentColor = Color.White,
        textContentColor = AppTextMuted,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = text,
                fontSize = 16.sp
            )
        },
        confirmButton = {
            PrimaryButton(
                text = confirmText,
                onClick = onConfirm
            )
        },
        dismissButton = {
            SecondaryButton(
                text = dismissText,
                onClick = onDismiss
            )
        }
    )
}

// ---------------------------------------------------------------------------
// Dashboard
// ---------------------------------------------------------------------------

@Composable
fun DashboardScreen(
    hasSavedGame: Boolean,
    onContinueGame: () -> Unit,
    onShowRules: () -> Unit,
    onPlayerCountSelected: (Int) -> Unit
) {
    AppBackground {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 700.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Schafbuck Tabellenblatt",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Wähle aus, wie viele Spieler mitspielen.",
                color = AppTextMuted,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                if (hasSavedGame) {
                    AccentButton(
                        text = "Spiel fortsetzen",
                        onClick = onContinueGame,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }

                for (playerCount in 4..8) {
                    PlayerCountButton(
                        playerCount = playerCount,
                        onClick = {
                            onPlayerCountSelected(playerCount)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                SecondaryButton(
                    text = "Spielregeln",
                    onClick = onShowRules,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun RulesScreen(
    onBack: () -> Unit
) {
    AppBackground(contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize()
        ) {
            Text(
                text = "Spielregeln",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RulesHeading("Hinweis")
                RulesText("Schafbuck basiert auf Schafkopf. Die App erklärt die Schafbuck-Sonderregeln, setzt aber grundlegende Schafkopf-Kenntnisse voraus.")

                RulesHeading("Bedienung der App")
                RulesText("Nach jeder Runde tippst du auf „Punkte eintragen“ und trägst die Punkte jedes Spielers ein. Der Knopf „+15“ neben jedem Feld addiert die 15 Bonuspunkte für eine getroffene Ansage.")
                RulesText("Die Tabelle zeigt den laufenden Gesamtstand. Zum Korrigieren tippst du einen Eintrag an und gibst die richtigen Punkte dieser Runde ein, nicht den Gesamtstand. Vor dem Speichern fragt die App noch einmal nach.")
                RulesText("Mit „-5 Punkte“ vergibst du die Strafe für unerlaubtes Abheben. Sie erscheint rot in der Tabelle.")
                RulesText("Unter „Verlauf“ ist jede Aktion mit Uhrzeit gespeichert. Tippst du eine an, wird sie mit allem danach rückgängig gemacht. So lässt sich auch ein versehentlich neu gestartetes Spiel zurückholen.")

                RulesHeading("Kartenblatt")
                RulesText("Gespielt wird mit dem Bayerischen Blatt. Bei 4, 5 und 8 Spielern reichen 32 Karten (ohne 6er), bei 6 und 7 Spielern braucht ihr 36 Karten (mit 6ern). Die App zeigt das beim Spielstart noch einmal an.")

                RulesHeading("Ziel des Spiels")
                RulesText("Ziel ist es, über alle Runden möglichst viele Punkte zu sammeln. Punkte gibt es durch gemachte Stiche und vor allem durch korrekt angesagte Stichzahlen.")

                RulesHeading("Grundregeln")
                RulesText("Es muss immer die angespielte Farbe bedient werden, wenn möglich. Wer die Farbe nicht hat, muss Trumpf spielen, wenn möglich. Wer weder Farbe noch Trumpf hat, darf eine beliebige Karte abwerfen. Wenn überstochen werden kann, muss überstochen werden.")

                RulesHeading("Trumpf")
                RulesText("In normalen Runden bestimmt die oberste Karte nach dem Austeilen die Trumpffarbe. Ist die aufgedeckte Karte ein Ober, wird Geier gespielt. Ist sie ein Unter, wird Wenz gespielt.")
                RulesText("Wenn alle Karten im Spiel sind und keine Karte zum Aufdecken übrig bleibt, wird der Trumpf beim Mischen bestimmt: Der Spieler rechts vom Geber hebt einmal ab.")
                RulesText("Hebt jemand ab, obwohl kein Trumpf bestimmt werden muss, erhält diese Person 5 Minuspunkte.")

                RulesHeading("Runden")
                RulesText("Die App zeigt die Rundenfolge automatisch an. Die Zahlen geben an, wie viele Karten pro Spieler ausgeteilt werden. R steht für Ramsch, O für Ober/Geier und U für Unter/Wenz.")

                RulesHeading("Ablauf einer normalen Runde")
                RulesText("Zuerst werden die Karten gemischt und ausgeteilt. Danach sagt jeder Spieler reihum an, wie viele Stiche er machen möchte. Es beginnt der Spieler links vom Geber.")
                RulesText("Die Summe aller Ansagen darf nicht genau der Anzahl der ausgeteilten Karten entsprechen. Bei 5 Karten dürfen also zusammen nicht genau 5 Stiche angesagt werden. Es muss insgesamt zu viel oder zu wenig angesagt sein.")
                RulesText("Anschließend wird ausgespielt. Der Spieler links vom Geber spielt zuerst aus. Danach spielt immer der Spieler aus, der den letzten Stich gemacht hat.")

                RulesHeading("Trumpfansage-Runden")
                RulesText("In den Runden zwischen Ramsch, Ober und Unter wird der Trumpf nicht durch eine Karte bestimmt. Zuerst wird gemischt, ausgeteilt und angesagt. Danach wird der erste Stich ohne Trumpf gespielt. Ober und Unter zählen dabei nur als normale Karten.")
                RulesText("Anschließend sagt ein Spieler eine Trumpffarbe an. Wer ansagen darf, wechselt in diesen Runden reihum, sodass jeder einmal diesen Vorteil hat. Es darf nur eine Farbe gewählt werden, kein Geier und kein Wenz. Die restlichen Stiche werden dann mit dieser Trumpffarbe gespielt.")

                RulesHeading("Ramsch")
                RulesText("Beim Ramsch ist das Ziel, möglichst wenige Stiche zu machen. Es gibt keine Stichansage; die Runde beginnt direkt.")
                RulesText("Gespielt wird wie beim klassischen Schafkopf-Ramsch: Ober, Unter und Herz sind Trumpf. Es muss nicht überstochen werden. Wer die angespielte Farbe nicht hat, muss aber Trumpf spielen, wenn möglich.")
                RulesText("Die Ramsch-Punkte werden nach Stichanzahl vergeben: wenigste Stiche 15 Punkte, zweitwenigste Stiche 10 Punkte, drittwenigste Stiche 5 Punkte. Haben mehrere Spieler gleich viele Stiche, entscheidet die Punktzahl der gewonnenen Karten nach Schafkopf-Wertung.")

                RulesHeading("Punktevergabe")
                RulesText("Wer seine angesagte Stichzahl genau trifft, erhält 15 Bonuspunkte plus 1 Punkt pro gemachtem Stich. Wer seine Ansage nicht trifft, erhält nur 1 Punkt pro gemachtem Stich.")
                RulesText("Beispiel: Ein Spieler sagt 3 Stiche an. Macht er nur 2 Stiche, bekommt er 2 Punkte. Macht er genau 3 Stiche, bekommt er 18 Punkte: 15 Bonuspunkte plus 3 Stichpunkte.")

                RulesHeading("Endabrechnung")
                RulesText("Nach der letzten Runde wird abgerechnet. Die Platzierung richtet sich nach den echten Gesamtpunkten. Für die Geldabrechnung werden die Punkte kaufmännisch auf Zehner gerundet, z. B. 314 auf 310 und 185 auf 190.")
                RulesText("Der Letzte zahlt an den Ersten, der Vorletzte an den Zweiten und so weiter. Bei ungerader Spielerzahl ist der mittlere Spieler gerettet und zahlt nichts.")
                RulesText("10 Punkte Unterschied entsprechen 0,50 €.")

                RulesHeading("Datenschutz")
                RulesText("Die App speichert Spielernamen und Punkte nur lokal auf diesem Gerät. Es werden keine Daten erhoben oder weitergegeben, es gibt keine Werbung und kein Tracking.")

                val uriHandler = LocalUriHandler.current
                Text(
                    text = "Datenschutzerklärung öffnen",
                    color = AppPrimary,
                    fontSize = 18.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clickable { uriHandler.openUri("https://sites.google.com/view/schafbuckscores-datenschutz") }
                        .padding(vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SecondaryButton(
                text = "Zurück",
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun RulesHeading(text: String) {
    Text(
        text = text,
        color = AppPrimary,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp
    )
}

@Composable
fun RulesText(text: String) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 16.sp
    )
}

@Composable
fun PlayerCountButton(
    playerCount: Int,
    onClick: () -> Unit
) {
    PrimaryButton(
        text = "$playerCount Spieler",
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    )
}

// ---------------------------------------------------------------------------
// Namenseingabe
// ---------------------------------------------------------------------------

@Composable
fun PlayerSetupScreen(
    playerCount: Int,
    playerNames: List<String>,
    isNewGame: Boolean,
    onNameChanged: (Int, String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val focusRequesters = remember(playerCount) {
        List(playerCount) { FocusRequester() }
    }

    AppBackground {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 700.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Spielernamen",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isNewGame) {
                    "Trage die Namen für $playerCount Spieler ein."
                } else {
                    "Namen ändern – die Punkte bleiben erhalten."
                },
                color = AppTextMuted,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                playerNames.forEachIndexed { index, name ->
                    val isLastInput = index == playerNames.lastIndex

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            onNameChanged(index, it)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequesters[index]),
                        label = {
                            Text("Spieler ${index + 1}")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = if (isLastInput) ImeAction.Done else ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                focusRequesters
                                    .getOrNull(index + 1)
                                    ?.requestFocus()
                            },
                            onDone = {
                                focusManager.clearFocus()
                                onContinue()
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = AppPrimary,
                            unfocusedBorderColor = AppSecondary,
                            focusedLabelColor = AppPrimary,
                            unfocusedLabelColor = AppSecondary,
                            cursorColor = AppPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SecondaryButton(
                    text = "Zurück",
                    onClick = onBack,
                    modifier = Modifier.weight(1f)
                )

                PrimaryButton(
                    text = if (isNewGame) "Weiter" else "Speichern",
                    onClick = onContinue,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Tabellenblatt
// ---------------------------------------------------------------------------

@Composable
fun ScoreSheetScreen(
    game: GameState,
    history: List<HistoryEntry>,
    onSaveRound: (List<Int?>) -> Unit,
    onEditEntry: (roundIndex: Int, playerIndex: Int, newValue: Int) -> Unit,
    onPenalty: (playerIndex: Int) -> Unit,
    onRestore: (entryIndex: Int) -> Unit,
    onBack: () -> Unit,
    onDashboard: () -> Unit,
    onRestartGame: () -> Unit
) {
    // Bildschirm bleibt an, solange das Tabellenblatt offen ist
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var showPointsDialog by remember { mutableStateOf(false) }
    var showFinalDialog by remember { mutableStateOf(false) }
    var showPenaltyDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var editCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showLeaveDialog by remember { mutableStateOf(false) }

    val gameFinished = game.isFinished

    // Zurück-Geste bei beendetem Spiel: erst nachfragen
    BackHandler(enabled = gameFinished) { showLeaveDialog = true }

    AppBackground(
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 140.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Tabellenblatt",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (gameFinished) {
                        "Alle Runden eingetragen · Eintrag antippen zum Korrigieren"
                    } else {
                        "Aktuelle Runde: ${game.roundLabels[game.currentRoundIndex]} · Eintrag antippen zum Korrigieren"
                    },
                    color = AppTextMuted,
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                ScoreTable(
                    game = game,
                    onCellClick = { roundIndex, playerIndex ->
                        editCell = roundIndex to playerIndex
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SecondaryButton(
                        text = "$PENALTY_POINTS Punkte",
                        onClick = { showPenaltyDialog = true },
                        enabled = !gameFinished,
                        modifier = Modifier.weight(1f)
                    )

                    PrimaryButton(
                        text = if (gameFinished) "Endergebnis" else "Punkte eintragen",
                        onClick = {
                            if (!gameFinished) showPointsDialog = true else showFinalDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryButton(
                        text = "Namen ändern",
                        onClick = onBack,
                        modifier = Modifier.weight(1f)
                    )

                    SecondaryButton(
                        text = "Verlauf",
                        onClick = { showHistoryDialog = true },
                        enabled = history.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    )

                    SecondaryButton(
                        text = "Hauptmenü",
                        onClick = {
                            if (gameFinished) showLeaveDialog = true else onDashboard()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showPointsDialog && !gameFinished) {
        PointsEntryDialog(
            playerNames = game.playerNames,
            roundLabel = game.roundLabels[game.currentRoundIndex],
            expectedTricks = expectedTricksForRound(game.roundLabels, game.currentRoundIndex),
            onDismiss = {
                showPointsDialog = false
            },
            onSave = { points ->
                val wasLastRound = game.currentRoundIndex + 1 >= game.roundLabels.size
                onSaveRound(points)
                showPointsDialog = false
                if (wasLastRound) showFinalDialog = true
            }
        )
    }

    val cell = editCell
    if (cell != null) {
        val (roundIndex, playerIndex) = cell
        EditEntryDialog(
            playerName = game.playerNames[playerIndex],
            roundLabel = game.roundLabels[roundIndex],
            oldValue = game.roundScores[roundIndex][playerIndex] ?: 0,
            onDismiss = { editCell = null },
            onSave = { newValue ->
                onEditEntry(roundIndex, playerIndex, newValue)
                editCell = null
            }
        )
    }

    if (showPenaltyDialog) {
        PenaltyDialog(
            playerNames = game.playerNames,
            onDismiss = { showPenaltyDialog = false },
            onSelect = { playerIndex ->
                onPenalty(playerIndex)
                showPenaltyDialog = false
            }
        )
    }

    if (showHistoryDialog) {
        HistoryDialog(
            history = history,
            onDismiss = { showHistoryDialog = false },
            onRestore = { entryIndex ->
                onRestore(entryIndex)
                showHistoryDialog = false
            }
        )
    }

    if (showFinalDialog) {
        FinalResultDialog(
            game = game,
            onDismiss = { showFinalDialog = false },
            onRestart = {
                onRestartGame()
                showFinalDialog = false
            },
            onMainMenu = {
                showFinalDialog = false
                showLeaveDialog = true
            }
        )
    }

    if (showLeaveDialog) {
        ConfirmDialog(
            title = "Spiel abschließen?",
            text = "Das Spiel ist beendet. Im Hauptmenü kannst du es danach nicht mehr fortsetzen. " +
                    "Falls ihr es doch noch braucht: Nach dem Start eines neuen Spiels findet ihr es unter „Verlauf“.",
            confirmText = "Zum Hauptmenü",
            onConfirm = {
                showLeaveDialog = false
                onDashboard()
            },
            onDismiss = { showLeaveDialog = false }
        )
    }
}

/**
 * Eine durchgehende Tabelle, scrollbar.
 * Tablet: Spalten auf volle Breite und große Schrift skaliert.
 */
@Composable
fun ScoreTable(
    game: GameState,
    onCellClick: (roundIndex: Int, playerIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    val density = LocalDensity.current

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = AppSurfaceSofter
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val playerCount = game.playerNames.size
            val isTablet = maxWidth >= 600.dp

            // Tablet: Spalten füllen die ganze Breite, große Zeilen, vertikal scrollbar
            val playerWidth = if (isTablet) {
                maxOf(96.dp, (maxWidth - 4.dp) / (playerCount + 0.7f))
            } else {
                96.dp
            }
            val roundWidth = if (isTablet) playerWidth * 0.7f else 72.dp
            val rowHeight = if (isTablet) 64.dp else 40.dp
            val fontSize = if (isTablet) tableFontSize(rowHeight, playerWidth) else 15f

            // Automatisch zur aktuellen Runde scrollen (2 Zeilen Vorlauf)
            LaunchedEffect(game.currentRoundIndex, rowHeight) {
                val rowPx = with(density) { rowHeight.toPx() }
                val target = (rowPx * (game.currentRoundIndex - 1)).toInt().coerceAtLeast(0)
                verticalScrollState.animateScrollTo(target)
            }

            Column(
                modifier = Modifier
                    .verticalScroll(verticalScrollState)
                    .horizontalScroll(horizontalScrollState)
            ) {
                TableBlock(
                    game = game,
                    rows = game.roundLabels.indices,
                    roundWidth = roundWidth,
                    playerWidth = playerWidth,
                    rowHeight = rowHeight,
                    fontSize = fontSize,
                    onCellClick = onCellClick
                )
            }
        }
    }
}

fun tableFontSize(rowHeight: Dp, columnWidth: Dp): Float =
    minOf(rowHeight.value * 0.42f, columnWidth.value * 0.28f).coerceIn(13f, 30f)

@Composable
fun TableBlock(
    game: GameState,
    rows: IntRange,
    roundWidth: Dp,
    playerWidth: Dp,
    rowHeight: Dp,
    fontSize: Float,
    onCellClick: (roundIndex: Int, playerIndex: Int) -> Unit
) {
    Column {
        Row {
            TableHeaderCell("Runde", width = roundWidth, height = rowHeight, fontSize = fontSize * 0.8f)

            game.playerNames.forEach { playerName ->
                TableHeaderCell(playerName, width = playerWidth, height = rowHeight, fontSize = fontSize * 0.9f)
            }
        }

        for (roundIndex in rows) {
            val isActiveRound = roundIndex == game.currentRoundIndex

            Row(
                modifier = Modifier.background(
                    if (isActiveRound) AppPrimarySoft else Color.Transparent,
                    RoundedCornerShape(10.dp)
                )
            ) {
                TableRoundCell(
                    text = game.roundLabels[roundIndex],
                    width = roundWidth,
                    height = rowHeight,
                    fontSize = fontSize,
                    isActive = isActiveRound
                )

                game.playerNames.indices.forEach { playerIndex ->
                    val roundValue = game.roundScores
                        .getOrNull(roundIndex)
                        ?.getOrNull(playerIndex)

                    val shownValue = if (roundValue == null) {
                        "-"
                    } else {
                        game.totalAfterRound(playerIndex, roundIndex).toString()
                    }

                    TableBodyCell(
                        text = shownValue,
                        penalty = game.penaltyAt(playerIndex, roundIndex),
                        width = playerWidth,
                        height = rowHeight,
                        fontSize = fontSize,
                        isActive = isActiveRound,
                        onClick = if (roundValue != null) {
                            { onCellClick(roundIndex, playerIndex) }
                        } else {
                            null
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun TableHeaderCell(
    text: String,
    width: Dp,
    height: Dp,
    fontSize: Float
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = AppPrimary,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TableRoundCell(
    text: String,
    width: Dp,
    height: Dp,
    fontSize: Float,
    isActive: Boolean
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isActive) AppPrimary else Color.White,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun TableBodyCell(
    text: String,
    penalty: Int,
    width: Dp,
    height: Dp,
    fontSize: Float,
    isActive: Boolean,
    onClick: (() -> Unit)?
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                color = if (isActive) AppPrimary else AppTextMuted,
                fontSize = fontSize.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1
            )

            if (penalty != 0) {
                Spacer(modifier = Modifier.width(3.dp))

                Text(
                    text = penalty.toString(),
                    color = AppPenalty,
                    fontSize = (fontSize * 0.7f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Dialoge im Tabellenblatt
// ---------------------------------------------------------------------------

/** Zahlenfeld mit +15-Schnellknopf (für „Ansage getroffen“). */
@Composable
fun PointsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    scale: Float,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { char -> char.isDigit() }.take(3))
        },
        modifier = modifier
            .fillMaxWidth()
            .height((64 * scale).dp),
        label = {
            Text(
                text = label,
                fontSize = (14 * scale).sp
            )
        },
        textStyle = TextStyle(
            fontSize = (18 * scale).sp,
            color = Color.White
        ),
        singleLine = true,
        trailingIcon = {
            TextButton(
                onClick = {
                    onValueChange(((value.toIntOrNull() ?: 0) + 15).toString())
                }
            ) {
                Text(
                    text = "+15",
                    color = AppPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = (16 * scale).sp
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onDone = { onImeAction() }
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = AppPrimary,
            unfocusedBorderColor = AppSecondary,
            focusedLabelColor = AppPrimary,
            unfocusedLabelColor = AppSecondary,
            cursorColor = AppPrimary
        )
    )
}

@Composable
fun PointsEntryDialog(
    playerNames: List<String>,
    roundLabel: String,
    expectedTricks: Int?,
    onDismiss: () -> Unit,
    onSave: (List<Int?>) -> Unit
) {
    var inputValues by remember {
        mutableStateOf(playerNames.map { "" })
    }
    var pendingPoints by remember { mutableStateOf<List<Int>?>(null) }

    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600
    val scale = if (isTablet) 1.5f else 1f

    val focusRequesters = remember(playerNames.size) {
        List(playerNames.size) { FocusRequester() }
    }

    val focusManager = LocalFocusManager.current

    fun trySave() {
        val points = inputValues.map { it.toIntOrNull() ?: 0 }
        focusManager.clearFocus()

        val tricks = points.sumOf { tricksFromPoints(it) }
        if (expectedTricks != null && tricks != expectedTricks) {
            pendingPoints = points
        } else {
            onSave(points)
        }
    }

    AlertDialog(
        modifier = Modifier.fillMaxWidth(if (isTablet) 0.85f else 0.95f),
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        titleContentColor = Color.White,
        textContentColor = AppTextMuted,
        title = {
            Text(
                text = "Punkte eintragen - Runde $roundLabel",
                fontSize = (20 * scale).sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (isTablet) 650.dp else 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy((12 * scale).dp)
            ) {
                playerNames.forEachIndexed { index, playerName ->
                    val isLastInput = index == playerNames.lastIndex

                    PointsTextField(
                        value = inputValues[index],
                        onValueChange = { newValue ->
                            inputValues = inputValues.toMutableList().also { it[index] = newValue }
                        },
                        label = playerName,
                        scale = scale,
                        imeAction = if (isLastInput) ImeAction.Done else ImeAction.Next,
                        onImeAction = {
                            if (isLastInput) {
                                trySave()
                            } else {
                                focusRequesters.getOrNull(index + 1)?.requestFocus()
                            }
                        },
                        modifier = Modifier.focusRequester(focusRequesters[index])
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { trySave() },
                modifier = Modifier.height((46 * scale).dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppSecondary,
                    contentColor = AppTextDark
                )
            ) {
                Text(
                    text = "Fertig",
                    fontSize = (14 * scale).sp
                )
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.height((46 * scale).dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppSurfaceSoft,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Abbrechen",
                    fontSize = (14 * scale).sp
                )
            }
        }
    )

    val points = pendingPoints
    if (points != null && expectedTricks != null) {
        val tricks = points.sumOf { tricksFromPoints(it) }

        ConfirmDialog(
            title = "Stiche passen nicht",
            text = "Aus den eingetragenen Punkten ergeben sich $tricks Stiche, " +
                    "in Runde $roundLabel gibt es aber $expectedTricks Stiche. Trotzdem speichern?",
            confirmText = "Trotzdem speichern",
            dismissText = "Korrigieren",
            onConfirm = {
                pendingPoints = null
                onSave(points)
            },
            onDismiss = { pendingPoints = null }
        )
    }
}

/** Einzelnen Eintrag korrigieren – mit Sicherheitsabfrage. */
@Composable
fun EditEntryDialog(
    playerName: String,
    roundLabel: String,
    oldValue: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var input by remember { mutableStateOf(oldValue.toString()) }
    var confirmValue by remember { mutableStateOf<Int?>(null) }

    val configuration = LocalConfiguration.current
    val scale = if (configuration.screenWidthDp >= 600) 1.5f else 1f

    fun next() {
        val newValue = input.toIntOrNull() ?: 0
        if (newValue == oldValue) onDismiss() else confirmValue = newValue
    }

    val valueToConfirm = confirmValue

    if (valueToConfirm == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = AppSurface,
            titleContentColor = Color.White,
            textContentColor = AppTextMuted,
            title = {
                Text(
                    text = "Eintrag korrigieren",
                    fontSize = (20 * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "$playerName · Runde $roundLabel · bisher $oldValue Punkte",
                        fontSize = (15 * scale).sp
                    )

                    PointsTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = "Neue Punkte",
                        scale = scale,
                        imeAction = ImeAction.Done,
                        onImeAction = { next() }
                    )
                }
            },
            confirmButton = {
                PrimaryButton(
                    text = "Weiter",
                    onClick = { next() }
                )
            },
            dismissButton = {
                SecondaryButton(
                    text = "Abbrechen",
                    onClick = onDismiss
                )
            }
        )
    } else {
        ConfirmDialog(
            title = "Eintrag ändern?",
            text = "$playerName, Runde $roundLabel: $oldValue → $valueToConfirm Punkte",
            confirmText = "Ändern",
            onConfirm = { onSave(valueToConfirm) },
            onDismiss = { confirmValue = null },
            dismissText = "Zurück"
        )
    }
}

@Composable
fun PenaltyDialog(
    playerNames: List<String>,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        titleContentColor = Color.White,
        textContentColor = AppTextMuted,
        title = {
            Text(
                text = "$PENALTY_POINTS Punkte vergeben",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Wer hat unerlaubt abgehoben?",
                    fontSize = 16.sp
                )

                playerNames.forEachIndexed { index, name ->
                    PrimaryButton(
                        text = name,
                        onClick = { onSelect(index) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            SecondaryButton(
                text = "Abbrechen",
                onClick = onDismiss
            )
        }
    )
}

@Composable
fun HistoryDialog(
    history: List<HistoryEntry>,
    onDismiss: () -> Unit,
    onRestore: (Int) -> Unit
) {
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.GERMANY) }

    AlertDialog(
        modifier = Modifier.fillMaxWidth(0.95f),
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        titleContentColor = Color.White,
        textContentColor = AppTextMuted,
        title = {
            Text(
                text = "Verlauf",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tippe auf eine Aktion, um sie und alles danach rückgängig zu machen. " +
                            "Neueste Aktion oben.",
                    fontSize = 14.sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                history.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppSurfaceSoft)
                            .clickable { selectedIndex = index }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeFormat.format(Date(entry.timestamp)),
                            color = AppPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = entry.description,
                            color = Color.White,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            SecondaryButton(
                text = "Schließen",
                onClick = onDismiss
            )
        }
    )

    val index = selectedIndex
    if (index != null) {
        val entry = history[index]

        ConfirmDialog(
            title = "Wiederherstellen?",
            text = "Der Spielstand wird auf den Stand vor „${entry.description}“ " +
                    "(${timeFormat.format(Date(entry.timestamp))}) zurückgesetzt. " +
                    "Das lässt sich über den Verlauf wieder rückgängig machen.",
            confirmText = "Wiederherstellen",
            onConfirm = {
                selectedIndex = null
                onRestore(index)
            },
            onDismiss = { selectedIndex = null }
        )
    }
}

// ---------------------------------------------------------------------------
// Berechnungen
// ---------------------------------------------------------------------------

/** Höchste Kartenzahl pro Spieler laut Rundenplan, z. B. 8 bei 4 Spielern. */
fun maxCardsPerPlayer(playerCount: Int): Int =
    ROUND_CONFIGS[playerCount]?.mapNotNull { it.toIntOrNull() }?.maxOrNull() ?: 0

/** Welches Blatt wird gebraucht? 32 Karten ohne 6er reichen, solange Spieler × Karten ≤ 32. */
fun deckHintText(playerCount: Int): String {
    val maxCards = maxCardsPerPlayer(playerCount)
    val needed = playerCount * maxCards
    val deck = if (needed <= 32) {
        "das Bayerische Blatt mit 32 Karten (ohne 6er)"
    } else {
        "das Bayerische Blatt mit 36 Karten (mit 6ern)"
    }

    return "Bei $playerCount Spielern bekommt jeder in den größten Runden $maxCards Karten, " +
            "zusammen also $needed Karten. Ihr braucht $deck."
}

/** Getroffene Ansage = 15 + Stiche, sonst nur Stiche (max. 8 Stiche, also eindeutig). */
fun tricksFromPoints(points: Int): Int = if (points >= 15) points - 15 else points

/**
 * Anzahl Stiche einer Runde. Ramsch: kein Check (andere Punktevergabe).
 * Ober/Unter-Runden: mit voller Kartenzahl (größte Zahl im Rundenplan).
 */
fun expectedTricksForRound(roundLabels: List<String>, roundIndex: Int): Int? {
    val label = roundLabels.getOrNull(roundIndex) ?: return null
    if (label == "R") return null
    return label.toIntOrNull() ?: roundLabels.mapNotNull { it.toIntOrNull() }.maxOrNull()
}

data class FinalPlayerResult(
    val name: String,
    val total: Int,
    val roundedTotal: Int
)

/** Kaufmännisch auf Zehner runden – auch für negative Werte. */
fun roundToNearestTen(value: Int): Int {
    return if (value >= 0) {
        ((value + 5) / 10) * 10
    } else {
        -(((-value + 5) / 10) * 10)
    }
}

fun formatEuro(value: Double): String {
    return "%.2f €".format(value).replace(".", ",")
}

fun calculateFinalResults(game: GameState): List<FinalPlayerResult> {
    return game.playerNames.mapIndexed { index, name ->
        val total = game.playerTotal(index)

        FinalPlayerResult(
            name = name,
            total = total,
            roundedTotal = roundToNearestTen(total)
        )
    }.sortedByDescending { it.total }
}

@Composable
fun FinalResultDialog(
    game: GameState,
    onDismiss: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit
) {
    val ranking = calculateFinalResults(game)

    AlertDialog(
        modifier = Modifier.fillMaxWidth(0.95f),
        onDismissRequest = onDismiss,
        containerColor = AppSurface,
        titleContentColor = Color.White,
        textContentColor = AppTextMuted,
        title = {
            Text(
                "Endabrechnung",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Platzierung",
                    color = AppPrimary,
                    fontWeight = FontWeight.Bold
                )

                ranking.forEachIndexed { index, player ->
                    Text(
                        text = "${index + 1}. ${player.name}: ${player.total} Punkte (${player.roundedTotal})",
                        fontSize = 18.sp,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Zahlungen",
                    color = AppPrimary,
                    fontWeight = FontWeight.Bold
                )

                for (i in 0 until ranking.size / 2) {
                    val winner = ranking[i]
                    val loser = ranking[ranking.size - 1 - i]

                    val difference = winner.roundedTotal - loser.roundedTotal
                    val euroAmount = (difference / 10) * EURO_PER_TEN_POINTS

                    if (euroAmount > 0) {
                        Text(
                            text = "${winner.name} bekommt ${formatEuro(euroAmount)} von ${loser.name}.",
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            text = "${winner.name} und ${loser.name} sind ausgeglichen.",
                            fontSize = 18.sp,
                            color = Color.White
                        )
                    }
                }

                if (ranking.size % 2 == 1) {
                    val middlePlayer = ranking[ranking.size / 2]

                    Text(
                        text = "${middlePlayer.name} ist gerettet und zahlt nichts.",
                        fontSize = 18.sp,
                        color = AppTextMuted
                    )
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryButton(
                    text = "Neues Spiel",
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SecondaryButton(
                        text = "Tabelle",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )

                    SecondaryButton(
                        text = "Hauptmenü",
                        onClick = onMainMenu,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    )
}

// ---------------------------------------------------------------------------
// Speichern / Laden (lokal auf dem Gerät)
// ---------------------------------------------------------------------------

fun GameState.toJson(): JSONObject = JSONObject().apply {
    put("selectedPlayerCount", selectedPlayerCount)
    put("currentRoundIndex", currentRoundIndex)
    put("playerNames", JSONArray(playerNames))
    put("roundLabels", JSONArray(roundLabels))

    val scoresArray = JSONArray()
    roundScores.forEach { round ->
        val roundArray = JSONArray()
        round.forEach { score ->
            if (score == null) roundArray.put(JSONObject.NULL) else roundArray.put(score)
        }
        scoresArray.put(roundArray)
    }
    put("roundScores", scoresArray)

    val penaltiesArray = JSONArray()
    penalties.forEach { penalty ->
        penaltiesArray.put(
            JSONObject().apply {
                put("playerIndex", penalty.playerIndex)
                put("roundIndex", penalty.roundIndex)
                put("points", penalty.points)
            }
        )
    }
    put("penalties", penaltiesArray)
}

fun gameStateFromJson(json: JSONObject): GameState {
    val playerNamesJson = json.getJSONArray("playerNames")
    val roundLabelsJson = json.getJSONArray("roundLabels")
    val roundScoresJson = json.getJSONArray("roundScores")
    val penaltiesJson = json.optJSONArray("penalties") // fehlt in alten Spielständen

    return GameState(
        selectedPlayerCount = json.getInt("selectedPlayerCount"),
        playerNames = List(playerNamesJson.length()) { playerNamesJson.getString(it) },
        roundLabels = List(roundLabelsJson.length()) { roundLabelsJson.getString(it) },
        roundScores = List(roundScoresJson.length()) { roundIndex ->
            val roundArray = roundScoresJson.getJSONArray(roundIndex)
            List(roundArray.length()) { playerIndex ->
                if (roundArray.isNull(playerIndex)) null else roundArray.getInt(playerIndex)
            }
        },
        currentRoundIndex = json.getInt("currentRoundIndex"),
        penalties = if (penaltiesJson == null) {
            emptyList()
        } else {
            List(penaltiesJson.length()) { index ->
                val penalty = penaltiesJson.getJSONObject(index)
                Penalty(
                    playerIndex = penalty.getInt("playerIndex"),
                    roundIndex = penalty.getInt("roundIndex"),
                    points = penalty.optInt("points", PENALTY_POINTS)
                )
            }
        }
    )
}

fun saveGame(context: Context, game: GameState) {
    context
        .getSharedPreferences(SAVE_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(SAVE_KEY_GAME, game.toJson().toString())
        .apply()
}

fun loadGame(context: Context): GameState? {
    val jsonString = context
        .getSharedPreferences(SAVE_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(SAVE_KEY_GAME, null)
        ?: return null

    return try {
        gameStateFromJson(JSONObject(jsonString))
    } catch (error: Exception) {
        null
    }
}

fun saveHistory(context: Context, history: List<HistoryEntry>) {
    val array = JSONArray()
    history.forEach { entry ->
        array.put(
            JSONObject().apply {
                put("description", entry.description)
                put("timestamp", entry.timestamp)
                put("state", entry.state.toJson())
            }
        )
    }

    context
        .getSharedPreferences(SAVE_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(SAVE_KEY_HISTORY, array.toString())
        .apply()
}

fun loadHistory(context: Context): List<HistoryEntry> {
    val jsonString = context
        .getSharedPreferences(SAVE_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(SAVE_KEY_HISTORY, null)
        ?: return emptyList()

    return try {
        val array = JSONArray(jsonString)
        List(array.length()) { index ->
            val entry = array.getJSONObject(index)
            HistoryEntry(
                description = entry.getString("description"),
                timestamp = entry.getLong("timestamp"),
                state = gameStateFromJson(entry.getJSONObject("state"))
            )
        }
    } catch (error: Exception) {
        emptyList()
    }
}