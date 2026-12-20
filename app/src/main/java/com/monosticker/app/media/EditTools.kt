package com.monosticker.app.media

enum class VideoEffect { NONE, MONO, VIVID }

enum class TextPosition { TOP, BOTTOM }

/** Caption colours; each draws with a border of [border] so it reads on any frame. */
enum class TextColor(val fill: Long, val border: Long) {
    WHITE(0xFFFFFFFF, 0xFF000000),
    BLACK(0xFF000000, 0xFFFFFFFF),
    YELLOW(0xFFFFD60A, 0xFF000000),
    GREEN(0xFF25D366, 0xFF000000),
}

/** Everything the editor can do to the merged clips, besides trimming. */
data class EditTools(
    val speed: Float = 1f,
    val effect: VideoEffect = VideoEffect.NONE,
    /** Clockwise, one of 0, 90, 180, 270. */
    val rotation: Int = 0,
    val flip: Boolean = false,
    val boomerang: Boolean = false,
    val text: String = "",
    val textPosition: TextPosition = TextPosition.BOTTOM,
    val textColor: TextColor = TextColor.WHITE,
) {
    /** Tools applied when merging (rotation and flip are applied per clip). */
    val needsCompose: Boolean
        get() = speed != 1f || effect != VideoEffect.NONE || boomerang || text.isNotBlank()

    /** Output length of [sourceMs] of source video. */
    fun outputMs(sourceMs: Long): Long = (sourceMs / speed).toLong() * (if (boomerang) 2 else 1)

    /** Most source video that still fits in [outputLimitMs] of sticker. */
    fun sourceBudgetMs(outputLimitMs: Long): Long = (outputLimitMs * speed).toLong() / (if (boomerang) 2 else 1)

    companion object {
        val SPEEDS = listOf(0.5f, 1f, 1.5f, 2f)
        const val MAX_TEXT = 28

        /**
         * What a caption can hold: one line of letters, digits and punctuation. Emoji are
         * dropped because the burned-in font has no glyphs for them.
         */
        fun cleanCaption(input: String): String = buildString {
            var i = 0
            while (i < input.length) {
                val cp = input.codePointAt(i)
                val type = Character.getType(cp)
                val keep = cp == ' '.code || (
                    !Character.isISOControl(cp) && !Character.isSupplementaryCodePoint(cp) &&
                        type != Character.OTHER_SYMBOL.toInt() && type != Character.SURROGATE.toInt() &&
                        type != Character.FORMAT.toInt() && type != Character.NON_SPACING_MARK.toInt() &&
                        cp !in 0xFE00..0xFE0F
                    )
                if (keep) appendCodePoint(cp) else if (cp == '\n'.code || cp == '\t'.code) append(' ')
                i += Character.charCount(cp)
            }
        }.take(MAX_TEXT)
    }
}

/** One trimmed clip to merge. [input] is called per FFmpeg command (SAF descriptors are single-use). */
data class ClipSpec(
    val input: () -> String,
    val startMs: Long,
    val durMs: Long,
    val hasAudio: Boolean,
    val hardwareDecoder: String?,
)
