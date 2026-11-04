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

    fun load(): AppConfig {
        if (!file.exists()) return AppConfig()
        return try {
            migrate(AppJson.decodeFromString(AppConfig.serializer(), file.readText()))
        } catch (_: Throwable) {
            // No sobrescribir una config ilegible: se aparta para poder recuperarla a mano.
            try { file.renameTo(File(file.parentFile, "config.json.bad")) } catch (_: Throwable) {}
            AppConfig()
        }
    }

    /** v1 guardaba emojis; los convierte al id de icono más cercano y limpia el campo. */
    private fun migrate(c: AppConfig) = c.copy(
        buttons = c.buttons.map { b ->
            if (b.emoji.isNotBlank()) b.copy(icon = IconRegistry.migrate(b.emoji), emoji = "") else b
        },
    )

    @Synchronized
    fun save(c: AppConfig) {
        val af = android.util.AtomicFile(file)
        val out = af.startWrite()
        try {
            out.write(AppJson.encodeToString(AppConfig.serializer(), c).toByteArray())
            af.finishWrite(out)
        } catch (e: Throwable) {
            af.failWrite(out)
            throw e
        }
    }
}
