import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RangeSplittingTest {

    @Test
    fun `test even division into ranges`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("splitIntoRanges", Long::class.java, Int::class.java)
        method.isAccessible = true

        @Suppress("UNCHECKED_CAST")
        val ranges = method.invoke(downloader, 1000L, 4) as List<LongRange>

        assertEquals(4, ranges.size)
        assertEquals(0L..249L, ranges[0])
        assertEquals(250L..499L, ranges[1])
        assertEquals(500L..749L, ranges[2])
        assertEquals(750L..999L, ranges[3])
    }

    @Test
    fun `test uneven division with remainder distribution`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("splitIntoRanges", Long::class.java, Int::class.java)
        method.isAccessible = true

        val ranges = method.invoke(downloader, 1000L, 3) as List<LongRange>

        assertEquals(3, ranges.size)

        val total = ranges.sumOf { it.last - it.first + 1 }
        assertEquals(1000L, total)
    }

    @Test
    fun `test single range`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("splitIntoRanges", Long::class.java, Int::class.java)
        method.isAccessible = true

        @Suppress("UNCHECKED_CAST")
        val ranges = method.invoke(downloader, 500L, 1) as List<LongRange>

        assertEquals(1, ranges.size)
        assertEquals(0L..499L, ranges[0])
    }

    @Test
    fun `test more parts than file size defaults to file size`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("splitIntoRanges", Long::class.java, Int::class.java)
        method.isAccessible = true

        val ranges = method.invoke(downloader, 5L, 100) as List<LongRange>

        assertEquals(5, ranges.size)
    }
}

class FileNameExtractionTest {

    @Test
    fun `test extract filename from URL with path`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("extractFileName", String::class.java)
        method.isAccessible = true

        val fileName = method.invoke(downloader, "https://example.com/path/to/file.zip") as String
        assertEquals("file.zip", fileName)
    }

    @Test
    fun `test default filename when URL has no file name`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("extractFileName", String::class.java)
        method.isAccessible = true

        val fileName = method.invoke(downloader, "https://example.com/path/to/") as String
        assertEquals("download.bin", fileName)
    }

    @Test
    fun `test default filename from root URL`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("extractFileName", String::class.java)
        method.isAccessible = true

        val fileName = method.invoke(downloader, "https://example.com/") as String
        assertEquals("download.bin", fileName)
    }

}

class FileInfoValidationTest {

    @Test
    fun `test validation fails when acceptRanges is false`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("validateFileInfo", FileInfo::class.java)
        method.isAccessible = true

        val badFileInfo = FileInfo(size = 1000, acceptRanges = false)
        val exception = assertThrows<Exception> {
            method.invoke(downloader, badFileInfo)
        }

        assertTrue(exception.cause?.message?.contains("Accept-Ranges") ?: false)
    }

    @Test
    fun `test validation fails when size is zero`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("validateFileInfo", FileInfo::class.java)
        method.isAccessible = true

        val badFileInfo = FileInfo(size = 0, acceptRanges = true)
        val exception = assertThrows<Exception> {
            method.invoke(downloader, badFileInfo)
        }

        assertTrue(exception.cause?.message?.contains("Invalid file size") ?: false)
    }

    @Test
    fun `test validation fails when size is negative`() {
        val downloader = Downloader()
        val method = Downloader::class.java.getDeclaredMethod("validateFileInfo", FileInfo::class.java)
        method.isAccessible = true

        val badFileInfo = FileInfo(size = -100, acceptRanges = true)
        val exception = assertThrows<Exception> {
            method.invoke(downloader, badFileInfo)
        }

        assertTrue(exception.cause?.message?.contains("Invalid file size") ?: false)
    }
}



