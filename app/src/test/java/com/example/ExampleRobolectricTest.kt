package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name, firestore database id, and google web client id resolve properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        val webClientId = com.example.viewmodel.GoogleAuthHelper.resolveWebClientId(context)
        assertEquals("TripMate", appName)
        assertTrue("Firestore database ID should not be blank", dbId.isNotBlank())
        assertTrue(
            "default_web_client_id should resolve when app/google-services.json is present",
            !webClientId.isNullOrBlank()
        )
    }
}
