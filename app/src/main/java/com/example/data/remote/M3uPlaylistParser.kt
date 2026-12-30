package com.example.data.remote

import com.example.data.model.Category
import com.example.data.model.ContentType
import com.example.data.model.LiveChannel
import java.net.URI
import java.util.Locale

data class M3uPlaylistResult(
    val channels: List<LiveChannel>,
    val categories: List<Category>,
    val epgUrl: String? = null
)

/**
 * Lightweight streaming parser for standard IPTV M3U / M3U8 playlists.
 * Extracts #EXTM3U header EPG URL, #EXTINF metadata (tvg-id, tvg-name, tvg-logo,
 * group-title, tvg-chno, catchup-days), #EXTGRP fallback, and direct HTTP(S) stream URLs.
 * Never parses HTML pages or unsafe URL schemes.
 */
object M3uPlaylistParser {
    const val ID_PREFIX = "m3u_"
    const val CATEGORY_PREFIX = "m3u_cat_"
    const val DEFAULT_GROUP_NAME = "Live TV"
    const val MAX_CHANNELS = 15_000

    private val ATTR_REGEX = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s,]+))""")

    fun isM3uChannel(streamId: String): Boolean = streamId.startsWith(ID_PREFIX)

    fun normalizePlaylistUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase(Locale.US) ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = parsed.host?.trim().orEmpty()
        if (host.isEmpty() || host.contains(' ')) return null
        return trimmed
    }

    /**
     * Returns only scheme and host for safe diagnostic logging without exposing tokenized paths/queries.
     */
    fun redactUrlForLog(rawUrl: String): String {
        val parsed = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return "<invalid-url>"
        val scheme = parsed.scheme?.lowercase(Locale.US).orEmpty()
        val host = parsed.host.orEmpty()
        return if (scheme.isNotEmpty() && host.isNotEmpty()) "$scheme://$host/..." else "<redacted>"
    }

    fun parse(content: String): M3uPlaylistResult {
        if (content.isBlank()) return M3uPlaylistResult(emptyList(), emptyList(), null)

        val cleanedStart = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        if (looksLikeHtml(cleanedStart)) {
            throw IllegalArgumentException("URL returned a webpage (HTML) instead of an M3U playlist.")
        }

        val channels = ArrayList<LiveChannel>(256)
        val categoriesBySlug = LinkedHashMap<String, Category>()
        val seenIds = HashSet<String>(256)
        var epgUrl: String? = null

        var pendingAttrs: Map<String, String>? = null
        var pendingDisplayName: String? = null
        var pendingGroup: String? = null
        var pendingUserAgent: String? = null
        var pendingReferer: String? = null
        var autoChannelNumber = 1

        val lines = cleanedStart.lineSequence()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> {
                    val headerAttrs = parseAttributes(line.substring(7))
                    if (epgUrl == null) {
                        val candidateEpg = headerAttrs["url-tvg"]
                            ?: headerAttrs["x-tvg-url"]
                            ?: headerAttrs["tvg-url"]
                        epgUrl = normalizePlaylistUrl(candidateEpg.orEmpty().substringBefore(','))
                    }
                }

                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val payload = line.substringAfter(':', missingDelimiterValue = "")
                    val commaIdx = findUnquotedCommaIndex(payload)
                    val attrPart = if (commaIdx >= 0) payload.substring(0, commaIdx) else payload
                    val namePart = if (commaIdx >= 0) payload.substring(commaIdx + 1).trim() else ""
                    pendingAttrs = parseAttributes(attrPart)
                    pendingDisplayName = namePart
                    pendingUserAgent = null
                    pendingReferer = null
                }

                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = line.substringAfter(':').trim()
                    if (grp.isNotEmpty()) pendingGroup = grp
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter(':').trim()
                    val key = opt.substringBefore('=').trim().lowercase(Locale.US)
                    val value = opt.substringAfter('=', missingDelimiterValue = "").trim()
                    if (value.isNotEmpty()) {
                        when (key) {
                            "http-user-agent" -> pendingUserAgent = value
                            "http-referrer", "http-referer" -> pendingReferer = value
                        }
                    }
                }

                line.startsWith("#") -> {
                    // Skip other directives (#KODIPROP, comments, etc.)
                    continue
                }

                else -> {
                    if (channels.size >= MAX_CHANNELS) break
                    val (rawUrlPart, pipeHeaders) = splitPipeHeaders(line)
                    val streamUrl = validateStreamUrl(rawUrlPart)
                    if (streamUrl != null) {
                        val attrs = pendingAttrs
                        val resolvedUserAgent = pipeHeaders["user-agent"]
                            ?: pendingUserAgent
                            ?: attrs?.get("http-user-agent")
                        val resolvedReferer = pipeHeaders["referer"]
                            ?: pipeHeaders["referrer"]
                            ?: pendingReferer
                            ?: attrs?.get("http-referrer")
                        val displayName = resolveChannelName(
                            extInfName = pendingDisplayName,
                            tvgName = attrs?.get("tvg-name"),
                            fallbackUrl = streamUrl,
                            index = autoChannelNumber
                        )
                        val groupTitle = resolveGroupName(
                            attrGroup = attrs?.get("group-title"),
                            extGrp = pendingGroup
                        )
                        val catSlug = slugify(groupTitle)
                        val categoryId = "$CATEGORY_PREFIX$catSlug"
                        categoriesBySlug.putIfAbsent(
                            catSlug,
                            Category(
                                id = categoryId,
                                name = groupTitle,
                                contentType = ContentType.LIVE
                            )
                        )

                        val chNum = attrs?.get("tvg-chno")
                            ?.trim()
                            ?.toIntOrNull()
                            ?.takeIf { it > 0 }
                            ?: autoChannelNumber

                        val catchupDays = attrs?.get("catchup-days")
                            ?.trim()
                            ?.toIntOrNull()
                            ?.coerceAtLeast(0)
                            ?: 0

                        val rawLogo = attrs?.get("tvg-logo")?.trim()
                        val iconUrl = XtreamUrlBuilder.sanitizeArtworkUrl(rawLogo)
                        val epgId = attrs?.get("tvg-id")?.trim()?.takeIf { it.isNotEmpty() }

                        val baseId = "$ID_PREFIX${fnv1a64Hex("$displayName|$streamUrl")}"
                        val streamId = if (seenIds.add(baseId)) {
                            baseId
                        } else {
                            // Exact duplicate entry (same name & URL) — skip to keep LazyColumn keys unique
                            pendingAttrs = null
                            pendingDisplayName = null
                            pendingGroup = null
                            continue
                        }

                        channels.add(
                            LiveChannel(
                                streamId = streamId,
                                num = chNum,
                                name = displayName,
                                iconUrl = iconUrl,
                                categoryId = categoryId,
                                categoryName = groupTitle,
                                epgChannelId = epgId,
                                tvArchive = catchupDays > 0,
                                tvArchiveDurationDays = catchupDays,
                                directSource = streamUrl,
                                httpUserAgent = resolvedUserAgent?.takeIf { it.isNotBlank() },
                                httpReferer = resolvedReferer?.takeIf { it.isNotBlank() }
                            )
                        )
                        autoChannelNumber++
                    }
                    pendingAttrs = null
                    pendingDisplayName = null
                    pendingGroup = null
                    pendingUserAgent = null
                    pendingReferer = null
                }
            }
        }

        return M3uPlaylistResult(
            channels = channels,
            categories = categoriesBySlug.values.toList(),
            epgUrl = epgUrl
        )
    }

    internal fun looksLikeHtml(sample: String): Boolean {
        val prefix = sample.take(256).lowercase(Locale.US)
        return prefix.startsWith("<!doctype html") ||
            prefix.startsWith("<html") ||
            prefix.contains("<head>") ||
            prefix.contains("<body>")
    }

    private fun validateStreamUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.contains(' ')) return null
        val lower = trimmed.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (parsed.host.isNullOrBlank()) return null
        return trimmed
    }

    private fun findUnquotedCommaIndex(text: String): Int {
        var inDoubleQuotes = false
        var inSingleQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' && !inSingleQuotes -> inDoubleQuotes = !inDoubleQuotes
                ch == '\'' && !inDoubleQuotes -> inSingleQuotes = !inSingleQuotes
                ch == ',' && !inDoubleQuotes && !inSingleQuotes -> return i
            }
            i++
        }
        return -1
    }

    private fun parseAttributes(segment: String): Map<String, String> {
        if (segment.isBlank()) return emptyMap()
        val result = HashMap<String, String>()
        for (match in ATTR_REGEX.findAll(segment)) {
            val key = match.groupValues[1].lowercase(Locale.US)
            val value = match.groupValues[2]
                .ifEmpty { match.groupValues[3] }
                .ifEmpty { match.groupValues[4] }
                .trim()
            if (value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun resolveChannelName(
        extInfName: String?,
        tvgName: String?,
        fallbackUrl: String,
        index: Int
    ): String {
        extInfName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        tvgName?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val lastSegment = fallbackUrl.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
        return lastSegment.takeIf { it.isNotBlank() && it.length <= 48 } ?: "Channel $index"
    }

    private fun resolveGroupName(attrGroup: String?, extGrp: String?): String {
        val raw = attrGroup?.trim()?.takeIf { it.isNotEmpty() }
            ?: extGrp?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_GROUP_NAME
        return raw.replace(';', ' ').replace(Regex("\\s+"), " ").trim().ifEmpty { DEFAULT_GROUP_NAME }
    }

    private fun slugify(name: String): String {
        val lower = name.lowercase(Locale.US)
        val sb = StringBuilder(lower.length)
        var lastWasUnderscore = false
        for (ch in lower) {
            if (ch in 'a'..'z' || ch in '0'..'9') {
                sb.append(ch)
                lastWasUnderscore = false
            } else if (!lastWasUnderscore && sb.isNotEmpty()) {
                sb.append('_')
                lastWasUnderscore = true
            }
        }
        return sb.toString().trimEnd('_').ifEmpty { "general" }
    }

    private fun splitPipeHeaders(rawLine: String): Pair<String, Map<String, String>> {
        val pipeIdx = rawLine.indexOf('|')
        if (pipeIdx < 0) return rawLine to emptyMap()
        val urlPart = rawLine.substring(0, pipeIdx).trim()
        val headerPart = rawLine.substring(pipeIdx + 1).trim()
        if (headerPart.isEmpty()) return urlPart to emptyMap()
        val headers = HashMap<String, String>()
        for (pair in headerPart.split('&')) {
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val key = pair.substring(0, eqIdx).trim().lowercase(Locale.US)
            val rawVal = pair.substring(eqIdx + 1).trim()
            val decodedVal = runCatching {
                java.net.URLDecoder.decode(rawVal, "UTF-8")
            }.getOrDefault(rawVal).trim()
            if (decodedVal.isNotEmpty()) {
                headers[key] = decodedVal
            }
        }
        return urlPart to headers
    }

    private fun fnv1a64Hex(input: String): String {
        var hash = -0x340d631b7bdddcdbL // 14695981039346656037 unsigned
        val prime = 0x100000001b3L
        for (i in input.indices) {
            hash = hash xor input[i].code.toLong()
            hash *= prime
        }
        return java.lang.Long.toUnsignedString(hash, 16).padStart(16, '0')
    }
}
