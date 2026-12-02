package com.example.feeder.utils

object PhaseUtils {

    fun normalizePhase(input: String?): String {
        return input?.trim()?.uppercase() ?: ""
    }
}
