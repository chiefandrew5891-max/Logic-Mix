package com.akynex.logicmix.core.review

import android.app.Activity
import android.app.Application
import com.google.android.play.core.review.testing.FakeReviewManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlayReviewLauncherTest {
    @Test fun fakeReviewManagerCompletesTheFlowWithoutError() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        var result: Throwable? = IllegalStateException("not finished")
        var called = false
        PlayReviewLauncher(FakeReviewManager(RuntimeEnvironment.getApplication())).launch(activity) { result = it; called = true }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(called)
        assertEquals(null, result)
    }

    @Test fun storeLinksUseTheApplicationId() {
        assertEquals("market://details?id=com.akynex.logicmix", PlayStoreLinks.market("com.akynex.logicmix"))
        assertEquals("https://play.google.com/store/apps/details?id=com.akynex.logicmix", PlayStoreLinks.web("com.akynex.logicmix"))
    }

    private class Rejecting(base: android.content.Context, val rejectMarket: Boolean, val rejectWeb: Boolean) : android.content.ContextWrapper(base) {
        override fun startActivity(intent: android.content.Intent) {
            val market = intent.data?.scheme == "market"
            if ((market && rejectMarket) || (!market && rejectWeb)) throw android.content.ActivityNotFoundException()
        }
    }

    @Test fun openerFallsBackToTheBrowserThenToNothing() {
        val app = RuntimeEnvironment.getApplication()
        assertEquals("market", PlayStoreOpener.open(Rejecting(app, rejectMarket = false, rejectWeb = false), "com.akynex.logicmix"))
        assertEquals("web", PlayStoreOpener.open(Rejecting(app, rejectMarket = true, rejectWeb = false), "com.akynex.logicmix"))
        assertEquals(null, PlayStoreOpener.open(Rejecting(app, rejectMarket = true, rejectWeb = true), "com.akynex.logicmix"))
    }
}
