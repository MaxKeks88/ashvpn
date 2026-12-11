package io.nekohasekai.sfa.ash

import io.nekohasekai.sfa.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * HTTPS-клиент к `linkpath.ru` по известным адресам входа.
 *
 * Адреса пробуются по очереди: Cloudflare → РФ-мост Beget → origin.
 * SNI и `Host` всегда `linkpath.ru`, сертификат проверяется штатно.
 * DNS не используется: на мобильных сетях он и системный
 * `HttpURLConnection` дают таймауты, хотя сервер отвечает.
 *
 * Ответ разбирается по `Content-Length` или chunked, поэтому закрытие
 * соединения сервером не требуется.
 */
object LinkPathHttp {
    private const val HOST = "linkpath.ru"
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 10_000

    private val ENDPOINTS = listOf(
        "172.67.128.197" to 443,
        "104.21.1.74" to 443,
        "185.207.0.155" to 7443,
        "2.56.125.183" to 443,
    )

    fun get(path: String): String = request(path, null)

    fun post(path: String, payload: String): String = request(path, payload)

    private fun request(path: String, payload: String?): String {
        var last: Exception? = null
        for ((address, port) in ENDPOINTS) {
            try {
                return once(address, port, path, payload)
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("нет доступных адресов сервера")
    }

    private fun once(
        address: String,
        port: Int,
        path: String,
        payload: String?,
    ): String {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val socket = factory.createSocket() as SSLSocket
        try {
            socket.connect(
                InetSocketAddress(InetAddress.getByName(address), port),
                CONNECT_TIMEOUT_MS,
            )
            socket.soTimeout = READ_TIMEOUT_MS
            val params = socket.sslParameters
            params.serverNames = listOf(SNIHostName(HOST))
            params.endpointIdentificationAlgorithm = "HTTPS"
            socket.sslParameters = params
            socket.startHandshake()

            val body = payload?.toByteArray(Charsets.UTF_8)
            val method = if (body == null) "GET" else "POST"
            val head = buildString {
                append("$method $path HTTP/1.1\r\n")
                append("Host: $HOST\r\n")
                append("Accept: application/json\r\n")
                append("User-Agent: LinkPath/${BuildConfig.VERSION_NAME}\r\n")
                if (body != null) {
                    append("Content-Type: application/json; charset=utf-8\r\n")
                    append("Content-Length: ${body.size}\r\n")
                }
                append("Connection: close\r\n\r\n")
            }
            val output = socket.outputStream
            output.write(head.toByteArray(Charsets.US_ASCII))
            if (body != null) output.write(body)
            output.flush()

            return readResponse(socket.inputStream)
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun readResponse(input: InputStream): String {
        val statusLine = readLine(input) ?: throw IOException("пустой ответ сервера")
        val code = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
        var contentLength = -1L
        var chunked = false
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val lower = line.lowercase()
            if (lower.startsWith("content-length:")) {
                contentLength = line.substringAfter(':').trim().toLongOrNull() ?: -1L
            } else if (lower.startsWith("transfer-encoding:") && lower.contains("chunked")) {
                chunked = true
            }
        }

        val bytes = when {
            chunked -> readChunked(input)
            contentLength >= 0 -> readExactly(input, contentLength)
            else -> readAll(input)
        }
        if (code !in 200..299 && bytes.isEmpty()) {
            throw IOException("HTTP $code")
        }
        return String(bytes, Charsets.UTF_8)
    }

    private fun readLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (out.size() == 0) null else out.toString("ISO-8859-1")
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val length = if (bytes.isNotEmpty() && bytes.last() == '\r'.code.toByte()) {
                    bytes.size - 1
                } else {
                    bytes.size
                }
                return String(bytes, 0, length, Charsets.ISO_8859_1)
            }
            out.write(b)
        }
    }

    private fun readExactly(input: InputStream, length: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var remaining = length
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (read < 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLine(input) ?: break
            val size = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
            if (size == 0) {
                readLine(input) // завершающий CRLF
                break
            }
            out.write(readExactly(input, size.toLong()))
            readLine(input) // CRLF после данных
        }
        return out.toByteArray()
    }

    private fun readAll(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
