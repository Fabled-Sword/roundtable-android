package com.fabledsword.roundtable

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.fabledsword.roundtable.notifications.DeliveryLauncher
import com.fabledsword.roundtable.voice.VoiceServiceLauncher
import com.fabledsword.roundtable.resilience.CrashRecorder
import com.fabledsword.roundtable.resilience.CrashReporter
import com.fabledsword.roundtable.resilience.LaunchGuard
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class RoundtableApplication :
    Application(),
    SingletonImageLoader.Factory {

    // The one shared OkHttp (base-URL + cookie interceptors) is also handed to
    // Coil so feed/avatar image requests reuse the same connection pool + TLS —
    // and, since /media stopped being public, so that they carry the session at
    // all. AuthCookieInterceptor recognises the live base URL's host as well as
    // the Retrofit placeholder for exactly this reason; without that, every
    // picture in the app would 401.
    //
    // Every field here is Lazy, so injecting builds nothing: in safe mode the
    // dependency graph may be the very thing that crashes.
    @Inject lateinit var okHttpClient: Lazy<OkHttpClient>

    // Built purely to start it: it observes the app-global call state and runs
    // the mic foreground service for the call's lifetime.
    @Inject lateinit var voiceServiceLauncher: Lazy<VoiceServiceLauncher>

    // Same reason: building it starts the observer that runs the delivery
    // service while the member is signed in and hasn't turned it off.
    @Inject lateinit var deliveryLauncher: Lazy<DeliveryLauncher>

    override fun onCreate() {
        // Before super: super.onCreate() is where Hilt injects, and the guard
        // has to decide before anything the app builds can crash it.
        CrashRecorder.install(this)
        LaunchGuard.begin(this)
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        if (!LaunchGuard.safeMode) startNormally()
    }

    /**
     * Everything that runs at startup outside safe mode. Called from onCreate,
     * and from safe mode's "Try the app again", in the same process.
     */
    fun startNormally() {
        voiceServiceLauncher.get()
        deliveryLauncher.get()
        // Once this launch has got going, an unsent crash from an earlier one
        // goes to the server's admin Logs.
        LaunchGuard.settleLater(this) {
            reporting.launch { CrashReporter.sendPending(this@RoundtableApplication) }
        }
    }

    // Its own scope, not the app's: a report should not depend on the parts it
    // reports on, and a failure in it is logged rather than fatal.
    private val reporting = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Timber.w(e, "crash report not sent") },
    )

    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient.get() }))
                // Animation is opt-in. Without this the animated WebP loads,
                // draws its first frame, and looks exactly like a feature that
                // works — which is the failure mode worth naming, because
                // nothing errors and nothing logs.
                //
                // AnimatedImageDecoder only: it is the one that handles animated
                // WEBP, which is what the server transcodes everything to.
                // coil-gif's other decoder (GifDecoder) reads GIF alone, so on
                // API 26-27 it would match nothing we ever serve — a decoder
                // registered to be thorough and never once used. Those two
                // versions get the still, and InlinePicture.kt withholds the
                // play badge there rather than offering a tap that does nothing.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    add(AnimatedImageDecoder.Factory())
                }
            }
            .build()
}
