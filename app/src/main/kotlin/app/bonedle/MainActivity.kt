package app.bonedle

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.bonedle.ads.AdsController
import app.bonedle.ads.ConsentManager
import app.bonedle.ads.LocalAds
import app.bonedle.ads.SessionTracker
import app.bonedle.analytics.Analytics
import app.bonedle.analytics.Events
import app.bonedle.analytics.LocalAnalytics
import app.bonedle.billing.BillingRepository
import app.bonedle.data.Clock
import app.bonedle.data.links.InstallReferrerChecker
import app.bonedle.data.links.LinkRepository
import app.bonedle.data.links.PendingLink
import app.bonedle.data.settings.Settings
import app.bonedle.data.settings.SettingsRepository
import app.bonedle.domain.InputValidator
import app.bonedle.domain.ValidationResult
import app.bonedle.navigation.BonedleNavHost
import app.bonedle.ui.sound.LocalSoundEffects
import app.bonedle.ui.sound.SoundEffects
import app.bonedle.ui.theme.BonedleTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * The single activity; everything else is Compose navigation. It also receives challenge links
 * (App Links, at launch or while running) and, on the first launch after install, reads the
 * Play install referrer.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settings: SettingsRepository

    @Inject lateinit var clock: Clock

    @Inject lateinit var sounds: SoundEffects

    @Inject lateinit var links: LinkRepository

    @Inject lateinit var referrer: InstallReferrerChecker

    @Inject lateinit var analytics: Analytics

    @Inject lateinit var ads: AdsController

    @Inject lateinit var consent: ConsentManager

    @Inject lateinit var sessions: SessionTracker

    @Inject lateinit var billing: BillingRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        sounds.warmUp()
        // A recreated activity already handled its launch intent.
        if (savedInstanceState == null) handleLink(intent)
        lifecycleScope.launch { referrer.checkOnce() }
        // Restores Bonedle Plus after a reinstall and finishes pending acknowledgements.
        lifecycleScope.launch { billing.refresh() }
        // Consent (where required) is gathered from the second session, before any ad request;
        // the first session never shows ads, so first launch goes straight to the tutorial.
        lifecycleScope.launch {
            val session = sessions.session.first { it > 0 }
            val debugNow = BuildConfig.DEBUG && BuildConfig.ADS_DEBUG_NOW
            if (BuildConfig.ADS_ENABLED && (session >= 2 || debugNow)) consent.gather(this@MainActivity)
        }
        setContent {
            val current: Settings? by settings.settings.collectAsStateWithLifecycle(initialValue = null)
            val pending: PendingLink? by links.pending.collectAsStateWithLifecycle(initialValue = null)
            val loaded = current
            BonedleTheme(mode = loaded?.theme ?: Settings().theme) {
                CompositionLocalProvider(LocalSoundEffects provides sounds, LocalAnalytics provides analytics, LocalAds provides ads) {
                    if (loaded == null) {
                        // Settings load in a few milliseconds; until then, just the background.
                        Box(Modifier.fillMaxSize().background(BonedleTheme.colors.bgBase))
                    } else {
                        // The start destination is decided once, from the first settings read.
                        val onboarded = remember { loaded.onboarded }
                        BonedleNavHost(
                            onboarded = onboarded,
                            today = clock::today,
                            onOnboarded = { skipped ->
                                analytics.log(Events.tutorialComplete(skipped))
                                lifecycleScope.launch { settings.setOnboarded() }
                            },
                            onExit = ::finish,
                            pendingLink = pending,
                            onLinkOpened = { link -> lifecycleScope.launch { links.opened(link) } },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLink(intent)
    }

    /** A board link opens that board; any other link is logged and ignored. */
    private fun handleLink(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        when (val result = InputValidator.validateAppLinkUri(intent.dataString)) {
            is ValidationResult.Valid -> lifecycleScope.launch { links.accept(result.value, installed = true) }
            is ValidationResult.Invalid -> Timber.w("Ignored external VIEW intent: reason=%s", result.reason)
        }
    }
}
