package com.tclpro.remote

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

val AppJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/** Persistencia simple: un config.json en el almacenamiento privado de la app. */
class Store(ctx: Context) {
    private val file = File(ctx.filesDir, "config.json")

    fun load(): AppConfig = try {
        if (file.exists()) AppJson.decodeFromString(AppConfig.serializer(), file.readText()) else AppConfig()
    } catch (_: Throwable) {
        AppConfig()
    }

    fun save(c: AppConfig) {
        val tmp = File(file.parentFile, "config.json.tmp")
        tmp.writeText(AppJson.encodeToString(AppConfig.serializer(), c))
        tmp.renameTo(file)
    }
}
