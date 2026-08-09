package com.example.recai.presentation.common

import androidx.compose.ui.graphics.Color
import com.example.recai.data.local.entity.TagEntity
import com.example.recai.theme.TagFallback

/**
 * Bezpieczna zamiana zapisu #RRGGBB / #AARRGGBB na Color.
 *
 * android.graphics.Color.parseColor rzuca IllegalArgumentException przy
 * niepoprawnym napisie. Wywolania rozsiane po LibraryScreen, DetailScreen
 * i TagsSettingsScreen nie mialy zabezpieczenia, wiec jeden uszkodzony wpis
 * w tabeli tags wywracal cala kompozycje ekranu.
 */
fun parseTagColor(colorHex: String?, fallback: Color = TagFallback): Color {
    if (colorHex.isNullOrBlank()) return fallback
    return runCatching { Color(android.graphics.Color.parseColor(colorHex)) }.getOrDefault(fallback)
}

/** Kolor tagu o podanej nazwie, wyszukany w liscie tagow z bazy. */
fun tagColorFor(name: String, tags: List<TagEntity>): Color =
    parseTagColor(tags.firstOrNull { it.name == name }?.colorHex)

/** Rozbija zapisana liste tagow ("Praca, Dom") na pojedyncze, niepuste etykiety. */
fun splitTags(raw: String?): List<String> =
    raw?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
