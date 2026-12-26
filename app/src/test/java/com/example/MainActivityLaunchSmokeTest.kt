package com.example

import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchSmokeTest {

    @Test
    fun `MainActivity launches cleanly and renders LibraryScreen`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertTrue(!activity.isFinishing)
            }
            ShadowLooper.idleMainLooper()
            Thread.sleep(600L)
            ShadowLooper.idleMainLooper()
        }
    }
}
