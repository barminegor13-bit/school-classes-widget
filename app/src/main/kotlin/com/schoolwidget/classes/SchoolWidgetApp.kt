package com.schoolwidget.classes

import android.app.Application
import com.schoolwidget.classes.widget.SchoolWidgetManager

class SchoolWidgetApp : Application() {
  override fun onCreate() {
    super.onCreate()
    SchoolWidgetManager.ensureInitialized(this)
  }
}
