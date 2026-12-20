package com.kevin.icc.core.util

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlin.random.Random

/**
 * Key sent in the Idempotency-Key header of a non-replayable POST (guest, child). A retry with the
 * same key gets the same row back, so a double send never counts a person twice. 32 hex characters
 * fit the server's rule (8 to 64 characters of [A-Za-z0-9_-]).
 */
fun newIdempotencyKey(random: Random = Random.Default): String =
    (1..16).joinToString("") { random.nextInt(256).toString(16).padStart(2, '0') }

/** Current instant as ISO 8601 UTC without fractional seconds, e.g. "2026-12-20T07:00:31Z". */
fun isoNowSeconds(): String = Instant.fromEpochSeconds(Clock.System.now().epochSeconds).toString()
