package com.graphium.musicplayer.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets

object LyricsManager {

    private val lrcLineRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parseLrc(rawText: String, source: String = "Local", savedOffsetMs: Long = 0L): Lyrics {
        val cleaned = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.isBlank()) return Lyrics()

        var tagOffsetMs = 0L
        offsetRegex.find(cleaned)?.groupValues?.getOrNull(1)?.toLongOrNull()?.let {
            tagOffsetMs = it
        }

        val synced = mutableListOf<SyncedLine>()
        val plain = mutableListOf<String>()

        for (line in cleaned.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val matches = lrcLineRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricText = trimmed.replace(lrcLineRegex, "").trim()
                if (lyricText.isNotEmpty()) {
                    for (match in matches) {
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = match.groupValues[3]
                        val millis = when (fracStr.length) {
                            0 -> 0L
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                        }
                        val timestampMs = (min * 60_000L + sec * 1_000L + millis - tagOffsetMs).coerceAtLeast(0L)
                        synced += SyncedLine(timestampMs = timestampMs, text = lyricText)
                    }
                }
            } else if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                plain += trimmed
            }
        }

        val sortedSynced = synced.sortedBy { it.timestampMs }
        val derivedPlain = if (plain.isNotEmpty()) plain else sortedSynced.map { it.text }
        return Lyrics(
            syncedLines = sortedSynced,
            plainLines = derivedPlain,
            source = source,
            offsetMs = savedOffsetMs,
        )
    }

    suspend fun loadLyricsForSong(
        context: Context,
        song: Song,
        customRawLyrics: String?,
        savedOffsetMs: Long,
    ): Lyrics = withContext(Dispatchers.IO) {
        if (!customRawLyrics.isNullOrBlank()) {
            return@withContext parseLrc(customRawLyrics, source = "Custom", savedOffsetMs = savedOffsetMs)
        }

        // 1. Check sidecar .lrc or .txt next to the audio file
        if (song.filePath.isNotBlank()) {
            val audioFile = File(song.filePath)
            val basePath = audioFile.parentFile
            val baseName = audioFile.nameWithoutExtension
            if (basePath != null && basePath.exists()) {
                val candidates = listOf(
                    File(basePath, "$baseName.lrc"),
                    File(basePath, "$baseName.LRC"),
                    File(basePath, "$baseName.txt"),
                )
                for (candidate in candidates) {
                    if (candidate.isFile && candidate.canRead() && candidate.length() in 1..512_000L) {
                        val content = runCatching { candidate.readText(StandardCharsets.UTF_8) }.getOrNull()
                        if (!content.isNullOrBlank()) {
                            return@withContext parseLrc(
                                rawText = content,
                                source = candidate.name,
                                savedOffsetMs = savedOffsetMs,
                            )
                        }
                    }
                }
            }

            // 2. Scan embedded ID3v2 USLT or Vorbis/FLAC LYRICS tag in audio header
            val embedded = extractEmbeddedLyrics(audioFile)
            if (!embedded.isNullOrBlank()) {
                return@withContext parseLrc(
                    rawText = embedded,
                    source = "Embedded",
                    savedOffsetMs = savedOffsetMs,
                )
            }
        }

        Lyrics(offsetMs = savedOffsetMs)
    }

    suspend fun importFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > 512_000) return@use null
                String(bytes, StandardCharsets.UTF_8).trim()
            }
        }.getOrNull()
    }

    /**
     * Lightweight pure-Kotlin extractor for embedded ID3v2 USLT (MP3) and Vorbis/FLAC LYRICS tags.
     */
    private fun extractEmbeddedLyrics(file: File): String? {
        if (!file.isFile || !file.canRead()) return null
        return runCatching {
            val maxRead = minOf(file.length(), 256 * 1024L).toInt()
            if (maxRead < 32) return@runCatching null
            val header = ByteArray(maxRead)
            file.inputStream().use { input ->
                var offset = 0
                while (offset < maxRead) {
                    val read = input.read(header, offset, maxRead - offset)
                    if (read <= 0) break
                    offset += read
                }
            }
            extractId3Uslt(header) ?: extractVorbisLyrics(header)
        }.getOrNull()
    }

    private fun extractId3Uslt(data: ByteArray): String? {
        if (data.size < 16) return null
        if (data[0] != 'I'.code.toByte() || data[1] != 'D'.code.toByte() || data[2] != '3'.code.toByte()) {
            return null
        }
        val versionMajor = data[3].toInt() and 0xFF
        val tagSize = ((data[6].toInt() and 0x7F) shl 21) or
            ((data[7].toInt() and 0x7F) shl 14) or
            ((data[8].toInt() and 0x7F) shl 7) or
            (data[9].toInt() and 0x7F)
        val end = minOf(10 + tagSize, data.size)
        var pos = 10
        while (pos + 10 < end) {
            val frameId = String(data, pos, 4, StandardCharsets.ISO_8859_1)
            if (frameId.all { it == '\u0000' }) break
            val frameSize = if (versionMajor >= 4) {
                ((data[pos + 4].toInt() and 0x7F) shl 21) or
                    ((data[pos + 5].toInt() and 0x7F) shl 14) or
                    ((data[pos + 6].toInt() and 0x7F) shl 7) or
                    (data[pos + 7].toInt() and 0x7F)
            } else {
                ((data[pos + 4].toInt() and 0xFF) shl 24) or
                    ((data[pos + 5].toInt() and 0xFF) shl 16) or
                    ((data[pos + 6].toInt() and 0xFF) shl 8) or
                    (data[pos + 7].toInt() and 0xFF)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > end) break
            if (frameId == "USLT" && frameSize > 5) {
                val encoding = data[pos].toInt() and 0xFF
                var cursor = pos + 4 // encoding (1) + language (3)
                val frameEnd = pos + frameSize
                // Skip content descriptor (null-terminated)
                if (encoding == 1 || encoding == 2) {
                    while (cursor + 1 < frameEnd && !(data[cursor].toInt() == 0 && data[cursor + 1].toInt() == 0)) {
                        cursor += 2
                    }
                    cursor = (cursor + 2).coerceAtMost(frameEnd)
                } else {
                    while (cursor < frameEnd && data[cursor].toInt() != 0) {
                        cursor++
                    }
                    cursor = (cursor + 1).coerceAtMost(frameEnd)
                }
                val textLen = frameEnd - cursor
                if (textLen > 0) {
                    val charset = when (encoding) {
                        1 -> StandardCharsets.UTF_16
                        2 -> StandardCharsets.UTF_16BE
                        3 -> StandardCharsets.UTF_8
                        else -> StandardCharsets.ISO_8859_1
                    }
                    return String(data, cursor, textLen, charset).trim('\u0000', ' ', '\n', '\r')
                }
            }
            pos += frameSize
        }
        return null
    }

    private fun extractVorbisLyrics(data: ByteArray): String? {
        val text = String(data, StandardCharsets.ISO_8859_1)
        val keys = listOf("LYRICS=", "UNSYNCEDLYRICS=", "lyrics=", "unsyncedlyrics=")
        for (key in keys) {
            val idx = text.indexOf(key)
            if (idx >= 4) {
                val lenOffset = idx - 4
                val commentLen = (data[lenOffset].toInt() and 0xFF) or
                    ((data[lenOffset + 1].toInt() and 0xFF) shl 8) or
                    ((data[lenOffset + 2].toInt() and 0xFF) shl 16) or
                    ((data[lenOffset + 3].toInt() and 0xFF) shl 24)
                if (commentLen in key.length..128_000 && idx + commentLen <= data.size) {
                    val valueStart = idx + key.length
                    val valueLen = commentLen - key.length
                    if (valueLen > 0) {
                        return String(data, valueStart, valueLen, StandardCharsets.UTF_8).trim()
                    }
                }
            }
        }
        return null
    }
}
