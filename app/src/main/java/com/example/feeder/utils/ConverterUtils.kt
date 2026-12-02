package com.example.feeder.utils

import com.example.feeder.service.remote.RetrofitClient
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object ConverterUtils {

    private val DISPLAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")

    fun dateTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            LocalDateTime.parse(raw).format(DISPLAY_FORMAT)
        } catch (e: Exception) {
            raw
        }
    }

    fun imageUrl(imageUrl: String?): String? {
        if (imageUrl.isNullOrEmpty()) return null
        return if (imageUrl.startsWith("http")) imageUrl
        else RetrofitClient.BASE_URL.removeSuffix("/") + "/" + imageUrl.removePrefix("/")
    }
}
