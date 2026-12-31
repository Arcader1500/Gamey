package com.gamey.offline.games.word.wordguess

import com.gamey.offline.registry.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordGuessEngineTest {

    @Test
    fun dictionaryContainsAtLeast350UniqueUppercaseFiveLetterTargets() {
        val allTargets = (WordGuessEngine.EASY_WORDS + WordGuessEngine.MEDIUM_WORDS + WordGuessEngine.HARD_WORDS).toSet()
        assertTrue("Expected >= 350 target words, got ${allTargets.size}", allTargets.size >= 350)
        assertTrue(allTargets.all { it.length == 5 && it.all { ch -> ch in 'A'..'Z' } })
        assertTrue(WordGuessEngine.VALID_GUESSES.containsAll(allTargets))
        assertEquals(WordGuessEngine.EASY_WORDS.size, WordGuessEngine.EASY_WORDS.distinct().size)
        assertEquals(WordGuessEngine.MEDIUM_WORDS.size, WordGuessEngine.MEDIUM_WORDS.distinct().size)
        assertEquals(WordGuessEngine.HARD_WORDS.size, WordGuessEngine.HARD_WORDS.distinct().size)
    }

    @Test
    fun evaluateGuessHandlesExactAndAbsentLetters() {
        val exact = WordGuessEngine.evaluateGuess("CRANE", "CRANE")
        assertTrue(exact.all { it.status == LetterStatus.CORRECT })

        val none = WordGuessEngine.evaluateGuess("PLUMB", "CRANE")
        assertTrue(none.all { it.status == LetterStatus.ABSENT })
    }

    @Test
    fun evaluateGuessDuplicateLettersFollowTwoPassRule() {
        // Guess has two 'E's, target "CRANE" has one 'E' at index 4 (exact match).
        // Index 1 ('E') MUST be ABSENT, index 4 ('E') MUST be CORRECT.
        val res1 = WordGuessEngine.evaluateGuess("GEESE", "CRANE").map { it.status }
        assertEquals(
            listOf(
                LetterStatus.ABSENT,
                LetterStatus.ABSENT,
                LetterStatus.ABSENT,
                LetterStatus.ABSENT,
                LetterStatus.CORRECT
            ),
            res1
        )

        // Guess "SPEED" vs target "ABIDE": one 'E' in target at index 4.
        // First 'E' (index 2) gets PRESENT, second 'E' (index 3) gets ABSENT.
        val res2 = WordGuessEngine.evaluateGuess("SPEED", "ABIDE").map { it.status }
        assertEquals(
            listOf(
                LetterStatus.ABSENT,
                LetterStatus.ABSENT,
                LetterStatus.PRESENT,
                LetterStatus.ABSENT,
                LetterStatus.PRESENT
            ),
            res2
        )

        // Guess "ALLEY" vs target "APPLE" (A-P-P-L-E):
        // Index 0 A=CORRECT, index 1 L=PRESENT (L at idx 3), index 2 L=ABSENT, index 3 E=PRESENT, index 4 Y=ABSENT.
        val res3 = WordGuessEngine.evaluateGuess("ALLEY", "APPLE").map { it.status }
        assertEquals(
            listOf(
                LetterStatus.CORRECT,
                LetterStatus.PRESENT,
                LetterStatus.ABSENT,
                LetterStatus.PRESENT,
                LetterStatus.ABSENT
            ),
            res3
        )

        // Guess "MAMMA" vs target "AMONG":
        // Index 0 M=PRESENT, 1 A=PRESENT, 2 M=ABSENT, 3 M=ABSENT, 4 A=ABSENT
        val res4 = WordGuessEngine.evaluateGuess("MAMMA", "AMONG").map { it.status }
        assertEquals(
            listOf(
                LetterStatus.PRESENT,
                LetterStatus.PRESENT,
                LetterStatus.ABSENT,
                LetterStatus.ABSENT,
                LetterStatus.ABSENT
            ),
            res4
        )
    }

    @Test
    fun keyboardStatusesPreserveHighestPriority() {
        val engine = WordGuessEngine(DifficultyTier.EASY, fixedTarget = "CRANE")

        // "TEETH": E(1)=PRESENT, E(2)=ABSENT -> keyboard 'E' must be PRESENT (not ABSENT)
        "SLATE".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.ACCEPTED, engine.submitGuess())
        assertEquals(LetterStatus.CORRECT, engine.keyboardStatuses['E'])
        assertEquals(LetterStatus.CORRECT, engine.keyboardStatuses['A'])
        assertEquals(LetterStatus.ABSENT, engine.keyboardStatuses['S'])

        // Guessing "E" in a wrong spot must not downgrade keyboard 'E' from CORRECT
        "EAGLE".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.ACCEPTED, engine.submitGuess())
        assertEquals(LetterStatus.CORRECT, engine.keyboardStatuses['E'])
    }

    @Test
    fun submitValidationWinLossAndRestart() {
        val engine = WordGuessEngine(DifficultyTier.HARD, fixedTarget = "BRAIN")
        assertEquals(5, engine.config.maxAttempts)

        // Too short
        "BRA".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.TOO_SHORT, engine.submitGuess())

        // Invalid word
        engine.deleteLetter()
        engine.deleteLetter()
        engine.deleteLetter()
        "ZZZZZ".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.INVALID_WORD, engine.submitGuess())

        // Clear and win
        repeat(5) { engine.deleteLetter() }
        "BRAIN".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.WON, engine.submitGuess())
        assertTrue(engine.isWon)
        assertTrue(engine.isGameOver)
        assertTrue(engine.score > 0L)
        assertEquals(SubmitResult.GAME_OVER, engine.submitGuess())

        // Restart and lose after maxAttempts
        engine.restart(fixedTarget = "HOUSE")
        assertFalse(engine.isGameOver)
        assertEquals(0, engine.guesses.size)
        assertEquals(0L, engine.score)
        assertTrue(engine.keyboardStatuses.isEmpty())

        repeat(4) {
            "CRANE".forEach { engine.addLetter(it) }
            assertEquals(SubmitResult.ACCEPTED, engine.submitGuess())
        }
        "CRANE".forEach { engine.addLetter(it) }
        assertEquals(SubmitResult.LOST, engine.submitGuess())
        assertTrue(engine.isLost)
        assertTrue(engine.isGameOver)
        assertEquals(0L, engine.score)
        assertEquals(0, engine.attemptsRemaining)
    }
}
