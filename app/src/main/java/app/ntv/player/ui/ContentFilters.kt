package app.ntv.player.ui

import app.ntv.player.core.model.ADULT_REGEX
import app.ntv.player.core.model.Catalog
import app.ntv.player.core.model.Category
import app.ntv.player.core.model.KIDS_REGEX

fun Category.isAdult() = ADULT_REGEX.containsMatchIn(name)
fun Category.isKids() = KIDS_REGEX.containsMatchIn(name)

fun allowedCategoryIds(catalog: Catalog, kidsProfile: Boolean, adultUnlocked: Boolean): Set<String> =
    catalog.categories.filter { cat ->
        when {
            kidsProfile -> cat.isKids()
            cat.isAdult() -> adultUnlocked
            else -> true
        }
    }.map { it.id }.toSet()

fun Catalog.filtered(kidsProfile: Boolean, adultUnlocked: Boolean): Catalog {
    val allowed = allowedCategoryIds(this, kidsProfile, adultUnlocked)
    return copy(
        channels = channels.filter { it.categoryId in allowed },
        movies = movies.filter { it.categoryId in allowed },
        series = series.filter { it.categoryId in allowed },
        categories = categories.filter { it.id in allowed },
    )
}

data class StreamingBrand(val name: String, val color: androidx.compose.ui.graphics.Color, val category: Category)

private val BRAND_DEFS = listOf(
    Triple("Netflix", Regex("netflix", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFFE50914)),
    Triple("Prime Video", Regex("prime ?video|amazon", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF00A8E1)),
    Triple("Disney+", Regex("disney", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF113CCF)),
    Triple("Apple TV+", Regex("apple ?tv", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF5A5A66)),
    Triple("Max", Regex("\\bmax\\b|hbo", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF002BE7)),
    Triple("Globoplay", Regex("globoplay", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFFFF5A00)),
    Triple("Paramount+", Regex("paramount", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF0064FF)),
    Triple("Star+", Regex("star\\+", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF6421FF)),
    Triple("Crunchyroll", Regex("crunchyroll", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFFF47521)),
    Triple("Hulu", Regex("hulu", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF1CE783)),
    Triple("Looke", Regex("looke", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFF00B4A0)),
    Triple("Claro tv+", Regex("claro", RegexOption.IGNORE_CASE), androidx.compose.ui.graphics.Color(0xFFDA291C)),
)

fun streamingBrands(categories: List<Category>): List<StreamingBrand> =
    BRAND_DEFS.mapNotNull { (name, rx, color) ->
        categories.firstOrNull { rx.containsMatchIn(it.name) }?.let { StreamingBrand(name, color, it) }
    }

fun titleYear(year: String?): Long = year?.filter { it.isDigit() }?.take(4)?.toLongOrNull() ?: 0L
private fun yearScore(year: String?): Long = titleYear(year) * 100_000L
fun app.ntv.player.core.model.Movie.noveltyScore(): Long = if (addedAt > 0) addedAt else yearScore(year)
fun app.ntv.player.core.model.Series.noveltyScore(): Long = if (addedAt > 0) addedAt else yearScore(year)

val RELEASE_REGEX = Regex("lan[cç]amento|novidade|recent|adicionad|estreia|destaque", RegexOption.IGNORE_CASE)
val HIGHLIGHT_REGEX = Regex("lan[cç]amento|uhd|4k|destaque|top", RegexOption.IGNORE_CASE)
val SHELF_PRIORITY_REGEX = Regex("lan[cç]amento|novidade|4k|uhd|2160", RegexOption.IGNORE_CASE)

fun List<Category>.shelfOrder(): List<Category> = sortedByDescending { SHELF_PRIORITY_REGEX.containsMatchIn(it.name) }