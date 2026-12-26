package nl.giejay.android.tv.immich.api.service

import nl.giejay.android.tv.immich.api.serializer.ApiJson
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceConfigTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/auth/$name")) {
            "Missing test fixture fixtures/auth/$name"
        }.bufferedReader().use { it.readText() }

    @Test
    fun parsesPayloadWithKeyId() {
        val parsed = ApiJson.decodeFromString<DeviceConfigResponse>(fixture("device-config-with-key-id.json"))

        assertEquals("SUCCESS", parsed.status)
        assertEquals("https://immich.example.com", parsed.configuration.host)
        assertEquals("test-secret-key", parsed.configuration.apiKey)
        assertEquals("3c71f194-99c6-453d-9b5f-d70090d5e43a", parsed.configuration.keyId)
    }

    @Test
    fun parsesLegacyPayloadWithoutKeyIdToEmptyKeyId() {
        val parsed = ApiJson.decodeFromString<DeviceConfigResponse>(fixture("device-config-without-key-id.json"))

        assertEquals("https://immich.example.com", parsed.configuration.host)
        assertEquals("test-secret-key", parsed.configuration.apiKey)
        assertEquals("", parsed.configuration.keyId)
    }

    @Test
    fun parsesExplicitNullKeyIdToEmptyKeyId() {
        val json = """
            {"status":"SUCCESS","configuration":{
             "host":"https://immich.example.com","apiKey":"k","keyId":null}}
        """.trimIndent()

        val parsed = ApiJson.decodeFromString<DeviceConfigResponse>(json)

        assertEquals("", parsed.configuration.keyId)
    }

    @Test
    fun parsesPayloadWithUnknownFutureField() {
        val json = """
            {"status":"SUCCESS","configuration":{
             "host":"https://immich.example.com","apiKey":"k","keyId":"id-1","future":true}}
        """.trimIndent()

        val parsed = ApiJson.decodeFromString<DeviceConfigResponse>(json)

        assertEquals("id-1", parsed.configuration.keyId)
    }
}
