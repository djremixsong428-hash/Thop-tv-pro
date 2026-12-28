package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.example.data.local.ImportedEpisodeEntity
import com.example.data.local.ImportedSerialDao
import com.example.data.local.ImportedSerialEntity
import com.example.data.local.ImportedSerialWithEpisodes
import com.example.data.model.ZdkEpisode
import com.example.data.model.ZdkSerial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.LinkedHashSet

/**
 * Manages permanent Room persistence and JSON import/export for authorized TV Serial metadata.
 * Only accepts valid authorized JSON catalogs (never scrapes HTML or invokes undocumented AJAX endpoints).
 */
class ImportedSerialsRepository(
    private val dao: ImportedSerialDao
) {
    sealed interface ImportResult {
        data class Success(val serialCount: Int, val episodeCount: Int) : ImportResult
        data class Failure(val message: String) : ImportResult
    }

    sealed interface ExportResult {
        data class Success(val serialCount: Int) : ExportResult
        data class Failure(val message: String) : ExportResult
    }

    fun observeSerials(): Flow<List<ZdkSerial>> =
        dao.observeAllWithEpisodes().map { rows -> rows.map(::mapRowToModel) }

    suspend fun getAllSerialsOnce(): List<ZdkSerial> = withContext(Dispatchers.IO) {
        dao.getAllWithEpisodesOnce().map(::mapRowToModel)
    }

    suspend fun importFromJson(
        rawJson: String,
        sourceLabel: String = "local-json"
    ): ImportResult = withContext(Dispatchers.IO) {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return@withContext ImportResult.Failure("JSON input is empty.")
        }
        val byteSize = trimmed.toByteArray(Charsets.UTF_8).size
        if (byteSize > MAX_IMPORT_BYTES) {
            return@withContext ImportResult.Failure(
                "JSON payload exceeds the ${MAX_IMPORT_BYTES / (1024 * 1024)} MB safe memory limit."
            )
        }
        if (
            trimmed.startsWith("<!doctype", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            trimmed.startsWith("<")
        ) {
            return@withContext ImportResult.Failure(
                "HTML content is not allowed. Provide an authorized JSON catalog (no HTML scraping)."
            )
        }
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) {
            return@withContext ImportResult.Failure(
                "Invalid JSON format. Expected a JSON object with a \"serials\" array or a JSON array."
            )
        }

        val parsed = try {
            ZdkSerialsRepository.parseAuthorizedCatalog(trimmed)
        } catch (e: JSONException) {
            return@withContext ImportResult.Failure(
                "Could not parse JSON: ${e.message ?: "malformed JSON"}."
            )
        }

        if (parsed.serials.isEmpty()) {
            return@withContext ImportResult.Failure(
                "No valid serial entries found. Each item requires non-empty \"id\" and \"title\" fields."
            )
        }

        val now = System.currentTimeMillis()
        val serialEntities = ArrayList<ImportedSerialEntity>(parsed.serials.size)
        val episodeEntities = ArrayList<ImportedEpisodeEntity>()

        for (serial in parsed.serials) {
            serialEntities.add(
                ImportedSerialEntity(
                    id = serial.id,
                    title = serial.title,
                    posterUrl = serial.posterUrl,
                    channel = serial.channel,
                    language = serial.language,
                    category = serial.category,
                    description = serial.description,
                    sourceLabel = sourceLabel,
                    importedAtMs = now
                )
            )
            val seenEpIds = HashSet<String>(serial.episodes.size)
            for ((index, ep) in serial.episodes.withIndex()) {
                val safeEpId = if (seenEpIds.add(ep.id)) ep.id else "${serial.id}_s${ep.seasonNumber}_e${ep.number}_$index"
                seenEpIds.add(safeEpId)
                episodeEntities.add(
                    ImportedEpisodeEntity(
                        id = safeEpId,
                        serialId = serial.id,
                        seasonNumber = ep.seasonNumber.coerceAtLeast(1),
                        episodeNumber = ep.number.coerceAtLeast(1),
                        title = ep.title,
                        airDate = ep.airDate,
                        duration = ep.duration,
                        thumbnailUrl = ep.thumbnailUrl,
                        streamUrl = ep.streamUrl
                    )
                )
            }
        }

        try {
            dao.upsertCatalog(serialEntities, episodeEntities)
            ImportResult.Success(
                serialCount = serialEntities.size,
                episodeCount = episodeEntities.size
            )
        } catch (e: Exception) {
            ImportResult.Failure("Failed to save serials to local database: ${e.message ?: "storage error"}.")
        }
    }

    suspend fun importFromUri(context: Context, uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext ImportResult.Failure("Could not open the selected file.")
            val rawText = stream.use { readBoundedUtf8(it, MAX_IMPORT_BYTES) }
                ?: return@withContext ImportResult.Failure(
                    "Selected file exceeds the ${MAX_IMPORT_BYTES / (1024 * 1024)} MB safe memory limit."
                )
            importFromJson(rawText, sourceLabel = "json-file")
        } catch (e: IOException) {
            ImportResult.Failure("Could not read file: ${e.message ?: "I/O error"}.")
        } catch (e: SecurityException) {
            ImportResult.Failure("Permission denied while reading the selected file.")
        }
    }

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        serials: List<ZdkSerial>
    ): ExportResult = withContext(Dispatchers.IO) {
        if (serials.isEmpty()) {
            return@withContext ExportResult.Failure("There are no serials available to export.")
        }
        try {
            val json = exportToJson(serials)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext ExportResult.Failure("Could not open destination file for writing.")
            stream.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            ExportResult.Success(serials.size)
        } catch (e: IOException) {
            ExportResult.Failure("Could not write JSON file: ${e.message ?: "I/O error"}.")
        } catch (e: SecurityException) {
            ExportResult.Failure("Permission denied while saving the export file.")
        }
    }

    suspend fun deleteSerial(serialId: String) = withContext(Dispatchers.IO) {
        dao.deleteSerialById(serialId)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAll()
    }

    private fun mapRowToModel(row: ImportedSerialWithEpisodes): ZdkSerial {
        val sortedEpisodes = row.episodes
            .sortedWith(compareBy<ImportedEpisodeEntity>({ it.seasonNumber }, { it.episodeNumber }, { it.title }))
            .map { ep ->
                ZdkEpisode(
                    id = ep.id,
                    number = ep.episodeNumber,
                    title = ep.title,
                    seasonNumber = ep.seasonNumber,
                    airDate = ep.airDate,
                    duration = ep.duration,
                    thumbnailUrl = ep.thumbnailUrl,
                    streamUrl = ep.streamUrl
                )
            }
        return ZdkSerial(
            id = row.serial.id,
            title = row.serial.title,
            posterUrl = row.serial.posterUrl,
            channel = row.serial.channel,
            language = row.serial.language,
            category = row.serial.category,
            description = row.serial.description,
            episodes = sortedEpisodes,
            isImported = true
        )
    }

    companion object {
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB cap for Fire TV Stick Lite safety

        private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String? {
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }

        /**
         * Serializes TV Serial metadata into the exact authorized JSON schema accepted by
         * [ZdkSerialsRepository.parseAuthorizedCatalog] for lossless round-trip import/export.
         */
        fun exportToJson(serials: List<ZdkSerial>): String {
            val categoriesSet = LinkedHashSet<String>()
            val serialsArr = JSONArray()
            for (serial in serials) {
                if (serial.category.isNotBlank()) categoriesSet.add(serial.category.trim())
                val obj = JSONObject()
                    .put("id", serial.id)
                    .put("title", serial.title)
                if (!serial.posterUrl.isNullOrBlank()) obj.put("posterUrl", serial.posterUrl)
                if (serial.channel.isNotBlank()) obj.put("channel", serial.channel)
                if (serial.language.isNotBlank()) obj.put("language", serial.language)
                if (serial.category.isNotBlank()) obj.put("category", serial.category)
                if (serial.description.isNotBlank()) obj.put("description", serial.description)

                val episodesArr = JSONArray()
                for (ep in serial.episodes) {
                    val epObj = JSONObject()
                        .put("id", ep.id)
                        .put("seasonNumber", ep.seasonNumber.coerceAtLeast(1))
                        .put("number", ep.number.coerceAtLeast(1))
                        .put("title", ep.title)
                    if (ep.airDate.isNotBlank()) epObj.put("airDate", ep.airDate)
                    if (ep.duration.isNotBlank()) epObj.put("duration", ep.duration)
                    if (!ep.thumbnailUrl.isNullOrBlank()) epObj.put("thumbnailUrl", ep.thumbnailUrl)
                    if (!ep.streamUrl.isNullOrBlank()) epObj.put("streamUrl", ep.streamUrl)
                    episodesArr.put(epObj)
                }
                obj.put("episodes", episodesArr)
                serialsArr.put(obj)
            }
            val root = JSONObject()
                .put("categories", JSONArray(categoriesSet.toList()))
                .put("serials", serialsArr)
            return root.toString(2)
        }
    }
}
