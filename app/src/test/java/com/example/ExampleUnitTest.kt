package com.example

import com.example.data.AppThemeMode
import com.example.data.MengiPreferences
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun themeMode_resolvesSystemLightAndDarkAccurately() {
    assertEquals(AppThemeMode.SYSTEM, MengiPreferences().themeMode)
    assertTrue(AppThemeMode.SYSTEM.resolveIsDark(systemIsDark = true))
    assertFalse(AppThemeMode.SYSTEM.resolveIsDark(systemIsDark = false))
    assertFalse(AppThemeMode.LIGHT.resolveIsDark(systemIsDark = true))
    assertFalse(AppThemeMode.LIGHT.resolveIsDark(systemIsDark = false))
    assertTrue(AppThemeMode.DARK.resolveIsDark(systemIsDark = false))
    assertTrue(AppThemeMode.DARK.resolveIsDark(systemIsDark = true))
  }
}
