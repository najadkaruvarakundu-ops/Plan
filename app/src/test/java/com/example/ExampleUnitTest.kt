package com.example

import com.example.data.remote.RoutesApiRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Local JVM unit tests verifying core project invariants including safe BuildConfig defaults.
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun buildConfigFields_areValidNonNullStrings() {
    assertNotNull(BuildConfig.ROUTES_PROXY_BASE_URL)
    assertNotNull(BuildConfig.MAPS_API_KEY)
  }

  @Test
  fun routesProxy_unconfiguredByDefaultInManualMode() {
    assertFalse(RoutesApiRepository.isRoutesProxyConfigured())
  }
}
