package com.gamey.offline.games.word.wordguess

import com.gamey.offline.registry.DifficultyTier
import kotlin.random.Random

enum class LetterStatus(val priority: Int) {
    UNKNOWN(0),
    ABSENT(1),
    PRESENT(2),
    CORRECT(3)
}

data class EvaluatedLetter(
    val char: Char,
    val status: LetterStatus
)

data class GuessRow(
    val word: String,
    val results: List<EvaluatedLetter>
)

enum class SubmitResult {
    ACCEPTED,
    WON,
    LOST,
    TOO_SHORT,
    INVALID_WORD,
    GAME_OVER
}

data class WordGuessConfig(
    val wordLength: Int = 5,
    val maxAttempts: Int
)

class WordGuessEngine(
    val difficulty: DifficultyTier,
    seed: Long = System.currentTimeMillis(),
    fixedTarget: String? = null
) {
    val config: WordGuessConfig = configFor(difficulty)

    private var random = Random(seed)

    var targetWord: String = selectTarget(fixedTarget)
        private set

    var currentInput: String = ""
        private set

    private val _guesses = mutableListOf<GuessRow>()
    val guesses: List<GuessRow> get() = _guesses

    private val _keyboardStatuses = mutableMapOf<Char, LetterStatus>()
    val keyboardStatuses: Map<Char, LetterStatus> get() = _keyboardStatuses

    var isWon: Boolean = false
        private set

    var isLost: Boolean = false
        private set

    val isGameOver: Boolean
        get() = isWon || isLost

    var score: Long = 0L
        private set

    val attemptsRemaining: Int
        get() = (config.maxAttempts - _guesses.size).coerceAtLeast(0)

    fun restart(
        newSeed: Long = System.currentTimeMillis(),
        fixedTarget: String? = null
    ) {
        random = Random(newSeed)
        targetWord = selectTarget(fixedTarget)
        currentInput = ""
        _guesses.clear()
        _keyboardStatuses.clear()
        isWon = false
        isLost = false
        score = 0L
    }

    private fun selectTarget(fixedTarget: String?): String {
        if (fixedTarget != null) {
            val upper = fixedTarget.uppercase()
            require(upper.length == config.wordLength && upper.all { it in 'A'..'Z' }) {
                "Fixed target must be ${config.wordLength} A-Z letters, got '$fixedTarget'"
            }
            return upper
        }
        val pool = targetPoolFor(difficulty)
        return pool[random.nextInt(pool.size)]
    }

    fun addLetter(ch: Char): Boolean {
        if (isGameOver) return false
        val upper = ch.uppercaseChar()
        if (upper !in 'A'..'Z') return false
        if (currentInput.length >= config.wordLength) return false
        currentInput += upper
        return true
    }

    fun deleteLetter(): Boolean {
        if (isGameOver || currentInput.isEmpty()) return false
        currentInput = currentInput.dropLast(1)
        return true
    }

    fun submitGuess(): SubmitResult {
        if (isGameOver) return SubmitResult.GAME_OVER
        if (currentInput.length < config.wordLength) return SubmitResult.TOO_SHORT

        val word = currentInput.uppercase()
        if (word !in VALID_GUESSES && word != targetWord) {
            return SubmitResult.INVALID_WORD
        }

        val evaluated = evaluateGuess(word, targetWord)
        _guesses.add(GuessRow(word = word, results = evaluated))
        currentInput = ""

        for (letter in evaluated) {
            val previous = _keyboardStatuses[letter.char] ?: LetterStatus.UNKNOWN
            if (letter.status.priority > previous.priority) {
                _keyboardStatuses[letter.char] = letter.status
            }
        }

        return when {
            word == targetWord -> {
                isWon = true
                val difficultyBonus = when (difficulty) {
                    DifficultyTier.EASY -> 0L
                    DifficultyTier.MEDIUM -> 75L
                    else -> 150L
                }
                score = (config.maxAttempts - _guesses.size + 1) * 100L + difficultyBonus
                SubmitResult.WON
            }
            _guesses.size >= config.maxAttempts -> {
                isLost = true
                score = 0L
                SubmitResult.LOST
            }
            else -> SubmitResult.ACCEPTED
        }
    }

    companion object {
        const val WORD_LENGTH = 5

        fun configFor(difficulty: DifficultyTier): WordGuessConfig {
            return when (difficulty) {
                DifficultyTier.EASY -> WordGuessConfig(wordLength = WORD_LENGTH, maxAttempts = 6)
                DifficultyTier.MEDIUM -> WordGuessConfig(wordLength = WORD_LENGTH, maxAttempts = 6)
                DifficultyTier.HARD,
                DifficultyTier.EXTRA_HARD,
                DifficultyTier.ULTRA_HARD -> WordGuessConfig(wordLength = WORD_LENGTH, maxAttempts = 5)
            }
        }

        /**
         * Exact two-pass duplicate-letter-safe evaluation algorithm:
         * Pass 1 marks exact matches (`CORRECT`) and counts remaining target letters.
         * Pass 2 marks `PRESENT` only while remaining target letter count > 0, else `ABSENT`.
         */
        fun evaluateGuess(guess: String, target: String): List<EvaluatedLetter> {
            val g = guess.uppercase()
            val t = target.uppercase()
            require(g.length == t.length) {
                "Guess length (${g.length}) must match target length (${t.length})"
            }

            val statuses = Array(g.length) { LetterStatus.ABSENT }
            val remaining = mutableMapOf<Char, Int>()

            // Pass 1: exact matches first
            for (i in g.indices) {
                if (g[i] == t[i]) {
                    statuses[i] = LetterStatus.CORRECT
                } else {
                    remaining[t[i]] = (remaining[t[i]] ?: 0) + 1
                }
            }

            // Pass 2: present vs absent using remaining counts
            for (i in g.indices) {
                if (statuses[i] == LetterStatus.CORRECT) continue
                val count = remaining[g[i]] ?: 0
                if (count > 0) {
                    statuses[i] = LetterStatus.PRESENT
                    remaining[g[i]] = count - 1
                }
            }

            return g.indices.map { i -> EvaluatedLetter(g[i], statuses[i]) }
        }

        fun targetPoolFor(difficulty: DifficultyTier): List<String> {
            return when (difficulty) {
                DifficultyTier.EASY -> EASY_WORDS
                DifficultyTier.MEDIUM -> EASY_WORDS + MEDIUM_WORDS
                DifficultyTier.HARD,
                DifficultyTier.EXTRA_HARD,
                DifficultyTier.ULTRA_HARD -> MEDIUM_WORDS + HARD_WORDS
            }
        }

        val EASY_WORDS: List<String> = listOf(
            "ABOUT", "ABOVE", "ACTOR", "ADULT", "AFTER", "AGAIN", "AGENT", "AGREE", "AHEAD", "ALARM",
            "ALLOW", "ALONE", "ALONG", "ANGEL", "ANGRY", "APPLE", "ARENA", "ARROW", "ASIDE", "AUDIO",
            "AWAKE", "AWARD", "AWARE", "BEACH", "BEGIN", "BEING", "BELOW", "BENCH", "BERRY", "BIRTH",
            "BLACK", "BLADE", "BLAME", "BLANK", "BLAST", "BLEND", "BLIND", "BLOCK", "BLOOD", "BOARD",
            "BOOST", "BRAIN", "BRAND", "BRAVE", "BREAD", "BREAK", "BRICK", "BRIEF", "BRING", "BROAD",
            "BROWN", "BRUSH", "BUILD", "BUYER", "CABIN", "CABLE", "CANDY", "CARRY", "CATCH", "CAUSE",
            "CHAIN", "CHAIR", "CHALK", "CHARM", "CHART", "CHASE", "CHEAP", "CHECK", "CHESS", "CHEST",
            "CHIEF", "CHILD", "CHINA", "CHORD", "CIVIL", "CLAIM", "CLASS", "CLEAN", "CLEAR", "CLIMB",
            "CLOCK", "CLOSE", "CLOUD", "CLOWN", "COACH", "COAST", "COLOR", "CORAL", "COUCH", "COUNT",
            "COURT", "COVER", "CRAFT", "CRANE", "CRASH", "CRAZY", "CREAM", "CRIME", "CROSS", "CROWD",
            "CROWN", "CURVE", "CYCLE", "DAILY", "DANCE", "DEPTH", "DIARY", "DIRTY", "DOUBT", "DRAFT",
            "DRAIN", "DRAMA", "DREAM", "DRESS", "DRILL", "DRINK", "DRIVE", "EAGLE", "EARLY", "EARTH",
            "EIGHT", "EMPTY", "ENEMY", "ENJOY", "ENTER", "EQUAL", "ERROR", "EVENT", "EVERY", "EXACT",
            "EXTRA", "FAITH", "FALSE", "FAULT", "FEAST", "FIELD", "FIFTH", "FIGHT", "FINAL", "FIRST",
            "FLAME", "FLASH", "FLEET", "FLOOR", "FLOUR", "FOCUS", "FORCE", "FRAME", "FRANK", "FRESH",
            "FRONT", "FROST", "FRUIT", "FUNNY", "GHOST", "GIANT", "GIVEN", "GLASS", "GLOBE", "GLOVE",
            "GRACE", "GRADE", "GRAIN", "GRAND", "GRANT", "GRAPE", "GRAPH", "GRASP", "GRASS", "GREAT",
            "GREEN", "GREET", "GROUP", "GUARD", "GUESS", "GUEST", "GUIDE", "HABIT", "HAPPY", "HEART",
            "HEAVY", "HELLO", "HONEY", "HORSE", "HOTEL", "HOUSE", "HUMAN", "HUMOR", "HURRY", "IDEAL"
        ).distinct()

        val MEDIUM_WORDS: List<String> = listOf(
            "ABBEY", "ABIDE", "ACORN", "ADAPT", "ADMIT", "ADOPT", "AFFIX", "AGILE", "AISLE", "ALGAE",
            "ALIBI", "ALIEN", "ALIGN", "ALLOY", "ALOFT", "ALTAR", "AMBER", "AMEND", "AMONG", "AMPLE",
            "AMUSE", "ANGER", "ANGLE", "ANKLE", "ANNEX", "ANNOY", "ANVIL", "AORTA", "APRON", "ARBOR",
            "ARGUE", "ARISE", "ARMOR", "AROMA", "ARRAY", "ARROW", "ARSON", "ASSET", "ATLAS", "ATTIC",
            "AUDIT", "AVOID", "AWAIT", "AZURE", "BACON", "BADGE", "BAGEL", "BAKER", "BANJO", "BARGE",
            "BARON", "BASIC", "BASIL", "BASIN", "BATCH", "BATON", "BAYOU", "BEARD", "BEAST", "BEVEL",
            "BIBLE", "BINGE", "BIOME", "BIRCH", "BISON", "BLAZE", "BLEAK", "BLIMP", "BLINK", "BLISS",
            "BLOAT", "BLUFF", "BLUNT", "BLURT", "BLUSH", "BONUS", "BOOTH", "BOUND", "BRACE", "BRAID",
            "BRASS", "BRAWN", "BRIDE", "BRINE", "BRINK", "BRISK", "BROIL", "BROKE", "BROOK", "BROOM",
            "BRUTE", "BUDDY", "BUDGE", "BUGGY", "BUGLE", "BUILT", "BUMPY", "BUNCH", "BURST", "CADDY",
            "CAMEL", "CANAL", "CANOE", "CANON", "CARGO", "CARVE", "CASTE", "CEDAR", "CELLO", "CHAFE",
            "CHAOS", "CHARD", "CHASM", "CHEEP", "CHEER", "CHICK", "CHIDE", "CHILI", "CHILL", "CHIME",
            "CHIRP", "CHIVE", "CHOIR", "CHOKE", "CHOMP", "CHORE", "CHURN", "CIDER", "CIGAR", "CINCH",
            "CIVIC", "CLAMP", "CLANG", "CLASH", "CLASP", "CLAWN", "CLEAT", "CLEFT", "CLERK", "CLICK"
        ).filter { it != "CLAWN" }.distinct()

        val HARD_WORDS: List<String> = listOf(
            "ABYSS", "ACRID", "AFFIX", "AGLOW", "AGONY", "ALOOF", "AMASS", "AMISS", "APHID", "AROMA",
            "ASKEW", "ATOLL", "AUNTS", "AXIAL", "AXIOM", "BANAL", "BARDIC", "BELCH", "BERTH", "BLIGHT",
            "BLURB", "BOUGH", "BRACT", "BRAZE", "BRUNT", "CAIRN", "CALYX", "CAMEO", "CARAT", "CAVIL",
            "CHAFE", "CHURL", "CLOVE", "COVEN", "COYLY", "CRASS", "CRONY", "CROON", "CRUMB", "CRYPT",
            "CUMIN", "CUPID", "CURIO", "CYNIC", "DAISY", "DANDY", "DAUNT", "DECAY", "DECOY", "DEIGN",
            "DELTA", "DELVE", "DEPOT", "DERBY", "DIRGE", "DIZZY", "DOGGY", "DROLL", "DROOL", "DRUID",
            "DUMPY", "DUSKY", "DWELT", "EBBED", "EERIE", "EGRET", "ELEGY", "ELIDE", "EMBER", "EMCEE",
            "ENACT", "EPOCH", "EPOXY", "EQUIP", "ERODE", "ETHIC", "ETHOS", "EVADE", "EVOKE", "EXALT",
            "EXERT", "EXILE", "EXULT", "FABLE", "FACET", "FEIGN", "FERAL", "FERRY", "FETCH", "FETID",
            "FIEND", "FIERY", "FJORD", "FLAIR", "FLASK", "FLORA", "FLUKE", "FLUNG", "FLUTE", "FOLLY",
            "FORAY", "FORGE", "FORTE", "FOYER", "FRAIL", "FRAUD", "FRISK", "FROND", "FROTH", "FUNGI",
            "FUROR", "FUZZY", "GAFFE", "GAMUT", "GAUZE", "GAVEL", "GAZER", "GECKO", "GENRE", "GHOUL",
            "GIMPY", "GLAZE", "GLEAM", "GLINT", "GLOAT", "GLYPH", "GNARL", "GNASH", "GORGE", "GOUGE",
            "GRATE", "GRAZE", "GRIEF", "GRIME", "GRIMY", "GROAN", "GROIN", "GROOM", "GROUT", "GRUFF",
            "GUAVA", "GUILE", "GUISE", "GULCH", "GULLY", "GUMMY", "GUSTO", "GYPSY"
        ).filter { it.length == WORD_LENGTH && it.all { ch -> ch in 'A'..'Z' } }.distinct()

        // Extra widely-used valid guesses (starters, everyday words, duplicate-letter test words)
        private val EXTRA_VALID_GUESSES: List<String> = listOf(
            "ADIEU", "ALLOT", "ALLEY", "ALLOW", "AMPLE", "ANGER", "ANGLE", "APART", "APPLIED", "AREAS",
            "ARISE", "ARRAY", "ASIDE", "AUDIO", "AWAIT", "BELLE", "BOOKS", "CATER", "CRATE", "CARTE",
            "DEALT", "DOING", "DOZEN", "ERASE", "FOUND", "GAMES", "GIVES", "GOING", "GOODS", "GRAVY",
            "HELLO", "IMAGE", "INDEX", "INNER", "INPUT", "IRATE", "ISSUE", "ITEMS", "JOINT", "JUDGE",
            "JUICE", "KNIFE", "KNOCK", "KNOWN", "LABEL", "LARGE", "LASER", "LATER", "LAUGH", "LAYER",
            "LEARN", "LEAST", "LEAVE", "LEGAL", "LEMON", "LEVEL", "LIGHT", "LIMIT", "LINKS", "LISTS",
            "LIVES", "LOCAL", "LOGIC", "LOOSE", "LOVER", "LOWER", "LUCKY", "LUNCH", "MAGIC", "MAJOR",
            "MAKER", "MARCH", "MATCH", "MAYBE", "MEDIA", "METAL", "METER", "MIGHT", "MINOR", "MINUS",
            "MODEL", "MONEY", "MONTH", "MORAL", "MOTOR", "MOUNT", "MOUSE", "MOUTH", "MOVIE", "MUSIC",
            "NERVE", "NEVER", "NEWLY", "NIGHT", "NOISE", "NORTH", "NOTED", "NOVEL", "NURSE", "OCCUR",
            "OCEAN", "OFFER", "OFTEN", "ORDER", "OTHER", "OUGHT", "OUTER", "OWNER", "PAINT", "PANEL",
            "PAPER", "PARTY", "PATCH", "PAUSE", "PEACE", "PENNY", "PHASE", "PHONE", "PHOTO", "PIANO",
            "PIECE", "PILOT", "PITCH", "PLACE", "PLAIN", "PLANE", "PLANT", "PLATE", "POINT", "POUND",
            "POWER", "PRESS", "PRICE", "PRIDE", "PRIME", "PRINT", "PRIOR", "PRIZE", "PROOF", "PROUD",
            "PROVE", "QUEEN", "QUICK", "QUIET", "QUITE", "RADIO", "RAISE", "RANGE", "RAPID", "RATIO",
            "REACH", "READY", "REFER", "RELAX", "REPLY", "RIGHT", "RIVAL", "RIVER", "ROATE", "ROBOT",
            "ROMAN", "ROUGH", "ROUND", "ROUTE", "ROYAL", "RURAL", "SCALE", "SCENE", "SCOPE", "SCORE",
            "SENSE", "SERVE", "SEVEN", "SHADE", "SHAKE", "SHALL", "SHAPE", "SHARE", "SHARP", "SHEET",
            "SHELF", "SHELL", "SHIFT", "SHINE", "SHIRT", "SHOCK", "SHOOT", "SHORT", "SHOUT", "SHOWN",
            "SIGHT", "SILLY", "SIMILAR", "SINCE", "SKILL", "SLATE", "SLEEP", "SLICE", "SLIDE", "SMALL",
            "SMART", "SMILE", "SMOKE", "SNAKE", "SOARE", "SOLID", "SOLVE", "SORRY", "SOUND", "SOUTH",
            "SPACE", "SPARE", "SPEAK", "SPEED", "SPELL", "SPEND", "SPICE", "SPLIT", "SPOON", "SPORT",
            "SPRAY", "STAFF", "STAGE", "STAIR", "STAKE", "STAND", "STARE", "START", "STATE", "STEAM",
            "STEEL", "STEEP", "STICK", "STILL", "STOCK", "STONE", "STORE", "STORM", "STORY", "STOVE",
            "STRAP", "STRIP", "STUCK", "STUDY", "STUFF", "STYLE", "SUGAR", "SUITE", "SUPER", "SWEET",
            "TABLE", "TASTE", "TEACH", "TEETH", "TENSE", "THANK", "THEFT", "THEIR", "THEME", "THERE",
            "THESE", "THICK", "THING", "THINK", "THIRD", "THOSE", "THREE", "THROW", "THUMB", "TIGHT",
            "TIMER", "TITLE", "TODAY", "TOKEN", "TOPIC", "TOTAL", "TOUCH", "TOUGH", "TOWER", "TRACE",
            "TRACK", "TRADE", "TRAIL", "TRAIN", "TREAT", "TREND", "TRIAL", "TRIBE", "TRICK", "TRUCK",
            "TRULY", "TRUST", "TRUTH", "TWICE", "UNCLE", "UNDER", "UNION", "UNITY", "UNTIL", "UPPER",
            "UPSET", "URBAN", "USAGE", "USUAL", "VALID", "VALUE", "VIDEO", "VIRUS", "VISIT", "VITAL",
            "VOICE", "WASTE", "WATCH", "WATER", "WEARY", "WHEEL", "WHERE", "WHICH", "WHILE", "WHITE",
            "WHOLE", "WHOSE", "WOMAN", "WORLD", "WORRY", "WORSE", "WORST", "WORTH", "WOULD", "WOUND",
            "WRITE", "WRONG", "YIELD", "YOUNG", "YOUTH", "ZEBRA"
        ).filter { it.length == WORD_LENGTH && it.all { ch -> ch in 'A'..'Z' } }

        val VALID_GUESSES: Set<String> = buildSet {
            addAll(EASY_WORDS)
            addAll(MEDIUM_WORDS)
            addAll(HARD_WORDS)
            addAll(EXTRA_VALID_GUESSES)
        }
    }
}
