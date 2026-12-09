package com.ktacrack.sudokueink

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MainScreen(
    currentMode: String? = null,
    onModeSelected: (String) -> Unit = {},
    onGameModeSelected: (GameMode, Difficulty, Boolean) -> Unit = { _, _, _ -> },
    onStatisticsClick: () -> Unit = {},
    onDailySudokuClick: () -> Unit = {},
    onAchievementsClick: () -> Unit = {},
    onBackToMainMenu: () -> Unit = {},
    onThemeChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val palette = puzzleColors()
    var language by remember { mutableStateOf(LanguageManager.loadLanguage(context)) }
    var dark by remember { mutableStateOf(ThemeManager.loadDarkMode(context)) }
    var zen by rememberSaveable(currentMode) { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var dailyPlayed by remember { mutableStateOf(false) }
    val strings = when (language) {
        Language.CATALAN -> StringsCa
        Language.SPANISH -> StringsEs
        Language.ENGLISH -> StringsEn
    }
    val goBack = {
        zen = false
        onBackToMainMenu()
    }
    BackHandler(enabled = currentMode != null, onBack = goBack)

    Column(
        Modifier.fillMaxSize().background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentMode == null) {
                    Surface(color = palette.tint, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Default.GridOn, null, Modifier.padding(12.dp).size(24.dp), tint = palette.accent)
                    }
                    Box {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, strings.settingsTitle, tint = palette.ink)
                        }
                        DropdownMenu(expanded = showSettings, onDismissRequest = { showSettings = false }) {
                            val languages = listOf(
                                Language.CATALAN to strings.catalan,
                                Language.SPANISH to strings.spanish,
                                Language.ENGLISH to strings.english
                            )
                            for ((option, label) in languages) {
                                DropdownMenuItem(
                                    text = { Text(label, fontWeight = if (option == language) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        language = option
                                        LanguageManager.saveLanguage(context, option)
                                        showSettings = false
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (dark) strings.lightTheme else strings.darkTheme) },
                                leadingIcon = {
                                    Icon(if (dark) Icons.Default.LightMode else Icons.Default.DarkMode, null)
                                },
                                onClick = {
                                    dark = !dark
                                    ThemeManager.saveDarkMode(context, dark)
                                    onThemeChange(dark)
                                    showSettings = false
                                }
                            )
                        }
                    }
                } else {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = palette.ink)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            if (currentMode == null) {
                Text(
                    strings.appTitle,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink
                )
                Spacer(Modifier.height(24.dp))
                MenuTile(
                    title = strings.dailySudokuTitle,
                    detail = "${strings.todayDifficulty} · ${DailySudokuManager.getDailyDifficultyName(strings)}",
                    icon = Icons.Default.CalendarToday,
                    featured = true,
                    onClick = {
                        if (DailySudokuManager.hasPlayedToday(context)) dailyPlayed = true
                        else onDailySudokuClick()
                    }
                )
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile(strings.normalMode, icon = Icons.Default.GridOn, onClick = { onModeSelected("NORMAL") })
                    MenuTile(strings.attackMode, icon = Icons.Default.Timer, onClick = { onModeSelected("ATTACK") })
                    MenuTile(strings.statistics.removePrefix("📊 "), icon = Icons.Default.BarChart, onClick = onStatisticsClick)
                    MenuTile(strings.achievements, icon = Icons.Default.EmojiEvents, onClick = onAchievementsClick)
                }
                Spacer(Modifier.height(16.dp))
                Text(strings.createdBy, color = palette.muted, style = MaterialTheme.typography.labelMedium)
            } else {
                val gameMode = if (currentMode == "ATTACK") GameMode.ATTACK else GameMode.NORMAL
                Text(
                    if (gameMode == GameMode.NORMAL) strings.normalMode else strings.attackMode,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.ink
                )
                Spacer(Modifier.height(22.dp))
                if (gameMode == GameMode.NORMAL) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = if (zen) palette.tint else palette.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.line)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(strings.zenMode, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                                Text(strings.zenModeDescription, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                            }
                            Switch(
                                checked = zen,
                                onCheckedChange = { zen = it },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = palette.accent,
                                    checkedThumbColor = palette.onAccent,
                                    uncheckedTrackColor = palette.background,
                                    uncheckedThumbColor = palette.muted,
                                    uncheckedBorderColor = palette.grid
                                )
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
                val levels = listOf(
                    Difficulty.EASY to strings.difficultyEasy,
                    Difficulty.MEDIUM to strings.difficultyMedium,
                    Difficulty.HARD to strings.difficultyHard
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    levels.forEachIndexed { index, (difficulty, title) ->
                        MenuTile(title, level = index + 1, onClick = { onGameModeSelected(gameMode, difficulty, zen) })
                    }
                }
            }
        }
    }

    if (dailyPlayed) {
        AlertDialog(
            onDismissRequest = { dailyPlayed = false },
            title = { Text(strings.alreadyPlayedToday) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${strings.dailyBestTime} · ${formatTime(DailySudokuManager.getDailyBestTime(context))}")
                    Text("${strings.currentStreak} · ${DailySudokuManager.getCurrentStreak(context)} ${strings.days}")
                }
            },
            confirmButton = { TextButton(onClick = { dailyPlayed = false }) { Text(strings.back) } }
        )
    }
}

@Composable
private fun MenuTile(
    title: String,
    detail: String? = null,
    icon: ImageVector? = null,
    level: Int = 0,
    featured: Boolean = false,
    onClick: () -> Unit
) {
    val palette = puzzleColors()
    val contentColor = if (featured) palette.onAccent else palette.ink
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (featured) 22.dp else 15.dp),
        color = if (featured) palette.accent else palette.surface,
        contentColor = contentColor,
        border = if (featured) null else BorderStroke(1.dp, palette.line)
    ) {
        Row(
            Modifier.heightIn(min = if (featured) 96.dp else 60.dp).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(24.dp), tint = if (featured) contentColor else palette.accent)
            } else {
                Canvas(Modifier.size(24.dp)) {
                    val barWidth = size.width / 6f
                    repeat(3) { index ->
                        val height = size.height * (0.32f + index * 0.28f)
                        drawRect(
                            if (index < level) palette.accent else palette.line,
                            topLeft = Offset(index * barWidth * 2f, size.height - height),
                            size = Size(barWidth, height)
                        )
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = if (featured) 23.sp else 17.sp, fontWeight = FontWeight.SemiBold)
                detail?.let { Text(it, color = contentColor.copy(alpha = 0.87f), style = MaterialTheme.typography.bodyMedium) }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp))
        }
    }
}
