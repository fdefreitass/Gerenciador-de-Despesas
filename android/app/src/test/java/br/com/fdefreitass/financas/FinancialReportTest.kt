package br.com.fdefreitass.financas
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
class FinancialReportTest{
 @Test fun csvEscaping(){assertEquals("\"'=1+1\"",csvCell("=1+1"));assertEquals("\"a\"\"b\"",csvCell("a\"b"))}
 @Test fun summary(){val start=LocalDate.of(2026,9,1);val r=FinancialReport(start,start.plusMonths(1),start.minusMonths(1),listOf(ProjectionMonth(start,100,125,0,-25,-25,2)),listOf(ReportCategory("Outros",125,0,100)),100,125,0,0,2);assertEquals(-25L,r.result);assertTrue(financialReportCsv(r).contains("1,00;1,25;-0,25;0,00"))}
}
