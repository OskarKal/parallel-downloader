import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test as JUnitTest
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.http.HttpClient
import java.nio.charset.StandardCharsets
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DownloadIntegrationTest {

    @TempDir
    lateinit var tempDir: File

    @JUnitTest
    fun `downloads a file correctly`() {
        runBlocking {
            val fileData = ByteArray(1000) { it.toByte() }
            LocalHttpTestServer(fileData).use { server ->
                val output = Downloader(HttpClient.newBuilder().build(), tempDir).download(server.url())
                assertContentEquals(fileData, File(output).readBytes())
                assertEquals(fileData.size.toLong(), File(output).length())
            }
        }
    }

    @JUnitTest
    fun `downloads multiple ranges correctly`() {
        runBlocking {
            val fileData = ByteArray(1024) { (it % 251).toByte() }
            LocalHttpTestServer(fileData).use { server ->
                val output = Downloader(HttpClient.newBuilder().build(), tempDir).download(server.url())
                assertContentEquals(fileData, File(output).readBytes())
            }
        }
    }

    @JUnitTest
    fun `retries and eventually succeeds`() {
        runBlocking {
            val fileData = "retry-success".toByteArray(StandardCharsets.UTF_8)
            LocalHttpTestServer(fileData, failFirstGetRequests = 2).use { server ->
                val output = Downloader(HttpClient.newBuilder().build(), tempDir).download(server.url())
                assertContentEquals(fileData, File(output).readBytes())
            }
        }
    }

    @JUnitTest
    fun `fails after max retries are exceeded`() {
        runBlocking {
            val fileData = "never-used".toByteArray(StandardCharsets.UTF_8)
            LocalHttpTestServer(fileData, alwaysFail = true).use { server ->
                assertFailsWith<RuntimeException> {
                    Downloader(HttpClient.newBuilder().build(), tempDir).download(server.url())
                }
            }
        }
    }
}
