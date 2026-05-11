import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class FileInfo(val size: Long, val acceptRanges: Boolean)

class MetadataFetch(private val client: HttpClient) {
    fun getInfo(urlPath: String): Result<FileInfo> {
        val uri = try {
            URI(urlPath)
        } catch (e: URISyntaxException) {
            return Result.failure(e)
        }

        val request = HttpRequest.newBuilder().uri(uri)
            .uri(uri)
            .method("HEAD", HttpRequest.BodyPublishers.noBody())
            .timeout(Duration.ofSeconds(5))
            .build()
        var lastException : Exception? = null
        val maxRetries = 3
        for (attempt in 1..maxRetries) {
            try {
                val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
                if (response.statusCode() in 200..<300) {
                    val acceptRanges = response.headers().firstValue("Accept-Ranges").orElse(null)
                    val size = response.headers().firstValue("Content-Length").orElse(null)?.toLong()
                    if (size == null || acceptRanges == null) {
                        return Result.failure(IOException("Didnt receive one of headers"))
                    }
                    return Result.success(FileInfo(size, acceptRanges.equals("bytes", ignoreCase = true)))
                }
                if (response.statusCode() in 400..<500) return Result.failure(IOException("Server error: ${response.statusCode()}"))
            } catch (e: Exception) {
                lastException = e
                Thread.sleep(1000L * attempt)
            }
        }
        return Result.failure(IOException("Failed to fetch metadata after $maxRetries attempts", lastException))
    }
}
