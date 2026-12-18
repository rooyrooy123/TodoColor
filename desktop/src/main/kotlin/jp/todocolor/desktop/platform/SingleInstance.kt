package jp.todocolor.desktop.platform

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Keeps one running copy. A second launch (a toast button, the Start menu while already in the
 * tray) hands its arguments to the first one over a loopback socket and exits.
 */
class SingleInstance private constructor(private val server: ServerSocket) {

    fun listen(onMessage: (List<String>) -> Unit) {
        thread(isDaemon = true, name = "single-instance") {
            while (!server.isClosed) {
                runCatching {
                    server.accept().use { socket ->
                        val args = socket.getInputStream().bufferedReader().readLines()
                        onMessage(args)
                    }
                }
            }
        }
    }

    companion object {
        private const val PORT = 47_815

        /** Returns null after forwarding [args] if another copy is already running. */
        fun claim(args: List<String>): SingleInstance? = try {
            SingleInstance(ServerSocket(PORT, 8, InetAddress.getLoopbackAddress()))
        } catch (e: IOException) {
            runCatching {
                Socket(InetAddress.getLoopbackAddress(), PORT).use { socket ->
                    socket.getOutputStream().bufferedWriter().apply {
                        args.ifEmpty { listOf("--show") }.forEach { write(it); newLine() }
                        flush()
                    }
                }
            }
            null
        }
    }
}
