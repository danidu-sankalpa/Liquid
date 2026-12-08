package com.danidu.ytplayer

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import kotlin.math.max
import kotlinx.coroutines.delay

private val Bg = Color(0xFF0B0B12)
private val Accent = Color(0xFF8B6CFF)
private val Panel = Color.White.copy(alpha = 0.06f)
private val Hairline = Color.White.copy(alpha = 0.08f)
private val Muted = Color(0xFFC9C5E6)
private const val SKIP = 10f

@Composable
fun YtTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Bg)) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = Color.Transparent,
      contentColor = Color.White,
      content = content,
    )
  }
}

// ============================================================================================
// App: page 1 (link)  ->  page 2 (player)
// ============================================================================================

@Composable
fun App() {
  var videoId by rememberSaveable { mutableStateOf<String?>(null) }
  var lastLink by rememberSaveable { mutableStateOf("") }

  Box(
    Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(Color(0xFF1A1633), Bg)))
      .safeDrawingPadding(),
  ) {
    val id = videoId
    if (id == null) {
      LinkScreen(
        initial = lastLink,
        onNext = { link, vid ->
          lastLink = link
          videoId = vid
        },
      )
    } else {
      BackHandler { videoId = null }
      key(id) { PlayerScreen(videoId = id, onBack = { videoId = null }) }
    }
  }
}

// ============================================================================================
// Page 1
// ============================================================================================

private fun readClipboard(context: Context): String {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  val clip = cm.primaryClip ?: return ""
  if (clip.itemCount == 0) return ""
  return clip.getItemAt(0).coerceToText(context)?.toString()?.trim() ?: ""
}

@Composable
fun LinkScreen(initial: String, onNext: (String, String) -> Unit) {
  var text by rememberSaveable { mutableStateOf(initial) }
  val id = parseVideoId(text)
  val context = LocalContext.current
  val cardShape = RoundedCornerShape(22.dp)

  Column(
    Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .clip(cardShape)
        .background(Panel)
        .border(1.dp, Hairline, cardShape)
        .padding(horizontal = 22.dp, vertical = 28.dp),
    ) {
      Text("YouTube Player", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(6.dp))
      Text(
        "YouTube link එකක් paste කරලා Next ඔබන්න. Video එක ඊළඟ page එකේ play වෙනවා.",
        color = Muted,
        fontSize = 14.sp,
        lineHeight = 21.sp,
      )
      Spacer(Modifier.height(18.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          modifier = Modifier.weight(1f),
          singleLine = true,
          placeholder = { Text("https://youtu.be/...") },
          shape = RoundedCornerShape(14.dp),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
          keyboardActions = KeyboardActions(onGo = { if (id != null) onNext(text, id) }),
          colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Accent,
            unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
            cursorColor = Accent,
            focusedContainerColor = Color.Black.copy(alpha = 0.3f),
            unfocusedContainerColor = Color.Black.copy(alpha = 0.3f),
            focusedPlaceholderColor = Muted.copy(alpha = 0.5f),
            unfocusedPlaceholderColor = Muted.copy(alpha = 0.5f),
          ),
        )
        Spacer(Modifier.size(8.dp))
        Button(
          onClick = {
            val c = readClipboard(context)
            if (c.isNotEmpty()) text = c
          },
          modifier = Modifier.height(48.dp),
          shape = RoundedCornerShape(14.dp),
          contentPadding = PaddingValues(horizontal = 14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = Color.White.copy(alpha = 0.08f),
            contentColor = Color.White,
          ),
        ) { Text("Paste", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
      }

      val hint = when {
        text.isBlank() -> ""
        id != null -> "✓ Video ID: $id"
        else -> "මේක valid YouTube link එකක් නෙවෙයි."
      }
      val hintColor = when {
        text.isBlank() -> Muted
        id != null -> Color(0xFF8FE3B0)
        else -> Color(0xFFFF8A9B)
      }
      Text(
        hint,
        color = hintColor,
        fontSize = 13.sp,
        modifier = Modifier
          .padding(start = 2.dp, top = 10.dp)
          .height(20.dp),
      )

      Spacer(Modifier.height(16.dp))
      Button(
        onClick = { if (id != null) onNext(text, id) },
        enabled = id != null,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = Accent,
          contentColor = Color.White,
          disabledContainerColor = Accent.copy(alpha = 0.4f),
          disabledContentColor = Color.White.copy(alpha = 0.6f),
        ),
      ) { Text("Next", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
  }
}

// ============================================================================================
// Page 2
// ============================================================================================

private data class Fx(val forward: Boolean, val id: Long)

private fun fmt(sec: Float): String {
  val t = sec.toInt().coerceAtLeast(0)
  val m = t / 60
  val s = t % 60
  return "$m:${if (s < 10) "0" else ""}$s"
}

private fun rateLabel(r: Float): String =
  (if (r % 1f == 0f) r.toInt().toString() else r.toString()) + "x"

private fun errorMessage(code: Int): String {
  val base = when (code) {
    -1 -> "YouTube player API එක load වුණේ නෑ. Internet connection එක බලන්න."
    101, 150 -> "මේ video එක embed කරන්න අවසර නෑ (owner disable කරලා)."
    100 -> "Video එක හොයාගන්න බෑ — private හෝ delete කරලා වෙන්න පුලුවන්."
    2 -> "Video ID එක වැරදියි."
    else -> "Video එක play කරන්න බැරි වුණා (error $code)."
  }
  return base + "\n\"← වෙනත් link එකක්\" ඔබලා වෙන එකක් try කරන්න."
}

@Composable
fun PlayerScreen(videoId: String, onBack: () -> Unit) {
  val state = remember { PlayerState() }
  var coverVisible by remember { mutableStateOf(true) }
  var coverTick by remember { mutableIntStateOf(0) }
  var fx by remember { mutableStateOf<Fx?>(null) }
  var dragValue by remember { mutableStateOf<Float?>(null) }

  fun poke() {
    coverVisible = true
    coverTick++
  }

  // Controls fade out 4s after playback starts; they stay up while paused / buffering
  // (that also keeps YouTube's own paused overlay hidden behind our buttons).
  LaunchedEffect(coverTick, state.ytState) {
    when {
      state.ytState == YtState.PLAYING -> {
        delay(4000)
        coverVisible = false
      }
      state.ytState == YtState.BUFFERING && System.currentTimeMillis() < state.skipUntil -> Unit
      else -> coverVisible = true
    }
  }
  LaunchedEffect(fx) {
    if (fx != null) {
      delay(600)
      fx = null
    }
  }

  Column(
    Modifier
      .fillMaxSize()
      .padding(16.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(
      Modifier
        .widthIn(max = 900.dp)
        .fillMaxWidth(),
    ) {
      Button(
        onClick = onBack,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = Color.White.copy(alpha = 0.08f),
          contentColor = Color.White,
        ),
      ) { Text("← වෙනත් link එකක්", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }

      Spacer(Modifier.height(12.dp))

      // ---------------- the video row: only the surface inside is a WebView ----------------
      Box(
        Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .shadow(20.dp, RoundedCornerShape(20.dp), ambientColor = Accent, spotColor = Accent)
          .clip(RoundedCornerShape(20.dp))
          .background(Color.Black),
      ) {
        YouTubeSurface(videoId = videoId, state = state, modifier = Modifier.fillMaxSize())

        // Gesture layer: tap = play/pause, double-tap left/right half = skip -/+ 10s.
        Box(
          Modifier
            .fillMaxSize()
            .pointerInput(state) {
              detectTapGestures(
                onTap = {
                  if (state.ready) {
                    poke()
                    state.togglePlay()
                  }
                },
                onDoubleTap = { offset ->
                  if (state.ready) {
                    val forward = offset.x > size.width / 2f
                    state.skip(if (forward) SKIP else -SKIP)
                    fx = Fx(forward, System.nanoTime())
                  }
                },
              )
            },
        )

        // Our own prev / play / next, sitting where YouTube's own buttons would appear.
        val coverAlpha by animateFloatAsState(
          targetValue = if (coverVisible) 1f else 0f,
          animationSpec = tween(if (coverVisible) 120 else 600),
          label = "cover",
        )
        Box(
          Modifier
            .fillMaxSize()
            .alpha(coverAlpha),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(38.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CoverButton(38.dp, Color(0xFF241C4A), coverVisible, onClick = {
              poke()
              state.skip(-SKIP)
            }) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphIcon(Glyph.Back, 14.dp)
                Text("10", color = Color.White, fontSize = 8.sp, lineHeight = 9.sp)
              }
            }
            CoverButton(58.dp, Accent, coverVisible, onClick = {
              poke()
              state.togglePlay()
            }) {
              GlyphIcon(if (state.isPlaying) Glyph.Pause else Glyph.Play, 26.dp)
            }
            CoverButton(38.dp, Color(0xFF241C4A), coverVisible, onClick = {
              poke()
              state.skip(SKIP)
            }) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GlyphIcon(Glyph.Forward, 14.dp)
                Text("10", color = Color.White, fontSize = 8.sp, lineHeight = 9.sp)
              }
            }
          }
        }

        // double-tap skip feedback
        val f = fx
        if (f != null) {
          Text(
            text = if (f.forward) "10s ⏩" else "⏪ 10s",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
              .align(if (f.forward) Alignment.CenterEnd else Alignment.CenterStart)
              .padding(horizontal = 28.dp)
              .alpha(0.7f)
              .background(Color(0xFF120F26).copy(alpha = 0.6f), RoundedCornerShape(20.dp))
              .padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }

        // error overlay (embedding disabled, API failed to load, ...)
        if (state.errorCode != 0) {
          Box(
            Modifier
              .fillMaxSize()
              .background(Color(0xEB0B0B12))
              .pointerInput(Unit) {},
            contentAlignment = Alignment.Center,
          ) {
            Text(
              errorMessage(state.errorCode),
              color = Color(0xFFFFB3BF),
              fontSize = 15.sp,
              lineHeight = 24.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(20.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      // ---------------- controls (all native Compose) ----------------
      val panelShape = RoundedCornerShape(18.dp)
      Column(
        Modifier
          .fillMaxWidth()
          .clip(panelShape)
          .background(Panel)
          .border(1.dp, Hairline, panelShape)
          .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
      ) {
        val maxV = max(state.durationSec, 1f)
        val shownPos = (dragValue ?: state.positionSec).coerceIn(0f, maxV)

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(fmt(shownPos), color = Muted, fontSize = 12.sp)
          Slider(
            value = shownPos,
            onValueChange = {
              state.dragging = true
              dragValue = it
              poke()
            },
            onValueChangeFinished = {
              dragValue?.let { state.seekTo(it) }
              dragValue = null
              state.dragging = false
              poke()
            },
            valueRange = 0f..maxV,
            modifier = Modifier
              .weight(1f)
              .padding(horizontal = 10.dp),
            colors = SliderDefaults.colors(
              thumbColor = Color.White,
              activeTrackColor = Accent,
              inactiveTrackColor = Color.White.copy(alpha = 0.18f),
            ),
          )
          Text(fmt(state.durationSec), color = Muted, fontSize = 12.sp)
        }

        Row(
          Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
          horizontalArrangement = Arrangement.Center,
        ) {
          Button(
            onClick = {
              poke()
              state.cycleRate()
            },
            modifier = Modifier
              .height(44.dp)
              .widthIn(min = 56.dp),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = Color.White.copy(alpha = 0.08f),
              contentColor = Color.White,
            ),
          ) { Text(rateLabel(state.rate), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
      }
    }
  }
}

// ============================================================================================
// Pieces
// ============================================================================================

@Composable
private fun CoverButton(
  buttonSize: Dp,
  color: Color,
  enabled: Boolean,
  onClick: () -> Unit,
  content: @Composable () -> Unit,
) {
  Box(
    Modifier
      .size(buttonSize)
      .shadow(6.dp, CircleShape)
      .clip(CircleShape)
      .background(color)
      .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
      .clickable(enabled = enabled, onClick = onClick),
    contentAlignment = Alignment.Center,
  ) { content() }
}

private enum class Glyph { Play, Pause, Back, Forward }

@Composable
private fun GlyphIcon(glyph: Glyph, iconSize: Dp) {
  Canvas(Modifier.size(iconSize)) {
    val w = this.size.width
    val h = this.size.height

    fun tri(tipX: Float, baseX: Float) {
      val p = Path().apply {
        moveTo(tipX * w, 0.5f * h)
        lineTo(baseX * w, 0.2f * h)
        lineTo(baseX * w, 0.8f * h)
        close()
      }
      drawPath(p, Color.White)
    }

    when (glyph) {
      Glyph.Play -> tri(0.85f, 0.25f)
      Glyph.Pause -> {
        drawRect(Color.White, Offset(0.22f * w, 0.18f * h), Size(0.20f * w, 0.64f * h))
        drawRect(Color.White, Offset(0.58f * w, 0.18f * h), Size(0.20f * w, 0.64f * h))
      }
      Glyph.Back -> {
        tri(0.05f, 0.5f)
        tri(0.5f, 0.95f)
      }
      Glyph.Forward -> {
        tri(0.95f, 0.5f)
        tri(0.5f, 0.05f)
      }
    }
  }
}

/**
 * The only WebView in the app. It shows the YouTube iframe (cropped so the title bar / logo
 * fall outside the frame) and ignores all touches; the Compose layers above handle input.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeSurface(videoId: String, state: PlayerState, modifier: Modifier) {
  val context = LocalContext.current
  // Serve player.html from assets over https, so the YouTube embed gets a real origin/referrer.
  val assetLoader = remember {
    WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
      .build()
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        setBackgroundColor(android.graphics.Color.BLACK)
        isClickable = false
        isFocusable = false
        isLongClickable = false
        isHapticFeedbackEnabled = false
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        setOnTouchListener { _, _ -> true }

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false

        webViewClient = object : WebViewClient() {
          override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest,
          ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)
        }
        webChromeClient = WebChromeClient()
        addJavascriptInterface(PlayerBridge(state), "Native")

        state.webView = this
        PlayerHost.webView = this
        loadUrl("https://appassets.androidplatform.net/assets/player.html?v=$videoId")
      }
    },
    onRelease = { view ->
      if (PlayerHost.webView === view) PlayerHost.webView = null
      state.webView = null
      view.destroy()
    },
  )
}
