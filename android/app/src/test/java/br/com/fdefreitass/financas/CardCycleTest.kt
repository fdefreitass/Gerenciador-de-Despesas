package br.com.fdefreitass.financas
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test
class CardCycleTest {
 @Test fun cutoffAndYear(){assertEquals(LocalDate.parse("2027-01-05"),cardDue(LocalDate.parse("2026-12-19"),20,5));assertEquals(LocalDate.parse("2027-02-05"),cardDue(LocalDate.parse("2026-12-20"),20,5))}
 @Test fun shortMonths(){assertEquals(LocalDate.parse("2026-02-28"),cardDue(LocalDate.parse("2026-02-19"),20,31));assertEquals(LocalDate.parse("2026-03-31"),cardDue(LocalDate.parse("2026-02-19"),20,31,1));assertEquals(LocalDate.parse("2028-02-29"),cardDue(LocalDate.parse("2028-02-19"),20,31))}
}
