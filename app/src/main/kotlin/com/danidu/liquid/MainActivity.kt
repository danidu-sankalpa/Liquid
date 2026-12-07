package com.danidu.liquid

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    setContent { LiquidApp() }
  }
}

private const val GLASS_FROST_DP = 15.72f

private data class Tab(val title: String, val icon: ImageVector)

private val tabs = listOf(
  Tab("Home", Icons.Default.Home),
  Tab("Explore", Icons.Default.Search),
  Tab("Profile", Icons.Default.Person),
)

// Fake "photo" palettes (no internet / no image files needed).
private val palettes = listOf(
  Color(0xFFFF6B6B) to Color(0xFF4D2C91),
  Color(0xFF42E695) to Color(0xFF3BB2B8),
  Color(0xFFFFC371) to Color(0xFFFF5F6D),
  Color(0xFF56CCF2) to Color(0xFF2F80ED),
  Color(0xFFF7971E) to Color(0xFF8E2DE2),
  Color(0xFFA8FF78) to Color(0xFF0F7B6C),
)

private val BouncySpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

@Composable
fun LiquidApp() {
  val liquidState = rememberLiquidState()
  var selectedTab by remember { mutableIntStateOf(0) }
  val listStates = tabs.map { rememberLazyListState() }
  var menuOpen by remember { mutableStateOf(false) }
  var compact by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

  BackHandler(enabled = menuOpen || selectedTab != 0) {
    if (menuOpen) menuOpen = false else selectedTab = 0
  }

  val activeList = listStates[selectedTab]

  // Scrolling down shrinks the bottom bar into a compact pill, scrolling up expands it again (iOS style).
  LaunchedEffect(activeList) {
    var lastIndex = activeList.firstVisibleItemIndex
    var lastOffset = activeList.firstVisibleItemScrollOffset
    snapshotFlow { activeList.firstVisibleItemIndex to activeList.firstVisibleItemScrollOffset }
      .collect { (index, offset) ->
        val delta = (index - lastIndex) * 10_000 + (offset - lastOffset)
        when {
          index == 0 && offset < 10 -> compact = false
          delta > 8 -> compact = true
          delta < -8 -> compact = false
        }
        lastIndex = index
        lastOffset = offset
      }
  }

  Box(Modifier.fillMaxSize()) {
    // Source layer: everything that should be sampled by the glass controls.
    // It is a SIBLING of the liquid controls (never their ancestor).
    Box(Modifier.fillMaxSize().liquefiable(liquidState).background(Color.Black)) {
      ImageFeed(tab = selectedTab, state = activeList)
    }

    // Transparent scrim to dismiss the menu when tapping outside.
    if (menuOpen) {
      Box(
        Modifier
          .fillMaxSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { menuOpen = false },
      )
    }

    // Top controls: back button, title pill, three-dot pill.
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .align(Alignment.TopCenter),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      GlassButton(
        liquidState = liquidState,
        onClick = { if (selectedTab != 0) selectedTab = 0 else dispatcher?.onBackPressed() },
        modifier = Modifier.entrance(0).size(48.dp),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
      }

      GlassBox(
        liquidState = liquidState,
        modifier = Modifier
          .entrance(80)
          .height(48.dp)
          .animateContentSize(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)),
      ) {
        AnimatedContent(targetState = selectedTab, label = "title") { tab ->
          Text(
            text = tabs[tab].title,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp),
          )
        }
      }

      GlassButton(
        liquidState = liquidState,
        onClick = { menuOpen = !menuOpen },
        modifier = Modifier.entrance(160).width(72.dp).height(48.dp),
      ) {
        val spread by animateFloatAsState(
          targetValue = if (menuOpen) 8f else 5f,
          animationSpec = BouncySpring,
          label = "dots",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spread.dp)) {
          repeat(3) { Box(Modifier.size(6.dp).background(Color.White, CircleShape)) }
        }
      }
    }

    // Frosted light dropdown that pops out of the three-dot button with a spring.
    AnimatedVisibility(
      visible = menuOpen,
      modifier = Modifier
        .align(Alignment.TopEnd)
        .statusBarsPadding()
        .padding(top = 64.dp, end = 16.dp),
      enter = scaleIn(
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        transformOrigin = TransformOrigin(1f, 0f),
        initialScale = 0.3f,
      ) + fadeIn(tween(120)),
      exit = scaleOut(
        animationSpec = tween(160),
        transformOrigin = TransformOrigin(1f, 0f),
        targetScale = 0.5f,
      ) + fadeOut(tween(140)),
    ) {
      FrostedMenu(liquidState) { label ->
        menuOpen = false
        Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
      }
    }

    // Bottom: frosted capsule tab bar + separate round glass button (like the reference).
    Row(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 16.dp)
        .entrance(240, fromBottom = true),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        GlassTabBar(
          liquidState = liquidState,
          selected = selectedTab,
          onSelect = {
            if (it != selectedTab) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedTab = it
          },
          compact = compact,
        )
      }
      GlassButton(
        liquidState = liquidState,
        onClick = { Toast.makeText(context, "New", Toast.LENGTH_SHORT).show() },
        modifier = Modifier.size(64.dp),
      ) {
        Icon(Icons.Default.Add, contentDescription = "New", tint = Color.White, modifier = Modifier.size(28.dp))
      }
    }
  }
}

/** Dark frosted menu card (top icon row, divider, label + trailing icon rows). */
@Composable
private fun FrostedMenu(liquidState: LiquidState, onAction: (String) -> Unit) {
  val menuShape = RoundedCornerShape(28.dp)
  val ink = Color.White
  Column(
    Modifier
      .width(260.dp)
      .shadow(
        24.dp,
        menuShape,
        ambientColor = Color.Black.copy(alpha = 0.35f),
        spotColor = Color.Black.copy(alpha = 0.35f),
      )
      .liquid(liquidState) {
        // Blur-only frost (no lens) + dark tint = dark glass card.
        frost = 28.dp
        shape = menuShape
        refraction = 0f
        curve = 0f
        edge = 0f
        tint = Color(0xFF1C1C1E).copy(alpha = 0.82f)
        saturation = 1.2f
      }
      .border(1.dp, Color.White.copy(alpha = 0.16f), menuShape)
      .padding(vertical = 8.dp),
  ) {
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceAround,
    ) {
      listOf(Icons.Default.Favorite to "Like", Icons.Default.Share to "Share", Icons.Default.Person to "People")
        .forEach { (icon, label) ->
          Box(
            Modifier.size(44.dp).clip(CircleShape).clickable { onAction(label) },
            contentAlignment = Alignment.Center,
          ) { Icon(icon, contentDescription = label, tint = ink) }
        }
    }
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.12f)))
    listOf(
      Triple("Refresh", Icons.Default.Refresh, ink),
      Triple("Favorite", Icons.Default.Star, Color(0xFFFF6A1A)),
      Triple("Settings", Icons.Default.Settings, ink),
      Triple("About", Icons.Default.Info, ink),
    ).forEach { (label, icon, color) ->
      Row(
        Modifier
          .fillMaxWidth()
          .clickable { onAction(label) }
          .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = label, color = ink, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
      }
    }
  }
}

/** Spring "pop in" when the controls first appear. */
@Composable
private fun Modifier.entrance(delayMs: Int, fromBottom: Boolean = false): Modifier {
  val progress = remember { Animatable(0f) }
  LaunchedEffect(Unit) {
    delay(delayMs.toLong())
    progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
  }
  return this.graphicsLayer {
    val v = progress.value
    alpha = v.coerceIn(0f, 1f)
    scaleX = 0.6f + 0.4f * v
    scaleY = 0.6f + 0.4f * v
    translationY = (1f - v) * (if (fromBottom) 120.dp.toPx() else -40.dp.toPx())
  }
}

/** Squishy spring scale while the finger is down. */
@Composable
private fun Modifier.pressScale(source: MutableInteractionSource, pressedScale: Float = 0.88f): Modifier {
  val isPressed by source.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) pressedScale else 1f,
    animationSpec = BouncySpring,
    label = "press",
  )
  return this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

@Composable
private fun GlassButton(
  liquidState: LiquidState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val source = remember { MutableInteractionSource() }
  GlassBox(
    liquidState = liquidState,
    modifier = modifier
      .pressScale(source)
      .clickable(interactionSource = source, indication = null, onClick = onClick),
    contentAlignment = Alignment.Center,
    content = content,
  )
}

/** A glass control: shadow + liquid effect sampling the [liquefiable] feed behind it. */
@Composable
private fun GlassBox(
  liquidState: LiquidState,
  modifier: Modifier = Modifier,
  shape: Shape = CircleShape,
  frost: Float = GLASS_FROST_DP,
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .shadow(8.dp, shape)
      .liquid(liquidState) {
        this.frost = frost.dp
        this.shape = shape
        refraction = 0.315f
        curve = 0.55f
        edge = 0.05f
        // Almost no tint: on a black background a white tint turns the glass gray.
        tint = Color.White.copy(alpha = 0.02f)
        saturation = 2.0f
        dispersion = 0.1f
        contrast = 1.5f
      },
    contentAlignment = contentAlignment,
    content = content,
  )
}

@Composable
private fun GlassTabBar(
  liquidState: LiquidState,
  selected: Int,
  onSelect: (Int) -> Unit,
  compact: Boolean,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val padPx = with(density) { 6.dp.toPx() }
  val last = tabs.lastIndex
  var barWidthPx by remember { mutableIntStateOf(0) }
  var pressed by remember { mutableStateOf(false) }
  // Indicator position in "tab index" units. `pos` is animated, `dragPos` follows the finger directly.
  val pos = remember { Animatable(selected.toFloat()) }
  var dragging by remember { mutableStateOf(false) }
  var dragPos by remember { mutableFloatStateOf(selected.toFloat()) }
  val tabWidthPx = if (barWidthPx > 0) (barWidthPx - 2 * padPx) / tabs.size else 0f
  val tabWidthDp = with(density) { tabWidthPx.toDp() }
  // Gestures read the live width, so they are not restarted while the bar animates its size.
  val tabWidthState = rememberUpdatedState(tabWidthPx)
  val settle = spring<Float>(dampingRatio = 0.7f, stiffness = 320f)

  LaunchedEffect(selected) { pos.animateTo(selected.toFloat(), settle) }

  val widthFraction by animateFloatAsState(
    targetValue = if (compact) 0.75f else 1f,
    animationSpec = spring(dampingRatio = 0.75f, stiffness = 300f),
    label = "barWidth",
  )
  val barScale by animateFloatAsState(
    targetValue = if (pressed) 1.03f else 1f,
    animationSpec = BouncySpring,
    label = "barScale",
  )
  // Uniform swell (no squash) while the finger is down.
  val indicatorScale by animateFloatAsState(
    targetValue = if (pressed) 1.06f else 1f,
    animationSpec = BouncySpring,
    label = "indicatorScale",
  )

  GlassBox(
    liquidState = liquidState,
    modifier = modifier
      .fillMaxWidth(widthFraction)
      .height(64.dp)
      .graphicsLayer {
        scaleX = barScale
        scaleY = barScale
      },
    contentAlignment = Alignment.TopStart,
  ) {
    Box(
      Modifier
        .fillMaxSize()
        .onSizeChanged { barWidthPx = it.width }
        .pointerInput(Unit) {
          detectTapGestures(
            onPress = {
              pressed = true
              tryAwaitRelease()
              pressed = false
            },
            onTap = { offset ->
              val w = tabWidthState.value
              if (w > 0f) onSelect(((offset.x - padPx) / w).toInt().coerceIn(0, last))
            },
          )
        }
        .pointerInput(Unit) {
          detectHorizontalDragGestures(
            onDragStart = {
              dragPos = pos.value
              dragging = true
              pressed = true
            },
            onDragEnd = {
              dragging = false
              pressed = false
              val target = dragPos.roundToInt().coerceIn(0, last)
              scope.launch {
                pos.snapTo(dragPos)
                onSelect(target)
                pos.animateTo(target.toFloat(), settle)
              }
            },
            onDragCancel = {
              dragging = false
              pressed = false
            },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              val w = tabWidthState.value
              if (w > 0f) dragPos = (dragPos + dragAmount / w).coerceIn(0f, last.toFloat())
            },
          )
        },
    ) {
      // Selection indicator: thin outlined pill, clamped inside the bar.
      // A small horizontal stretch while it travels between tabs gives a soft "liquid" feel.
      if (tabWidthPx > 0f) {
        Box(
          Modifier
            .padding(vertical = 6.dp)
            .offset {
              val p = (if (dragging) dragPos else pos.value).coerceIn(0f, last.toFloat())
              IntOffset((padPx + p * tabWidthPx).roundToInt(), 0)
            }
            .width(tabWidthDp)
            .fillMaxHeight()
            .graphicsLayer {
              val stretch = 1f + (abs(pos.velocity) * 0.025f).coerceAtMost(0.08f)
              scaleX = stretch * indicatorScale
              scaleY = indicatorScale
            }
            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        )
      }

      Row(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        tabs.forEachIndexed { index, tab ->
          Box(
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .graphicsLayer {
                val p = if (dragging) dragPos else pos.value
                val near = 1f - min(1f, abs(p - index))
                alpha = 0.55f + 0.45f * near
                val sc = 1f + 0.1f * near
                scaleX = sc
                scaleY = sc
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(tab.icon, contentDescription = tab.title, tint = Color.White, modifier = Modifier.size(26.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ImageFeed(
  tab: Int,
  state: LazyListState,
) {
  LazyColumn(
    state = state,
    modifier = Modifier.fillMaxSize(),
    // Space so the first/last items can scroll out from under the glass bars.
    contentPadding = PaddingValues(top = 96.dp, bottom = 120.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    items((0 until 30).toList(), key = { "$tab-$it" }) { index ->
      PhotoCard(seed = tab * 100 + index, label = "${tabs[tab].title} · Photo ${index + 1}")
    }
  }
}

@Composable
private fun PhotoCard(seed: Int, label: String) {
  Box(
    Modifier
      .fillMaxWidth()
      .height(if (seed % 3 == 0) 280.dp else 210.dp)
      .clip(RoundedCornerShape(28.dp)),
  ) {
    FakePhoto(seed, Modifier.fillMaxSize())
    Text(
      text = label,
      color = Color.White,
      style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
      textAlign = TextAlign.Start,
      modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
    )
  }
}

/** Fake landscape "photo" from a seed. Geometry is built once (drawWithCache), then only replayed. */
@Composable
private fun FakePhoto(seed: Int, modifier: Modifier = Modifier) {
  Spacer(
    modifier.drawWithCache {
      val rnd = Random(seed)
      val (c1, c2) = palettes[Math.floorMod(seed, palettes.size)]
      val w = size.width
      val h = size.height
      val sky = Brush.linearGradient(listOf(c1, c2), start = Offset.Zero, end = Offset(w, h))
      val bokeh = List(8) {
        val color = Color.White.copy(alpha = 0.05f + rnd.nextFloat() * 0.12f)
        val radius = 20f + rnd.nextFloat() * 110f
        Triple(color, radius, Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.7f))
      }
      val sunCenter = Offset(w * (0.2f + rnd.nextFloat() * 0.6f), h * 0.28f)
      val mountains = List(3) { layer ->
        val base = h * (0.62f + layer * 0.12f)
        val path = Path().apply {
          moveTo(0f, h)
          lineTo(0f, base)
          var x = 0f
          while (x < w) {
            x += w / 6f
            lineTo(x, base - rnd.nextFloat() * h * 0.28f)
          }
          lineTo(w, h)
          close()
        }
        path to Color.Black.copy(alpha = 0.18f + layer * 0.14f)
      }
      onDrawBehind {
        drawRect(sky)
        bokeh.forEach { (color, radius, center) -> drawCircle(color, radius, center) }
        drawCircle(Color.White.copy(alpha = 0.85f), radius = h * 0.09f, center = sunCenter)
        mountains.forEach { (path, color) -> drawPath(path, color) }
      }
    },
  )
}
