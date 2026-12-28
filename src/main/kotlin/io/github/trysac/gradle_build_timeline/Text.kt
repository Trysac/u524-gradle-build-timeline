package io.github.trysac.gradle_build_timeline

private const val CLIP_CHARS = 100

/** Escapes [text] so it is safe inside HTML text and attribute values. */
internal fun escapeHtml(text: String): String =
    buildString {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }

/** Shortens [text] to at most 100 characters for use inside an error message. */
internal fun clip(text: String): String = text.take(CLIP_CHARS)
