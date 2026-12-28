package com.jeiel85.retropixelracer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.jeiel85.retropixelracer.core.Breaks
import com.jeiel85.retropixelracer.shop.Counter
import com.jeiel85.retropixelracer.shop.PlayAds
import com.jeiel85.retropixelracer.shop.PlayShop
import com.jeiel85.retropixelracer.view.Game
import com.jeiel85.retropixelracer.view.Host
import com.jeiel85.retropixelracer.view.Trade
import java.util.Locale
import java.util.TimeZone

class MainActivity : AndroidApplication(), Host {
    private val kept by lazy { getSharedPreferences("racer", Context.MODE_PRIVATE) }
    private val vibrator by lazy { if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator) }
    private lateinit var shop: PlayShop
    private var asked = false
    private lateinit var game: Game
    override lateinit var trade: Trade; private set
    override val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
    override val korean get() = Locale.getDefault().language == "ko"
    override val today get() = System.currentTimeMillis().let { ((it + TimeZone.getDefault().getOffset(it)) / 86_400_000L).toInt() }
    /** Whether what happens is written to the log (tag "racer"), for tools/play.py: the game is one picture, and the script has to know what is on it. */
    private val talks by lazy { applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tell: ((String) -> Unit)? = if (talks) ::tell else null
        shop = PlayShop(this, getSharedPreferences("play", Context.MODE_PRIVATE), tell)
        // (A debug build can be started with a seed for its races: --ei seed N, and with a full-screen ad due after the very first race: --ez eager true.)
        trade = Counter(this, shop, PlayAds(this, { shop.free }, if (talks && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell))
        game = Game(this).also { if (talks) { it.seed = intent.getIntExtra("seed", 0); it.drives = intent.getBooleanExtra("drive", false) } }
        initialize(game, AndroidApplicationConfiguration().apply { useImmersiveMode = true; renderUnderCutout = true; useAccelerometer = false; useCompass = false; numSamples = 0; maxSimultaneousSounds = 20 })
    }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); if (asked) shop.ask(); asked = true }
    // (A debug build drives by itself when started with --ez drive true, until it is started again without.)
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (talks) game.drives = intent.getBooleanExtra("drive", false) }
    override fun onDestroy() { shop.close(); super.onDestroy() }

    override fun old() = Old.coins(this)
    override fun read(name: String) = kept.getString(name, "").orEmpty()
    override fun write(name: String, value: String) { kept.edit().putString(name, value).apply() }
    override fun open(url: String) { runOnUiThread { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { Log.w("racer", "nothing here opens $url", e) } } }
    override fun knock(ms: Int, strength: Float) { if (!vibrator.hasVibrator()) return; if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createOneShot(ms.toLong(), (strength * 255).toInt().coerceIn(1, 255))) else @Suppress("DEPRECATION") vibrator.vibrate(ms.toLong()) }
    override fun leave() { runOnUiThread { moveTaskToBack(true) } }
    override fun tell(words: String) { if (talks) Log.d("racer", words) }
}
