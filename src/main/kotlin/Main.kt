import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

fun main(vararg args: String) = runBlocking {
    if (args.count() != 1) {
        println("One argument expected")
        return@runBlocking
    }

    val url = args[0]
    try {
        val downloader = Downloader()
        val outputPath = downloader.download(url)
        println("Downloaded to $outputPath")
    } catch (e: Exception) {
        println("Download failed: ${e.message}")
        e.printStackTrace()
        exitProcess(1)
    }
}


