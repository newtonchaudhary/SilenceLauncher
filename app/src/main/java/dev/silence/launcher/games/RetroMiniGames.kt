package dev.silence.launcher.games

import kotlin.random.Random

// 1. MINESWEEPER (6x6, 6 mines)
data class MineCell(
    val row: Int,
    val col: Int,
    val hasMine: Boolean,
    val adjacentMines: Int,
    val revealed: Boolean = false,
    val flagged: Boolean = false
)

object MinesweeperEngine {
    const val SIZE = 6
    const val MINES = 6

    fun newBoard(seed: Int = Random.nextInt()): List<List<MineCell>> {
        val rng = Random(seed)
        val positions = (0 until SIZE * SIZE).shuffled(rng).take(MINES).toSet()
        val mineGrid = Array(SIZE) { r ->
            BooleanArray(SIZE) { c -> (r * SIZE + c) in positions }
        }
        return List(SIZE) { r ->
            List(SIZE) { c ->
                var adj = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until SIZE && nc in 0 until SIZE && mineGrid[nr][nc]) {
                            adj++
                        }
                    }
                }
                MineCell(r, c, mineGrid[r][c], adj)
            }
        }
    }

    fun reveal(board: List<List<MineCell>>, row: Int, col: Int): List<List<MineCell>> {
        val target = board[row][col]
        if (target.revealed || target.flagged) return board
        val mutable = board.map { it.toMutableList() }

        fun flood(r: Int, c: Int) {
            if (r !in 0 until SIZE || c !in 0 until SIZE) return
            val cell = mutable[r][c]
            if (cell.revealed || cell.flagged) return
            mutable[r][c] = cell.copy(revealed = true)
            if (!cell.hasMine && cell.adjacentMines == 0) {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr != 0 || dc != 0) flood(r + dr, c + dc)
                    }
                }
            }
        }

        flood(row, col)
        return mutable
    }

    fun toggleFlag(board: List<List<MineCell>>, row: Int, col: Int): List<List<MineCell>> {
        val cell = board[row][col]
        if (cell.revealed) return board
        return board.mapIndexed { r, rowList ->
            if (r != row) rowList
            else rowList.mapIndexed { c, item ->
                if (c != col) item else item.copy(flagged = !item.flagged)
            }
        }
    }
}

// 2. CHECKERS (8x8, 'W' white, 'B' black, 'WK'/'BK' kings)
object CheckersEngine {
    fun initialBoard(): Array<Array<String?>> {
        val b = Array(8) { arrayOfNulls<String>(8) }
        for (r in 0..2) {
            for (c in 0..7) {
                if ((r + c) % 2 == 1) b[r][c] = "B"
            }
        }
        for (r in 5..7) {
            for (c in 0..7) {
                if ((r + c) % 2 == 1) b[r][c] = "W"
            }
        }
        return b
    }

    fun tryMove(
        board: Array<Array<String?>>,
        fromR: Int,
        fromC: Int,
        toR: Int,
        toC: Int
    ): Boolean {
        if (toR !in 0..7 || toC !in 0..7) return false
        val piece = board[fromR][fromC] ?: return false
        if (board[toR][toC] != null) return false

        val isWhite = piece.startsWith("W")
        val isKing = piece.endsWith("K")
        val dr = toR - fromR
        val dc = toC - fromC

        if (kotlin.math.abs(dr) == 1 && kotlin.math.abs(dc) == 1) {
            if (!isKing) {
                if (isWhite && dr != -1) return false
                if (!isWhite && dr != 1) return false
            }
            board[toR][toC] = promoteIfNeeded(piece, toR)
            board[fromR][fromC] = null
            return true
        }

        if (kotlin.math.abs(dr) == 2 && kotlin.math.abs(dc) == 2) {
            val midR = (fromR + toR) / 2
            val midC = (fromC + toC) / 2
            val midPiece = board[midR][midC] ?: return false
            val midIsWhite = midPiece.startsWith("W")
            if (midIsWhite == isWhite) return false
            if (!isKing) {
                if (isWhite && dr != -2) return false
                if (!isWhite && dr != 2) return false
            }
            board[toR][toC] = promoteIfNeeded(piece, toR)
            board[midR][midC] = null
            board[fromR][fromC] = null
            return true
        }
        return false
    }

    private fun promoteIfNeeded(piece: String, row: Int): String = when {
        piece == "W" && row == 0 -> "WK"
        piece == "B" && row == 7 -> "BK"
        else -> piece
    }
}

// 3. SOLITAIRE DRAW-1 POCKET DECK
data class PocketCard(val rank: String, val suit: String) {
    override fun toString(): String = "$rank$suit"
}

object PocketSolitaireEngine {
    private val ranks = listOf("A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K")
    private val suits = listOf("S", "H", "D", "C")

    fun newDeck(seed: Int = Random.nextInt()): List<PocketCard> {
        val deck = mutableListOf<PocketCard>()
        for (s in suits) {
            for (r in ranks) {
                deck.add(PocketCard(r, s))
            }
        }
        return deck.shuffled(Random(seed))
    }
}

// 4. COMPACT CHESS BOARD
object MiniChessBoard {
    fun initialBoard(): Array<Array<String>> = arrayOf(
        arrayOf("r", "n", "b", "q", "k", "b", "n", "r"),
        arrayOf("p", "p", "p", "p", "p", "p", "p", "p"),
        arrayOf(".", ".", ".", ".", ".", ".", ".", "."),
        arrayOf(".", ".", ".", ".", ".", ".", ".", "."),
        arrayOf(".", ".", ".", ".", ".", ".", ".", "."),
        arrayOf(".", ".", ".", ".", ".", ".", ".", "."),
        arrayOf("P", "P", "P", "P", "P", "P", "P", "P"),
        arrayOf("R", "N", "B", "Q", "K", "B", "N", "R")
    )
}
