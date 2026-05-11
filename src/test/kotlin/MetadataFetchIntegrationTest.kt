import java.net.URISyntaxException
import org.junit.jupiter.api.Test as JUnitTest
import java.net.http.HttpClient
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MetadataFetchIntegrationTest {

    @JUnitTest
    fun `metadata fetch succeeds`() {
        val fileData = ByteArray(16) { it.toByte() }
        LocalHttpTestServer(fileData).use { server ->
            val result = MetadataFetch(HttpClient.newBuilder().build()).getInfo(server.url())
            assertTrue(result.isSuccess)
            val info = result.getOrNull()
            assertEquals(fileData.size.toLong(), info?.size)
            assertTrue(info?.acceptRanges == true)
        }
    }

    @JUnitTest
    fun `metadata fetch fails when accept-ranges missing`() {
        val fileData = ByteArray(8) { it.toByte() }
        LocalHttpTestServer(fileData, headAcceptRanges = false).use { server ->
            val result = MetadataFetch(HttpClient.newBuilder().build()).getInfo(server.url())
            assertTrue(result.isFailure)
            val ex = result.exceptionOrNull()
            assertTrue(ex?.message?.contains("Didnt receive") ?: false)
        }
    }

    @JUnitTest
    fun `metadata fetch fails when content-length missing`() {
        val fileData = ByteArray(8) { it.toByte() }
        LocalHttpTestServer(fileData, headContentLength = false).use { server ->
            val result = MetadataFetch(HttpClient.newBuilder().build()).getInfo(server.url())
            assertTrue(result.isFailure)
            val ex = result.exceptionOrNull()
            assertTrue(ex?.message?.contains("Didnt receive") ?: false)
        }
    }

    @JUnitTest
    fun `metadata fetch yields server error on 4xx`() {
        val fileData = ByteArray(8) { it.toByte() }
        LocalHttpTestServer(fileData, headStatus = 404).use { server ->
            val result = MetadataFetch(HttpClient.newBuilder().build()).getInfo(server.url())
            assertTrue(result.isFailure)
            val ex = result.exceptionOrNull()
            assertTrue(ex?.message?.contains("Server error: 404") ?: false)
        }
    }
    @JUnitTest
    fun `fails fast for malformed url`() {
        val result = MetadataFetch(HttpClient.newBuilder().build()).getInfo("http://exa mple.com")

        assertIs<URISyntaxException>(result.exceptionOrNull())
    }
}


