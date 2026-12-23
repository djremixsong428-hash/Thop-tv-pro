package com.example.data.remote

import com.example.data.model.LiveChannel
import com.example.data.model.MovieItem
import com.example.data.model.SeriesItem
import com.example.data.repository.CatalogSnapshot

/**
 * 100% strict allow-list filter for Hindi & Marathi content ONLY.
 * Drops every non-Hindi/non-Marathi category (English, South, regional, foreign,
 * mixed/dual/multi-language, adult, and unlabeled/unknown buckets) and every
 * item inside them.
 */
object HindiMarathiFilter {

    const val FILTER_ALL: String = ""
    const val FILTER_HINDI: String = "lang_hindi"
    const val FILTER_MARATHI: String = "lang_marathi"

    private val adultContent = Regex(
        pattern = "(?<![a-z])(adult|xxx|18\\+|erotic|porn|playboy|sex)(?![a-z])",
        option = RegexOption.IGNORE_CASE
    )

    private val explicitMarathi = Regex(
        pattern = "(" +
            "(?<![a-z])(marathi|maharashtra|maratha|marathibana|sahyadri|majha|lokmat|taas|pravah)(?![a-z])|" +
            "[\\[\\(]\\s*(mr|mar)\\s*[\\]\\)]" +
            ")",
        option = RegexOption.IGNORE_CASE
    )

    private val explicitHindi = Regex(
        pattern = "(" +
            "(?<![a-z])(hindi|bollywood|hindustan|hinglish|devanagari)(?![a-z])|" +
            "[\\[\\(]\\s*(hi|hin)\\s*[\\]\\)]" +
            ")",
        option = RegexOption.IGNORE_CASE
    )

    private val excludedNetworks = Regex(
        pattern = "(" +
            "(?<![a-z])colors\\s*(tamil|telugu|kannada|bangla|gujarati|odia|super|infinity)(?![a-z])|" +
            "(?<![a-z])zee\\s*(tamil|telugu|kannada|bangla|punjabi|sarthak|keralam|cafe|café|thirai|cinemalu|picchar|alpha|ganga|biskope|salaam|zest)(?![a-z])|" +
            "(?<![a-z])star\\s*(vijay|maa(?!\\s*hindi)|jalsha|suvarna|kirn|kiran)(?![a-z])|" +
            "(?<![a-z])sun\\s*(tv|music|movies|life|nxt|bangla|gemini|udaya|surya|kiran)(?![a-z])|" +
            "(?<![a-z])(asianet|etv\\s*(telugu|kannada|bal\\s*bharat)|gemini\\s*(tv|movies|comedy)|udaya|surya\\s*tv|polimer|jaya\\s*tv|kalaignar|mazhavil|ptc\\s*punjabi|maha\\s*punjabi|hum\\s*tv|ary\\s*digital|geo\\s*tv|ptv|dd\\s*(podhigai|saptagiri|chandana|malayalam|bangla|girnar|punjabi|odia))(?![a-z])" +
            ")",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Unconditional block-list: if ANY of these appear in a category or title
     * (even alongside "Hindi" or "Marathi", e.g., "ENGLISH / HINDI" or "HOLLYWOOD HINDI"),
     * it is strictly removed so only pure Hindi & pure Marathi remain.
     */
    private val excludedLanguages = Regex(
        pattern = "(" +
            "(?<![a-z])(english|eng|hollywood|multi|dual|world|intl|international|europe|africa|french|fre|spanish|spa|latino|german|ger|italian|ita|russian|rus|arabic|arb|turkish|tur|persian|farsi|portuguese|polish|dutch|greek|chinese|chi|korean|kor|japanese|jpn|thai|vietnamese|filipino|indonesian|malay|kpop|anime|albania|brazil|bulgaria|croatia|denmark|finland|hungary|iran|iraq|israel|mexico|norway|romania|serbia|slovakia|sweden|ukraine|canada|australia)(?![a-z])|" +
            "(?<![a-z])(tamil|tam|telugu|tel|malayalam|mal|kannada|kan|punjabi|pun|punj|bengali|bangla|ben|gujarati|guj|bhojpuri|bhoj|odia|oriya|ori|assamese|assam|urdu|urd|rajasthani|haryanvi|sinhala|nepali|afghan|pak|pakistan|bangladesh|tollywood|kollywood|mollywood|sandalwood|pollywood)(?![a-z])|" +
            "(?<![a-z])(usa|uk|en|ca|au|de|fr|es|it|ru|tr|br|pt|nl|pl|se|no|dk|ro|bg|hu|cz|sk|al|gr|pk|bd|lk|np|cn|kr|jp|ae|sa|eg)\\s*[|:\\-_]" +
            ")",
        option = RegexOption.IGNORE_CASE
    )

    private val marathiNetworks = Regex(
        pattern = "(?<![a-z])(star\\s*pravah|pravah\\s*picture|zee\\s*(marathi|talkies|yuva|24\\s*taas)|colors\\s*marathi|sony\\s*marathi|sun\\s*marathi|fakt\\s*marathi|shemaroo\\s*marathibana|abp\\s*majha|tv9\\s*marathi|saam\\s*tv|news18\\s*lokmat|lokmat|jai\\s*maharashtra|dd\\s*sahyadri)(?![a-z])",
        option = RegexOption.IGNORE_CASE
    )

    private val tmkocPattern = Regex(
        pattern = "(?<![a-z])(ta+rak\\s*mehta|tmkoc|ooltah\\s*chashm+a+h?|ulta\\s*chashm+a+h?|gokuldham|sab\\s*(tv|hd|sd|india|sony))(?![a-z])",
        option = RegexOption.IGNORE_CASE
    )

    private val hindiNetworks = Regex(
        pattern = "(" +
            "(?<![a-z])star\\s*(plus|bharat|gold|utsav|maa\\s*hindi|sports\\s*\\d*\\s*hindi)(?![a-z])|" +
            "(?<![a-z])zee\\s*(tv|cinema|anmol|bollywood|action|classic|news|hindustan)(?![a-z])|" +
            "(?<![a-z])colors\\s*(tv|hd|sd|rishtey|cineplex)(?![a-z])|" +
            "(?<![a-z])sony\\s*(tv|set|sab|max|pal|yay|wah|mix|ten\\s*\\d*\\s*hindi)(?![a-z])|" +
            "(?<![a-z])sab\\s*(tv|hd|sd|india|sony)(?![a-z])|" +
            "(?<![a-z])(&|and)\\s*(tv|pictures)(?![a-z])|" +
            "(?<![a-z])(shemaroo(\\s*(tv|umang))?|dangal|ishara|atrangii|nazara|big\\s*magic|enterr10|manoranjan|goldmines|b4u|9xm|mtv\\s*india|zing|mastiii|zoom\\s*tv|bindass|epic\\s*tv)(?![a-z])|" +
            "(?<![a-z])(aaj\\s*tak|abp\\s*news|tv9\\s*bharatvarsh|news18\\s*india|ndtv\\s*india|republic\\s*bharat|india\\s*tv|dd\\s*(national|news|bharati))(?![a-z])" +
            ")",
        option = RegexOption.IGNORE_CASE
    )

    fun isTmkoc(title: String, categoryName: String = "", extraText: String = ""): Boolean {
        return tmkocPattern.containsMatchIn(title) ||
            (categoryName.isNotEmpty() && tmkocPattern.containsMatchIn(categoryName)) ||
            (extraText.isNotEmpty() && tmkocPattern.containsMatchIn(extraText))
    }

    private val categoryAllowedCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun isMarathi(title: String, categoryName: String, extraText: String = ""): Boolean {
        return explicitMarathi.containsMatchIn(categoryName) ||
            marathiNetworks.containsMatchIn(categoryName) ||
            explicitMarathi.containsMatchIn(title) ||
            marathiNetworks.containsMatchIn(title) ||
            (extraText.isNotEmpty() && (explicitMarathi.containsMatchIn(extraText) || marathiNetworks.containsMatchIn(extraText)))
    }

    fun isHindi(title: String, categoryName: String, extraText: String = ""): Boolean {
        return isTmkoc(title, categoryName, extraText) ||
            explicitHindi.containsMatchIn(categoryName) ||
            hindiNetworks.containsMatchIn(categoryName) ||
            explicitHindi.containsMatchIn(title) ||
            hindiNetworks.containsMatchIn(title) ||
            (extraText.isNotEmpty() && (explicitHindi.containsMatchIn(extraText) || hindiNetworks.containsMatchIn(extraText)))
    }

    /**
     * Strict allow-list for categories: returns true ONLY when the category is
     * unambiguously pure Hindi or pure Marathi with zero other language labels.
     */
    fun isAllowedCategory(categoryName: String): Boolean {
        if (categoryName.isBlank()) return false
        categoryAllowedCache[categoryName]?.let { return it }
        val allowed = !adultContent.containsMatchIn(categoryName) &&
            !excludedNetworks.containsMatchIn(categoryName) &&
            !excludedLanguages.containsMatchIn(categoryName) &&
            (explicitHindi.containsMatchIn(categoryName) ||
                explicitMarathi.containsMatchIn(categoryName) ||
                hindiNetworks.containsMatchIn(categoryName) ||
                marathiNetworks.containsMatchIn(categoryName) ||
                tmkocPattern.containsMatchIn(categoryName))
        if (categoryAllowedCache.size > 2000) categoryAllowedCache.clear()
        categoryAllowedCache[categoryName] = allowed
        return allowed
    }

    /**
     * Strict check for every Movie, Series, and Live TV channel:
     * Must belong to a pure Hindi/Marathi category (or match Taarak Mehta / Sony SAB directly)
     * and must not contain any non-Hindi/non-Marathi language, network, or adult label.
     */
    fun matches(
        title: String,
        categoryName: String,
        extraText: String = "",
        knownTmkoc: Boolean? = null,
        categoryAlreadyAllowed: Boolean = false
    ): Boolean {
        if (adultContent.containsMatchIn(title)) return false
        if (extraText.isNotEmpty() && adultContent.containsMatchIn(extraText)) return false
        if (excludedNetworks.containsMatchIn(title) || excludedLanguages.containsMatchIn(title)) return false
        val tmkocMatch = knownTmkoc ?: isTmkoc(title, categoryName, extraText)
        if (tmkocMatch) return true
        if (!categoryAlreadyAllowed && !isAllowedCategory(categoryName)) return false
        return true
    }

    fun filterSnapshot(snapshot: CatalogSnapshot): CatalogSnapshot {
        val allowedLiveCats = snapshot.liveCategories.filter { isAllowedCategory(it.name) }
        val allowedMovieCats = snapshot.movieCategories.filter { isAllowedCategory(it.name) }
        val allowedSeriesCats = snapshot.seriesCategories.filter { isAllowedCategory(it.name) }

        val allowedLiveCatIds = allowedLiveCats.mapTo(HashSet()) { it.id }
        val allowedMovieCatIds = allowedMovieCats.mapTo(HashSet()) { it.id }
        val allowedSeriesCatIds = allowedSeriesCats.mapTo(HashSet()) { it.id }

        val filteredLive: List<LiveChannel> = snapshot.liveChannels.filter {
            (it.categoryId in allowedLiveCatIds || isTmkoc(it.name, it.categoryName)) &&
                matches(it.name, it.categoryName)
        }
        val filteredMovies: List<MovieItem> = snapshot.movies.filter {
            (it.categoryId in allowedMovieCatIds || isTmkoc(it.name, it.categoryName)) &&
                matches(it.name, it.categoryName)
        }
        val filteredSeries: List<SeriesItem> = snapshot.series.filter {
            (it.categoryId in allowedSeriesCatIds || isTmkoc(it.name, it.categoryName, it.genre)) &&
                matches(it.name, it.categoryName, it.genre)
        }

        val usedLiveCatIds = filteredLive.mapTo(HashSet()) { it.categoryId }
        val usedMovieCatIds = filteredMovies.mapTo(HashSet()) { it.categoryId }
        val usedSeriesCatIds = filteredSeries.mapTo(HashSet()) { it.categoryId }

        return CatalogSnapshot(
            liveCategories = allowedLiveCats.filter { it.id in usedLiveCatIds },
            liveChannels = filteredLive,
            movieCategories = allowedMovieCats.filter { it.id in usedMovieCatIds },
            movies = filteredMovies,
            seriesCategories = allowedSeriesCats.filter { it.id in usedSeriesCatIds },
            series = filteredSeries
        )
    }
}
