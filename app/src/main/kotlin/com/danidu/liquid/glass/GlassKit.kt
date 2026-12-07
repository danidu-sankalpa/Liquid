// GlassKit - reusable "liquid glass" UI kit for Jetpack Compose (uses io.github.fletchmckee.liquid:liquid).
// Package is a placeholder: change it to the target project's package when copying.
package com.danidu.liquid.glass

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Tokens, colors, state
// ---------------------------------------------------------------------------------------------

/** Tuned liquid values (taken from the Liquid demo app after on-device tuning). */
object GlassTokens {
  val Frost: Dp = 15.72.dp
  const val Refraction = 0.315f
  const val Curve = 0.55f
  const val Edge = 0.05f
  const val Dispersion = 0.1f
  const val Saturation = 2.0f
  const val Contrast = 1.5f
}

/** The real liquid effect needs RuntimeShader (API 33+). Below that we draw a clean solid surface instead. */
val glassSupported: Boolean get() = Build.VERSION.SDK_INT >= 33

val LocalGlassState = staticCompositionLocalOf<LiquidState> {
  error("Glass controls must be inside GlassHost { }")
}

@Immutable
class GlassColors(
  val content: Color,
  val rim: Color,
  /** Glass tint. MUST stay ~0.02 alpha in dark theme, otherwise glass on black turns gray. */
  val tint: Color,
  /** Fallback solid surface used on API < 33. */
  val solid: Color,
  val menuTint: Color,
  val menuBorder: Color,
  val divider: Color,
  val destructive: Color,
)

private val DarkGlass = GlassColors(
  content = Color.White,
  rim = Color.White.copy(alpha = 0.12f),
  tint = Color.White.copy(alpha = 0.02f),
  solid = Color.Black,
  menuTint = Color(0xFF1C1C1E).copy(alpha = 0.82f),
  menuBorder = Color.White.copy(alpha = 0.16f),
  divider = Color.White.copy(alpha = 0.12f),
  destructive = Color(0xFFFF453A),
)

private val LightGlass = GlassColors(
  content = Color(0xFF111111),
  rim = Color.Black.copy(alpha = 0.08f),
  tint = Color.White.copy(alpha = 0.22f),
  solid = Color.White,
  menuTint = Color.White.copy(alpha = 0.86f),
  menuBorder = Color.Black.copy(alpha = 0.06f),
  divider = Color.Black.copy(alpha = 0.12f),
  destructive = Color(0xFFFF3B30),
)

@Composable
fun glassColors(dark: Boolean = isSystemInDarkTheme()): GlassColors = if (dark) DarkGlass else LightGlass

private val BouncySpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)

// ---------------------------------------------------------------------------------------------
// Host: ONE liquefiable source + glass chrome layered on top as SIBLINGS
// ---------------------------------------------------------------------------------------------

/**
 * Root of every screen that uses glass.
 *
 * [source] = the real app content (NavHost / screens / lists). It is recorded as the liquid source.
 * [chrome] = glass top bar, bottom bar, menus. They are siblings of [source], never inside it
 * (a `liquid` node inside a `liquefiable` ancestor crashes with SIGSEGV).
 */
@Composable
fun GlassHost(
  modifier: Modifier = Modifier,
  background: Color = MaterialTheme.colorScheme.background,
  source: @Composable () -> Unit,
  chrome: @Composable BoxScope.() -> Unit,
) {
  val state = rememberLiquidState()
  CompositionLocalProvider(LocalGlassState provides state) {
    Box(modifier.fillMaxSize()) {
      Box(
        Modifier
          .fillMaxSize()
          // liquefiable BEFORE background/clip so the background is part of the sampled source.
          .then(if (glassSupported) Modifier.liquefiable(state) else Modifier)
          .background(background),
      ) { source() }
      chrome()
    }
  }
}

/** Padding for scrolling content so it can start below / scroll under the glass bars. */
@Composable
fun glassContentPadding(top: Boolean = true, bottom: Boolean = true, horizontal: Dp = 16.dp): PaddingValues {
  val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  return PaddingValues(
    top = if (top) status + 72.dp else 0.dp,
    bottom = if (bottom) nav + 96.dp else 0.dp,
    start = horizontal,
    end = horizontal,
  )
}

// ---------------------------------------------------------------------------------------------
// Surfaces
// ---------------------------------------------------------------------------------------------

/** Glass surface modifier. API 33+: liquid lens + frost. Older: clean solid surface (no blur, no effects). */
@Composable
fun Modifier.glassSurface(shape: Shape = CircleShape, frost: Dp = GlassTokens.Frost): Modifier {
  val colors = glassColors()
  if (!glassSupported) return this.background(colors.solid, shape).border(1.dp, colors.rim, shape)
  val state = LocalGlassState.current
  return this
    .shadow(8.dp, shape)
    .liquid(state) {
      this.frost = frost
      this.shape = shape
      refraction = GlassTokens.Refraction
      curve = GlassTokens.Curve
      edge = GlassTokens.Edge
      tint = colors.tint
      saturation = GlassTokens.Saturation
      dispersion = GlassTokens.Dispersion
      contrast = GlassTokens.Contrast
    }
}

@Composable
fun GlassBox(
  modifier: Modifier = Modifier,
  shape: Shape = CircleShape,
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable BoxScope.() -> Unit,
) = Box(modifier.glassSurface(shape), contentAlignment, content = content)

/** Round/pill glass button with spring press feedback. */
@Composable
fun GlassButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  shape: Shape = CircleShape,
  content: @Composable BoxScope.() -> Unit,
) {
  val source = remember { MutableInteractionSource() }
  GlassBox(
    modifier = modifier
      .pressScale(source)
      .clickable(interactionSource = source, indication = null, onClick = onClick),
    shape = shape,
    content = content,
  )
}

/** Squishy spring scale while the finger is down. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressedScale: Float = 0.88f): Modifier {
  val isPressed by source.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed) pressedScale else 1f, BouncySpring, label = "press")
  return this.graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}

/** Spring "pop in" when controls first appear. Stagger with [delayMs]. */
@Composable
fun Modifier.glassEntrance(delayMs: Int = 0, fromBottom: Boolean = false): Modifier {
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

// ---------------------------------------------------------------------------------------------
// Top bar: back button, title pill, three-dot pill
// ---------------------------------------------------------------------------------------------

/**
 * Place inside GlassHost chrome with `Modifier.align(Alignment.TopCenter)`.
 * Pass null for [onBack] / [onMore] to hide that side (title stays centered).
 */
@Composable
fun GlassTopBar(
  title: String?,
  onBack: (() -> Unit)?,
  onMore: (() -> Unit)?,
  modifier: Modifier = Modifier,
  menuOpen: Boolean = false,
) {
  val colors = glassColors()
  Row(
    modifier = modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    if (onBack != null) {
      GlassButton(onClick = onBack, modifier = Modifier.glassEntrance(0).size(48.dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.content)
      }
    } else {
      Spacer(Modifier.size(48.dp))
    }

    if (title != null) {
      GlassBox(
        modifier = Modifier
          .glassEntrance(80)
          .height(48.dp)
          .animateContentSize(spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)),
      ) {
        AnimatedContent(targetState = title, label = "glassTitle") { text ->
          Text(
            text = text,
            color = colors.content,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp),
          )
        }
      }
    } else {
      Spacer(Modifier.size(48.dp))
    }

    if (onMore != null) {
      GlassButton(onClick = onMore, modifier = Modifier.glassEntrance(160).width(72.dp).height(48.dp)) {
        val spread by animateFloatAsState(if (menuOpen) 8f else 5f, BouncySpring, label = "dots")
        Row(horizontalArrangement = Arrangement.spacedBy(spread.dp)) {
          repeat(3) { Box(Modifier.size(6.dp).background(colors.content, CircleShape)) }
        }
      }
    } else {
      Spacer(Modifier.size(48.dp))
    }
  }
}

// ---------------------------------------------------------------------------------------------
// Bottom tab bar (capsule) with draggable outlined indicator + optional round action button
// ---------------------------------------------------------------------------------------------

data class GlassTabItem(val label: String, val icon: ImageVector)

/**
 * Capsule tab bar (icons only). Tap or drag to switch. Place with
 * `Modifier.align(Alignment.BottomCenter)`; use [GlassBottomBar] for the bar + round action button row.
 * [compact] shrinks the bar (drive it from scroll direction).
 */
@Composable
fun GlassTabBar(
  items: List<GlassTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val colors = glassColors()
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val padPx = with(density) { 6.dp.toPx() }
  val last = items.lastIndex
  var barWidthPx by remember { mutableIntStateOf(0) }
  var pressed by remember { mutableStateOf(false) }
  val pos = remember { Animatable(selectedIndex.toFloat()) }
  var dragging by remember { mutableStateOf(false) }
  var dragPos by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
  val tabWidthPx = if (barWidthPx > 0) (barWidthPx - 2 * padPx) / items.size else 0f
  val tabWidthDp = with(density) { tabWidthPx.toDp() }
  // Gestures read the live width so they are NOT restarted while the bar animates its size.
  val tabWidthState = rememberUpdatedState(tabWidthPx)
  val settle = spring<Float>(dampingRatio = 0.7f, stiffness = 320f)

  LaunchedEffect(selectedIndex) { pos.animateTo(selectedIndex.toFloat(), settle) }

  val widthFraction by animateFloatAsState(
    if (compact) 0.75f else 1f,
    spring(dampingRatio = 0.75f, stiffness = 300f),
    label = "barWidth",
  )
  val barScale by animateFloatAsState(if (pressed) 1.03f else 1f, BouncySpring, label = "barScale")
  val indicatorScale by animateFloatAsState(if (pressed) 1.06f else 1f, BouncySpring, label = "indicatorScale")

  fun select(index: Int) {
    if (index != selectedIndex) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    onSelect(index)
  }

  GlassBox(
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
              if (w > 0f) select(((offset.x - padPx) / w).toInt().coerceIn(0, last))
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
                select(target)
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
      // Indicator = thin OUTLINED pill (never filled: a fill turns a black bar gray). Clamped inside the bar.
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
              // Tiny horizontal stretch while travelling. NEVER stretch height or exceed ~8% (looks dented).
              val stretch = 1f + (abs(pos.velocity) * 0.025f).coerceAtMost(0.08f)
              scaleX = stretch * indicatorScale
              scaleY = indicatorScale
            }
            .border(1.dp, colors.content.copy(alpha = 0.45f), CircleShape),
        )
      }
      Row(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        items.forEachIndexed { index, item ->
          Box(
            Modifier
              .weight(1f)
              .fillMaxHeight()
              .graphicsLayer {
                val p = if (dragging) dragPos else pos.value
                val near = 1f - min(1f, abs(p - index))
                alpha = 0.55f + 0.45f * near
                val s = 1f + 0.1f * near
                scaleX = s
                scaleY = s
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(item.icon, contentDescription = item.label, tint = colors.content, modifier = Modifier.size(26.dp))
          }
        }
      }
    }
  }
}

/** Tab bar + optional separate round glass action button (like the Instagram-style reference). */
@Composable
fun GlassBottomBar(
  items: List<GlassTabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
  actionIcon: ImageVector? = Icons.Default.Add,
  onAction: (() -> Unit)? = null,
) {
  val colors = glassColors()
  Row(
    modifier = modifier
      .navigationBarsPadding()
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 16.dp)
      .glassEntrance(240, fromBottom = true),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
      GlassTabBar(items, selectedIndex, onSelect, compact = compact)
    }
    if (actionIcon != null && onAction != null) {
      GlassButton(onClick = onAction, modifier = Modifier.size(64.dp)) {
        Icon(actionIcon, contentDescription = null, tint = colors.content, modifier = Modifier.size(28.dp))
      }
    }
  }
}

// ---------------------------------------------------------------------------------------------
// Menu: text-only frosted card. Opens DOWN (top bar) or UP (bottom bar) with a spring.
// ---------------------------------------------------------------------------------------------

data class GlassMenuItem(val label: String, val destructive: Boolean = false, val onClick: () -> Unit)

/**
 * Replacement for DropdownMenu / DropdownMenuItem. NO icons.
 * A real DropdownMenu is a separate window and cannot sample the background, so this is an in-composition overlay.
 * Position it with [modifier], e.g. top bar menu:
 *   Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 64.dp, end = 16.dp)
 * bottom menu (expandUp = true):
 *   Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 96.dp, end = 16.dp)
 */
@Composable
fun GlassMenu(
  visible: Boolean,
  onDismiss: () -> Unit,
  items: List<GlassMenuItem>,
  modifier: Modifier = Modifier,
  expandUp: Boolean = false,
  alignEnd: Boolean = true,
  width: Dp = 220.dp,
  dividers: Boolean = false,
) {
  val colors = glassColors()
  val origin = TransformOrigin(if (alignEnd) 1f else 0f, if (expandUp) 1f else 0f)
  val shape = RoundedCornerShape(28.dp)

  if (visible) {
    // Invisible scrim: tap outside to dismiss.
    Box(
      Modifier
        .fillMaxSize()
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
    )
  }
  AnimatedVisibility(
    visible = visible,
    modifier = modifier,
    enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 420f), initialScale = 0.3f, transformOrigin = origin) +
      fadeIn(tween(120)),
    exit = scaleOut(tween(160), targetScale = 0.5f, transformOrigin = origin) + fadeOut(tween(140)),
  ) {
    val surface = if (glassSupported) {
      Modifier
        .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
        .liquid(LocalGlassState.current) {
          // Blur-only frost (no lens) + theme tint = frosted card.
          frost = 28.dp
          this.shape = shape
          refraction = 0f
          curve = 0f
          edge = 0f
          tint = colors.menuTint
          saturation = 1.2f
        }
    } else {
      Modifier.background(colors.menuTint.copy(alpha = 1f), shape)
    }
    Column(
      Modifier
        .width(width)
        .then(surface)
        .border(1.dp, colors.menuBorder, shape)
        .padding(vertical = 8.dp),
    ) {
      items.forEachIndexed { index, item ->
        if (dividers && index > 0) {
          Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(1.dp).background(colors.divider))
        }
        Text(
          text = item.label,
          color = if (item.destructive) colors.destructive else colors.content,
          fontSize = 17.sp,
          fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
          modifier = Modifier
            .fillMaxWidth()
            .clickable {
              onDismiss()
              item.onClick()
            }
            .padding(horizontal = 24.dp, vertical = 14.dp),
        )
      }
    }
  }
}
