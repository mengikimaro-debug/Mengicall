package com.example

import android.telecom.Call
import com.example.core.GitHubAppUpdater
import com.example.data.AppThemeMode
import com.example.data.MengiPreferences
import com.example.telecom.CallPhase
import com.example.telecom.mapTelecomCallStateToPhase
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
    assertEquals("1.7.0", BuildConfig.VERSION_NAME)
    assertEquals(10700, BuildConfig.VERSION_CODE)
    assertTrue(MengiPreferences().autoUpdateEnabled)
    assertTrue(GitHubAppUpdater.isNewerVersion("1.7.0", "1.6.0"))
    assertTrue(GitHubAppUpdater.isNewerVersion("v1.7.1", "1.7.0"))
    assertFalse(GitHubAppUpdater.isNewerVersion("1.7.0", "1.7.0"))
    assertFalse(GitHubAppUpdater.isNewerVersion("1.6.0", "1.7.0"))
    assertEquals("owner/repo", GitHubAppUpdater.normalizeRepoSlug("https://github.com/owner/repo.git"))
  }

  @Test
  fun telecomStateMapping_identifiesIncomingRingingAndSimulatedRinging() {
    assertEquals(
      CallPhase.INCOMING,
      mapTelecomCallStateToPhase(Call.STATE_RINGING, isIncomingDirection = false)
    )
    assertEquals(
      CallPhase.INCOMING,
      mapTelecomCallStateToPhase(13 /* Call.STATE_SIMULATED_RINGING */, isIncomingDirection = true)
    )
    assertEquals(
      CallPhase.INCOMING,
      mapTelecomCallStateToPhase(Call.STATE_NEW, isIncomingDirection = true)
    )
    assertEquals(
      CallPhase.DIALING,
      mapTelecomCallStateToPhase(Call.STATE_NEW, isIncomingDirection = false)
    )
    assertEquals(
      CallPhase.DIALING,
      mapTelecomCallStateToPhase(Call.STATE_DIALING, isIncomingDirection = false)
    )
    assertEquals(
      CallPhase.ACTIVE,
      mapTelecomCallStateToPhase(Call.STATE_ACTIVE, isIncomingDirection = true)
    )
    assertEquals(
      CallPhase.HOLDING,
      mapTelecomCallStateToPhase(Call.STATE_HOLDING, isIncomingDirection = true)
    )
    assertEquals(
      CallPhase.ENDED,
      mapTelecomCallStateToPhase(Call.STATE_DISCONNECTED, isIncomingDirection = true)
    )
    assertEquals(
      CallPhase.ENDED,
      mapTelecomCallStateToPhase(Call.STATE_DISCONNECTING, isIncomingDirection = false)
    )
  }
}
