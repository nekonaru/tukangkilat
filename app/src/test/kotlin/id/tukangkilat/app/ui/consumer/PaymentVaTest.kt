package id.tukangkilat.app.ui.consumer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaymentVaTest {

    @Test
    fun `va number uses the bank prefix and the reference digits`() {
        val va = vaNumber("BCA-1234567890", "BCA")
        assertEquals("88081234567890", va)
        assertEquals("8808 1234 5678 90", formatVa(va))
    }

    @Test
    fun `unknown bank falls back to the generic prefix`() {
        assertTrue(vaNumber("XYZ-0001", "XYZ").startsWith("8800"))
    }

    @Test
    fun `short references are padded to ten digits`() {
        val va = vaNumber("BCA-12", "BCA")
        assertEquals(14, va.length)
        assertTrue(va.endsWith("0000000012"))
    }
}
