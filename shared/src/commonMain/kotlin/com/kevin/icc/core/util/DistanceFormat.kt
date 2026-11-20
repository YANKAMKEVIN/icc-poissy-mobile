package com.kevin.icc.core.util

/** Distance the French way: "850 m" under a kilometre, then "1,2 km" (one decimal, none when round). */
fun formatDistanceFr(meters: Int): String {
    if (meters < 1000) return "${meters.coerceAtLeast(0)} m"
    val tenths = (meters + 50) / 100
    return if (tenths % 10 == 0) "${tenths / 10} km" else "${tenths / 10},${tenths % 10} km"
}

/** Time left before arrival: "< 1 min" under a minute, otherwise whole minutes ("7 min"). */
fun formatEtaFr(seconds: Int): String = if (seconds < 60) "< 1 min" else "${seconds / 60} min"
