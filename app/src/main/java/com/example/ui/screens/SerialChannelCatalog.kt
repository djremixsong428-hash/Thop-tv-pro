package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.local.DevicePerformanceProfile
import com.example.data.model.LiveChannel
import com.example.data.model.SeriesItem
import com.example.data.remote.HindiMarathiFilter
import com.example.ui.components.TvFocusableCard
import java.util.Locale

@Immutable
data class SerialChannelBrand(
    val id: String,
    val displayName: String,
    val tagline: String,
    val isMarathi: Boolean,
    val bgStart: Color,
    val bgEnd: Color,
    val accent: Color,
    private val matcher: Regex?,
    private val logoMatcher: Regex? = matcher,
    private val logoExclude: Regex? = null,
    private val logoTokens: List<String> = emptyList()
) {
    val brush: Brush = Brush.linearGradient(listOf(bgStart, bgEnd))

    fun matches(text: String): Boolean = matcher?.containsMatchIn(text) == true

    /**
     * Strict channel-name matcher used to pull the REAL HD channel logo from Live TV
     * (prevents picking e.g. Colors Cineplex / Colors Marathi / Zee Cinema / Sony Max).
     */
    fun logoScore(channelName: String): Int {
        val normalized = channelName.replace('_', ' ').replace('-', ' ')
        return logoScoreNormalized(normalized, normalized.lowercase(Locale.ROOT))
    }

    internal fun logoScoreNormalized(normalized: String, lower: String): Int {
        val lm = logoMatcher ?: return -1
        if (logoTokens.isNotEmpty() && logoTokens.none { lower.contains(it) }) return -1
        if (!lm.containsMatchIn(normalized)) return -1
        if (logoExclude != null && logoExclude.containsMatchIn(normalized)) return -1
        var score = 10
        if (lower.contains("fhd")) {
            score += 4
        } else if (lower.contains("hd")) {
            score += 6
        }
        // Many Xtream providers attach a generic "4K" graphic instead of the real network logo
        if (lower.contains("4k") || lower.contains("uhd") || lower.contains("hevc")) {
            score -= 6
        }
        if (lower.contains("uk") || lower.contains("usa")) {
            score -= 2
        }
        if (normalized.length <= 24) score += 2
        return score
    }
}

@Immutable
data class SerialChannelGroup(
    val brand: SerialChannelBrand,
    val logoUrl: String?,
    val logoCandidates: List<String> = emptyList(),
    val series: List<SeriesItem>
)

private val ChannelCountPillShape = RoundedCornerShape(50)
private val ChannelCountPillBg = Color(0x9908080D)
private val ChannelCountPillBorder = Color.White.copy(alpha = 0.22f)
private val HdQualityRegex = Regex("(?<![a-z])(fhd|hd)(?![a-z])", RegexOption.IGNORE_CASE)
private val Generic4kRegex = Regex("(?<![a-z])(4k|uhd|hevc)(?![a-z])", RegexOption.IGNORE_CASE)

/**
 * Pure Hindi & Marathi serial channel boxes ONLY (inspired by the Popular Channels grid).
 * Marathi variants are placed BEFORE base Hindi networks so e.g. Colors Marathi never lands in Colors TV.
 * Every box automatically pulls the exact REAL HD channel logo(s) from the user's connected Live TV catalog.
 */
object SerialChannelCatalog {

    val brands: List<SerialChannelBrand> = listOf(
        // --- Marathi Networks (checked first to prevent base-network overlap) ---
        SerialChannelBrand(
            id = "star_pravah",
            displayName = "Star प्रवाह",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF1F234A),
            bgEnd = Color(0xFF121530),
            accent = Color(0xFF818CF8),
            matcher = Regex("(?<![a-z])(star\\s*pravah|pravah\\s*picture)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])star\\s*pravah(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(picture|cinema|movie)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("star")
        ),
        SerialChannelBrand(
            id = "zee_marathi",
            displayName = "ZEE मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF10303E),
            bgEnd = Color(0xFF0A1B24),
            accent = Color(0xFF38BDF8),
            matcher = Regex("(?<![a-z])zee\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(talkies|yuva|taas|cinema|news)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("zee")
        ),
        SerialChannelBrand(
            id = "colors_marathi",
            displayName = "colors मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF3B1A2A),
            bgEnd = Color(0xFF1F0E16),
            accent = Color(0xFFFB7185),
            matcher = Regex("(?<![a-z])colors\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(cineplex|rishtey|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("colors")
        ),
        SerialChannelBrand(
            id = "sony_marathi",
            displayName = "SONY मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF162742),
            bgEnd = Color(0xFF0C1626),
            accent = Color(0xFF60A5FA),
            matcher = Regex("(?<![a-z])sony\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("sony")
        ),
        SerialChannelBrand(
            id = "sun_marathi",
            displayName = "SUN मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF3D2216),
            bgEnd = Color(0xFF21110B),
            accent = Color(0xFFF59E0B),
            matcher = Regex("(?<![a-z])sun\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("sun")
        ),
        SerialChannelBrand(
            id = "fakt_marathi",
            displayName = "Fakt मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF12312C),
            bgEnd = Color(0xFF0B1C19),
            accent = Color(0xFF34D399),
            matcher = Regex("(?<![a-z])(fakt\\s*marathi|shemaroo\\s*marathibana)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])(fakt\\s*marathi|marathibana)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("fakt", "marathibana")
        ),
        SerialChannelBrand(
            id = "zee_yuva",
            displayName = "ZEE युवा",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF281942),
            bgEnd = Color(0xFF140C24),
            accent = Color(0xFFA78BFA),
            matcher = Regex("(?<![a-z])zee\\s*yuva(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("zee", "yuva")
        ),

        // --- Hindi Networks ---
        SerialChannelBrand(
            id = "star_plus",
            displayName = "StarPlus",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF341825),
            bgEnd = Color(0xFF1B0D14),
            accent = Color(0xFFFF4D6D),
            matcher = Regex("(?<![a-z])(star\\s*plus|star\\s*utsav|starplus)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])(star\\s*plus|starplus)(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(gold|bharat|pravah|sports|vijay|maa|jalsha|utsav|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("star")
        ),
        SerialChannelBrand(
            id = "colors_hindi",
            displayName = "colors",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF311F3E),
            bgEnd = Color(0xFF191021),
            accent = Color(0xFFC084FC),
            matcher = Regex("(?<![a-z])colors(\\s*(tv|hd|sd|rishtey|cineplex))?(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])colors(\\s*(tv|hd|sd|india|in))?(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(marathi|cineplex|rishtey|tamil|telugu|kannada|bangla|gujarati|odia|super|infinity|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("colors")
        ),
        SerialChannelBrand(
            id = "sony_sab",
            displayName = "SONY SAB",
            tagline = "HINDI • TMKOC",
            isMarathi = false,
            bgStart = Color(0xFF122C42),
            bgEnd = Color(0xFF091826),
            accent = Color(0xFFFBBF24),
            matcher = Regex("(?<![a-z])(sony\\s*sab|sab\\s*(tv|hd|sd|india|sony)|ta+rak\\s*mehta|tmkoc|ooltah\\s*chashm+a+h?|ulta\\s*chashm+a+h?|gokuldham)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])(sony\\s*sab|sab\\s*(tv|hd|sd|india))(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(max|pix|yay|wah|mix|marathi|sports|ten|bbc|pal)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("sab")
        ),
        SerialChannelBrand(
            id = "zee_tv",
            displayName = "ZEE TV",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF1B2145),
            bgEnd = Color(0xFF0E1226),
            accent = Color(0xFF818CF8),
            matcher = Regex("(?<![a-z])zee\\s*(tv|hd|sd|anmol|classic|zindagi)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])(zee\\s*tv|zeetv)(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(marathi|cinema|action|bollywood|classic|anmol|news|talkies|yuva|taas|tamil|telugu|kannada|bangla|punjabi|sarthak|cafe|zest)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("zee")
        ),
        SerialChannelBrand(
            id = "sony_tv",
            displayName = "SONY SET",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF1A223D),
            bgEnd = Color(0xFF0D1121),
            accent = Color(0xFF38BDF8),
            matcher = Regex("(?<![a-z])sony\\s*(tv|set|pal|hd|sd|liv)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])(sony\\s*(tv|set|hd|sd|ent)|set\\s*(hd|india|max\\s*no)?)(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(sab|max|pix|yay|wah|mix|marathi|sports|ten|bbc|pal|kal)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("sony", "set")
        ),
        SerialChannelBrand(
            id = "star_bharat",
            displayName = "Star भारत",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF172748),
            bgEnd = Color(0xFF0C1427),
            accent = Color(0xFF60A5FA),
            matcher = Regex("(?<![a-z])star\\s*bharat(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(gold|plus|pravah|sports|vijay|maa|jalsha)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("star")
        ),
        SerialChannelBrand(
            id = "and_tv",
            displayName = "&TV",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF3A1A26),
            bgEnd = Color(0xFF1C0C12),
            accent = Color(0xFFFB7185),
            matcher = Regex("(?<![a-z])(&|and)\\s*tv(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(pictures|xplor|prive|flix)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("tv")
        ),
        SerialChannelBrand(
            id = "dangal",
            displayName = "Dangal TV",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF3D1C19),
            bgEnd = Color(0xFF200E0C),
            accent = Color(0xFFF97316),
            matcher = Regex("(?<![a-z])(dangal|ishara|atrangii|nazara)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])dangal(\\s*(tv|hd|2))?(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("dangal")
        ),
        SerialChannelBrand(
            id = "shemaroo",
            displayName = "Shemaroo",
            tagline = "HINDI",
            isMarathi = false,
            bgStart = Color(0xFF1B2B33),
            bgEnd = Color(0xFF0E171C),
            accent = Color(0xFF2DD4BF),
            matcher = Regex("(?<![a-z])shemaroo(\\s*(tv|umang))?(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])shemaroo(\\s*(tv|umang|hd))?(?![a-z])", RegexOption.IGNORE_CASE),
            logoExclude = Regex("(?<![a-z])(marathibana|bollywood|bhakti|josh)(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("shemaroo")
        ),
        SerialChannelBrand(
            id = "dd_national",
            displayName = "DD National",
            tagline = "HINDI • CLASSIC",
            isMarathi = false,
            bgStart = Color(0xFF172C40),
            bgEnd = Color(0xFF0C1824),
            accent = Color(0xFF38BDF8),
            matcher = Regex("(?<![a-z])(dd\\s*national|dd\\s*bharati|doordarshan)(?![a-z])", RegexOption.IGNORE_CASE),
            logoMatcher = Regex("(?<![a-z])dd\\s*national(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("dd", "national")
        ),
        SerialChannelBrand(
            id = "big_magic",
            displayName = "BIG Magic",
            tagline = "HINDI • COMEDY",
            isMarathi = false,
            bgStart = Color(0xFF3B2414),
            bgEnd = Color(0xFF1F120A),
            accent = Color(0xFFFBBF24),
            matcher = Regex("(?<![a-z])big\\s*magic(?![a-z])", RegexOption.IGNORE_CASE),
            logoTokens = listOf("big", "magic")
        )
    )

    private val otherHindiBrand = SerialChannelBrand(
        id = "other_hindi",
        displayName = "Hindi Serials",
        tagline = "HINDI",
        isMarathi = false,
        bgStart = Color(0xFF2A1822),
        bgEnd = Color(0xFF140B10),
        accent = Color(0xFFF43F5E),
        matcher = null
    )

    private val otherMarathiBrand = SerialChannelBrand(
        id = "other_marathi",
        displayName = "मराठी मालिका",
        tagline = "MARATHI",
        isMarathi = true,
        bgStart = Color(0xFF19243B),
        bgEnd = Color(0xFF0D1320),
        accent = Color(0xFFA78BFA),
        matcher = null
    )

    /**
     * Groups real provider series into pure Hindi & Marathi channel boxes.
     * Ranks and attaches up to 3 real HD Live TV channel logo URLs per brand so broken links fall back automatically.
     */
    fun buildChannelGroups(
        seriesList: List<SeriesItem>,
        liveChannels: List<LiveChannel>
    ): List<SerialChannelGroup> {
        if (seriesList.isEmpty()) return emptyList()

        val buckets = LinkedHashMap<String, MutableList<SeriesItem>>()
        val brandById = LinkedHashMap<String, SerialChannelBrand>()

        for (item in seriesList) {
            val matchedBrand = findBrandFor(item)
            brandById.putIfAbsent(matchedBrand.id, matchedBrand)
            buckets.getOrPut(matchedBrand.id) { ArrayList() }.add(item)
        }

        val orderedIds = brands.map { it.id }.filter { it in buckets } +
            listOf(otherHindiBrand.id, otherMarathiBrand.id).filter { it in buckets }

        val normalizedChannels = ArrayList<NormalizedLiveChannel>(liveChannels.size)
        for (ch in liveChannels) {
            val url = ch.iconUrl
            if (url.isNullOrBlank()) continue
            val normalized = ch.name.replace('_', ' ').replace('-', ' ')
            val lower = normalized.lowercase(Locale.ROOT)
            // Compute fast word-bounded quality penalty/boost once per channel instead of once per brand
            normalizedChannels.add(
                NormalizedLiveChannel(
                    name = ch.name,
                    normalized = normalized,
                    lower = lower,
                    iconUrl = url,
                    fallbackQuality = -1 // lazily computed only when a brand misses strict match
                )
            )
        }

        // Pre-index normalized channels per brand logo in a single pass over live channels when strict scoring runs
        val strictBuckets = HashMap<String, ArrayList<Pair<Int, String>>>()
        val matchedBrands = orderedIds.mapNotNull { id ->
            val brand = brandById[id] ?: return@mapNotNull null
            if (id == otherHindiBrand.id || id == otherMarathiBrand.id) return@mapNotNull null
            brand
        }

        if (matchedBrands.isNotEmpty() && normalizedChannels.isNotEmpty()) {
            for (nc in normalizedChannels) {
                for (brand in matchedBrands) {
                    val score = brand.logoScoreNormalized(nc.normalized, nc.lower)
                    if (score > 0) {
                        strictBuckets.getOrPut(brand.id) { ArrayList(4) }.add(score to nc.iconUrl)
                    }
                }
            }
        }

        return orderedIds.mapNotNull { id ->
            val brand = brandById[id] ?: return@mapNotNull null
            val list = buckets[id] ?: return@mapNotNull null
            if (list.isEmpty()) return@mapNotNull null

            val candidates = if (brand.id != otherHindiBrand.id && brand.id != otherMarathiBrand.id) {
                val strictScored = strictBuckets[brand.id]
                if (!strictScored.isNullOrEmpty()) {
                    strictScored.sortByDescending { it.first }
                    val top = ArrayList<String>(3)
                    for (entry in strictScored) {
                        val url = entry.second
                        if (url !in top) {
                            top.add(url)
                            if (top.size == 3) break
                        }
                    }
                    top
                } else {
                    findFallbackLogoCandidates(brand, normalizedChannels)
                }
            } else {
                emptyList()
            }
            SerialChannelGroup(
                brand = brand,
                logoUrl = candidates.firstOrNull(),
                logoCandidates = candidates,
                series = list
            )
        }
    }

    private class NormalizedLiveChannel(
        val name: String,
        val normalized: String,
        val lower: String,
        val iconUrl: String,
        var fallbackQuality: Int
    )

    private fun findFallbackLogoCandidates(
        brand: SerialChannelBrand,
        channelsWithIcons: List<NormalizedLiveChannel>
    ): List<String> {
        val scored = ArrayList<Pair<Int, String>>()
        for (nc in channelsWithIcons) {
            if (!brand.matches(nc.name)) continue
            val q = if (nc.fallbackQuality != -1) {
                nc.fallbackQuality
            } else {
                val computed = when {
                    Generic4kRegex.containsMatchIn(nc.name) -> 0
                    HdQualityRegex.containsMatchIn(nc.name) -> 3
                    else -> 2
                }
                nc.fallbackQuality = computed
                computed
            }
            scored.add(q to nc.iconUrl)
        }
        if (scored.isEmpty()) return emptyList()
        scored.sortByDescending { it.first }
        val top = ArrayList<String>(3)
        for (entry in scored) {
            val url = entry.second
            if (url !in top) {
                top.add(url)
                if (top.size == 3) break
            }
        }
        return top
    }

    private fun findBrandFor(item: SeriesItem): SerialChannelBrand {
        val name = item.name
        val cat = item.categoryName
        val genre = item.genre
        for (brand in brands) {
            if (brand.matches(cat) || brand.matches(name) || (genre.isNotEmpty() && brand.matches(genre))) {
                return brand
            }
        }
        return if (HindiMarathiFilter.isMarathi(name, cat, genre)) otherMarathiBrand else otherHindiBrand
    }
}

@Composable
fun SerialChannelBoxCard(
    group: SerialChannelGroup,
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    cornerRadius: Dp = 10.dp,
    badgeTextOverride: String? = null,
    highlightBadge: Boolean = false,
    testTag: String = "serial_channel_box_${group.brand.id}",
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val candidates = remember(group.logoCandidates, group.logoUrl) {
        if (group.logoCandidates.isNotEmpty()) group.logoCandidates else listOfNotNull(group.logoUrl)
    }
    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var logoLoaded by remember(candidates) { mutableStateOf(false) }

    val activeUrl = candidates.getOrNull(candidateIndex)
    val logoRequest = remember(context, activeUrl) {
        activeUrl?.takeIf { it.isNotBlank() }?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(DevicePerformanceProfile.channelLogoWidthPx, DevicePerformanceProfile.channelLogoHeightPx)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(false) // Preserve crisp alpha transparency on PNG channel logos!
                .crossfade(false)
                .build()
        }
    }
    val sizedModifier = if (cardWidth != null) {
        modifier.width(cardWidth).aspectRatio(16f / 9f)
    } else {
        modifier.fillMaxWidth().aspectRatio(16f / 9f)
    }

    TvFocusableCard(
        onClick = onClick,
        cornerRadius = cornerRadius,
        focusScale = 1.045f,
        backgroundColor = group.brand.bgEnd,
        modifier = sizedModifier.testTag(testTag)
    ) { isFocused ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(group.brand.brush)
        ) {
            // Subtle glossy specular top sheen so every network card pops crisp on OLED TVs
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = if (isFocused) 0.24f else 0.14f), Color.Transparent)
                        )
                    )
            )
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .align(Alignment.TopCenter)
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }

            // Show crisp scaled brand wordmark until a real HD logo finishes loading
            if (!logoLoaded) {
                val isCompact = cardWidth != null && cardWidth < 185.dp
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = group.brand.displayName,
                        style = (if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge)
                            .copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(group.brand.accent)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = group.brand.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Real crisp channel logo centered large (JioHotstar-style), auto-trying backup URLs if one fails
            if (logoRequest != null) {
                AsyncImage(
                    model = logoRequest,
                    contentDescription = group.brand.displayName,
                    contentScale = ContentScale.Fit,
                    filterQuality = if (DevicePerformanceProfile.isLowRamDevice) FilterQuality.Medium else FilterQuality.High,
                    onSuccess = { logoLoaded = true },
                    onError = {
                        logoLoaded = false
                        if (candidateIndex + 1 < candidates.size) {
                            candidateIndex++
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                )
            }

            // Show count pill or custom status badge inside bottom-right corner
            val resolvedBadge = badgeTextOverride ?: "${group.series.size} shows"
            Text(
                text = resolvedBadge,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (highlightBadge) FontWeight.Bold else FontWeight.Medium,
                color = Color.White.copy(alpha = if (highlightBadge) 1f else 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(ChannelCountPillShape)
                    .background(if (highlightBadge) com.example.ui.theme.TvBadgeRed else ChannelCountPillBg)
                    .border(
                        0.75.dp,
                        if (highlightBadge) Color.White.copy(alpha = 0.45f) else ChannelCountPillBorder,
                        ChannelCountPillShape
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
