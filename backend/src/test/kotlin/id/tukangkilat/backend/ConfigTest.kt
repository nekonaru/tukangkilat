package id.tukangkilat.backend

import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ConfigTest {
    @Test
    fun `fromEnv requires database password`() {
        assertFailsWith<IllegalStateException> {
            AppConfig.fromEnv(mapOf("JWT_SECRET" to "a-secret-that-is-long-enough-for-tests"))
        }
    }

    @Test
    fun `fromEnv requires JWT secret`() {
        assertFailsWith<IllegalStateException> {
            AppConfig.fromEnv(mapOf("DB_PASSWORD" to ""))
        }
    }

    @Test
    fun `demo seeding is disabled by default`() {
        val config = AppConfig.fromEnv(
            mapOf(
                "DB_PASSWORD" to "",
                "JWT_SECRET" to "a-secret-that-is-long-enough-for-tests"
            )
        )
        assertFalse(config.seedDemoData)
    }
}
