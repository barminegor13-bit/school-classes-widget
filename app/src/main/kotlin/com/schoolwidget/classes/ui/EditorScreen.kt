package com.schoolwidget.classes.ui

import android.app.AlarmManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schoolwidget.classes.data.BellSlot
import com.schoolwidget.classes.data.BorderStyle
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.DemoMode
import com.schoolwidget.classes.data.FontScaleMode
import com.schoolwidget.classes.data.GradientDirection
import com.schoolwidget.classes.data.RichTextFormatter
import com.schoolwidget.classes.data.SampleData
import com.schoolwidget.classes.data.SchoolData
import com.schoolwidget.classes.data.SnowDensity
import com.schoolwidget.classes.data.TimeUtils
import com.schoolwidget.classes.data.WidgetFontFamily
import com.schoolwidget.classes.widget.WidgetBridge
import com.schoolwidget.classes.widget.WidgetSizePreset

private enum class EditorTab(val title: String, val iconText: String) {
  PREVIEW("Виджет", "📱"),
  LAYOUT("Макет", "🧩"),
  BELLS("Звонки", "⏰"),
  SCHEDULE("Уроки", "📚"),
  STYLE("Стиль", "🎨"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorAppScreen(viewModel: EditorViewModel = viewModel()) {
  val schoolData by viewModel.schoolData.collectAsState()
  val selectedDay by viewModel.selectedDay.collectAsState()
  var currentTabOrdinal by rememberSaveable { mutableIntStateOf(0) }
  val currentTab = EditorTab.entries[currentTabOrdinal.coerceIn(0, EditorTab.entries.lastIndex)]
  val context = LocalContext.current

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "Уроки и Звонки ✨",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = when (currentTab) {
                EditorTab.PREVIEW -> "Живое превью, новогодний снег и добавление виджета"
                EditorTab.LAYOUT -> "Своё расположение текста, скрытие и кастомные надписи"
                EditorTab.BELLS -> "Своё время звонков и перемен на каждый день"
                EditorTab.SCHEDULE -> "Предметы, смайлы и форматирование слов"
                EditorTab.STYLE -> "Градиенты, шрифты, цвета, рамки и снежинки"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      )
    },
    bottomBar = {
      NavigationBar {
        EditorTab.entries.forEachIndexed { index, tab ->
          NavigationBarItem(
            selected = currentTabOrdinal == index,
            onClick = { currentTabOrdinal = index },
            icon = { Text(text = tab.iconText, fontSize = 17.sp) },
            label = { Text(text = tab.title, fontSize = 11.sp, maxLines = 1) },
          )
        }
      }
    }
  ) { innerPadding ->
    when (currentTab) {
      EditorTab.PREVIEW -> PreviewAndGuideTab(
        schoolData = schoolData,
        onSetDemoMode = viewModel::setDemoMode,
        onToggleSnow = viewModel::setSnowflakesEnabled,
        onLoadSample = {
          viewModel.loadSampleSchedule()
          Toast.makeText(context, "Загружен пример с разным временем по дням!", Toast.LENGTH_SHORT).show()
        },
        onNavigateTab = { currentTabOrdinal = it.ordinal },
        contentPadding = innerPadding,
      )
      EditorTab.LAYOUT -> LayoutBuilderTab(
        schoolData = schoolData,
        viewModel = viewModel,
        contentPadding = innerPadding,
      )
      EditorTab.BELLS -> BellsEditorTab(
        schoolData = schoolData,
        selectedDay = selectedDay,
        onSelectDay = viewModel::selectDay,
        onUpdateBellForDay = viewModel::updateBellTimeForDay,
        onAddBellForDay = viewModel::addBellSlotForDay,
        onRemoveBellForDay = viewModel::removeBellSlotForDay,
        onCopyDayBells = viewModel::copyDayBells,
        onApplyDayBellsToDays = viewModel::applyDayBellsToDays,
        contentPadding = innerPadding,
      )
      EditorTab.SCHEDULE -> ScheduleEditorTab(
        schoolData = schoolData,
        selectedDay = selectedDay,
        onSelectDay = viewModel::selectDay,
        onUpdateLesson = viewModel::updateLesson,
        onUpdateBellForDay = viewModel::updateBellTimeForDay,
        onAddBellForDay = viewModel::addBellSlotForDay,
        onClearDay = viewModel::clearDay,
        onCopyDay = viewModel::copyDaySchedule,
        contentPadding = innerPadding,
      )
      EditorTab.STYLE -> StyleCustomizationTab(
        schoolData = schoolData,
        viewModel = viewModel,
        contentPadding = innerPadding,
      )
    }
  }
}

private fun showTimePicker(context: Context, initialMinutes: Int, onPicked: (Int) -> Unit) {
  val initH = (initialMinutes / 60).coerceIn(0, 23)
  val initM = (initialMinutes % 60).coerceIn(0, 59)
  TimePickerDialog(
    context,
    { _, hourOfDay, minute ->
      onPicked(hourOfDay * 60 + minute)
    },
    initH,
    initM,
    true,
  ).show()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewAndGuideTab(
  schoolData: SchoolData,
  onSetDemoMode: (DemoMode) -> Unit,
  onToggleSnow: (Boolean) -> Unit,
  onLoadSample: () -> Unit,
  onNavigateTab: (EditorTab) -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  var previewSizeOrdinal by rememberSaveable { mutableIntStateOf(WidgetSizePreset.MEDIUM.ordinal) }
  val previewSize = WidgetSizePreset.entries[previewSizeOrdinal]
  var showResetSampleDialog by remember { mutableStateOf(false) }

  if (showResetSampleDialog) {
    AlertDialog(
      onDismissRequest = { showResetSampleDialog = false },
      title = { Text("Загрузить пример расписания?") },
      text = {
        Text("Текущие звонки и предметы заменятся школьным примером с разным временем по дням (Пн с 08:00, Вт–Пт с 08:30, Сб сокращённая с 09:00). Ваши настройки стиля и макета сохранятся.")
      },
      confirmButton = {
        Button(onClick = {
          showResetSampleDialog = false
          onLoadSample()
        }) {
          Text("Загрузить пример")
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetSampleDialog = false }) {
          Text("Отмена")
        }
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = "Превью виджета (${previewSize.title})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        WidgetSizePreset.entries.forEach { preset ->
          FilterChip(
            selected = previewSize == preset,
            onClick = { previewSizeOrdinal = preset.ordinal },
            label = { Text(preset.title) },
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      LiveWidgetPreviewCard(
        schoolData = schoolData,
        sizePreset = previewSize,
      )
    }

    // Quick New Year Snowfall & Layout Constructor banner
    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "❄️ Новогодние падающие снежинки",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Живая плавная анимация снега прямо на виджете рабочего стола",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = schoolData.style.snowflakesEnabled,
              onCheckedChange = onToggleSnow,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = { onNavigateTab(EditorTab.LAYOUT) },
              modifier = Modifier.weight(1f),
            ) {
              Text("🧩 Конструктор макета", fontSize = 12.sp)
            }
            FilledTonalButton(
              onClick = { onNavigateTab(EditorTab.STYLE) },
              modifier = Modifier.weight(1f),
            ) {
              Text("🎨 Градиенты и шрифты", fontSize = 12.sp)
            }
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "Режим проверки (отображается и на виджете)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = "Можно включить тест урока или перемены, чтобы проверить цвета и таймер даже вечером или в выходной. Для обычной работы оставьте «Реальное время».",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(8.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            DemoMode.entries.forEach { mode ->
              FilterChip(
                selected = schoolData.demoMode == mode,
                onClick = { onSetDemoMode(mode) },
                label = { Text(mode.title) },
              )
            }
          }
        }
      }
    }

    item {
      Card {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Добавить виджет на рабочий стол",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Выберите подходящий размер. После добавления любой виджет можно свободно растягивать за края на рабочем столе смартфона!",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))

          WidgetSizePreset.entries.forEach { preset ->
            FilledTonalButton(
              onClick = {
                val pinned = WidgetBridge.requestPinWidget(context, preset)
                if (!pinned) {
                  Toast.makeText(
                    context,
                    "Зажмите пустое место на рабочем столе → Виджеты → «Уроки и Звонки»",
                    Toast.LENGTH_LONG
                  ).show()
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
              ) {
                Text("➕ ${preset.title}", fontWeight = FontWeight.Bold)
                Text(preset.subtitle, style = MaterialTheme.typography.labelSmall)
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          OutlinedButton(
            onClick = {
              WidgetBridge.refreshAllWidgets(context)
              Toast.makeText(context, "Все виджеты обновлены!", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("🔄 Обновить уже добавленные виджеты")
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val exactAllowed = alarmManager?.canScheduleExactAlarms() == true
            if (!exactAllowed) {
              Spacer(modifier = Modifier.height(8.dp))
              OutlinedButton(
                onClick = {
                  try {
                    context.startActivity(
                      Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                      }
                    )
                  } catch (_: Exception) {
                  }
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("⚡ Разрешить точное переключение по секунде звонка")
              }
            }
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        )
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "📖 Краткий гид по всем функциям",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "• Вкладка «Макет» — перетаскивайте надписи пальцем в любое место виджета, скрывайте лишние и добавляйте свои кастомные надписи!",
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            text = "• Вкладка «Звонки» и «Уроки» — своё время на каждый день недели. Нажмите кнопку «✍️✨» рядом с любым предметом, чтобы добавить смайлы или сделать отдельные слова жирными, подчёркнутыми, зачёркнутыми или другим шрифтом!",
            style = MaterialTheme.typography.bodySmall,
          )
          Text(
            text = "• Вкладка «Стиль» — градиенты, праздничные рамки, смена шрифта всего виджета и переключатель падающих новогодних снежинок ❄️.",
            style = MaterialTheme.typography.bodySmall,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = { onNavigateTab(EditorTab.SCHEDULE) },
              modifier = Modifier.weight(1f),
            ) {
              Text("К расписанию")
            }
            OutlinedButton(
              onClick = { showResetSampleDialog = true },
              modifier = Modifier.weight(1f),
            ) {
              Text("Сбросить к примеру")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BellsEditorTab(
  schoolData: SchoolData,
  selectedDay: Int,
  onSelectDay: (Int) -> Unit,
  onUpdateBellForDay: (Int, Int, Int, Int) -> Unit,
  onAddBellForDay: (Int) -> Unit,
  onRemoveBellForDay: (Int, Int) -> Unit,
  onCopyDayBells: (Int, Int) -> Unit,
  onApplyDayBellsToDays: (Int, List<Int>) -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  val bells = schoolData.bellsForDay(selectedDay)
  var showCopyFromDialog by remember { mutableStateOf(false) }
  var showApplyToDialog by remember { mutableStateOf(false) }

  if (showCopyFromDialog) {
    AlertDialog(
      onDismissRequest = { showCopyFromDialog = false },
      title = { Text("Скопировать звонки в ${TimeUtils.dayFullName(selectedDay).lowercase()}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Выберите день, чьё время уроков нужно скопировать:",
            style = MaterialTheme.typography.bodySmall,
          )
          (1..7).filter { it != selectedDay }.forEach { sourceDay ->
            val srcBells = schoolData.bellsForDay(sourceDay)
            val summary = srcBells.firstOrNull()?.let { first ->
              "${first.startText()}..${srcBells.last().endText()} (${srcBells.size} ур.)"
            } ?: "пусто"
            OutlinedButton(
              onClick = {
                onCopyDayBells(sourceDay, selectedDay)
                showCopyFromDialog = false
                Toast.makeText(
                  context,
                  "Звонки скопированы из: ${TimeUtils.dayFullName(sourceDay)}",
                  Toast.LENGTH_SHORT
                ).show()
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("${TimeUtils.dayFullName(sourceDay)} • $summary")
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showCopyFromDialog = false }) { Text("Закрыть") }
      }
    )
  }

  if (showApplyToDialog) {
    AlertDialog(
      onDismissRequest = { showApplyToDialog = false },
      title = { Text("Применить звонки (${TimeUtils.dayShortName(selectedDay)}) на другие дни") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(
            onClick = {
              onApplyDayBellsToDays(selectedDay, listOf(1, 2, 3, 4, 5))
              showApplyToDialog = false
              Toast.makeText(context, "Звонки применены на Пн–Пт", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("На будни (Пн – Пт)")
          }
          FilledTonalButton(
            onClick = {
              onApplyDayBellsToDays(selectedDay, listOf(1, 2, 3, 4, 5, 6))
              showApplyToDialog = false
              Toast.makeText(context, "Звонки применены на Пн–Сб", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("На учебную неделю (Пн – Сб)")
          }
          FilledTonalButton(
            onClick = {
              onApplyDayBellsToDays(selectedDay, (1..7).toList())
              showApplyToDialog = false
              Toast.makeText(context, "Звонки применены на все дни недели", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("На все 7 дней (Пн – Вс)")
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showApplyToDialog = false }) { Text("Отмена") }
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        (1..7).forEach { day ->
          val dayBells = schoolData.bellsForDay(day)
          val firstStart = dayBells.firstOrNull()?.startText() ?: "--:--"
          FilterChip(
            selected = selectedDay == day,
            onClick = { onSelectDay(day) },
            label = {
              Text(
                text = "${TimeUtils.dayShortName(day)} • $firstStart",
                fontWeight = if (selectedDay == day) FontWeight.Bold else FontWeight.Normal,
              )
            },
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Звонки: ${TimeUtils.dayFullName(selectedDay)}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Меняются только для выбранного дня",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
      )

      Spacer(modifier = Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { showCopyFromDialog = true },
          modifier = Modifier.weight(1f),
        ) {
          Text("Вставить из дня…", fontSize = 12.sp)
        }
        OutlinedButton(
          onClick = { showApplyToDialog = true },
          modifier = Modifier.weight(1f),
        ) {
          Text("На другие дни…", fontSize = 12.sp)
        }
      }
    }

    itemsIndexed(bells, key = { _, b -> "${selectedDay}_bell_${b.number}" }) { index, bell ->
      BellSlotCard(
        bell = bell,
        canDelete = bells.size > 1,
        onPickStart = {
          showTimePicker(context, bell.startMinutes) { newStart ->
            val duration = bell.durationMinutes.coerceAtLeast(30)
            val newEnd = if (bell.endMinutes > newStart) bell.endMinutes else (newStart + duration)
            onUpdateBellForDay(selectedDay, bell.number, newStart, newEnd)
          }
        },
        onPickEnd = {
          showTimePicker(context, bell.endMinutes) { newEnd ->
            val adjustedStart = bell.startMinutes.coerceAtMost((newEnd - 5).coerceAtLeast(0))
            onUpdateBellForDay(selectedDay, bell.number, adjustedStart, newEnd)
          }
        },
        onShiftMinutes = { delta ->
          val ns = (bell.startMinutes + delta).coerceIn(0, 23 * 60 + 40)
          val ne = (bell.endMinutes + delta).coerceIn(ns + 5, 23 * 60 + 59)
          onUpdateBellForDay(selectedDay, bell.number, ns, ne)
        },
        onDelete = { onRemoveBellForDay(selectedDay, bell.number) },
      )

      val nextBell = bells.getOrNull(index + 1)
      if (nextBell != null) {
        val breakMinutes = nextBell.startMinutes - bell.endMinutes
        val isOverlap = breakMinutes < 0
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 12.dp, end = 12.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          Text(
            text = if (isOverlap) {
              "⚠️ Внимание: следующий урок начинается раньше конца этого (${nextBell.startText()} < ${bell.endText()})"
            } else if (breakMinutes == 0) {
              "⏱ Без перемены (${bell.endText()})"
            } else {
              "☕ Перемена: $breakMinutes мин (${bell.endText()} – ${nextBell.startText()})"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (isOverlap) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    item {
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = { onAddBellForDay(selectedDay) },
        enabled = bells.size < 12,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("➕ Добавить ${bells.size + 1}-й урок в этот день")
      }
    }
  }
}

@Composable
private fun BellSlotCard(
  bell: BellSlot,
  canDelete: Boolean,
  onPickStart: () -> Unit,
  onPickEnd: () -> Unit,
  onShiftMinutes: (Int) -> Unit,
  onDelete: () -> Unit,
) {
  Card {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${bell.number}-й урок (${bell.durationMinutes} мин)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          AssistChip(onClick = { onShiftMinutes(-5) }, label = { Text("-5м") })
          AssistChip(onClick = { onShiftMinutes(+5) }, label = { Text("+5м") })
          if (canDelete) {
            TextButton(onClick = onDelete) {
              Text("✕", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilledTonalButton(
          onClick = onPickStart,
          modifier = Modifier.weight(1f),
        ) {
          Text("Начало: ${bell.startText()}", fontWeight = FontWeight.Bold)
        }
        Text("—")
        FilledTonalButton(
          onClick = onPickEnd,
          modifier = Modifier.weight(1f),
        ) {
          Text("Конец: ${bell.endText()}", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun ScheduleEditorTab(
  schoolData: SchoolData,
  selectedDay: Int,
  onSelectDay: (Int) -> Unit,
  onUpdateLesson: (Int, Int, String, String) -> Unit,
  onUpdateBellForDay: (Int, Int, Int, Int) -> Unit,
  onAddBellForDay: (Int) -> Unit,
  onClearDay: (Int) -> Unit,
  onCopyDay: (Int, Int, Boolean) -> Unit,
  contentPadding: PaddingValues,
) {
  val context = LocalContext.current
  val bells = schoolData.bellsForDay(selectedDay)
  val entriesForDay = schoolData.weeklySchedule[selectedDay].orEmpty().associateBy { it.slotNumber }
  var showCopyDialog by remember { mutableStateOf(false) }
  var copyBellsToo by remember { mutableStateOf(true) }
  var richEditingSlot by remember { mutableStateOf<Int?>(null) }

  richEditingSlot?.let { slotNum ->
    val curEntry = entriesForDay[slotNum]
    RichTextEditorDialog(
      title = "$slotNum-й урок — смайлы и стиль слов",
      initialValue = curEntry?.subject.orEmpty(),
      placeholder = "Напр.: 📐 Алгебра контрольная",
      styleConfig = schoolData.style,
      onDismiss = { richEditingSlot = null },
      onConfirm = { formattedSubject ->
        onUpdateLesson(selectedDay, slotNum, formattedSubject, curEntry?.room.orEmpty())
        richEditingSlot = null
      }
    )
  }

  if (showCopyDialog) {
    AlertDialog(
      onDismissRequest = { showCopyDialog = false },
      title = { Text("Скопировать из другого дня") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Скопировать вместе со временем звонков",
              style = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f),
            )
            Switch(checked = copyBellsToo, onCheckedChange = { copyBellsToo = it })
          }
          HorizontalDivider()
          (1..7).filter { it != selectedDay }.forEach { sourceDay ->
            val count = schoolData.weeklySchedule[sourceDay].orEmpty()
              .count { RichTextFormatter.stripTags(it.subject).isNotBlank() }
            val firstStart = schoolData.bellsForDay(sourceDay).firstOrNull()?.startText() ?: ""
            OutlinedButton(
              onClick = {
                onCopyDay(sourceDay, selectedDay, copyBellsToo)
                showCopyDialog = false
                Toast.makeText(context, "Скопировано из: ${TimeUtils.dayFullName(sourceDay)}", Toast.LENGTH_SHORT).show()
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("${TimeUtils.dayFullName(sourceDay)} ($count ур., с $firstStart)")
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showCopyDialog = false }) { Text("Закрыть") }
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        (1..7).forEach { day ->
          val count = schoolData.weeklySchedule[day].orEmpty()
            .count { RichTextFormatter.stripTags(it.subject).isNotBlank() }
          val label = if (count > 0) "${TimeUtils.dayShortName(day)} ($count)" else TimeUtils.dayShortName(day)
          FilterChip(
            selected = selectedDay == day,
            onClick = { onSelectDay(day) },
            label = { Text(label, fontWeight = if (selectedDay == day) FontWeight.Bold else FontWeight.Normal) },
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = TimeUtils.dayFullName(selectedDay),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Кнопка «✍️✨» позволяет добавить смайлы и выделить отдельные слова (жирным, подчёркиванием, зачёркиванием, шрифтом)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(onClick = { showCopyDialog = true }) {
          Text("Вставить из дня…")
        }
        TextButton(onClick = { onClearDay(selectedDay) }) {
          Text("Очистить", color = MaterialTheme.colorScheme.error)
        }
      }
    }

    itemsIndexed(bells, key = { _, b -> "${selectedDay}_${b.number}" }) { _, bell ->
      val entry = entriesForDay[bell.number]
      val subjectVal = entry?.subject.orEmpty()
      val roomVal = entry?.room.orEmpty()
      val hasWordTags = RichTextFormatter.hasFormattingTags(subjectVal)

      Card {
        Column(modifier = Modifier.padding(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${bell.number}-й урок",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AssistChip(
                onClick = { richEditingSlot = bell.number },
                label = { Text("✍️✨", fontSize = 12.sp) },
              )
              AssistChip(
                onClick = {
                  showTimePicker(context, bell.startMinutes) { newStart ->
                    val duration = bell.durationMinutes.coerceAtLeast(30)
                    val newEnd = if (bell.endMinutes > newStart) bell.endMinutes else (newStart + duration)
                    onUpdateBellForDay(selectedDay, bell.number, newStart, newEnd)
                  }
                },
                label = { Text("⏰ ${bell.startText()}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
              )
              Text("–")
              AssistChip(
                onClick = {
                  showTimePicker(context, bell.endMinutes) { newEnd ->
                    val adjustedStart = bell.startMinutes.coerceAtMost((newEnd - 5).coerceAtLeast(0))
                    onUpdateBellForDay(selectedDay, bell.number, adjustedStart, newEnd)
                  }
                },
                label = { Text(bell.endText(), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
              )
            }
          }

          if (hasWordTags) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .clickable { richEditingSlot = bell.number }
                .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
              Text(
                text = RichTextFormatter.toComposeAnnotatedString(subjectVal, schoolData.style),
                fontSize = 15.sp,
              )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedTextField(
              value = RichTextFormatter.stripTags(subjectVal),
              onValueChange = { newPlain ->
                val merged = RichTextFormatter.mergePlainEditPreservingWordTags(subjectVal, newPlain)
                onUpdateLesson(selectedDay, bell.number, merged, roomVal)
              },
              label = { Text("Предмет") },
              placeholder = { Text("Напр.: Математика") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = roomVal,
              onValueChange = { newRoom ->
                onUpdateLesson(selectedDay, bell.number, subjectVal, newRoom)
              },
              label = { Text("Каб.") },
              placeholder = { Text("204") },
              singleLine = true,
              modifier = Modifier.width(88.dp),
            )
          }
        }
      }
    }

    item {
      OutlinedButton(
        onClick = { onAddBellForDay(selectedDay) },
        enabled = bells.size < 12,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("➕ Добавить ${bells.size + 1}-й слот урока в этот день")
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleCustomizationTab(
  schoolData: SchoolData,
  viewModel: EditorViewModel,
  contentPadding: PaddingValues,
) {
  val style = schoolData.style
  var customLessonHex by remember(style.activeLessonColorHex) { mutableStateOf(style.activeLessonColorHex) }
  var customBreakHex by remember(style.activeBreakColorHex) { mutableStateOf(style.activeBreakColorHex) }
  var customGradStart by remember(style.gradientStartHex) { mutableStateOf(style.gradientStartHex) }
  var customGradEnd by remember(style.gradientEndHex) { mutableStateOf(style.gradientEndHex) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      LiveWidgetPreviewCard(
        schoolData = schoolData,
        sizePreset = WidgetSizePreset.MEDIUM,
      )
    }

    // 1. New Year Falling Snowflakes section
    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        )
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "❄️ Падающие снежинки на виджете",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Новогодний снегопад прямо на рабочем столе (не тратит заряд при выключенном экране)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = style.snowflakesEnabled,
              onCheckedChange = viewModel::setSnowflakesEnabled,
            )
          }

          if (style.snowflakesEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Интенсивность снегопада:", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              SnowDensity.entries.forEach { d ->
                FilterChip(
                  selected = style.snowDensity == d,
                  onClick = { viewModel.setSnowDensity(d) },
                  label = { Text(d.title) },
                )
              }
            }
          }
        }
      }
    }

    // 2. Gradient & Background section
    item {
      Card {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "🌈 Градиент на фоне виджета",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Switch(
              checked = style.useGradient,
              onCheckedChange = { enabled ->
                viewModel.updateStyle { it.copy(useGradient = enabled) }
              }
            )
          }

          if (style.useGradient) {
            Text("Готовые градиенты:", style = MaterialTheme.typography.labelMedium)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SampleData.gradientPresets.forEach { preset ->
                val c1 = Color(ColorUtils.parseHexOrDefault(preset.startHex, 0xFF0F172A.toInt()))
                val c2 = Color(ColorUtils.parseHexOrDefault(preset.centerHex, 0xFF1E1B4B.toInt()))
                val c3 = Color(ColorUtils.parseHexOrDefault(preset.endHex, 0xFF064E3B.toInt()))
                val isSel = style.gradientStartHex.equals(preset.startHex, true) &&
                  style.gradientEndHex.equals(preset.endHex, true)
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(c1, c2, c3)))
                    .border(
                      width = if (isSel) 2.5.dp else 1.dp,
                      color = if (isSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.25f),
                      shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { viewModel.applyGradientPreset(preset) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                  Text(
                    text = preset.name,
                    color = if (preset.isLight) Color(0xFF0F172A) else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }

            Text("Направление градиента:", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              GradientDirection.entries.forEach { dir ->
                FilterChip(
                  selected = style.gradientDirection == dir,
                  onClick = { viewModel.updateStyle { it.copy(gradientDirection = dir) } },
                  label = { Text(dir.title, fontSize = 12.sp) },
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = customGradStart,
                onValueChange = { raw ->
                  customGradStart = raw
                  val norm = if (raw.startsWith("#")) raw else "#$raw"
                  if (ColorUtils.isValidHex(norm)) {
                    viewModel.updateStyle { it.copy(gradientStartHex = norm.uppercase(), gradientCenterHex = "") }
                  }
                },
                label = { Text("Цвет 1 (#HEX)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = customGradEnd,
                onValueChange = { raw ->
                  customGradEnd = raw
                  val norm = if (raw.startsWith("#")) raw else "#$raw"
                  if (ColorUtils.isValidHex(norm)) {
                    viewModel.updateStyle { it.copy(gradientEndHex = norm.uppercase(), gradientCenterHex = "") }
                  }
                },
                label = { Text("Цвет 2 (#HEX)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }
          } else {
            Text("Однотонный фон:", style = MaterialTheme.typography.labelMedium)
            ColorSwatchesRow(
              presets = SampleData.backgroundPalette,
              selectedHex = style.backgroundColorHex,
              onSelect = { hex -> viewModel.setBackgroundPreset(hex) }
            )
          }

          Text("Непрозрачность фона: ${style.backgroundOpacityPercent}%", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = style.backgroundOpacityPercent.toFloat(),
            onValueChange = { v -> viewModel.updateStyle { it.copy(backgroundOpacityPercent = v.toInt()) } },
            valueRange = 25f..100f,
          )

          Text("Скругление углов: ${style.cornerRadiusDp} dp", style = MaterialTheme.typography.bodyMedium)
          Slider(
            value = style.cornerRadiusDp.toFloat(),
            onValueChange = { v -> viewModel.updateStyle { it.copy(cornerRadiusDp = v.toInt()) } },
            valueRange = 0f..32f,
          )

          Text("Рамка виджета:", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BorderStyle.entries.forEach { b ->
              FilterChip(
                selected = style.borderStyle == b,
                onClick = { viewModel.updateStyle { it.copy(borderStyle = b) } },
                label = { Text(b.title, fontSize = 12.sp) },
              )
            }
          }
        }
      }
    }

    // 3. Global Font Family & Text Styling
    item {
      Card {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "🔤 Шрифт всего виджета",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Меняет шрифт сразу у всех надписей (а отдельные слова можно стилизовать через кнопку «✍️✨» в Уроках и Макете):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            WidgetFontFamily.entries.forEach { font ->
              FilterChip(
                selected = style.globalFont == font,
                onClick = { viewModel.updateStyle { it.copy(globalFont = font) } },
                label = {
                  Text(
                    text = font.title,
                    fontFamily = RichTextFormatter.composeFontFamilyFor(font.systemName),
                  )
                },
              )
            }
          }

          Text("Глобальный стиль букв:", style = MaterialTheme.typography.labelMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = style.globalBold,
              onClick = { viewModel.updateStyle { it.copy(globalBold = !it.globalBold) } },
              label = { Text("B Всё жирным", fontWeight = FontWeight.Bold) },
            )
            FilterChip(
              selected = style.globalItalic,
              onClick = { viewModel.updateStyle { it.copy(globalItalic = !it.globalItalic) } },
              label = { Text("I Курсив", fontStyle = FontStyle.Italic) },
            )
            FilterChip(
              selected = style.globalUnderline,
              onClick = { viewModel.updateStyle { it.copy(globalUnderline = !it.globalUnderline) } },
              label = { Text("U Подчеркнуть", textDecoration = TextDecoration.Underline) },
            )
          }

          Text("Общий масштаб текста:", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FontScaleMode.entries.forEach { mode ->
              FilterChip(
                selected = style.fontScaleMode == mode,
                onClick = { viewModel.setFontScale(mode) },
                label = { Text(mode.title) },
              )
            }
          }
        }
      }
    }

    // 4. Active lesson & break colors
    item {
      Card {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "Цвет текущего урока, времени и таймера",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(8.dp))
          ColorSwatchesRow(
            presets = SampleData.activeLessonPalette,
            selectedHex = style.activeLessonColorHex,
            onSelect = { hex ->
              viewModel.updateStyle { it.copy(activeLessonColorHex = hex) }
            }
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = customLessonHex,
            onValueChange = { raw ->
              customLessonHex = raw
              val normalized = if (raw.startsWith("#")) raw else "#$raw"
              if (ColorUtils.isValidHex(normalized)) {
                viewModel.updateStyle { it.copy(activeLessonColorHex = normalized.uppercase()) }
              }
            },
            label = { Text("Свой HEX-цвет урока (#RRGGBB)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    item {
      Card {
        Column(modifier = Modifier.padding(14.dp)) {
          Text(
            text = "Цвет во время перемены",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(8.dp))
          ColorSwatchesRow(
            presets = SampleData.breakPalette,
            selectedHex = style.activeBreakColorHex,
            onSelect = { hex ->
              viewModel.updateStyle { it.copy(activeBreakColorHex = hex) }
            }
          )
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = customBreakHex,
            onValueChange = { raw ->
              customBreakHex = raw
              val normalized = if (raw.startsWith("#")) raw else "#$raw"
              if (ColorUtils.isValidHex(normalized)) {
                viewModel.updateStyle { it.copy(activeBreakColorHex = normalized.uppercase()) }
              }
            },
            label = { Text("Свой HEX-цвет перемены (#RRGGBB)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // 5. Extra switches & reset
    item {
      Card {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Показывать номер кабинета", modifier = Modifier.weight(1f))
            Switch(
              checked = style.showRoomNumbers,
              onCheckedChange = { checked ->
                viewModel.updateStyle { it.copy(showRoomNumbers = checked) }
              }
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Показывать перемену в строке следующего урока", modifier = Modifier.weight(1f))
            Switch(
              checked = style.showBreakInNextLine,
              onCheckedChange = { checked ->
                viewModel.updateStyle { it.copy(showBreakInNextLine = checked) }
              }
            )
          }

          Spacer(modifier = Modifier.height(12.dp))
          OutlinedButton(
            onClick = viewModel::resetStyleToDefault,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Сбросить оформление по умолчанию")
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorSwatchesRow(
  presets: List<SampleData.ColorPreset>,
  selectedHex: String,
  onSelect: (String) -> Unit,
) {
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    presets.forEach { preset ->
      val isSelected = preset.hex.equals(selectedHex, ignoreCase = true)
      val swatchColor = Color(ColorUtils.parseHexOrDefault(preset.hex, 0xFF34D399.toInt()))
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .clickable { onSelect(preset.hex) }
          .padding(4.dp),
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
              width = if (isSelected) 3.dp else 1.dp,
              color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
              shape = CircleShape,
            ),
          contentAlignment = Alignment.Center,
        ) {
          if (isSelected) {
            val checkColor = if (
              preset.hex.equals("#FFFFFF", true) ||
              preset.hex.equals("#F8FAFC", true) ||
              preset.hex.equals("#FDE047", true)
            ) {
              Color.Black
            } else {
              Color.White
            }
            Text("✓", color = checkColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = preset.name,
          style = MaterialTheme.typography.labelSmall,
        )
      }
    }
  }
}
