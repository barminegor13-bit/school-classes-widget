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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schoolwidget.classes.data.ColorUtils
import com.schoolwidget.classes.data.RichTextFormatter
import com.schoolwidget.classes.data.SampleData
import com.schoolwidget.classes.data.WidgetFontFamily
import com.schoolwidget.classes.data.WidgetStyleConfig

/**
 * Interactive rich-text & emoji editor allowing the user to:
 * - Add emojis from categorized tabs (New Year, School, Icons)
 * - Select ANY individual word (via clickable word chips) or the whole phrase
 * - Toggle Bold, Underline, Strikethrough, Italic, Font family, or Color on that specific word!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichTextEditorDialog(
  title: String,
  initialValue: String,
  placeholder: String,
  styleConfig: WidgetStyleConfig,
  showVariableHints: Boolean = false,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var rawText by remember { mutableStateOf(initialValue) }
  var selectedWordIndex by remember { mutableIntStateOf(-1) } // -1 = whole text, 0..N = specific word
  var selectedEmojiTab by remember { mutableIntStateOf(0) }

  val tokens = remember(rawText) { RichTextFormatter.tokenizeWords(rawText) }
  if (selectedWordIndex >= tokens.size) {
    selectedWordIndex = -1
  }

  fun applySimpleTag(tag: String) {
    if (rawText.isBlank()) return
    rawText = if (selectedWordIndex in tokens.indices) {
      RichTextFormatter.toggleWordSimpleTag(rawText, selectedWordIndex, tag)
    } else {
      val regex = Regex("""^<$tag>(.*)</$tag>$""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
      val trimmed = rawText.trim()
      if (regex.matches(trimmed)) {
        trimmed.replace(regex, "$1")
      } else {
        "<$tag>$trimmed</$tag>"
      }
    }
  }

  fun applyParamTag(tagName: String, paramValue: String?) {
    if (rawText.isBlank()) return
    rawText = if (selectedWordIndex in tokens.indices) {
      RichTextFormatter.setWordParamTag(rawText, selectedWordIndex, tagName, paramValue)
    } else {
      val stripRegex = Regex("""<$tagName=[^>]+>(.*?)</$tagName>""", RegexOption.IGNORE_CASE)
      var cleaned = rawText.trim()
      while (stripRegex.containsMatchIn(cleaned)) {
        cleaned = cleaned.replace(stripRegex, "$1")
      }
      if (paramValue.isNullOrBlank()) cleaned else "<$tagName=$paramValue>$cleaned</$tagName>"
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Live visual preview
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141824))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        ) {
          Column {
            Text(
              text = "Превью надписи:",
              color = Color(0xFF94A3B8),
              fontSize = 10.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val previewSource = rawText.ifBlank { placeholder }
            Text(
              text = RichTextFormatter.toComposeAnnotatedString(previewSource, styleConfig),
              color = if (rawText.isBlank()) Color(0xFF64748B) else Color(0xFFF8FAFC),
              fontSize = 17.sp,
            )
          }
        }

        // Plain text / markup input
        OutlinedTextField(
          value = RichTextFormatter.stripTags(rawText),
          onValueChange = { newPlain ->
            // If user edits plain words while no tags exist, direct replace; if tags existed, rebuild preserving unchanged word tokens!
            if (!RichTextFormatter.hasFormattingTags(rawText)) {
              rawText = newPlain
            } else {
              val oldTokens = RichTextFormatter.tokenizeWords(rawText)
              val newWords = newPlain.split(Regex("""\s+"""))
              if (newPlain.isBlank()) {
                rawText = ""
              } else {
                val merged = newWords.mapIndexed { idx, w ->
                  val old = oldTokens.getOrNull(idx)
                  if (old != null && old.cleanWord == w) {
                    old.rawToken
                  } else {
                    w
                  }
                }
                rawText = if (newPlain.endsWith(" ")) merged.joinToString(" ") + " " else merged.joinToString(" ")
              }
            }
          },
          label = { Text("Текст надписи") },
          placeholder = { Text(placeholder) },
          modifier = Modifier.fillMaxWidth(),
        )

        if (showVariableHints) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(
              onClick = { rawText = (rawText.trimEnd() + " {день}").trimStart() },
              label = { Text("+ {день}", fontSize = 11.sp) },
            )
            AssistChip(
              onClick = { rawText = (rawText.trimEnd() + " {уроков}").trimStart() },
              label = { Text("+ {уроков}", fontSize = 11.sp) },
            )
          }
        }

        // Emoji picker bar
        Text(
          text = "😊 Добавить смайл:",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SampleData.emojiGroups.forEachIndexed { idx, group ->
            FilterChip(
              selected = selectedEmojiTab == idx,
              onClick = { selectedEmojiTab = idx },
              label = { Text(group.title, fontSize = 11.sp) },
            )
          }
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SampleData.emojiGroups[selectedEmojiTab].emojis.forEach { emoji ->
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable {
                  rawText = if (rawText.isBlank()) emoji else "${rawText.trimEnd()} $emoji"
                },
              contentAlignment = Alignment.Center,
            ) {
              Text(text = emoji, fontSize = 18.sp)
            }
          }
        }

        HorizontalDivider()

        // Word selector for per-word formatting!
        Text(
          text = "✍️ Выберите слово (или весь текст) для изменения шрифта и стиля:",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
        )
        if (tokens.isEmpty()) {
          Text(
            text = "Сначала введите хотя бы одно слово выше",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            FilterChip(
              selected = selectedWordIndex == -1,
              onClick = { selectedWordIndex = -1 },
              label = { Text("Весь текст", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
            )
            tokens.forEach { token ->
              FilterChip(
                selected = selectedWordIndex == token.index,
                onClick = { selectedWordIndex = token.index },
                label = { Text(token.cleanWord, fontSize = 12.sp) },
              )
            }
          }

          // Formatting buttons: Bold, Underline, Strikethrough, Italic
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedButton(
              onClick = { applySimpleTag("b") },
              modifier = Modifier.weight(1f),
            ) {
              Text("B", fontWeight = FontWeight.ExtraBold)
            }
            OutlinedButton(
              onClick = { applySimpleTag("u") },
              modifier = Modifier.weight(1f),
            ) {
              Text("U", textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { applySimpleTag("s") },
              modifier = Modifier.weight(1f),
            ) {
              Text("S", textDecoration = TextDecoration.LineThrough, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { applySimpleTag("i") },
              modifier = Modifier.weight(1f),
            ) {
              Text("I", fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold)
            }
          }

          // Per-word Font family chips
          Text(
            text = if (selectedWordIndex == -1) "Шрифт всей фразы:" else "Шрифт выбранного слова:",
            style = MaterialTheme.typography.labelSmall,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AssistChip(
              onClick = { applyParamTag("font", null) },
              label = { Text("По умолч.", fontSize = 11.sp) },
            )
            WidgetFontFamily.entries.forEach { font ->
              AssistChip(
                onClick = { applyParamTag("font", font.systemName) },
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

          // Per-word Color swatches
          Text(
            text = if (selectedWordIndex == -1) "Цвет всей фразы:" else "Цвет выбранного слова:",
            style = MaterialTheme.typography.labelSmall,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AssistChip(
              onClick = { applyParamTag("color", null) },
              label = { Text("Авто", fontSize = 11.sp) },
            )
            SampleData.activeLessonPalette.forEach { preset ->
              val c = Color(ColorUtils.parseHexOrDefault(preset.hex, 0xFF34D399.toInt()))
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(c)
                  .border(1.dp, Color.Gray.copy(alpha = 0.5f), CircleShape)
                  .clickable { applyParamTag("color", preset.hex) }
              )
            }
          }

          if (RichTextFormatter.hasFormattingTags(rawText)) {
            TextButton(
              onClick = { rawText = RichTextFormatter.stripTags(rawText) },
            ) {
              Text("Очистить всё форматирование слов", fontSize = 12.sp)
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(rawText.trim()) }) {
        Text("Готово")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Отмена")
      }
    }
  )
}
