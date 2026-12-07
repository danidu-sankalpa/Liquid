package com.danidu.liquid

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.random.Random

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

@Composable
fun LiquidApp() {
  val liquidState = rememberLiquidState()
  var selectedTab by remember { mutableIntStateOf(0) }
  val listStates = tabs.map { rememberLazyListState() }
  var menuOpen by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

  BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }

  Box(Modifier.fillMaxSize()) {
    // Source layer: everything that should be sampled by the glass controls.
    // It is a SIBLING of the liquid controls (never their ancestor).
    Box(Modifier.fillMaxSize().liquefiable(liquidState)) {
      AmbientBackground(Modifier.fillMaxSize())
      ImageFeed(
        tab = selectedTab,
        state = listStates[selectedTab],
      )
    }

    // Top controls: back button + three-dot pill with dropdown.
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .align(Alignment.TopCenter),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      GlassBox(
        liquidState = liquidState,
        modifier = Modifier
          .size(48.dp)
          .clickable(onClick = {
            if (selectedTab != 0) selectedTab = 0 else dispatcher?.onBackPressed()
          }),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
      }

      GlassBox(
        liquidState = liquidState,
        modifier = Modifier.height(48.dp).padding(horizontal = 0.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = tabs[selectedTab].title,
          color = Color.White,
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
          modifier = Modifier.padding(horizontal = 24.dp),
        )
      }

      Box {
        GlassBox(
          liquidState = liquidState,
          modifier = Modifier
            .width(72.dp)
            .height(48.dp)
            .clickable { menuOpen = true },
          contentAlignment = Alignment.Center,
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { Box(Modifier.size(6.dp).background(Color.White, CircleShape)) }
          }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          listOf("Refresh", "Share", "Settings").forEach { label ->
            DropdownMenuItem(
              text = { Text(label) },
              onClick = {
                menuOpen = false
                Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
              },
            )
          }
        }
      }
    }

    // Bottom capsule navigation with 3 tabs.
    GlassBox(
      liquidState = liquidState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 32.dp, vertical = 16.dp)
        .fillMaxWidth()
        .height(68.dp),
    ) {
      Row(
        Modifier.fillMaxSize().padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        tabs.forEachIndexed { index, tab ->
          val selected = index == selectedTab
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxSize()
              .clip(CircleShape)
              .background(if (selected) Color.White.copy(alpha = 0.28f) else Color.Transparent)
              .clickable { selectedTab = index },
            contentAlignment = Alignment.Center,
          ) {
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(tab.icon, contentDescription = tab.title, tint = Color.White, modifier = Modifier.size(22.dp))
              Text(
                tab.title,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
              )
            }
          }
        }
      }
    }
  }
}

/** A glass control: shadow + liquid effect sampling the [liquefiable] feed behind it. */
@Composable
private fun GlassBox(
  liquidState: LiquidState,
  modifier: Modifier = Modifier,
  shape: Shape = CircleShape,
  frost: Float = GLASS_FROST_DP,
  contentAlignment: Alignment = Alignment.TopStart,
  content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
  Box(
    modifier = modifier
      .shadow(8.dp, shape)
      .liquid(liquidState) {
        this.frost = frost.dp
        this.shape = shape
        refraction = 0.5f
        curve = 0.698f
        edge = 0.077f
        tint = Color.White.copy(alpha = 0.06f)
        saturation = 2.0f
        dispersion = 0.086f
        contrast = 1.5f
      },
    contentAlignment = contentAlignment,
    content = content,
  )
}

@Composable
private fun ImageFeed(
  tab: Int,
  state: androidx.compose.foundation.lazy.LazyListState,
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

/** Draws a fake landscape "photo" from a seed: gradient sky, sun, bokeh circles and mountains. */
@Composable
private fun FakePhoto(seed: Int, modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val rnd = Random(seed)
    val (c1, c2) = palettes[Math.floorMod(seed, palettes.size)]
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(c1, c2), start = Offset.Zero, end = Offset(w, h)))
    repeat(8) {
      drawCircle(
        color = Color.White.copy(alpha = 0.05f + rnd.nextFloat() * 0.12f),
        radius = 20f + rnd.nextFloat() * 110f,
        center = Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.7f),
      )
    }
    drawCircle(
      Color.White.copy(alpha = 0.85f),
      radius = h * 0.09f,
      center = Offset(w * (0.2f + rnd.nextFloat() * 0.6f), h * 0.28f),
    )
    for (layer in 0 until 3) {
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
      drawPath(path, Color.Black.copy(alpha = 0.18f + layer * 0.14f))
    }
  }
}

/** Colorful gradient + glow blobs so the glass always has something to refract (never flat black/gray). */
@Composable
private fun AmbientBackground(modifier: Modifier = Modifier) {
  Canvas(modifier) {
    val w = size.width
    val h = size.height
    drawRect(
      Brush.verticalGradient(
        listOf(Color(0xFF1B1464), Color(0xFF6A1B9A), Color(0xFF00695C), Color(0xFF0D47A1)),
      ),
    )
    fun glow(c: Color, cx: Float, cy: Float, r: Float) = drawCircle(
      brush = Brush.radialGradient(listOf(c.copy(alpha = 0.75f), Color.Transparent), center = Offset(cx, cy), radius = r),
      radius = r,
      center = Offset(cx, cy),
    )
    glow(Color(0xFFFF6B6B), w * 0.85f, h * 0.15f, w * 0.8f)
    glow(Color(0xFF42E695), w * 0.1f, h * 0.55f, w * 0.9f)
    glow(Color(0xFFFFC371), w * 0.9f, h * 0.9f, w * 0.8f)
  }
}
