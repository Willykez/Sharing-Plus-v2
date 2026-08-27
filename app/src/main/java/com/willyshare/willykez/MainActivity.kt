package com.willyshare.willykez

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.willyshare.willykez.data.ThemePrefs
import com.willyshare.willykez.data.ThemeState
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.nav.SparkApp
import com.willyshare.willykez.ui.theme.SparkTheme
import com.willyshare.willykez.util.NotificationHelper
import com.willyshare.willykez.util.ShareIntentHandler
import com.willyshare.willykez.util.isShareIntent

class MainActivity : ComponentActivity() {

  /** Holds the latest incoming share intent until the composition below picks it up. */
  var pendingShareIntent: Intent? = null
    private set

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    NotificationHelper.ensureChannels(this)
    if (intent?.isShareIntent() == true) pendingShareIntent = intent

    setContent {
      val viewModel: PulseViewModel = viewModel()
      val themePrefs = remember { ThemePrefs(this) }
      val themeState by themePrefs.state.collectAsState(initial = ThemeState())

      var handledIntent by remember { mutableStateOf<Intent?>(null) }
      LaunchedEffect(pendingShareIntent) {
        val shareIntent = pendingShareIntent
        if (shareIntent != null && shareIntent != handledIntent) {
          val files = ShareIntentHandler.resolveSharedFiles(this@MainActivity, shareIntent)
          if (files.isNotEmpty()) viewModel.setPendingSharedFiles(files)
          handledIntent = shareIntent
        }
      }

      SparkTheme(themeState = themeState) {
        SparkApp(viewModel = viewModel)
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.isShareIntent()) pendingShareIntent = intent
  }

  companion object {
    /** Plain "bring the app to front" intent, used by notification taps. */
    fun newIntent(context: Context): Intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
  }
}
