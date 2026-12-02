package nl.giejay.android.tv.immich.api.model

import nl.giejay.android.tv.immich.api.serializer.ApiJson
import org.junit.Assert.assertEquals
import org.junit.Test

class ImmichErrorResponseTest {

    @Test
    fun `parses string message without throwing`() {
        val json = """{"message": "Invalid API key", "statusCode": 403}"""
        val parsed = ApiJson.decodeFromString<ImmichErrorResponse>(json)
        assertEquals("Invalid API key", parsed.message?.toDisplayMessage())
    }

    @Test
    fun `parses array message without throwing`() {
        val json = """{
            "message": "Validation failed",
            "errors": [
                { "code": "invalid_format", "path": ["ids", 0], "message": "Invalid UUID" }
            ]
        }"""
        val parsed = ApiJson.decodeFromString<ImmichErrorResponse>(json)
        assertEquals("Validation failed", parsed.message?.toDisplayMessage())
        assertEquals("Invalid UUID", parsed.errors?.first()?.message?.toDisplayMessage())
    }

    @Test
    fun `missing fields never throw`() {
        val json = """{}"""
        val parsed = ApiJson.decodeFromString<ImmichErrorResponse>(json)
        assertEquals("Unknown error", parsed.message?.toDisplayMessage() ?: "Unknown error")
    }

    @Test
    fun `malformed json falls back to null when caught`() {
        val json = """not json at all"""
        val result = runCatching { ApiJson.decodeFromString<ImmichErrorResponse>(json) }.getOrNull()
        assertEquals(null, result)
    }
}
