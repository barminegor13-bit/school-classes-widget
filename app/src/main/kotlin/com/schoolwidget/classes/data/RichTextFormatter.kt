package com.schoolwidget.classes.data

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

/**
 * Parses lightweight inline rich-text tags so individual words or entire lines can have:
 * - Bold: <b>слово</b>
 * - Italic: <i>слово</i>
 * - Underline: <u>слово</u>
 * - Strikethrough: <s>слово</s>
 * - Custom font family: <font=serif>слово</font>
 * - Custom color: <color=#FBBF24>слово</color>
 *
 * Outputs ParcelableSpan-only CharSequence for Android RemoteViews AND AnnotatedString for Compose.
 */
object RichTextFormatter {

  private sealed interface StyleMarker {
    data object Bold : StyleMarker
    data object Italic : StyleMarker
    data object Underline : StyleMarker
    data object Strikethrough : StyleMarker
    data class Font(val systemFamily: String) : StyleMarker
    data class HexColor(val colorInt: Int) : StyleMarker
  }

  private data class ParsedSpan(
    val start: Int,
    val end: Int,
    val marker: StyleMarker,
  )

  private data class ParseResult(
    val plainText: String,
    val spans: List<ParsedSpan>,
  )

  private val tagRegex = Regex("""<(/?)(b|i|u|s|font|color)(?:=([^>]+))?>""", RegexOption.IGNORE_CASE)

  fun stripTags(raw: String): String = parseInternal(raw).plainText

  fun hasFormattingTags(raw: String): Boolean = tagRegex.containsMatchIn(raw)

  private fun parseInternal(raw: String): ParseResult {
    if (!raw.contains('<')) {
      return ParseResult(raw, emptyList())
    }
    val sb = StringBuilder()
    val openStack = mutableListOf<Triple<String, Int, StyleMarker>>()
    val finished = mutableListOf<ParsedSpan>()

    var lastIdx = 0
    for (match in tagRegex.findAll(raw)) {
      if (match.range.first > lastIdx) {
        sb.append(raw, lastIdx, match.range.first)
      }
      val isClosing = match.groupValues[1] == "/"
      val tagName = match.groupValues[2].lowercase()
      val attr = match.groupValues[3].trim()

      if (!isClosing) {
        val marker: StyleMarker? = when (tagName) {
          "b" -> StyleMarker.Bold
          "i" -> StyleMarker.Italic
          "u" -> StyleMarker.Underline
          "s" -> StyleMarker.Strikethrough
          "font" -> if (attr.isNotEmpty()) StyleMarker.Font(resolveSystemFontName(attr)) else null
          "color" -> if (ColorUtils.isValidHex(attr)) {
            StyleMarker.HexColor(ColorUtils.parseHexOrDefault(attr, 0xFFFFFFFF.toInt()))
          } else null
          else -> null
        }
        if (marker != null) {
          openStack.add(Triple(tagName, sb.length, marker))
        } else {
          // Unknown/invalid attribute -> keep literal
          sb.append(match.value)
        }
      } else {
        val stackIdx = openStack.indexOfLast { it.first == tagName }
        if (stackIdx >= 0) {
          val (_, startPos, marker) = openStack.removeAt(stackIdx)
          if (sb.length > startPos) {
            finished.add(ParsedSpan(startPos, sb.length, marker))
          }
        }
      }
      lastIdx = match.range.last + 1
    }
    if (lastIdx < raw.length) {
      sb.append(raw, lastIdx, raw.length)
    }
    // Close any unclosed tags gracefully at end of string
    for ((_, startPos, marker) in openStack) {
      if (sb.length > startPos) {
        finished.add(ParsedSpan(startPos, sb.length, marker))
      }
    }
    return ParseResult(sb.toString(), finished)
  }

  private fun resolveSystemFontName(rawAttr: String): String {
    val clean = rawAttr.trim()
    val byEnum = WidgetFontFamily.entries.firstOrNull {
      it.name.equals(clean, ignoreCase = true) || it.systemName.equals(clean, ignoreCase = true)
    }
    return byEnum?.systemName ?: clean
  }

  fun toRemoteViewsSpanned(
    raw: String,
    style: WidgetStyleConfig,
    fontOverrideName: String = "",
    forceBaseBold: Boolean = false,
  ): CharSequence {
    val parsed = parseInternal(raw)
    val builder = SpannableStringBuilder(parsed.plainText)
    val len = builder.length
    if (len == 0) return builder

    val baseFamily = fontOverrideName.takeIf { it.isNotBlank() }?.let { resolveSystemFontName(it) }
      ?: style.globalFont.systemName

    if (baseFamily != "sans-serif") {
      builder.setSpan(TypefaceSpan(baseFamily), 0, len, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (style.globalBold || forceBaseBold) {
      builder.setSpan(StyleSpan(Typeface.BOLD), 0, len, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (style.globalItalic) {
      builder.setSpan(StyleSpan(Typeface.ITALIC), 0, len, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    if (style.globalUnderline) {
      builder.setSpan(UnderlineSpan(), 0, len, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    for (span in parsed.spans) {
      val parcelableSpan: Any = when (val m = span.marker) {
        StyleMarker.Bold -> StyleSpan(Typeface.BOLD)
        StyleMarker.Italic -> StyleSpan(Typeface.ITALIC)
        StyleMarker.Underline -> UnderlineSpan()
        StyleMarker.Strikethrough -> StrikethroughSpan()
        is StyleMarker.Font -> TypefaceSpan(m.systemFamily)
        is StyleMarker.HexColor -> ForegroundColorSpan(m.colorInt)
      }
      builder.setSpan(parcelableSpan, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return builder
  }

  fun toComposeAnnotatedString(
    raw: String,
    style: WidgetStyleConfig,
    fontOverrideName: String = "",
    forceBaseBold: Boolean = false,
  ): AnnotatedString {
    val parsed = parseInternal(raw)
    val baseFamilyName = fontOverrideName.takeIf { it.isNotBlank() }?.let { resolveSystemFontName(it) }
      ?: style.globalFont.systemName

    return buildAnnotatedString {
      append(parsed.plainText)
      val len = parsed.plainText.length
      if (len == 0) return@buildAnnotatedString

      val baseDecorations = mutableListOf<TextDecoration>()
      if (style.globalUnderline) baseDecorations.add(TextDecoration.Underline)

      addStyle(
        SpanStyle(
          fontFamily = composeFontFamilyFor(baseFamilyName),
          fontWeight = when {
            baseFamilyName == "sans-serif-black" -> FontWeight.Black
            style.globalBold || forceBaseBold -> FontWeight.Bold
            baseFamilyName == "sans-serif-light" -> FontWeight.Light
            else -> null
          },
          fontStyle = if (style.globalItalic) FontStyle.Italic else null,
          textDecoration = if (baseDecorations.isNotEmpty()) TextDecoration.combine(baseDecorations) else null,
        ),
        start = 0,
        end = len,
      )

      for (span in parsed.spans) {
        val composeStyle = when (val m = span.marker) {
          StyleMarker.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
          StyleMarker.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
          StyleMarker.Underline -> SpanStyle(textDecoration = TextDecoration.Underline)
          StyleMarker.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)
          is StyleMarker.Font -> SpanStyle(
            fontFamily = composeFontFamilyFor(m.systemFamily),
            fontWeight = when (m.systemFamily) {
              "sans-serif-black" -> FontWeight.Black
              "sans-serif-light" -> FontWeight.Light
              else -> null
            }
          )
          is StyleMarker.HexColor -> SpanStyle(color = Color(m.colorInt))
        }
        addStyle(composeStyle, span.start, span.end)
      }
    }
  }

  fun composeFontFamilyFor(systemName: String): FontFamily = when (systemName.lowercase()) {
    "serif" -> FontFamily.Serif
    "monospace" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily.SansSerif
  }

  /**
   * Splits raw markup string into whitespace-separated tokens so the user can tap any word chip
   * and toggle formatting (<b>, <u>, <s>, <i>, <font=...>, <color=...>) on that individual word!
   */
  data class WordToken(
    val index: Int,
    val rawToken: String,
    val cleanWord: String,
    val isBold: Boolean,
    val isUnderline: Boolean,
    val isStrikethrough: Boolean,
    val isItalic: Boolean,
  )

  fun tokenizeWords(raw: String): List<WordToken> {
    if (raw.isBlank()) return emptyList()
    return raw.trim().split(Regex("""\s+""")).mapIndexed { idx, token ->
      WordToken(
        index = idx,
        rawToken = token,
        cleanWord = stripTags(token).ifEmpty { token },
        isBold = Regex("""<b>.*</b>""", RegexOption.IGNORE_CASE).containsMatchIn(token),
        isUnderline = Regex("""<u>.*</u>""", RegexOption.IGNORE_CASE).containsMatchIn(token),
        isStrikethrough = Regex("""<s>.*</s>""", RegexOption.IGNORE_CASE).containsMatchIn(token),
        isItalic = Regex("""<i>.*</i>""", RegexOption.IGNORE_CASE).containsMatchIn(token),
      )
    }
  }

  fun toggleWordSimpleTag(raw: String, wordIndex: Int, tag: String): String {
    val parts = raw.trim().split(Regex("""\s+""")).toMutableList()
    if (wordIndex !in parts.indices) return raw
    val token = parts[wordIndex]
    val open = "<$tag>"
    val close = "</$tag>"
    val regex = Regex("""<$tag>(.*?)</$tag>""", RegexOption.IGNORE_CASE)
    parts[wordIndex] = if (regex.containsMatchIn(token)) {
      token.replace(regex, "$1")
    } else {
      "$open$token$close"
    }
    return parts.joinToString(" ")
  }

  fun setWordParamTag(raw: String, wordIndex: Int, tagName: String, paramValue: String?): String {
    val parts = raw.trim().split(Regex("""\s+""")).toMutableList()
    if (wordIndex !in parts.indices) return raw
    var token = parts[wordIndex]
    val stripExisting = Regex("""<$tagName=[^>]+>(.*?)</$tagName>""", RegexOption.IGNORE_CASE)
    while (stripExisting.containsMatchIn(token)) {
      token = token.replace(stripExisting, "$1")
    }
    parts[wordIndex] = if (paramValue.isNullOrBlank()) {
      token
    } else {
      "<$tagName=$paramValue>$token</$tagName>"
    }
    return parts.joinToString(" ")
  }

  fun expandVariables(template: String, dayName: String, lessonsCount: Int): String {
    return template
      .replace("{день}", dayName, ignoreCase = true)
      .replace("{уроков}", lessonsCount.toString(), ignoreCase = true)
  }

  fun mergePlainEditPreservingWordTags(oldRaw: String, newPlain: String): String {
    if (!hasFormattingTags(oldRaw)) return newPlain
    if (newPlain.isBlank()) return ""
    val oldTokens = tokenizeWords(oldRaw)
    val trimmedPlain = newPlain.trim()
    if (trimmedPlain.isEmpty()) return ""
    val newWords = trimmedPlain.split(Regex("""\s+"""))
    val merged = newWords.mapIndexed { idx, w ->
      val old = oldTokens.getOrNull(idx)
      if (old != null && old.cleanWord == w) old.rawToken else w
    }
    return if (newPlain.endsWith(" ")) merged.joinToString(" ") + " " else merged.joinToString(" ")
  }
}
