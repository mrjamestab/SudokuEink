package com.ktacrack.sudokueink

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PuzzleGameLayout(
    landscape: Boolean,
    header: @Composable () -> Unit,
    board: @Composable (Modifier) -> Unit,
    controls: @Composable () -> Unit
) {
    val palette = puzzleColors()
    BoxWithConstraints(
        Modifier.fillMaxSize().background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val contentHeight = maxHeight
        if (landscape) {
            Row(
                Modifier.widthIn(max = 1120.dp).fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1.25f), contentAlignment = Alignment.Center) {
                    board(Modifier.sizeIn(maxWidth = contentHeight, maxHeight = contentHeight).fillMaxWidth())
                }
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    header()
                    controls()
                }
            }
        } else {
            val boardLimit = (contentHeight - 208.dp).coerceAtLeast(minOf(320.dp, maxWidth))
            Column(
                Modifier.widthIn(max = 740.dp).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                header()
                board(Modifier.widthIn(max = boardLimit).fillMaxWidth())
                controls()
            }
        }
    }
}

@Composable
internal fun PuzzleHeader(
    title: String,
    detail: String?,
    progress: String,
    paused: Boolean,
    canReset: Boolean,
    isDaily: Boolean,
    strings: Strings,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onNew: () -> Unit,
    onReset: () -> Unit
) {
    val palette = puzzleColors()
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, strings.back, tint = palette.ink)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.ink)
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = palette.muted) }
        }
        Surface(
            onClick = onPause,
            shape = RoundedCornerShape(14.dp),
            color = palette.tint,
            contentColor = palette.accent
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    if (paused) strings.resume else strings.pause, Modifier.size(19.dp))
                Text(progress, style = MaterialTheme.typography.labelLarge)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, strings.gameActions, tint = palette.ink)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (!isDaily) {
                    DropdownMenuItem(text = { Text(strings.newGame.removePrefix("🔄 ")) }, onClick = {
                        menuOpen = false
                        onNew()
                    })
                }
                DropdownMenuItem(text = { Text(strings.reset) }, enabled = canReset, onClick = {
                    menuOpen = false
                    onReset()
                })
            }
        }
    }
}

internal data class PuzzleAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val selected: Boolean = false,
    val run: () -> Unit
)

@Composable
internal fun PuzzleControls(enabled: Boolean, onNumber: (Int) -> Unit, actions: List<PuzzleAction>) {
    val palette = puzzleColors()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (number in 1..9) {
                Surface(
                    onClick = { onNumber(number) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.line),
                    contentColor = if (enabled) palette.accent else palette.muted
                ) {
                    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text(number.toString(), fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (action in actions) {
                Surface(
                    onClick = action.run,
                    enabled = action.enabled,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = if (action.selected) palette.tint else palette.background,
                    border = BorderStroke(1.dp, if (action.selected) palette.accent else palette.line),
                    contentColor = if (action.enabled) palette.ink else palette.muted
                ) {
                    Column(
                        Modifier.heightIn(min = 58.dp).padding(horizontal = 2.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(action.icon, null, Modifier.size(18.dp))
                        Text(action.label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
