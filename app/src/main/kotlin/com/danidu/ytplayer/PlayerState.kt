package com.danidu.ytplayer

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** YouTube IFrame API player states. */
object YtState {
  const val UNSTARTED = -1
  const val ENDED = 0
  const val PLAYING = 1
  const val PAUSED = 2
  const val BUFFERING = 3
}

/** Lets the Activity pause the video surface when the app goes to the background. */
object PlayerHost {
  var webView: WebView? = null
}

/**
 * Compose-observable state of the video surface plus the commands the native UI sends to it.
 * The WebView only shows the (cropped) YouTube iframe; nothing else lives in it.
 */
class PlayerState {
  var webView: WebView? = null

  var ready by mutableStateOf(false)
  var ytState by mutableIntStateOf(YtState.UNSTARTED)
  var positionSec by mutableFloatStateOf(0f)
  var durationSec by mutableFloatStateOf(0f)
  var errorCode by mutableIntStateOf(0)
  var rate by mutableFloatStateOf(1f)

  /** True while the user drags the slider, so the 250ms time ticks don't fight the thumb. */
  var dragging = false

  /** After a skip the player briefly buffers; the controls shouldn't pop up because of that. */
  var skipUntil = 0L

  val isPlaying: Boolean
    get() = ytState == YtState.PLAYING || ytState == YtState.BUFFERING

  private fun js(code: String) {
    webView?.evaluateJavascript(code, null)
  }

  private fun num(v: Float): String = String.format(Locale.US, "%.2f", v)

  fun play() = js("ytPlay()")
  fun pause() = js("ytPause()")
  fun togglePlay() { if (isPlaying) pause() else play() }

  fun seekTo(sec: Float) {
    val d = durationSec
    val t = if (d > 0f) sec.coerceIn(0f, d) else sec.coerceAtLeast(0f)
    positionSec = t
    js("ytSeek(${num(t)})")
  }

  fun skip(deltaSec: Float) {
    skipUntil = System.currentTimeMillis() + 1800
    seekTo(positionSec + deltaSec)
  }

  fun cycleRate() {
    val i = (RATES.indexOf(rate) + 1) % RATES.size
    rate = RATES[i]
    js("ytRate($rate)")
  }

  companion object {
    val RATES = floatArrayOf(0.5f, 1f, 1.5f, 2f)
  }
}

/** Called from the page inside the WebView (on a background thread) -> hop to the main thread. */
class PlayerBridge(private val s: PlayerState) {
  private val main = Handler(Looper.getMainLooper())

  @JavascriptInterface
  fun onReady() { main.post { s.ready = true } }

  @JavascriptInterface
  fun onState(code: Int) { main.post { s.ytState = code } }

  @JavascriptInterface
  fun onTime(cur: Double, dur: Double) {
    main.post {
      if (!s.dragging) s.positionSec = cur.toFloat()
      s.durationSec = dur.toFloat()
    }
  }

  @JavascriptInterface
  fun onError(code: Int) { main.post { s.errorCode = code } }
}
