package com.kevin.icc.core.util

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Key sent in the Idempotency-Key header of a non-replayable POST (guest, child). A retry with the
 * same key gets the same row back, so a double send never counts a person twice. 32 hex characters
 * fit the server's rule (8 to 64 characters of [A-Za-z0-9_-]).
 */
fun newIdempotencyKey(random: Random = Random.Default): String =
    (1..16).joinToString("") { random.nextInt(256).toString(16).padStart(2, '0') }

/** Current instant as ISO 8601 UTC without fractional seconds, e.g. "2026-12-20T07:00:31Z". */
@OptIn(ExperimentalTime::class)
fun isoNowSeconds(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.UTC)
    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${now.year.toString().padStart(4, '0')}-${two(now.monthNumber)}-${two(now.dayOfMonth)}" +
        "T${two(now.hour)}:${two(now.minute)}:${two(now.second)}Z"
}
