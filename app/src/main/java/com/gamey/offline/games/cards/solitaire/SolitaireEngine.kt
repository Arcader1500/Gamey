package com.gamey.offline.games.cards.solitaire

import com.gamey.offline.core.engine.cards.Card
import com.gamey.offline.core.engine.cards.CardRunValidators
import com.gamey.offline.core.engine.cards.Deck
import com.gamey.offline.core.engine.cards.Rank
import com.gamey.offline.core.engine.cards.Suit
import com.gamey.offline.registry.DifficultyTier

enum class DrawMode(val drawCount: Int) {
    DRAW_1(1),
    DRAW_3(3)
}

/**
 * Difficulty-scaled rules for Klondike Solitaire.
 *
 * When [maxStockPasses] is non-null (e.g., 3 for Vegas rules), the player may go
 * through the stock at most that many times (initial pass + `maxStockPasses - 1` recycles).
 */
data class SolitaireConfig(
    val difficulty: DifficultyTier,
    val drawMode: DrawMode,
    val maxStockPasses: Int?
) {
    companion object {
        fun forDifficulty(difficulty: DifficultyTier): SolitaireConfig = when (difficulty) {
            DifficultyTier.EASY -> SolitaireConfig(
                difficulty = difficulty,
                drawMode = DrawMode.DRAW_1,
                maxStockPasses = null
            )
            DifficultyTier.MEDIUM -> SolitaireConfig(
                difficulty = difficulty,
                drawMode = DrawMode.DRAW_1,
                maxStockPasses = null
            )
            DifficultyTier.HARD -> SolitaireConfig(
                difficulty = difficulty,
                drawMode = DrawMode.DRAW_3,
                maxStockPasses = null
            )
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> SolitaireConfig(
                difficulty = DifficultyTier.EXTRA_HARD,
                drawMode = DrawMode.DRAW_3,
                maxStockPasses = 3
            )
        }
    }
}

data class TableauCard(
    val card: Card,
    val faceUp: Boolean
)

sealed class CardLocation {
    data object Stock : CardLocation()
    data object Waste : CardLocation()
    data class Foundation(val index: Int) : CardLocation()
    data class Tableau(val column: Int, val cardIndex: Int) : CardLocation()
}

data class SolitaireMove(
    val from: CardLocation,
    val to: CardLocation
)

/**
 * Immutable snapshot of a Klondike Solitaire game state.
 */
data class SolitaireState(
    val difficulty: DifficultyTier,
    val drawMode: DrawMode,
    val stock: List<Card>,
    val waste: List<Card>,
    val foundations: List<List<Card>>,
    val tableau: List<List<TableauCard>>,
    val stockRecyclesUsed: Int,
    val maxStockPasses: Int?,
    val moves: Int,
    val score: Long,
    val canUndo: Boolean,
    val isWon: Boolean,
    val canAutoComplete: Boolean,
    val stockExhausted: Boolean
) {
    val passesRemaining: Int?
        get() = maxStockPasses?.let { (it - stockRecyclesUsed).coerceAtLeast(0) }
}

/**
 * Pure-Kotlin Klondike Solitaire engine backed by core playing card primitives.
 */
class SolitaireEngine(
    val difficulty: DifficultyTier,
    seed: Long = System.currentTimeMillis()
) {
    val config: SolitaireConfig = SolitaireConfig.forDifficulty(difficulty)

    private data class Snapshot(
        val stock: List<Card>,
        val waste: List<Card>,
        val foundations: List<List<Card>>,
        val tableau: List<List<TableauCard>>,
        val stockRecyclesUsed: Int,
        val moves: Int,
        val score: Long
    )

    private val stock = ArrayList<Card>()
    private val waste = ArrayList<Card>()
    private val foundations = List(4) { ArrayList<Card>() }
    private val tableau = List(7) { ArrayList<TableauCard>() }
    private val undoStack = ArrayDeque<Snapshot>()

    private var stockRecyclesUsed: Int = 0
    private var moves: Int = 0
    private var score: Long = 0L

    init {
        newDeal(seed)
    }

    fun state(): SolitaireState {
        val isWon = foundations.all { it.size == 13 }
        val allTableauFaceUp = tableau.all { col -> col.all { it.faceUp } }
        val canAutoComplete = !isWon && stock.isEmpty() && waste.isEmpty() && allTableauFaceUp
        val maxPasses = config.maxStockPasses
        val canRecycle = maxPasses == null || stockRecyclesUsed < maxPasses - 1
        val stockExhausted = stock.isEmpty() && (waste.isEmpty() || !canRecycle)

        return SolitaireState(
            difficulty = difficulty,
            drawMode = config.drawMode,
            stock = stock.toList(),
            waste = waste.toList(),
            foundations = foundations.map { it.toList() },
            tableau = tableau.map { it.toList() },
            stockRecyclesUsed = stockRecyclesUsed,
            maxStockPasses = maxPasses,
            moves = moves,
            score = score,
            canUndo = undoStack.isNotEmpty(),
            isWon = isWon,
            canAutoComplete = canAutoComplete,
            stockExhausted = stockExhausted
        )
    }

    fun newDeal(seed: Long = System.currentTimeMillis()): SolitaireState {
        val deck = Deck.standard52()
        deck.shuffle(seed)

        stock.clear()
        waste.clear()
        foundations.forEach { it.clear() }
        tableau.forEach { it.clear() }
        undoStack.clear()
        stockRecyclesUsed = 0
        moves = 0
        score = 0L

        for (col in 0 until 7) {
            for (row in 0..col) {
                val card = deck.draw() ?: error("Deck unexpectedly empty during deal")
                tableau[col].add(TableauCard(card = card, faceUp = row == col))
            }
        }
        while (!deck.isEmpty) {
            deck.draw()?.let { stock.add(it) }
        }

        return state()
    }

    private fun saveUndoSnapshot() {
        undoStack.addLast(
            Snapshot(
                stock = stock.toList(),
                waste = waste.toList(),
                foundations = foundations.map { it.toList() },
                tableau = tableau.map { it.toList() },
                stockRecyclesUsed = stockRecyclesUsed,
                moves = moves,
                score = score
            )
        )
    }

    fun undo(): Boolean {
        val snap = undoStack.removeLastOrNull() ?: return false
        stock.clear()
        stock.addAll(snap.stock)
        waste.clear()
        waste.addAll(snap.waste)
        for (i in 0 until 4) {
            foundations[i].clear()
            foundations[i].addAll(snap.foundations[i])
        }
        for (i in 0 until 7) {
            tableau[i].clear()
            tableau[i].addAll(snap.tableau[i])
        }
        stockRecyclesUsed = snap.stockRecyclesUsed
        moves = snap.moves
        score = snap.score
        return true
    }

    /**
     * Draws 1 or 3 cards from the stock to waste, or recycles waste back into stock
     * if passes remain.
     */
    fun drawFromStock(): Boolean {
        if (stock.isNotEmpty()) {
            saveUndoSnapshot()
            val count = minOf(config.drawMode.drawCount, stock.size)
            repeat(count) {
                waste.add(stock.removeAt(stock.lastIndex))
            }
            moves++
            return true
        }

        if (waste.isEmpty()) return false
        val maxPasses = config.maxStockPasses
        if (maxPasses != null && stockRecyclesUsed >= maxPasses - 1) {
            return false
        }

        saveUndoSnapshot()
        while (waste.isNotEmpty()) {
            stock.add(waste.removeAt(waste.lastIndex))
        }
        stockRecyclesUsed++
        if (config.drawMode == DrawMode.DRAW_3) {
            score = (score - 20L).coerceAtLeast(0L)
        }
        moves++
        return true
    }

    fun canPlaceOnFoundation(card: Card, foundationIndex: Int): Boolean {
        if (foundationIndex !in 0..3) return false
        if (card.suit != FOUNDATION_HINTS[foundationIndex]) return false
        val pile = foundations[foundationIndex]
        return if (pile.isEmpty()) {
            card.rank == Rank.ACE
        } else {
            CardRunValidators.canStackAscendingSameSuit(card, pile.last())
        }
    }

    fun canPlaceOnTableau(cards: List<Card>, targetColumn: Int): Boolean {
        if (cards.isEmpty() || targetColumn !in 0..6) return false
        if (!CardRunValidators.isDescendingAlternatingRun(cards)) return false
        val dest = tableau[targetColumn]
        return if (dest.isEmpty()) {
            cards.first().rank == Rank.KING
        } else {
            val top = dest.last()
            top.faceUp && CardRunValidators.canStackDescendingAlternating(cards.first(), top.card)
        }
    }

    fun findFoundationForCard(card: Card): Int? {
        for (i in 0 until 4) {
            if (canPlaceOnFoundation(card, i)) return i
        }
        return null
    }

    /**
     * Executes a validated move between two [CardLocation]s.
     */
    fun move(from: CardLocation, to: CardLocation): Boolean {
        if (from == to) return false
        return when (from) {
            CardLocation.Stock -> drawFromStock()
            CardLocation.Waste -> when (to) {
                is CardLocation.Foundation -> moveWasteToFoundation(to.index)
                is CardLocation.Tableau -> moveWasteToTableau(to.column)
                else -> false
            }
            is CardLocation.Tableau -> when (to) {
                is CardLocation.Foundation -> moveTableauToFoundation(from.column, from.cardIndex, to.index)
                is CardLocation.Tableau -> moveTableauToTableau(from.column, from.cardIndex, to.column)
                else -> false
            }
            is CardLocation.Foundation -> when (to) {
                is CardLocation.Tableau -> moveFoundationToTableau(from.index, to.column)
                else -> false
            }
        }
    }

    private fun moveWasteToFoundation(foundationIndex: Int): Boolean {
        val card = waste.lastOrNull() ?: return false
        if (!canPlaceOnFoundation(card, foundationIndex)) return false
        saveUndoSnapshot()
        waste.removeAt(waste.lastIndex)
        foundations[foundationIndex].add(card)
        moves++
        score += 10L
        return true
    }

    private fun moveWasteToTableau(targetColumn: Int): Boolean {
        val card = waste.lastOrNull() ?: return false
        if (!canPlaceOnTableau(listOf(card), targetColumn)) return false
        saveUndoSnapshot()
        waste.removeAt(waste.lastIndex)
        tableau[targetColumn].add(TableauCard(card, faceUp = true))
        moves++
        score += 5L
        return true
    }

    private fun moveTableauToFoundation(column: Int, cardIndex: Int, foundationIndex: Int): Boolean {
        if (column !in 0..6) return false
        val col = tableau[column]
        if (cardIndex != col.lastIndex) return false
        val top = col.lastOrNull() ?: return false
        if (!top.faceUp || !canPlaceOnFoundation(top.card, foundationIndex)) return false

        saveUndoSnapshot()
        col.removeAt(col.lastIndex)
        foundations[foundationIndex].add(top.card)
        if (col.isNotEmpty() && !col.last().faceUp) {
            col[col.lastIndex] = col.last().copy(faceUp = true)
            score += 5L
        }
        moves++
        score += 10L
        return true
    }

    private fun moveTableauToTableau(fromColumn: Int, cardIndex: Int, toColumn: Int): Boolean {
        if (fromColumn !in 0..6 || toColumn !in 0..6 || fromColumn == toColumn) return false
        val src = tableau[fromColumn]
        if (cardIndex !in src.indices) return false
        val slice = src.subList(cardIndex, src.size)
        if (slice.any { !it.faceUp }) return false
        val cards = slice.map { it.card }
        if (!canPlaceOnTableau(cards, toColumn)) return false

        saveUndoSnapshot()
        val moving = slice.toList()
        repeat(cards.size) { src.removeAt(src.lastIndex) }
        tableau[toColumn].addAll(moving)
        if (src.isNotEmpty() && !src.last().faceUp) {
            src[src.lastIndex] = src.last().copy(faceUp = true)
            score += 5L
        }
        moves++
        return true
    }

    private fun moveFoundationToTableau(foundationIndex: Int, toColumn: Int): Boolean {
        if (foundationIndex !in 0..3) return false
        val pile = foundations[foundationIndex]
        val card = pile.lastOrNull() ?: return false
        if (!canPlaceOnTableau(listOf(card), toColumn)) return false

        saveUndoSnapshot()
        pile.removeAt(pile.lastIndex)
        tableau[toColumn].add(TableauCard(card, faceUp = true))
        moves++
        score = (score - 15L).coerceAtLeast(0L)
        return true
    }

    /**
     * Attempts to automatically move a selected/double-tapped card to a foundation first,
     * falling back to the first legal tableau column.
     */
    fun autoMoveFrom(from: CardLocation): Boolean {
        return when (from) {
            CardLocation.Stock -> drawFromStock()
            CardLocation.Waste -> {
                val card = waste.lastOrNull() ?: return false
                val foundation = findFoundationForCard(card)
                if (foundation != null) return moveWasteToFoundation(foundation)
                for (col in 0 until 7) {
                    if (canPlaceOnTableau(listOf(card), col)) {
                        return moveWasteToTableau(col)
                    }
                }
                false
            }
            is CardLocation.Tableau -> {
                val col = tableau.getOrNull(from.column) ?: return false
                if (from.cardIndex !in col.indices || !col[from.cardIndex].faceUp) return false
                if (from.cardIndex == col.lastIndex) {
                    val foundation = findFoundationForCard(col.last().card)
                    if (foundation != null) {
                        return moveTableauToFoundation(from.column, from.cardIndex, foundation)
                    }
                }
                val cards = col.subList(from.cardIndex, col.size).map { it.card }
                // Avoid pointless King-from-empty-base to another empty column move
                val isBaseKing = from.cardIndex == 0 && cards.first().rank == Rank.KING
                for (target in 0 until 7) {
                    if (target == from.column) continue
                    if (isBaseKing && tableau[target].isEmpty()) continue
                    if (canPlaceOnTableau(cards, target)) {
                        return moveTableauToTableau(from.column, from.cardIndex, target)
                    }
                }
                false
            }
            is CardLocation.Foundation -> false
        }
    }

    /**
     * Finds a guaranteed-safe card to auto-home to its foundation.
     * Aces and 2s are always safe; rank >= 3 is safe when both opposite-color
     * foundations already hold at least rank - 1.
     */
    fun findSafeAutoHomeMove(): SolitaireMove? {
        fun isSafeToAutoHome(card: Card): Boolean {
            if (card.rank.value <= 2) return true
            val minOpposite = foundations
                .filter { pile ->
                    val suit = pile.firstOrNull()?.suit
                    suit != null && suit.color != card.color
                }
                .map { it.size }
            if (minOpposite.size < 2) return false
            return minOpposite.all { it >= card.rank.value - 1 }
        }

        waste.lastOrNull()?.let { card ->
            val f = findFoundationForCard(card)
            if (f != null && isSafeToAutoHome(card)) {
                return SolitaireMove(CardLocation.Waste, CardLocation.Foundation(f))
            }
        }
        for (c in 0 until 7) {
            val col = tableau[c]
            val top = col.lastOrNull() ?: continue
            if (top.faceUp) {
                val f = findFoundationForCard(top.card)
                if (f != null && isSafeToAutoHome(top.card)) {
                    return SolitaireMove(CardLocation.Tableau(c, col.lastIndex), CardLocation.Foundation(f))
                }
            }
        }
        return null
    }

    /**
     * Advances auto-complete by one card move to a foundation when eligible.
     */
    fun autoCompleteStep(): Boolean {
        val current = state()
        if (!current.canAutoComplete) {
            val safeMove = findSafeAutoHomeMove() ?: return false
            return move(safeMove.from, safeMove.to)
        }
        for (c in 0 until 7) {
            val col = tableau[c]
            val top = col.lastOrNull() ?: continue
            val f = findFoundationForCard(top.card)
            if (f != null) {
                return moveTableauToFoundation(c, col.lastIndex, f)
            }
        }
        return false
    }

    /**
     * Suggests a helpful next move for the Hint button.
     */
    fun findHint(): SolitaireMove? {
        // 1. Any move to foundation
        waste.lastOrNull()?.let { card ->
            findFoundationForCard(card)?.let { f ->
                return SolitaireMove(CardLocation.Waste, CardLocation.Foundation(f))
            }
        }
        for (c in 0 until 7) {
            val col = tableau[c]
            val top = col.lastOrNull() ?: continue
            if (top.faceUp) {
                findFoundationForCard(top.card)?.let { f ->
                    return SolitaireMove(CardLocation.Tableau(c, col.lastIndex), CardLocation.Foundation(f))
                }
            }
        }

        // 2. Tableau run move that exposes a face-down card
        for (c in 0 until 7) {
            val col = tableau[c]
            val firstFaceUp = col.indexOfFirst { it.faceUp }
            if (firstFaceUp < 0) continue
            val cards = col.subList(firstFaceUp, col.size).map { it.card }
            val revealsHidden = firstFaceUp > 0
            for (target in 0 until 7) {
                if (target == c) continue
                if (!revealsHidden && tableau[target].isEmpty() && cards.first().rank == Rank.KING) continue
                if (revealsHidden && canPlaceOnTableau(cards, target)) {
                    return SolitaireMove(CardLocation.Tableau(c, firstFaceUp), CardLocation.Tableau(target, tableau[target].size))
                }
            }
        }

        // 3. Waste to tableau
        waste.lastOrNull()?.let { card ->
            for (target in 0 until 7) {
                if (canPlaceOnTableau(listOf(card), target)) {
                    return SolitaireMove(CardLocation.Waste, CardLocation.Tableau(target, tableau[target].size))
                }
            }
        }

        // 4. Draw or recycle from stock
        val st = state()
        if (!st.stockExhausted) {
            return SolitaireMove(CardLocation.Stock, CardLocation.Waste)
        }

        return null
    }

    /**
     * Foundation display suit order helper for empty foundation slots.
     */
    companion object {
        val FOUNDATION_HINTS: List<Suit> = listOf(Suit.SPADES, Suit.HEARTS, Suit.DIAMONDS, Suit.CLUBS)
    }
}
