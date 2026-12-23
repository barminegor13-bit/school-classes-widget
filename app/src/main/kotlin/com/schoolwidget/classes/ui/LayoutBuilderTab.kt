package com.schoolwidget.classes.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schoolwidget.classes.data.CanvasElement
import com.schoolwidget.classes.data.CanvasElementKind
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.RichTextFormatter
import com.schoolwidget.classes.data.SampleData
import com.schoolwidget.classes.data.SchoolData
import com.schoolwidget.classes.data.TextHorizontalAlign
import com.schoolwidget.classes.data.WidgetFontFamily
import com.schoolwidget.classes.widget.WidgetSizePreset

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayoutBuilderTab(
  schoolData: SchoolData,
  viewModel: EditorViewModel,
  contentPadding: PaddingValues,
) {
  val layout = schoolData.customLayout
  val visibleElements = layout.elements.filter { it.visible }
  val hiddenBuiltIns = layout.elements.filter { !it.visible && it.kind.isBuiltIn }

  var selectedId by rememberSaveable {
    mutableStateOf(visibleElements.firstOrNull()?.id ?: "builtin_current_title")
  }
  val selectedElement = visibleElements.firstOrNull { it.id == selectedId } ?: visibleElements.firstOrNull()
  if (selectedElement != null && selectedElement.id != selectedId) {
    selectedId = selectedElement.id
  }

  var editingRichTextElement by remember { mutableStateOf<CanvasElement?>(null) }

  editingRichTextElement?.let { el ->
    val dialogTitle = when (el.kind) {
      CanvasElementKind.CUSTOM_TEXT -> "Редактор своей надписи"
      CanvasElementKind.BADGE -> "Свой текст статуса (пусто = авто)"
      CanvasElementKind.TIMER -> "Префикс перед таймером"
      CanvasElementKind.CURRENT_TITLE -> "Префикс перед текущим уроком"
      CanvasElementKind.NEXT_LESSON -> "Свой префикс вместо «Далее:»"
      CanvasElementKind.CURRENT_TIME -> "Время урока"
    }
    val placeholder = when (el.kind) {
      CanvasElementKind.CUSTOM_TEXT -> "🎄 С Новым годом! ✨"
      CanvasElementKind.TIMER -> "До звонка:"
      CanvasElementKind.NEXT_LESSON -> "Следующий 👉"
      else -> "Оставьте пустым для стандартного текста"
    }
    RichTextEditorDialog(
      title = dialogTitle,
      initialValue = el.customText,
      placeholder = placeholder,
      styleConfig = schoolData.style,
      showVariableHints = el.kind == CanvasElementKind.CUSTOM_TEXT || el.kind == CanvasElementKind.BADGE,
      onDismiss = { editingRichTextElement = null },
      onConfirm = { updatedText ->
        viewModel.updateCanvasElement(el.id) { it.copy(customText = updatedText) }
        editingRichTextElement = null
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(contentPadding),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Mode toggle card
    item {
      Card(
        colors = CardDefaults.cardColors(
          containerColor = if (layout.enabled) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
          }
        )
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "🧩 Режим свободного макета",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (layout.enabled) {
                "Активен: виджет использует ваше расположение и надписи"
              } else {
                "Включите или перетащите элемент ниже, чтобы настроить макет под себя"
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = layout.enabled,
            onCheckedChange = viewModel::setCustomLayoutEnabled,
          )
        }
      }
    }

    // Interactive Drag & Drop Widget Canvas
    item {
      Text(
        text = "Перетаскивайте надписи пальцем прямо по макету:",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Spacer(modifier = Modifier.height(6.dp))
      LiveWidgetPreviewCard(
        schoolData = schoolData,
        sizePreset = WidgetSizePreset.MEDIUM,
        forceCustomCanvas = true,
        interactiveEdit = true,
        selectedElementId = selectedElement?.id,
        onSelectElement = { id -> selectedId = id },
        onDragElement = { id, newX, newY ->
          selectedId = id
          viewModel.moveCanvasElement(id, newX, newY)
        },
      )
    }

    // Action buttons: Add custom label & Reset positions
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = {
            val newId = viewModel.addCustomTextElement()
            selectedId = newId
          },
          modifier = Modifier.weight(1f),
        ) {
          Text("➕ Своя надпись")
        }
        OutlinedButton(
          onClick = viewModel::resetCustomLayoutToDefault,
        ) {
          Text("↺ Сброс мест")
        }
      }
    }

    // Active element selector chips
    item {
      Text(
        text = "Надписи на виджете (нажмите для настройки):",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
      )
      Spacer(modifier = Modifier.height(4.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        visibleElements.forEach { el ->
          val label = if (el.kind == CanvasElementKind.CUSTOM_TEXT) {
            "✨ " + RichTextFormatter.stripTags(el.customText).ifBlank { "Своя надпись" }.take(18)
          } else {
            el.kind.title
          }
          FilterChip(
            selected = selectedElement?.id == el.id,
            onClick = { selectedId = el.id },
            label = { Text(label, fontSize = 12.sp) },
          )
        }
      }
    }

    // Inspector for currently selected element
    if (selectedElement != null) {
      item {
        Card {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (selectedElement.kind == CanvasElementKind.CUSTOM_TEXT) {
                  "Настройка своей надписи"
                } else {
                  "Элемент: ${selectedElement.kind.title}"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              TextButton(
                onClick = { viewModel.removeOrHideCanvasElement(selectedElement.id) }
              ) {
                Text(
                  text = if (selectedElement.kind.isBuiltIn) "👁 Скрыть" else "🗑 Удалить",
                  color = MaterialTheme.colorScheme.error,
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            if (selectedElement.kind != CanvasElementKind.CURRENT_TIME) {
              FilledTonalButton(
                onClick = { editingRichTextElement = selectedElement },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = if (selectedElement.kind == CanvasElementKind.CUSTOM_TEXT) {
                    "✍️ Изменить текст, шрифт слов и смайлы"
                  } else {
                    "✍️ Задать свой текст / префикс / смайлы"
                  }
                )
              }
            }

            // Alignment selector
            Text("Выравнивание и привязка:", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              TextHorizontalAlign.entries.forEach { alignOpt ->
                FilterChip(
                  selected = selectedElement.align == alignOpt,
                  onClick = {
                    val snappedX = when (alignOpt) {
                      TextHorizontalAlign.LEFT -> if (selectedElement.xPercent > 80f) 5f else selectedElement.xPercent
                      TextHorizontalAlign.CENTER -> 50f
                      TextHorizontalAlign.RIGHT -> if (selectedElement.xPercent < 20f) 95f else selectedElement.xPercent
                    }
                    viewModel.updateCanvasElement(selectedElement.id) {
                      it.copy(align = alignOpt, xPercent = snappedX)
                    }
                  },
                  label = { Text(alignOpt.title, fontSize = 12.sp) },
                )
              }
            }

            // Nudge buttons + precise X/Y sliders
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              AssistChip(
                onClick = {
                  viewModel.moveCanvasElement(
                    selectedElement.id,
                    selectedElement.xPercent - 3f,
                    selectedElement.yPercent,
                  )
                },
                label = { Text("◀ Левее") },
              )
              AssistChip(
                onClick = {
                  viewModel.moveCanvasElement(
                    selectedElement.id,
                    selectedElement.xPercent,
                    selectedElement.yPercent - 4f,
                  )
                },
                label = { Text("▲ Выше") },
              )
              AssistChip(
                onClick = {
                  viewModel.moveCanvasElement(
                    selectedElement.id,
                    selectedElement.xPercent,
                    selectedElement.yPercent + 4f,
                  )
                },
                label = { Text("▼ Ниже") },
              )
              AssistChip(
                onClick = {
                  viewModel.moveCanvasElement(
                    selectedElement.id,
                    selectedElement.xPercent + 3f,
                    selectedElement.yPercent,
                  )
                },
                label = { Text("Правее ▶") },
              )
            }

            Text(
              text = "По горизонтали (X): ${selectedElement.xPercent.toInt()}%  •  По вертикали (Y): ${selectedElement.yPercent.toInt()}%",
              style = MaterialTheme.typography.labelSmall,
            )
            Slider(
              value = selectedElement.yPercent,
              onValueChange = { newY ->
                viewModel.moveCanvasElement(selectedElement.id, selectedElement.xPercent, newY)
              },
              valueRange = 3f..96f,
            )

            // Font size for this element
            Text(
              text = "Размер шрифта этого блока: ${selectedElement.fontSizeSp.toInt()} sp",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = selectedElement.fontSizeSp,
              onValueChange = { sz ->
                viewModel.updateCanvasElement(selectedElement.id) { it.copy(fontSizeSp = sz) }
              },
              valueRange = 9f..30f,
            )

            // Font override for this whole block
            Text("Шрифт этого блока:", style = MaterialTheme.typography.labelMedium)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              FilterChip(
                selected = selectedElement.fontOverride.isBlank(),
                onClick = {
                  viewModel.updateCanvasElement(selectedElement.id) { it.copy(fontOverride = "") }
                },
                label = { Text("Общий", fontSize = 11.sp) },
              )
              WidgetFontFamily.entries.forEach { font ->
                FilterChip(
                  selected = selectedElement.fontOverride.equals(font.systemName, ignoreCase = true),
                  onClick = {
                    viewModel.updateCanvasElement(selectedElement.id) { it.copy(fontOverride = font.systemName) }
                  },
                  label = {
                    Text(
                      text = font.title,
                      fontFamily = RichTextFormatter.composeFontFamilyFor(font.systemName),
                      fontSize = 11.sp,
                    )
                  },
                )
              }
            }

            // Color override for this block
            Text("Цвет этого блока:", style = MaterialTheme.typography.labelMedium)
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              FilterChip(
                selected = selectedElement.customColorHex.isBlank(),
                onClick = {
                  viewModel.updateCanvasElement(selectedElement.id) { it.copy(customColorHex = "") }
                },
                label = { Text("Авто", fontSize = 11.sp) },
              )
              SampleData.activeLessonPalette.forEach { preset ->
                val isSel = selectedElement.customColorHex.equals(preset.hex, ignoreCase = true)
                val c = Color(ColorUtils.parseHexOrDefault(preset.hex, 0xFF34D399.toInt()))
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(c)
                    .border(
                      width = if (isSel) 3.dp else 1.dp,
                      color = if (isSel) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.5f),
                      shape = CircleShape,
                    )
                    .clickable {
                      viewModel.updateCanvasElement(selectedElement.id) { it.copy(customColorHex = preset.hex) }
                    }
                )
              }
            }
          }
        }
      }
    }

    // Hidden built-in elements recovery section
    if (hiddenBuiltIns.isNotEmpty()) {
      item {
        Card(
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
          )
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "Скрытые стандартные надписи (нажмите, чтобы вернуть):",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              hiddenBuiltIns.forEach { hidden ->
                AssistChip(
                  onClick = {
                    viewModel.restoreBuiltInElement(hidden.id)
                    selectedId = hidden.id
                  },
                  label = { Text("➕ ${hidden.kind.title}") },
                )
              }
            }
          }
        }
      }
    }
  }
}
