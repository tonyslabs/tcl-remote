package com.tclpro.remote

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class SerializationTest {
    private val cases: List<Pair<TvAction, String>> = listOf(
        KeyAct(23, long = true, repeat = 3) to """{"type":"key","code":23,"long":true,"repeat":3}""",
        TextAct("Hola \"TV\"; &") to """{"type":"text","text":"Hola \"TV\"; &"}""",
        AppAct("com.tcl.tv") to """{"type":"app","pkg":"com.tcl.tv"}""",
        ShellAct("echo 'hola'; echo ok") to """{"type":"shell","cmd":"echo 'hola'; echo ok"}""",
        UrlAct("https://example.com/?a=1&b=2") to """{"type":"url","url":"https://example.com/?a=1&b=2"}""",
        DelayAct(1200) to """{"type":"delay","ms":1200}""",
        WaitAppAct("com.tcl.tv", 15000) to """{"type":"wait_app","pkg":"com.tcl.tv","timeoutMs":15000}""",
        VolumeToAct(22) to """{"type":"volume_to","percent":22}""",
        SleepTimerAct(30) to """{"type":"sleep_timer","minutes":30}""",
    )

    @Test fun allActionTypesEncodeWithStableDiscriminatorsAndDecodeIndependentJson() {
        for ((action, json) in cases) {
            val encoded = AppJson.encodeToString(TvAction.serializer(), action)
            assertEquals(AppJson.parseToJsonElement(json), AppJson.parseToJsonElement(encoded))
            assertEquals(action, AppJson.decodeFromString(TvAction.serializer(), json))
            assertEquals(action, AppJson.decodeFromString(TvAction.serializer(), encoded))
        }
    }

    @Test fun defaultActionFieldsAreDecodedAndEncoded() {
        assertEquals(KeyAct(3), AppJson.decodeFromString(TvAction.serializer(), """{"type":"key","code":3}"""))
        assertEquals(WaitAppAct("com.tcl.tv"), AppJson.decodeFromString(TvAction.serializer(),
            """{"type":"wait_app","pkg":"com.tcl.tv"}"""))
        val key = AppJson.parseToJsonElement(AppJson.encodeToString(TvAction.serializer(), KeyAct(3))).jsonObject
        assertEquals("false", key.getValue("long").jsonPrimitive.content)
        assertEquals("1", key.getValue("repeat").jsonPrimitive.content)
    }

    @Test fun customButtonRoundTripsAllFieldsAndPolymorphicActions() {
        val button = CustomButton(id = "fixed-id", label = "Mi botón 🎬", icon = "movie", emoji = "🎬",
            color = 0xFF5A1A22, page = "Macros", actions = cases.map { it.first })
        val encoded = AppJson.encodeToString(CustomButton.serializer(), button)
        assertEquals(button, AppJson.decodeFromString(CustomButton.serializer(), encoded))
        val config = AppConfig(buttons = listOf(button))
        assertEquals(config, AppJson.decodeFromString(AppConfig.serializer(),
            AppJson.encodeToString(AppConfig.serializer(), config)))
    }

    @Test fun legacyEmojiWithoutIconAndUnknownFieldsDecode() {
        // emoji sigue siendo un campo conocido: el campo extra prueba ignoreUnknownKeys.
        val json = """{"id":"legacy","label":"Cine","emoji":"🎬","oldFlag":true,
            "actions":[{"type":"key","code":3,"oldActionField":"ignored"}]}"""
        val button = AppJson.decodeFromString(CustomButton.serializer(), json)
        assertEquals("legacy", button.id)
        assertEquals("Cine", button.label)
        assertEquals("🎬", button.emoji)
        assertEquals("star", button.icon)
        assertEquals("General", button.page)
        assertEquals(0xFF3A3150L, button.color)
        assertEquals(listOf(KeyAct(3)), button.actions)
    }
}
