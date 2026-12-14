package br.com.fdefreitass.financas
import org.junit.Test
import org.junit.Assert.*
class AccountPositionTest{
 @Test fun signedOpeningAmounts(){assertEquals(0L,signedCents("0,00"));assertEquals(-12345L,signedCents("-123,45"));assertEquals(1200L,signedCents("+12"));assertTrue(runCatching{signedCents("x")}.isFailure)}
}
