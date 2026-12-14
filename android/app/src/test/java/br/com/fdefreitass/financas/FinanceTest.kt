package br.com.fdefreitass.financas
import org.junit.Test
import org.junit.Assert.*
import java.time.YearMonth
class FinanceTest{
 @Test fun cents(){assertEquals(5090L,parseCents("50,90"));assertEquals(1L,parseCents("0,01"));assertTrue(runCatching{parseCents("1,001")}.isFailure)}
 @Test fun month(){assertEquals("2026-12-01" to "2027-01-01",monthBounds(YearMonth.of(2026,12)))}
 @Test fun projected(){val entries=listOf(Entry("1","income","Salário","Salário",1000,"2026-12-01","settled",null),Entry("2","expense","Luz","Moradia",300,"2026-12-01","planned",null));assertEquals(700L,result(entries));assertEquals(1000L,result(entries,true))}

 @Test fun seriesPreviewValidation(){assertTrue(runCatching{seriesPreview(SeriesDraft(amount="0,01",count="3"))}.isFailure);assertTrue(runCatching{seriesPreview(SeriesDraft(amount="10",count="61"))}.isFailure);assertTrue(seriesPreview(SeriesDraft(amount="100",count="3")).contains("×"))}
}
