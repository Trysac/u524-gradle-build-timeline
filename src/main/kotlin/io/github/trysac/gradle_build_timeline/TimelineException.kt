package io.github.trysac.gradle_build_timeline

private const val MAX_MESSAGE = 200

/**
 * Base error of this library; [code] is a stable machine-readable identifier.
 *
 * @property code stable error code such as `invalid_json`, `cycle` or `io_error`
 */
public class TimelineException(
    public val code: String,
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message.take(MAX_MESSAGE), cause)
