package com.danidu.ytplayer

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )
    super.onCreate(savedInstanceState)
    setContent { YtTheme { App() } }
  }

  // Don't keep playing audio when the app goes to the background.
  override fun onPause() {
    PlayerHost.webView?.let {
      it.evaluateJavascript("ytPause()", null)
      it.onPause()
    }
    super.onPause()
  }

  override fun onResume() {
    super.onResume()
    PlayerHost.webView?.onResume()
  }
}
