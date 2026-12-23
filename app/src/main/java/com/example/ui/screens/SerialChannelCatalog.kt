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
    private val logoExclude: Regex? = null
) {
    val brush: Brush = Brush.linearGradient(listOf(bgStart, bgEnd))

    fun matches(text: String): Boolean = matcher?.containsMatchIn(text) == true

    /**
     * Strict channel-name matcher used to pull the REAL HD channel logo from Live TV
     * (prevents picking e.g. Colors Cineplex / Colors Marathi / Zee Cinema / Sony Max).
     */
    fun logoScore(channelName: String): Int {
        val lm = logoMatcher ?: return -1
        val normalized = channelName.replace('_', ' ').replace('-', ' ')
        if (!lm.containsMatchIn(normalized)) return -1
        if (logoExclude != null && logoExclude.containsMatchIn(normalized)) return -1
        var score = 10
        if (normalized.contains("FHD", ignoreCase = true)) {
            score += 4
        } else if (normalized.contains("HD", ignoreCase = true)) {
            score += 6
        }
        // Many Xtream providers attach a generic "4K" graphic instead of the real network logo
        if (normalized.contains("4K", ignoreCase = true) ||
            normalized.contains("UHD", ignoreCase = true) ||
            normalized.contains("HEVC", ignoreCase = true)
        ) {
            score -= 6
        }
        if (normalized.contains("UK", ignoreCase = true) || normalized.contains("USA", ignoreCase = true)) {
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
            logoExclude = Regex("(?<![a-z])(picture|cinema|movie)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(talkies|yuva|taas|cinema|news)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(cineplex|rishtey|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE)
        ),
        SerialChannelBrand(
            id = "sony_marathi",
            displayName = "SONY मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF162742),
            bgEnd = Color(0xFF0C1626),
            accent = Color(0xFF60A5FA),
            matcher = Regex("(?<![a-z])sony\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE)
        ),
        SerialChannelBrand(
            id = "sun_marathi",
            displayName = "SUN मराठी",
            tagline = "MARATHI",
            isMarathi = true,
            bgStart = Color(0xFF3D2216),
            bgEnd = Color(0xFF21110B),
            accent = Color(0xFFF59E0B),
            matcher = Regex("(?<![a-z])sun\\s*marathi(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoMatcher = Regex("(?<![a-z])(fakt\\s*marathi|marathibana)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(gold|bharat|pravah|sports|vijay|maa|jalsha|utsav|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(marathi|cineplex|rishtey|tamil|telugu|kannada|bangla|gujarati|odia|super|infinity|movie|cinema)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(max|pix|yay|wah|mix|marathi|sports|ten|bbc|pal)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(marathi|cinema|action|bollywood|classic|anmol|news|talkies|yuva|taas|tamil|telugu|kannada|bangla|punjabi|sarthak|cafe|zest)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(sab|max|pix|yay|wah|mix|marathi|sports|ten|bbc|pal|kal)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(gold|plus|pravah|sports|vijay|maa|jalsha)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(pictures|xplor|prive|flix)(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoMatcher = Regex("(?<![a-z])dangal(\\s*(tv|hd|2))?(?![a-z])", RegexOption.IGNORE_CASE)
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
            logoExclude = Regex("(?<![a-z])(marathibana|bollywood|bhakti|josh)(?![a-z])", RegexOption.IGNORE_CASE)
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

        val channelsWithIcons = liveChannels.filter { !it.iconUrl.isNullOrBlank() }

        return orderedIds.mapNotNull { id ->
            val brand = brandById[id] ?: return@mapNotNull null
            val list = buckets[id] ?: return@mapNotNull null
            if (list.isEmpty()) return@mapNotNull null

            val candidates = if (brand.id != otherHindiBrand.id && brand.id != otherMarathiBrand.id) {
                findRankedLogoCandidates(brand, channelsWithIcons)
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

    private fun findRankedLogoCandidates(
        brand: SerialChannelBrand,
        channelsWithIcons: List<LiveChannel>
    ): List<String> {
        val strictScored = ArrayList<Pair<Int, String>>()
        for (ch in channelsWithIcons) {
            val score = brand.logoScore(ch.name)
            if (score > 0) {
                val url = ch.iconUrl ?: continue
                strictScored.add(score to url)
            }
        }
        if (strictScored.isNotEmpty()) {
            return strictScored
                .sortedByDescending { it.first }
                .map { it.second }
                .distinct()
                .take(3)
        }
        // Fallback: prefer real HD/SD logos and push generic 4K streams to the end
        return channelsWithIcons
            .asSequence()
            .filter { brand.matches(it.name) }
            .sortedByDescending { ch ->
                when {
                    Generic4kRegex.containsMatchIn(ch.name) -> -1
                    HdQualityRegex.containsMatchIn(ch.name) -> 2
                    else -> 1
                }
            }
            .mapNotNull { it.iconUrl }
            .distinct()
            .take(3)
            .toList()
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
        cornerRadius = 14.dp,
        focusScale = 1.045f,
        backgroundColor = group.brand.bgEnd,
        modifier = sizedModifier.testTag(testTag)
    ) { isFocused ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(group.brand.brush)
        ) {
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.TopCenter)
                        .background(Color.White.copy(alpha = 0.7f))
                )
            }

            // Show stylized brand wordmark until a real HD logo finishes loading (and if all URLs fail)
            if (!logoLoaded) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = group.brand.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(group.brand.accent)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = group.brand.tagline,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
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

            // Show count pill inside bottom-right corner
            Text(
                text = "${group.series.size} shows",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(ChannelCountPillShape)
                    .background(ChannelCountPillBg)
                    .border(0.75.dp, ChannelCountPillBorder, ChannelCountPillShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
