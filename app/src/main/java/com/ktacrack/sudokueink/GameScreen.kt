package com.ktacrack.sudokueink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.foundation.combinedClickable


enum class NotesMode {
    OFF, MANUAL, AUTO
}

@Composable
fun GameScreen(
    difficulty: Difficulty,
    mode: GameMode,
    isZenMode: Boolean = false,
    isDaily: Boolean = false,
    dailySudoku: SudokuGame? = null,
    onDailyComplete: ((Int) -> Unit)? = null,
    onBack: () -> Unit
){
    val context = LocalContext.current
    val strings = rememberStrings()

    var resetTrigger by remember { mutableIntStateOf(0) }  // mutableIntStateOf
    var resetTimerTrigger by remember(resetTrigger) { mutableIntStateOf(0) }

    // Intentar carregar partida guardada
    val savedGame = remember(resetTrigger, isZenMode) {
        if (resetTrigger == 0)
            GameStateManager.loadGame(context, mode, difficulty, isDaily, isZenMode)
        else null
    } as SavedGameState?

    val initialGame = remember(resetTrigger, isDaily) {
        if (savedGame != null) {
            val restoredBoard = savedGame.board.map { row ->
                row.map { savedCell ->
                    SudokuCell(
                        value = savedCell.value,
                        isFixed = savedCell.isFixed,
                        notes = savedCell.notes.toSet()
                    )
                }
            }
            SudokuGame(restoredBoard, savedGame.solution)
        } else {
            if (isDaily && dailySudoku != null) {
                // ✅ dailySudoku ja és un SudokuGame complet
                dailySudoku
            } else {
                // Generar sudoku normal
                SudokuGenerator.generate(difficulty)
            }
        }
    }

    var isPaused by remember(resetTrigger) { mutableStateOf(savedGame != null) }
    var showPauseDialog by remember { mutableStateOf(false) }
    var shouldSaveOnExit by remember(resetTrigger) { mutableStateOf(true) }

    val scale = AdaptiveSizes.getScaleFactor()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val initialBoard = remember(resetTrigger) {
        if (savedGame != null) {
            savedGame.board.map { row ->
                row.map { savedCell ->
                    SudokuCell(
                        value = if (savedCell.isFixed) savedCell.value else 0,
                        isFixed = savedCell.isFixed,
                        notes = savedCell.notes.toSet()
                    )
                }
            }
        } else {
            initialGame.board.map { row -> row.map { it.copy() } }
        }
    }

    val solution = remember(resetTrigger) { initialGame.solution }

    var boardState by remember(resetTrigger) {
        mutableStateOf(
            initialGame.board.map { row ->
                row.map { cell -> cell.copy() }
            }
        )
    }

    var hadErrorsDuringGame by remember(resetTrigger) { mutableStateOf(false) }
    var selectedCell by remember(resetTrigger) { mutableStateOf<Pair<Int, Int>?>(null) }
    var inkRevision by remember(resetTrigger) { mutableIntStateOf(0) }
    var moveCount by remember(resetTrigger) { mutableIntStateOf(savedGame?.moveCount ?: 0) }
    var showVictoryDialog by remember(resetTrigger) { mutableStateOf(false) }
    var showTimeoutDialog by remember(resetTrigger) { mutableStateOf(false) }
    var showResumeDialog by remember(resetTrigger) { mutableStateOf(savedGame != null) }
    var showDrawingCanvas by remember(resetTrigger) { mutableStateOf(false) }
    var isPencilMode by remember(resetTrigger) { mutableStateOf(false) }

    // ✅ ESBORRADES: showAchievementUnlocked i unlockedAchievement (no s'usaven)
    var pendingVictoryDialog by remember { mutableStateOf(false) }
    var pendingClearGame by remember { mutableStateOf(false) }
    var unlockedQueue by remember { mutableStateOf<List<Achievement>>(emptyList()) }
    var showingAchievement by remember { mutableStateOf<Achievement?>(null) }

    var startTimeOffset by remember(resetTrigger) { mutableIntStateOf(savedGame?.elapsedSeconds ?: 0) }
    var currentElapsedSeconds by remember(resetTrigger) { mutableIntStateOf(startTimeOffset) }
    var pausedAtSeconds by remember(resetTrigger) { mutableIntStateOf(startTimeOffset) }

    val timeLimitSeconds = remember(mode, difficulty) {
        if (mode == GameMode.ATTACK) {
            when (difficulty) {
                Difficulty.EASY -> 20 * 60
                Difficulty.MEDIUM -> 30 * 60
                Difficulty.HARD -> 45 * 60
            }
        } else {
            null
        }
    }

    val timerText = rememberTimer(
        resetTrigger = resetTrigger,
        startOffset = startTimeOffset,
        isPaused = isPaused || isZenMode,  // ✅ Pausar timer si Mode Zen
        resetTimer = resetTimerTrigger,
        onTimeUpdate = { elapsedSeconds ->
            currentElapsedSeconds = elapsedSeconds
        }
    )

    val displayTimerText = if (timeLimitSeconds != null) {
        val remaining = (timeLimitSeconds - currentElapsedSeconds).coerceAtLeast(0)
        val minutes = remaining / 60
        val seconds = remaining % 60
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    } else {
        timerText
    }

    var hintsRemaining by rememberSaveable {
        mutableIntStateOf(
            savedGame?.hintsRemaining ?: when (difficulty) {
                Difficulty.EASY -> 5
                Difficulty.MEDIUM -> 3
                Difficulty.HARD -> 1
            }
        )
    }

    LaunchedEffect(resetTrigger) {
        if (resetTrigger > 0) {
            hintsRemaining = when (difficulty) {
                Difficulty.EASY -> 5
                Difficulty.MEDIUM -> 3
                Difficulty.HARD -> 1
            }
        }
    }

    var notesMode by remember(resetTrigger) { mutableStateOf(NotesMode.OFF) }
    var showAutoNotesDialog by remember { mutableStateOf(false) }
    val moveHistory = rememberSaveable { mutableStateListOf<List<List<SudokuCell>>>() }

    // Guardar automàticament
    LaunchedEffect(boardState, hintsRemaining) {
        if (!showVictoryDialog) {
            val savedState = SavedGameState(
                difficulty = difficulty.name,
                mode = mode.name,
                board = boardState.map { row ->
                    row.map { cell ->
                        SavedCell(
                            value = cell.value,
                            isFixed = cell.isFixed,
                            notes = cell.notes.toList()
                        )
                    }
                },
                solution = solution,
                elapsedSeconds = currentElapsedSeconds,
                hintsRemaining = hintsRemaining,
                moveCount = moveCount
            )
            GameStateManager.saveGame(context, savedState, isDaily, isZenMode)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!showVictoryDialog && shouldSaveOnExit) {
                val savedState = SavedGameState(
                    difficulty = difficulty.name,
                    mode = mode.name,
                    board = boardState.map { row ->
                        row.map { cell ->
                            SavedCell(
                                value = cell.value,
                                isFixed = cell.isFixed,
                                notes = cell.notes.toList()
                            )
                        }
                    },
                    solution = solution,
                    elapsedSeconds = currentElapsedSeconds,
                    hintsRemaining = hintsRemaining,
                    moveCount = moveCount
                )
                GameStateManager.saveGame(context, savedState, isDaily, isZenMode)
            }
        }
    }

    LaunchedEffect(pendingClearGame) {
        if (pendingClearGame) {
            GameStateManager.clearGame(context, mode, difficulty, isDaily, isZenMode)
            pendingClearGame = false
        }
    }

    fun getValidNotesForCell(row: Int, col: Int): Set<Int> {
        val usedNumbers = mutableSetOf<Int>()

        for (c in 0 until 9) {
            if (boardState[row][c].value != 0) {
                usedNumbers.add(boardState[row][c].value)
            }
        }

        for (r in 0 until 9) {
            if (boardState[r][col].value != 0) {
                usedNumbers.add(boardState[r][col].value)
            }
        }

        val blockRow = (row / 3) * 3
        val blockCol = (col / 3) * 3
        for (r in blockRow until blockRow + 3) {
            for (c in blockCol until blockCol + 3) {
                if (boardState[r][c].value != 0) {
                    usedNumbers.add(boardState[r][c].value)
                }
            }
        }

        return (1..9).toSet() - usedNumbers
    }

    fun cleanAutoNotes(newBoard: List<List<SudokuCell>>): List<List<SudokuCell>> {
        if (notesMode != NotesMode.AUTO) return newBoard

        return newBoard.mapIndexed { row, rowList ->
            rowList.mapIndexed { col, cell ->
                if (cell.isFixed || cell.value != 0) {
                    cell
                } else if (cell.notes.isEmpty()) {
                    cell
                } else {
                    val usedNumbers = mutableSetOf<Int>()

                    for (c in 0 until 9) {
                        if (newBoard[row][c].value != 0) {
                            usedNumbers.add(newBoard[row][c].value)
                        }
                    }

                    for (r in 0 until 9) {
                        if (newBoard[r][col].value != 0) {
                            usedNumbers.add(newBoard[r][col].value)
                        }
                    }

                    val blockRow = (row / 3) * 3
                    val blockCol = (col / 3) * 3
                    for (r in blockRow until blockRow + 3) {
                        for (c in blockCol until blockCol + 3) {
                            if (newBoard[r][c].value != 0) {
                                usedNumbers.add(newBoard[r][c].value)
                            }
                        }
                    }

                    val validNotes = (1..9).toSet() - usedNumbers
                    cell.copy(notes = cell.notes.intersect(validNotes))
                }
            }
        }
    }

    if (showAutoNotesDialog) {
        AlertDialog(
            onDismissRequest = { showAutoNotesDialog = false },
            title = {
                Text(
                    text = strings.autoNotesTitle,
                    fontSize = (30 * scale).sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = strings.autoNotesExplanation,
                    fontSize = (26 * scale).sp,
                    lineHeight = (30 * scale).sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { showAutoNotesDialog = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    Text(strings.understood, fontSize = (24 * scale).sp)
                }
            }
        )
    }

    LaunchedEffect(pendingVictoryDialog) {
        if (pendingVictoryDialog) {
            val updatedStats = StatisticsManager.loadStatistics(context)
            val newlyUnlocked = mutableListOf<Achievement>()
            // ✅ ESBORRAT: var unlockedSomething = false (mai s'usava)

            AchievementManager.checkAchievements(
                context = context,
                stats = updatedStats,
                strings = strings,
                onNewAchievement = { newAchievement ->
                    newlyUnlocked.add(newAchievement)
                }
            )

            if (newlyUnlocked.isNotEmpty()) {
                unlockedQueue = newlyUnlocked
                showingAchievement = unlockedQueue.first()
            } else {
                showVictoryDialog = true
                pendingClearGame = true
                pendingVictoryDialog = false
            }
        }
    }

    if (showingAchievement != null) {
        AlertDialog(
            onDismissRequest = { /* forcem a clicar botó */ },
            icon = {
                Icon(
                    Icons.Default.EmojiEvents,
                    null,
                    modifier = Modifier.size((64 * scale).dp),
                    tint = Color(0xFFFFD700)
                )
            },
            title = { Text("🏆 ${strings.achievementUnlocked}") },
            text = {
                Column {
                    Text(
                        showingAchievement!!.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = (20 * scale).sp
                    )
                    Text(
                        showingAchievement!!.description,
                        fontSize = (16 * scale).sp
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    unlockedQueue = unlockedQueue.drop(1)

                    if (unlockedQueue.isNotEmpty()) {
                        showingAchievement = unlockedQueue.first()
                    } else {
                        showingAchievement = null
                        showVictoryDialog = true
                        pendingClearGame = true
                        pendingVictoryDialog = false
                    }
                }) {
                    Text(strings.awesome)
                }
            }
        )
    }

    fun updateBoard(newBoard: List<List<SudokuCell>>) {
        moveHistory.add(boardState)
        boardState = cleanAutoNotes(newBoard)

        // ✅ NOU: Incrementar moviments en Mode Zen
        if (isZenMode) {
            moveCount++
        }
    }

    fun updateCell(row: Int, col: Int, updated: SudokuCell) {
        if (updated == boardState[row][col]) return
        updateBoard(boardState.mapIndexed { r, cells ->
            if (r == row) cells.mapIndexed { c, cell -> if (c == col) updated else cell }
            else cells
        })
    }

    fun eraseCell(row: Int, col: Int) {
        val cell = boardState[row][col]
        if (!isPaused && !cell.isFixed) updateCell(row, col, cell.copy(value = 0, notes = emptySet()))
    }

    fun eraseStruckValue(row: Int, col: Int, writtenValue: Int): Boolean {
        val cell = boardState[row][col]
        if (isPaused || cell.value != writtenValue || !cell.isIncorrect(solution[row][col])) return false
        updateCell(row, col, cell.copy(value = 0))
        return true
    }

    fun enterDigit(row: Int, col: Int, digit: Int) {
        val cell = boardState[row][col]
        if (isPaused || cell.isFixed || digit !in 1..9) return

        val updated = if (notesMode == NotesMode.MANUAL) {
            val notes = if (digit in cell.notes) cell.notes - digit else cell.notes + digit
            cell.copy(notes = notes)
        } else {
            if (digit != solution[row][col]) hadErrorsDuringGame = true
            cell.copy(value = digit, notes = emptySet())
        }

        updateCell(row, col, updated)
    }

    val selectPenCell: (Int, Int) -> Unit = { row, col -> selectedCell = row to col }
    val recognizePenDigit: (Int, Int, Int) -> Unit = { row, col, digit ->
        if (digit in 1..9) {
            enterDigit(row, col, digit)
        } else {
            Toast.makeText(context, strings.inkNotRecognized, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(timeLimitSeconds, currentElapsedSeconds, showVictoryDialog) {
        if (timeLimitSeconds != null &&
            !showVictoryDialog &&
            currentElapsedSeconds >= timeLimitSeconds
        ) {
            isPaused = true
            showTimeoutDialog = true
            shouldSaveOnExit = false
        }
    }

    LaunchedEffect(boardState) {
        val complete = boardState.all { row -> row.all { it.value != 0 } }
        if (complete && !showVictoryDialog) {
            val correct = boardState.mapIndexed { r, row ->
                row.mapIndexed { c, cell -> cell.value == solution[r][c] }
            }.all { it.all { it } }

            if (correct) {
                isPaused = true

                val hintsUsed = when (difficulty) {
                    Difficulty.EASY -> 5 - hintsRemaining
                    Difficulty.MEDIUM -> 3 - hintsRemaining
                    Difficulty.HARD -> 1 - hintsRemaining
                }

                if (!isDaily) {
                    StatisticsManager.recordCompletion(
                        context, difficulty, mode, currentElapsedSeconds,
                        hintsUsed = hintsUsed,
                        errorsCount = if (hadErrorsDuringGame) 1 else 0,
                        isDaily = false,
                        isZenMode = isZenMode
                    )
                } else {
                    DailySudokuManager.markDailyAsPlayed(context, currentElapsedSeconds)
                    DailySudokuManager.recordDailyCompletion(context)
                    DailySudokuManager.markTodayAsZenMode(context, isZenMode)
                    StatisticsManager.recordCompletion(
                        context, difficulty, mode, currentElapsedSeconds,
                        hintsUsed = hintsUsed,
                        errorsCount = if (hadErrorsDuringGame) 1 else 0,
                        isDaily = true,
                        isZenMode = isZenMode
                    )
                }
                pendingVictoryDialog = true

            }
        }
    }

    val difficultyName = when (difficulty) {
        Difficulty.EASY -> strings.difficultyEasy
        Difficulty.MEDIUM -> strings.difficultyMedium
        Difficulty.HARD -> strings.difficultyHard
    }
    val selectedEntry = selectedCell?.let { (row, col) -> boardState[row][col] }
    val canEnter = !isPaused && selectedEntry?.isFixed == false
    val hasEntry = selectedEntry?.let { it.value != 0 || it.notes.isNotEmpty() } == true

    PuzzleGameLayout(
        landscape = isLandscape,
        header = {
            PuzzleHeader(
                title = if (isDaily) strings.dailySudokuTitle else difficultyName,
                detail = if (isDaily) "${DailySudokuManager.getTodayFormatted()} · $difficultyName" else null,
                progress = if (isZenMode) "${strings.moves} · $moveCount" else displayTimerText,
                paused = isPaused,
                canReset = !isPaused,
                isDaily = isDaily,
                strings = strings,
                onBack = onBack,
                onPause = {
                    if (isPaused) {
                        startTimeOffset = pausedAtSeconds
                        isPaused = false
                    } else {
                        isPaused = true
                        pausedAtSeconds = currentElapsedSeconds
                        showPauseDialog = true
                    }
                },
                onNew = {
                    shouldSaveOnExit = false
                    GameStateManager.clearGame(context, mode, difficulty, isDaily, isZenMode)
                    moveHistory.clear()
                    resetTrigger++
                },
                onReset = {
                    inkRevision++
                    moveHistory.clear()
                    boardState = initialBoard.map { row -> row.map { it.copy() } }
                    selectedCell = null
                    moveCount = 0
                    hadErrorsDuringGame = false
                    hintsRemaining = when (difficulty) {
                        Difficulty.EASY -> 5
                        Difficulty.MEDIUM -> 3
                        Difficulty.HARD -> 1
                    }
                }
            )
        },
        board = { modifier ->
            key(resetTrigger, inkRevision) {
                SudokuBoard(
                    board = boardState,
                    selectedCell = selectedCell,
                    solution = solution,
                    handwritingEnabled = !isPaused && !showDrawingCanvas,
                    onPenCellSelected = selectPenCell,
                    onPenDigit = recognizePenDigit,
                    onStrikeThrough = ::eraseStruckValue,
                    modifier = modifier,
                    onCellClick = { row, col ->
                        if (!isPaused && !boardState[row][col].isFixed) {
                            selectedCell = row to col
                            if (isPencilMode) showDrawingCanvas = true
                        }
                    },
                    onCellLongClick = { row, col ->
                        val cell = boardState[row][col]
                        if (!isPaused && notesMode == NotesMode.AUTO && !cell.isFixed) {
                            updateCell(row, col, cell.copy(value = 0, notes = getValidNotesForCell(row, col)))
                        }
                    }
                )
            }
        },
        controls = {
            val notesLabel = when (notesMode) {
                NotesMode.OFF -> strings.notesOff
                NotesMode.MANUAL -> strings.notesManual
                NotesMode.AUTO -> strings.notesAuto
            }
            PuzzleControls(
                enabled = canEnter,
                onNumber = { number ->
                    selectedCell?.let { (row, col) ->
                        enterDigit(row, col, number)
                        if (notesMode != NotesMode.MANUAL) selectedCell = null
                    }
                },
                actions = listOf(
                    PuzzleAction(strings.writingPanel, Icons.Default.Edit, !isPaused, isPencilMode) {
                        isPencilMode = !isPencilMode
                    },
                    PuzzleAction(notesLabel, Icons.AutoMirrored.Filled.Notes, !isPaused, notesMode != NotesMode.OFF) {
                        notesMode = when (notesMode) {
                            NotesMode.OFF -> NotesMode.MANUAL
                            NotesMode.MANUAL -> {
                                showAutoNotesDialog = true
                                NotesMode.AUTO
                            }
                            NotesMode.AUTO -> NotesMode.OFF
                        }
                    },
                    PuzzleAction(strings.erase, Icons.AutoMirrored.Filled.Backspace, canEnter && hasEntry) {
                        selectedCell?.let { (row, col) -> eraseCell(row, col) }
                    },
                    PuzzleAction("${strings.hint} ($hintsRemaining)", Icons.Default.Lightbulb, !isPaused && hintsRemaining > 0) {
                        val emptyCells = boardState.flatMapIndexed { row, cells ->
                            cells.mapIndexedNotNull { col, cell ->
                                if (cell.value == 0 && !cell.isFixed) row to col else null
                            }
                        }
                        emptyCells.randomOrNull()?.let { (row, col) ->
                            updateCell(row, col, boardState[row][col].copy(value = solution[row][col], notes = emptySet()))
                            hintsRemaining--
                        }
                    },
                    PuzzleAction(strings.undo, Icons.AutoMirrored.Filled.Undo, !isPaused && moveHistory.isNotEmpty()) {
                        boardState = moveHistory.removeAt(moveHistory.lastIndex)
                    }
                )
            )
        }
    )

    // Diàleg canvas dibuix
    if (showDrawingCanvas) {
        AlertDialog(
            onDismissRequest = { showDrawingCanvas = false },
            title = { Text("Reconeixement de dígits", fontSize = (24 * scale).sp) },
            text = {
                DrawingCanvas(
                    onDigitRecognized = { digit ->
                        selectedCell?.let { (row, col) ->
                            if (!boardState[row][col].isFixed && digit in 1..9) {
                                enterDigit(row, col, digit)
                                showDrawingCanvas = false
                            }
                        }
                    },
                    onDismiss = { showDrawingCanvas = false }
                )
            },
            confirmButton = {}
        )
    }

    // Diàleg de pausa
    if (showPauseDialog) {  // ✅ ESBORRAT && isPaused (sempre és true aquí)
        AlertDialog(
            onDismissRequest = { },
            title = {
                Text(
                    text = strings.gamePaused,
                    fontSize = (32 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Text(
                    text = strings.gamePausedMessage,
                    fontSize = (26 * scale).sp,
                    textAlign = TextAlign.Center
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        startTimeOffset = pausedAtSeconds
                        isPaused = false
                        showPauseDialog = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                ) {
                    Text(strings.resume, fontSize = (24 * scale).sp)
                }
            },
            dismissButton = null
        )
    }

    // Diàleg de timeout (Time Attack)
    if (showTimeoutDialog) {
        AlertDialog(
            onDismissRequest = {
                showTimeoutDialog = false
                isPaused = false
            },
            title = {
                Text(
                    text = strings.timeUp,
                    fontSize = (32 * scale).sp,
                    lineHeight = (40 * scale).sp,
                    color = Color.Red
                )
            },
            text = {
                Text(
                    text = strings.timeUpMessage,
                    fontSize = (24 * scale).sp,
                    lineHeight = (32 * scale).sp
                )
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    if(!isDaily) {
                        Button(
                            onClick = {
                                showTimeoutDialog = false
                                shouldSaveOnExit = false
                                GameStateManager.clearGame(context, mode, difficulty, isDaily, isZenMode)
                                resetTrigger++
                                hadErrorsDuringGame = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height((50 * scale).dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(strings.newGame, fontSize = (22 * scale).sp)
                        }
                    }

                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height((50 * scale).dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(strings.backToMenu, fontSize = (22 * scale).sp)
                    }
                }
            },
            dismissButton = null
        )
    }

    // Diàleg de victòria
    if (showVictoryDialog) {
        AlertDialog(
            onDismissRequest = { showVictoryDialog = false },
            title = {
                Text(
                    text = strings.congratulations,
                    fontSize = (32 * scale).sp,
                    lineHeight = (40 * scale).sp
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (isZenMode) {
                        Text(
                            text = "${strings.completed}\n\n${strings.moves}: $moveCount",
                            fontSize = (24 * scale).sp,
                            lineHeight = (32 * scale).sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "${strings.completed}\n\n${strings.time} $displayTimerText",
                            fontSize = (24 * scale).sp,
                            lineHeight = (32 * scale).sp,
                            textAlign = TextAlign.Center
                        )

                        // Info Daily
                        if (isDaily) {
                            Spacer(modifier = Modifier.height((16 * scale).dp))
                            Text(
                                text = "🔥 ${strings.currentStreak}: ${DailySudokuManager.getCurrentStreak(context)} ${strings.days}",
                                fontSize = (20 * scale).sp,
                                color = Color(0xFFFF9800),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((8 * scale).dp)
                ) {
                    if(!isDaily) {
                        Button(
                            onClick = {
                                showVictoryDialog = false
                                shouldSaveOnExit = false
                                GameStateManager.clearGame(context, mode, difficulty, isDaily, isZenMode)
                                resetTrigger++
                                hadErrorsDuringGame = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height((50 * scale).dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(strings.newGame, fontSize = (22 * scale).sp)
                        }
                    }

                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height((50 * scale).dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(strings.backToMenu, fontSize = (22 * scale).sp)
                    }
                }
            },
            dismissButton = null
        )
    }

    // Diàleg de continuar partida guardada
    if (showResumeDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = {
                Text(
                    text = strings.resumeGame,
                    fontSize = (32 * scale).sp,
                    lineHeight = (40 * scale).sp
                )
            },
            text = {
                Column {
                    Text(
                        text = strings.resumeGameMessage,
                        fontSize = (26 * scale).sp,
                        lineHeight = (30 * scale).sp
                    )

                    Spacer(modifier = Modifier.height((16 * scale).dp))

                    Text(
                        text = if (isZenMode) {
                            "${strings.moves}: ${savedGame!!.moveCount}"
                        } else {
                            formatTime(savedGame!!.elapsedSeconds)
                        },
                        fontSize = (22 * scale).sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy((4 * scale).dp)
                ) {
                    Button(
                        onClick = {
                            startTimeOffset = pausedAtSeconds
                            showResumeDialog = false
                            isPaused = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .wrapContentHeight(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(strings.continue_, fontSize = (22 * scale).sp)
                    }
                    if (!isDaily) {
                        Button(
                            onClick = {
                                showResumeDialog = false
                                shouldSaveOnExit = false
                                GameStateManager.clearGame(context, mode, difficulty, isDaily, isZenMode)
                                resetTrigger++
                                hadErrorsDuringGame = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight(),
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Text(strings.newGame, fontSize = (22 * scale).sp)
                        }
                    }
                }
            },
            dismissButton = null
        )
    }
}

private fun SudokuCell.isIncorrect(expected: Int): Boolean = !isFixed && value != 0 && value != expected

@Composable
private fun SudokuBoard(
    board: List<List<SudokuCell>>,
    selectedCell: Pair<Int, Int>?,
    solution: List<List<Int>>,
    handwritingEnabled: Boolean,
    onPenCellSelected: (Int, Int) -> Unit,
    onPenDigit: (Int, Int, Int) -> Unit,
    onStrikeThrough: (Int, Int, Int) -> Boolean,
    onCellClick: (Int, Int) -> Unit,
    onCellLongClick: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = puzzleColors()
    val strings = rememberStrings()
    val shape = RoundedCornerShape(8.dp)
    val handwriting = boardHandwriting(
        enabled = handwritingEnabled,
        editableValue = { row, col -> board[row][col].takeUnless { it.isFixed }?.value },
        onStrikeThrough = onStrikeThrough,
        onCellSelected = onPenCellSelected,
        onDigit = onPenDigit
    )

    BoxWithConstraints(
        modifier.aspectRatio(1f).clip(shape).border(2.dp, palette.grid, shape)
            .then(handwriting)
            .drawWithContent {
                drawContent()
                for (line in 1..8) {
                    val heavy = line % 3 == 0
                    val color = if (heavy) palette.grid else palette.line
                    val width = if (heavy) 1.8.dp.toPx() else 0.65.dp.toPx()
                    val x = size.width * line / 9f
                    val y = size.height * line / 9f
                    drawLine(color, Offset(x, 0f), Offset(x, size.height), width)
                    drawLine(color, Offset(0f, y), Offset(size.width, y), width)
                }
            }
    ) {
        val cellSize = maxWidth.value / 9f
        val digitSize = (cellSize * 0.53f).coerceIn(15f, 40f).sp
        val noteSize = (cellSize * 0.21f).coerceIn(6f, 16f).sp

        Column(Modifier.fillMaxSize()) {
            for (row in 0..8) {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    for (col in 0..8) {
                        val cell = board[row][col]
                        val selected = selectedCell?.first == row && selectedCell.second == col
                        val incorrect = cell.isIncorrect(solution[row][col])
                        val background = when {
                            incorrect -> palette.errorBackground
                            selected -> palette.tint
                            cell.isFixed -> palette.fixed
                            else -> palette.surface
                        }
                        Box(
                            Modifier.weight(1f).fillMaxHeight().background(background)
                                .then(
                                    when {
                                        incorrect -> Modifier.padding(2.dp).border(1.5.dp, palette.error, RoundedCornerShape(4.dp))
                                        selected -> Modifier.padding(2.dp).border(1.5.dp, palette.accent, RoundedCornerShape(4.dp))
                                        else -> Modifier
                                    }
                                )
                                .semantics {
                                    val value = if (cell.value == 0) strings.cellEmpty else cell.value.toString()
                                    val selection = if (selected) ", ${strings.selected}" else ""
                                    contentDescription = "${strings.row} ${row + 1}, ${strings.column} ${col + 1}: $value$selection"
                                    if (incorrect) stateDescription = strings.incorrectDigit
                                }
                                .combinedClickable(
                                    enabled = handwritingEnabled && !cell.isFixed,
                                    onClick = { onCellClick(row, col) },
                                    onLongClick = { onCellLongClick(row, col) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cell.value != 0) {
                                Text(
                                    cell.value.toString(),
                                    fontSize = digitSize,
                                    lineHeight = digitSize,
                                    color = when {
                                        incorrect -> palette.error
                                        cell.isFixed -> palette.ink
                                        else -> palette.accent
                                    },
                                    fontWeight = if (cell.isFixed) FontWeight.Bold else FontWeight.Medium
                                )
                            } else if (cell.notes.isNotEmpty()) {
                                Column(Modifier.fillMaxSize().padding(3.dp)) {
                                    for (noteRow in 0..2) {
                                        Row(Modifier.fillMaxWidth().weight(1f)) {
                                            for (noteCol in 0..2) {
                                                val note = noteRow * 3 + noteCol + 1
                                                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                                    if (note in cell.notes) {
                                                        Text(note.toString(), fontSize = noteSize, lineHeight = noteSize, color = palette.muted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun rememberTimer(
    resetTrigger: Int = 0,
    startOffset: Int = 0,
    isPaused: Boolean = false,
    resetTimer: Int = 0,
    onTimeUpdate: (Int) -> Unit
): String {
    var elapsedTime by remember(resetTrigger, resetTimer) { mutableIntStateOf(startOffset) }
    var timeWhenPaused by remember(resetTrigger) { mutableIntStateOf(startOffset) }

    LaunchedEffect(resetTrigger, isPaused, resetTimer, startOffset) {
        if (!isPaused) {
            val startTime = System.currentTimeMillis() - (startOffset * 1000L)
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (!isPaused) {
                    elapsedTime = ((System.currentTimeMillis() - startTime) / 1000).toInt()
                    timeWhenPaused = elapsedTime
                    onTimeUpdate(elapsedTime)
                } else {
                    elapsedTime = timeWhenPaused
                }
            }
        } else {
            elapsedTime = timeWhenPaused
        }
    }

    val minutes = elapsedTime / 60
    val seconds = elapsedTime % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}
