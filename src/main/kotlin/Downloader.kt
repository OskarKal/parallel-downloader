import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import java.io.File
import java.io.RandomAccessFile
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

class Downloader(
    private val httpClient: HttpClient = HttpClient.newBuilder().build(),
    private val outputDirectory: File = File(".")
) {

    suspend fun download(url: String): String {
        val fileInfo = MetadataFetch(httpClient).getInfo(url).getOrElse {
            throw RuntimeException("Failed to fetch metadata: ${it.message}", it)
        }
        validateFileInfo(fileInfo)

        val nThreads = calculateThreadCount()
        val outputFileName = extractFileName(url)
        val ranges = splitIntoRanges(fileInfo.size, nThreads)
        val outputFile = File(outputDirectory, outputFileName)

        coroutineScope {
            val downloaderPool = Dispatchers.IO.limitedParallelism(nThreads)
            outputDirectory.mkdirs()
            RandomAccessFile(outputFile, "rw").use { file ->
                file.setLength(fileInfo.size)
                ranges.mapIndexed { index, range ->
                    async(downloaderPool) {
                        Worker(
                            id = index,
                            start = range.first,
                            end = range.last,
                            url = url,
                            file = file
                        ).download()
                    }
                }.awaitAll()
                }
        }

        return outputFile.absolutePath
    }

    private fun validateFileInfo(fileInfo: FileInfo) {
        if (!fileInfo.acceptRanges) {
            throw RuntimeException("Server does not support range requests (Accept-Ranges: bytes)")
        }
        if (fileInfo.size <= 0) {
            throw RuntimeException("Invalid file size: ${fileInfo.size}")
        }
    }

    private fun calculateThreadCount(): Int =
        Runtime.getRuntime().availableProcessors().coerceAtLeast(1).coerceAtMost(8)

    private fun splitIntoRanges(totalSize: Long, parts: Int): List<LongRange> {
        val safeParts = min(parts.coerceAtLeast(1), totalSize.toInt())
        val chunkSize = totalSize / safeParts
        val remainder = totalSize % safeParts

        val ranges = mutableListOf<LongRange>()
        var start = 0L

        repeat(safeParts) { i ->
            val extraByte = if (i < remainder) 1L else 0L
            val end = start + chunkSize + extraByte - 1
            ranges += start..end
            start = end + 1
        }

        return ranges
    }

    private fun extractFileName(url: String): String {
        val path = URI(url).path.orEmpty()
        val candidate = path.substringAfterLast('/', "").trim()
        return candidate.ifEmpty { "download.bin" }
    }

    // TODO(improvement): add an optional in-memory mode for small files when heap headroom is high.
    // TODO(improvement): benchmark auto/memory/stream modes and choose based on measured throughput.

    private inner class Worker(
        private val id: Int,
        private val start: Long,
        private val end: Long,
        private val url: String,
        private val file: RandomAccessFile
    ) {
        suspend fun download() {
            val maxRetries = 3
            var attempts = 0
            var currentWritePosition = start

            while (true) {
                try {
                    val request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("Range", "bytes=$currentWritePosition-$end")
                        .GET()
                        .build()

                    val response = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).await()
                    if (response.statusCode() != 206) {
                        throw RuntimeException("Code ${response.statusCode()}")
                    }

                    response.body().use { networkStream ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int

                        while (networkStream.read(buffer).also { bytesRead = it } != -1) {
                            synchronized(file) {
                                file.seek(currentWritePosition)
                                file.write(buffer, 0, bytesRead)
                            }
                            currentWritePosition += bytesRead
                        }
                    }
                    return
                } catch (e: Exception) {
                    attempts++
                    if (attempts >= maxRetries) {
                        throw RuntimeException("Worker $id failed after $maxRetries attempts", e)
                    }
                    delay((1000L * attempts).milliseconds)
                }
            }
        }
    }

}
