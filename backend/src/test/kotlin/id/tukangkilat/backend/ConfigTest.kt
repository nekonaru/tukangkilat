package id.tukangkilat.backend

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
            AppConfig.fromEnv(mapOf("DB_PASSWORD" to "test-password"))
        }
    }

    @Test
    fun `local H2 database accepts an empty password`() {
        val config = AppConfig.fromEnv(
            mapOf(
                "DB_URL" to "jdbc:h2:file:./data/test;MODE=PostgreSQL",
                "DB_PASSWORD" to "",
                "JWT_SECRET" to "a-secret-that-is-long-enough-for-tests"
            )
        )
        assertEquals("", config.dbPassword)
        assertEquals("", config.dbUser)
        assertTrue(config.h2InMemory)
    }

    @Test
    fun `demo seeding is disabled by default`() {
        val config = AppConfig.fromEnv(
            mapOf(
                "DB_PASSWORD" to "test-password",
                "JWT_SECRET" to "a-secret-that-is-long-enough-for-tests"
            )
        )
        assertFalse(config.seedDemoData)
    }
}
