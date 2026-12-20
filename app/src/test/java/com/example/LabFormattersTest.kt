package com.example

import com.example.data.LabFormatters
import com.example.data.LabOrder
import com.example.data.OrderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabFormattersTest {
    @Test
    fun parseCurrencyHandlesBrazilianAndDotDecimalInputs() {
        assertEquals(15050L, LabFormatters.parseCurrencyToCents("150,50"))
        assertEquals(125050L, LabFormatters.parseCurrencyToCents("1.250,50"))
        assertEquals(15050L, LabFormatters.parseCurrencyToCents("150.50"))
        assertEquals(125000L, LabFormatters.parseCurrencyToCents("1.250"))
        assertEquals(0L, LabFormatters.parseCurrencyToCents(""))
        assertEquals(6900L, LabFormatters.parseCurrencyToCents("R$ 69,00"))
        assertNull(LabFormatters.parseCurrencyToCents("-10,00"))
        assertNull(LabFormatters.parseCurrencyToCents("abc"))
    }

    @Test
    fun formatHelpersMatchReferenceStyle() {
        assertEquals("00100-1", LabFormatters.formatFicha(100))
        assertEquals("05h(s)54", LabFormatters.formatHoursMinutes(354))
        assertEquals("00h(s)00", LabFormatters.formatHoursMinutes(0))
        assertEquals("20/12/2026", LabFormatters.isoToDisplayDate("2026-12-20"))
        assertEquals("20/12", LabFormatters.isoToShortDate("2026-12-20"))
    }

    @Test
    fun overdueCheckIgnoresCompletedAndFaturadoOrders() {
        val openLate = LabOrder(status = OrderStatus.ABERTO.name, dueDateIso = "2026-12-10")
        val billedLate = LabOrder(status = OrderStatus.FATURADO.name, dueDateIso = "2026-12-10")
        val doneLate = LabOrder(status = OrderStatus.CONCLUIDO.name, dueDateIso = "2026-12-10")
        assertTrue(openLate.isOverdue("2026-12-20"))
        assertFalse(billedLate.isOverdue("2026-12-20"))
        assertFalse(doneLate.isOverdue("2026-12-20"))
    }

    @Test
    fun weekStartIsSundayAndGeneratesSevenDays() {
        val start = LabFormatters.currentWeekStartIso("2026-12-23") // Wednesday
        assertEquals("2026-12-20", start) // Sunday
        val days = LabFormatters.weekDaysIso(start)
        assertEquals(7, days.size)
        assertEquals("2026-12-26", days.last()) // Saturday
    }
}
