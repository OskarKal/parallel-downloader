import java.io.Closeable
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import com.sun.net.httpserver.HttpServer

class LocalHttpTestServer(
    private val data: ByteArray,
    private val failFirstGetRequests: Int = 0,
    private val alwaysFail: Boolean = false,
    private val headAcceptRanges: Boolean = true,
    private val headContentLength: Boolean = true,
    private val headStatus: Int = 200
) : Closeable {
    private val getAttempts = AtomicInteger(0)
    private val server = HttpServer.create(InetSocketAddress(0), 0).apply {
        createContext("/file.bin", Handler())
        executor = Executors.newCachedThreadPool()
    }

    init {
        server.start()
    }

    fun url(): String = "http://localhost:${server.address.port}/file.bin"

    override fun close() {
        server.stop(0)
        (server.executor as? java.util.concurrent.ExecutorService)?.shutdownNow()
    }

    private inner class Handler : HttpHandler {
        override fun handle(exchange: HttpExchange) {
            try {
                when (exchange.requestMethod.uppercase()) {
                    "HEAD" -> respondHead(exchange)
                    "GET" -> respondGet(exchange)
                    else -> exchange.sendResponseHeaders(405, -1)
                }
            } finally {
                exchange.close()
            }
        }

        private fun respondHead(exchange: HttpExchange) {
            if (headAcceptRanges) exchange.responseHeaders.add("Accept-Ranges", "bytes")
            if (headContentLength) exchange.responseHeaders.add("Content-Length", data.size.toString())
            exchange.sendResponseHeaders(headStatus, -1)
        }

        private fun respondGet(exchange: HttpExchange) {
            val attempt = getAttempts.incrementAndGet()
            if (alwaysFail || attempt <= failFirstGetRequests) {
                exchange.sendResponseHeaders(500, -1)
                return
            }

            val rangeHeader = exchange.requestHeaders.getFirst("Range")
                ?: throw IllegalArgumentException("Range header is required")
            val (start, end) = parseRange(rangeHeader)
            val from = start.coerceAtLeast(0).coerceAtMost((data.size - 1).toLong()).toInt()
            val to = end.coerceAtLeast(from.toLong()).coerceAtMost((data.size - 1).toLong()).toInt()
            val body = data.copyOfRange(from, to + 1)

            exchange.responseHeaders.add("Accept-Ranges", "bytes")
            exchange.responseHeaders.add("Content-Length", body.size.toString())
            exchange.responseHeaders.add("Content-Range", "bytes $from-$to/${data.size}")
            exchange.sendResponseHeaders(206, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }

        private fun parseRange(header: String): Pair<Long, Long> {
            val value = header.removePrefix("bytes=").trim()
            val parts = value.split("-", limit = 2)
            val start = parts[0].toLong()
            val end = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toLong() ?: (data.size - 1).toLong()
            return start to end
        }
    }
}
