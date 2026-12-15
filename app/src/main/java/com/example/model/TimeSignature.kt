package com.example.model

enum class AccentLevel {
    ACCENT,
    SUB_ACCENT,
    NORMAL,
    MUTED;

    fun next(): AccentLevel = when (this) {
        ACCENT -> SUB_ACCENT
        SUB_ACCENT -> NORMAL
        NORMAL -> MUTED
        MUTED -> ACCENT
    }
}

data class BeatGrouping(
    val label: String,
    val pattern: List<AccentLevel>
)

enum class TimeSignature(
    val label: String,
    val beats: Int,
    val noteValue: Int,
    val groupings: List<BeatGrouping>
) {
    TWO_FOUR(
        label = "2/4",
        beats = 2,
        noteValue = 4,
        groupings = listOf(
            BeatGrouping("2", listOf(AccentLevel.ACCENT, AccentLevel.NORMAL))
        )
    ),
    THREE_FOUR(
        label = "3/4",
        beats = 3,
        noteValue = 4,
        groupings = listOf(
            BeatGrouping("3", listOf(AccentLevel.ACCENT, AccentLevel.NORMAL, AccentLevel.NORMAL))
        )
    ),
    FOUR_FOUR(
        label = "4/4",
        beats = 4,
        noteValue = 4,
        groupings = listOf(
            BeatGrouping(
                "4",
                listOf(AccentLevel.ACCENT, AccentLevel.NORMAL, AccentLevel.SUB_ACCENT, AccentLevel.NORMAL)
            )
        )
    ),
    FIVE_EIGHT(
        label = "5/8",
        beats = 5,
        noteValue = 8,
        groupings = listOf(
            BeatGrouping(
                "3+2",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL
                )
            ),
            BeatGrouping(
                "2+3",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL
                )
            )
        )
    ),
    SIX_EIGHT(
        label = "6/8",
        beats = 6,
        noteValue = 8,
        groupings = listOf(
            BeatGrouping(
                "3+3",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL
                )
            )
        )
    ),
    SEVEN_EIGHT(
        label = "7/8",
        beats = 7,
        noteValue = 8,
        groupings = listOf(
            BeatGrouping(
                "2+2+3",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL
                )
            ),
            BeatGrouping(
                "3+2+2",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL
                )
            ),
            BeatGrouping(
                "2+3+2",
                listOf(
                    AccentLevel.ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL,
                    AccentLevel.NORMAL,
                    AccentLevel.SUB_ACCENT,
                    AccentLevel.NORMAL
                )
            )
        )
    );

    val isCompoundOrOddEighth: Boolean
        get() = noteValue == 8
}

enum class SoundProfile(val displayName: String) {
    WOODBLOCK("Wood"),
    STUDIO_CLICK("Click"),
    DIGITAL("Beep")
}

object TempoConstants {
    const val MIN_BPM = 30
    const val MAX_BPM = 500
    const val DEFAULT_BPM = 120

    fun italianMarking(bpm: Int): String = when {
        bpm < 45 -> "Largo"
        bpm < 60 -> "Larghetto"
        bpm < 72 -> "Adagio"
        bpm < 92 -> "Andante"
        bpm < 112 -> "Moderato"
        bpm < 126 -> "Allegretto"
        bpm < 152 -> "Allegro"
        bpm < 176 -> "Vivace"
        bpm < 208 -> "Presto"
        else -> "Prestissimo"
    }
}
