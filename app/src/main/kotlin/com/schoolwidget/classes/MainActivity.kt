package com.schoolwidget.classes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.schoolwidget.classes.ui.EditorAppScreen
import com.schoolwidget.classes.ui.theme.Theme
import com.schoolwidget.classes.widget.SchoolWidgetManager

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    SchoolWidgetManager.ensureInitialized(applicationContext)

    enableEdgeToEdge()
    setContent {
      Theme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          EditorAppScreen()
        }
      }
    }
  }
}
