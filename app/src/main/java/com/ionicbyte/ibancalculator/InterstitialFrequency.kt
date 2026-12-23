package com.ionicbyte.ibancalculator

class InterstitialFrequency {
    private var completed = 0
    private var lastShown: Long? = null

    fun onRestart(now: Long, available: Boolean): Boolean {
        completed++
        val previous = lastShown
        if (!available || completed < 3 || (previous != null && now - previous < 120_000L)) return false
        completed = 0
        lastShown = now
        return true
    }
}
