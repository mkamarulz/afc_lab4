package com.example.data.repository

import android.content.Context
import com.example.domain.StationDirectory

class StationRepository(private val context: Context) {
    val directory: StationDirectory by lazy {
        val json = context.assets.open("stations.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        StationDirectory.fromJsonString(json)
    }
}
