package br.com.fdefreitass.financas
import org.junit.Assert.*
import org.junit.Test
class SettingsTest{
 @Test fun invalidValues(){assertEquals(DevicePrefs(),normalizedPrefs(DevicePrefs(false,99,99)))}
 @Test fun validValues(){val p=DevicePrefs(true,2,15);assertEquals(p,normalizedPrefs(p))}
 @Test fun systemTheme(){assertTrue(resolveTheme("system",true));assertFalse(resolveTheme("light",true));assertTrue(resolveTheme("dark",false))}
}
