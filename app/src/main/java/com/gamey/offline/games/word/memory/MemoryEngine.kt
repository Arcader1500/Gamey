package com.gamey.offline.games.word.memory

import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

data class MemoryConfig(
    val rows: Int,
    val cols: Int,
    val botMemoryCapacity: Int
) {
    val pairCount: Int get() = (rows * cols) / 2

    companion object {
        fun forDifficulty(difficulty: DifficultyTier): MemoryConfig = when (difficulty) {
            DifficultyTier.EASY -> MemoryConfig(rows = 4, cols = 4, botMemoryCapacity = 2)
            DifficultyTier.MEDIUM -> MemoryConfig(rows = 5, cols = 4, botMemoryCapacity = 4)
            DifficultyTier.HARD -> MemoryConfig(rows = 6, cols = 6, botMemoryCapacity = 8)
            DifficultyTier.EXTRA_HARD,
            DifficultyTier.ULTRA_HARD -> MemoryConfig(rows = 6, cols = 6, botMemoryCapacity = 16)
        }
    }
}

data class MemoryCard(
    val symbolId: Int,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false
)

enum class FlipOutcome {
    IGNORED,
    FIRST_CARD,
    MATCH,
    MISMATCH
}

class MemoryEngine(
    val difficulty: DifficultyTier,
    private val seed: Long? = null
) {
    val config: MemoryConfig = MemoryConfig.forDifficulty(difficulty)
    val rows: Int get() = config.rows
    val cols: Int get() = config.cols

    private var cards: MutableList<MemoryCard> = mutableListOf()
    private val botMemory = LinkedHashMap<Int, Int>() // cardIndex -> symbolId (LRU bounded)
    private var rng: Random = seed?.let { Random(it) } ?: Random.Default

    var firstFlippedIndex: Int? = null
        private set

    var secondFlippedIndex: Int? = null
        private set

    var currentPlayer: Int = PLAYER_1
        private set

    var player1Pairs: Int = 0
        private set

    var player2Pairs: Int = 0
        private set

    var turnsTaken: Int = 0
        private set

    val isAwaitingHide: Boolean
        get() = firstFlippedIndex != null && secondFlippedIndex != null

    val isComplete: Boolean
        get() = cards.isNotEmpty() && cards.all { it.isMatched }

    val winner: Int?
        get() = when {
            !isComplete -> null
            player1Pairs > player2Pairs -> PLAYER_1
            player2Pairs > player1Pairs -> PLAYER_2
            else -> null
        }

    init {
        reset(seed)
    }

    fun getCards(): List<MemoryCard> = cards.toList()

    fun reset(newSeed: Long? = seed) {
        rng = newSeed?.let { Random(it) } ?: Random.Default
        val deck = mutableListOf<Int>()
        for (id in 0 until config.pairCount) {
            deck.add(id)
            deck.add(id)
        }
        deck.shuffle(rng)
        cards = deck.map { MemoryCard(symbolId = it) }.toMutableList()
        botMemory.clear()
        firstFlippedIndex = null
        secondFlippedIndex = null
        currentPlayer = PLAYER_1
        player1Pairs = 0
        player2Pairs = 0
        turnsTaken = 0
    }

    fun flipCard(index: Int): FlipOutcome {
        if (isComplete || isAwaitingHide) return FlipOutcome.IGNORED
        if (index !in cards.indices) return FlipOutcome.IGNORED
        val card = cards[index]
        if (card.isFaceUp || card.isMatched) return FlipOutcome.IGNORED

        cards[index] = card.copy(isFaceUp = true)
        rememberCard(index, card.symbolId)

        val first = firstFlippedIndex
        if (first == null) {
            firstFlippedIndex = index
            return FlipOutcome.FIRST_CARD
        }

        secondFlippedIndex = index
        turnsTaken++

        val firstCard = cards[first]
        return if (firstCard.symbolId == card.symbolId) {
            cards[first] = firstCard.copy(isFaceUp = true, isMatched = true)
            cards[index] = card.copy(isFaceUp = true, isMatched = true)
            botMemory.remove(first)
            botMemory.remove(index)
            if (currentPlayer == PLAYER_1) player1Pairs++ else player2Pairs++
            firstFlippedIndex = null
            secondFlippedIndex = null
            FlipOutcome.MATCH
        } else {
            FlipOutcome.MISMATCH
        }
    }

    fun hideMismatchedPair() {
        val first = firstFlippedIndex ?: return
        val second = secondFlippedIndex ?: return
        if (!cards[first].isMatched) {
            cards[first] = cards[first].copy(isFaceUp = false)
        }
        if (!cards[second].isMatched) {
            cards[second] = cards[second].copy(isFaceUp = false)
        }
        firstFlippedIndex = null
        secondFlippedIndex = null
        currentPlayer = if (currentPlayer == PLAYER_1) PLAYER_2 else PLAYER_1
    }

    /**
     * Picks the next card index for the recall-buffer bot.
     */
    fun chooseBotMove(): Int? {
        if (isComplete || isAwaitingHide) return null
        val faceDown = cards.indices.filter { !cards[it].isMatched && !cards[it].isFaceUp }
        if (faceDown.isEmpty()) return null

        val first = firstFlippedIndex
        if (first != null) {
            val targetSymbol = cards[first].symbolId
            val matchIndex = botMemory.entries.firstOrNull { (idx, sym) ->
                idx != first && sym == targetSymbol && idx in faceDown
            }?.key
            return matchIndex ?: faceDown[rng.nextInt(faceDown.size)]
        }

        // First pick: check if bot remembers any unmatched pair.
        val bySymbol = HashMap<Int, MutableList<Int>>()
        for ((idx, sym) in botMemory) {
            if (idx in faceDown) {
                bySymbol.getOrPut(sym) { mutableListOf() }.add(idx)
            }
        }
        val knownPair = bySymbol.values.firstOrNull { it.size >= 2 }
        if (knownPair != null) {
            return knownPair.first()
        }

        val unknown = faceDown.filter { it !in botMemory }
        return if (unknown.isNotEmpty()) {
            unknown[rng.nextInt(unknown.size)]
        } else {
            faceDown[rng.nextInt(faceDown.size)]
        }
    }

    fun calculateScore(vsBot: Boolean): Long {
        val base = player1Pairs * 100L
        return when (winner) {
            PLAYER_1 -> base + if (vsBot) difficulty.level * 100L else 100L
            null -> base + 50L
            else -> base
        }
    }

    private fun rememberCard(index: Int, symbolId: Int) {
        if (config.botMemoryCapacity <= 0) return
        botMemory.remove(index)
        botMemory[index] = symbolId
        while (botMemory.size > config.botMemoryCapacity) {
            val oldest = botMemory.keys.first()
            botMemory.remove(oldest)
        }
    }

    companion object {
        const val PLAYER_1 = 1
        const val PLAYER_2 = 2
    }
}
