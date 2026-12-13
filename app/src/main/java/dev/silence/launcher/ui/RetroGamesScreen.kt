package dev.silence.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import dev.silence.launcher.games.CheckersEngine
import dev.silence.launcher.games.MiniChessBoard
import dev.silence.launcher.games.MinesweeperEngine
import dev.silence.launcher.games.PocketSolitaireEngine

private enum class GameTab(val label: String) {
    MINES("MINES"),
    CHECKERS("CHECKERS"),
    SOLITAIRE("SOLITAIRE"),
    CHESS("CHESS")
}

@Composable
fun RetroGamesScreen(
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableStateOf(GameTab.MINES) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ARCADE // POCKET",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = onBackHome,
                shape = RectangleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("HOME")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GameTab.entries.forEach { t ->
                OutlinedButton(
                    onClick = { tab = t },
                    shape = RectangleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(if (tab == t) "[${t.label}]" else t.label, maxLines = 1)
                }
            }
        }

        when (tab) {
            GameTab.MINES -> {
                var seed by remember { mutableIntStateOf(101) }
                var board by remember(seed) { mutableStateOf(MinesweeperEngine.newBoard(seed)) }
                var flagMode by remember { mutableStateOf(false) }

                val hitMine = board.flatten().any { it.revealed && it.hasMine }
                val clearedSafe = board.flatten().none { !it.hasMine && !it.revealed }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { flagMode = !flagMode },
                        shape = RectangleShape
                    ) { Text(if (flagMode) "MODE: FLAG" else "MODE: DIG") }
                    OutlinedButton(
                        onClick = {
                            seed += 1
                            board = MinesweeperEngine.newBoard(seed)
                        },
                        shape = RectangleShape
                    ) { Text("NEW") }
                }

                Text(
                    text = when {
                        hitMine -> "BOOM — mine hit."
                        clearedSafe -> "CLEARED — all safe tiles opened."
                        else -> "Tap tiles to play."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                board.forEachIndexed { r, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEachIndexed { c, cell ->
                            val label = when {
                                cell.flagged && !cell.revealed -> "F"
                                !cell.revealed -> "#"
                                cell.hasMine -> "*"
                                cell.adjacentMines == 0 -> "."
                                else -> cell.adjacentMines.toString()
                            }
                            Surface(
                                shape = RectangleShape,
                                color = if (cell.revealed) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clickable(enabled = !hitMine && !clearedSafe) {
                                        board = if (flagMode) {
                                            MinesweeperEngine.toggleFlag(board, r, c)
                                        } else {
                                            MinesweeperEngine.reveal(board, r, c)
                                        }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            GameTab.CHECKERS -> {
                var board by remember { mutableStateOf(CheckersEngine.initialBoard()) }
                var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                var note by remember { mutableStateOf("Tap piece, then tap target square.") }

                OutlinedButton(
                    onClick = {
                        board = CheckersEngine.initialBoard()
                        selected = null
                        note = "Board reset."
                    },
                    shape = RectangleShape
                ) { Text("RESET BOARD") }

                Text(note, style = MaterialTheme.typography.bodyMedium)

                board.forEachIndexed { r, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        row.forEachIndexed { c, piece ->
                            val isSelected = selected?.first == r && selected?.second == c
                            Surface(
                                shape = RectangleShape,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clickable {
                                        val sel = selected
                                        if (sel == null) {
                                            if (piece != null) {
                                                selected = r to c
                                                note = "Selected $piece at ($r,$c)"
                                            }
                                        } else {
                                            val copy = board.map { it.copyOf() }.toTypedArray()
                                            val moved = CheckersEngine.tryMove(copy, sel.first, sel.second, r, c)
                                            if (moved) {
                                                board = copy
                                                note = "Moved to ($r,$c)"
                                            } else {
                                                note = "Invalid move."
                                            }
                                            selected = null
                                        }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = piece ?: ".",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            GameTab.SOLITAIRE -> {
                var seed by remember { mutableIntStateOf(7) }
                var deck by remember(seed) { mutableStateOf(PocketSolitaireEngine.newDeck(seed)) }
                var drawIndex by remember(seed) { mutableIntStateOf(0) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            drawIndex = if (drawIndex + 1 < deck.size) drawIndex + 1 else 0
                        },
                        shape = RectangleShape
                    ) { Text("DRAW") }
                    OutlinedButton(
                        onClick = {
                            seed += 1
                            drawIndex = 0
                        },
                        shape = RectangleShape
                    ) { Text("SHUFFLE") }
                }

                val current = deck.getOrNull(drawIndex)
                Text(
                    text = "CARD ${drawIndex + 1}/${deck.size}: ${current ?: "-"}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            GameTab.CHESS -> {
                var board by remember { mutableStateOf(MiniChessBoard.initialBoard()) }
                var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }

                OutlinedButton(
                    onClick = {
                        board = MiniChessBoard.initialBoard()
                        selected = null
                    },
                    shape = RectangleShape
                ) { Text("RESET CHESS") }

                board.forEachIndexed { r, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        row.forEachIndexed { c, sq ->
                            val isSel = selected?.first == r && selected?.second == c
                            Surface(
                                shape = RectangleShape,
                                color = if (isSel) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .clickable {
                                        val sel = selected
                                        if (sel == null) {
                                            if (sq != ".") selected = r to c
                                        } else {
                                            val copy = board.map { it.copyOf() }.toTypedArray()
                                            copy[r][c] = copy[sel.first][sel.second]
                                            copy[sel.first][sel.second] = "."
                                            board = copy
                                            selected = null
                                        }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = sq,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
