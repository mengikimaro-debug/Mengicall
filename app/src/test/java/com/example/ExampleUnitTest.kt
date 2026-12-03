package com.example

import com.example.core.GitHubAppUpdater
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

  @Test
  fun appVersionAndAutoUpdate_areConfiguredForInPlaceUpgrades() {
    assertEquals("com.aistudio.mengicall.vkwzqx", BuildConfig.APPLICATION_ID)
    assertEquals("1.6.0", BuildConfig.VERSION_NAME)
    assertEquals(10600, BuildConfig.VERSION_CODE)
    assertTrue(MengiPreferences().autoUpdateEnabled)
    assertTrue(GitHubAppUpdater.isNewerVersion("1.6.0", "1.5.1"))
    assertTrue(GitHubAppUpdater.isNewerVersion("v1.6.1", "1.6.0"))
    assertFalse(GitHubAppUpdater.isNewerVersion("1.6.0", "1.6.0"))
    assertFalse(GitHubAppUpdater.isNewerVersion("1.5.1", "1.6.0"))
    assertEquals("owner/repo", GitHubAppUpdater.normalizeRepoSlug("https://github.com/owner/repo.git"))
  }
}
