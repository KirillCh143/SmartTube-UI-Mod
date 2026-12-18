package com.liskovsoft.smartyoutubetv2.common.dpi

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Local HTTP CONNECT proxy (127.0.0.1) that applies the bypass [strategy] to the first TLS record
 * (ClientHello) of the connections to [hosts]. Other connections are just piped.<br/>
 * Plain HTTP requests (absolute URI) are forwarded too.<br/>
 * The strategy may be changed at any time, it's applied to the new connections.
 */
class DpiProxy @JvmOverloads constructor(
    strategy: DpiStrategy? = DpiStrategy.DEFAULT,
    private val hosts: DpiHosts = DpiHosts.YOUTUBE,
    private val logger: Logger? = null
) {
    fun interface Logger {
        fun log(message: String)
    }

    /** Called when the learned strategy changes (to persist it) */
    fun interface LearnedListener {
        fun onLearned(strategy: DpiStrategy?)
    }

    /** The chosen strategy. The strategies that worked for the addresses are forgotten on change. */
    @Volatile
    var strategy: DpiStrategy? = strategy
        set(value) {
            field = value
            workedStrategies.clear()
            rates.clear()
            learned = null
        }

    /**
     * A fallback strategy that answers better than the chosen one (e.g. other DPI rules for IPv6).
     * New connections start with it, so they don't wait for the chosen strategy to time out.
     * A restored (persisted) strategy starts with a good rate.
     */
    @Volatile
    var learned: DpiStrategy? = null
        set(value) {
            field = value

            if (value != null) {
                rates[value] = LEARNED_RATE
                // It was learned because the chosen one answered worse
                strategy?.takeIf { it != value && !rates.containsKey(it) }?.let { rates[it] = WORSE_RATE }
            }
        }

    /**
     * Answer rates of the strategies in this session (exponential moving average, 0..1).
     * One lost answer doesn't change the learned strategy, a steady difference does.
     */
    private val rates = java.util.concurrent.ConcurrentHashMap<DpiStrategy, Double>()

    /**
     * Auto mode: when the server doesn't answer, the ClientHello is sent again cut by the fallback strategies
     * and the working one is learned. Otherwise only the chosen strategy is used (to test it).
     */
    @Volatile
    var isAutoFallback: Boolean = true

    @Volatile
    var learnedListener: LearnedListener? = null

    /** The strategy that got an answer from the address (the retries may use another one), with the expiration time */
    private val workedStrategies = java.util.concurrent.ConcurrentHashMap<InetAddress, Pair<DpiStrategy, Long>>()
    private val sockets = Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<Socket, Boolean>())
    private var executor: ExecutorService? = null
    private val badAddresses = java.util.concurrent.ConcurrentHashMap<InetAddress, Long>()


    @Volatile
    private var server: ServerSocket? = null

    /** Connections accepted / bypassed / failed to connect */
    val connections = AtomicInteger()
    val bypassed = AtomicInteger()
    val failed = AtomicInteger()

    val isRunning: Boolean
        get() = server?.isClosed == false

    /** The listening port, 0 if not running */
    val port: Int
        get() = server?.takeIf { !it.isClosed }?.localPort ?: 0

    /** Starts on a free port. @return the port */
    @Synchronized
    @Throws(IOException::class)
    fun start(): Int {
        if (isRunning) {
            return port
        }

        val counter = AtomicInteger()
        val pool = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "dpi-proxy-" + counter.incrementAndGet()).apply { isDaemon = true }
        }
        val socket = ServerSocket(0, BACKLOG, InetAddress.getByName(LOCALHOST))

        executor = pool
        server = socket
        pool.execute { acceptLoop(socket, pool) }
        log { "started on $LOCALHOST:${socket.localPort}, strategy $strategy" }

        return socket.localPort
    }

    @Synchronized
    fun stop() {
        val socket = server ?: return
        server = null
        closeQuietly(socket)

        for (s in sockets.toTypedArray()) {
            closeQuietly(s)
        }

        sockets.clear()
        executor?.shutdownNow()
        executor = null
        log { "stopped" }
    }

    private fun acceptLoop(socket: ServerSocket, pool: ExecutorService) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (e: IOException) {
                break
            }

            sockets.add(client)

            try {
                pool.execute { handle(client) }
            } catch (e: RejectedExecutionException) {
                close(client)
            }
        }
    }

    private fun handle(client: Socket) {
        connections.incrementAndGet()
        var remote: Socket? = null

        try {
            client.tcpNoDelay = true
            client.soTimeout = HEAD_TIMEOUT_MS
            val clientIn = client.getInputStream()
            val clientOut = client.getOutputStream()

            val head = readHead(clientIn) ?: return close(client)
            val request = Request.parse(head.text) ?: return close(client)

            val started = System.currentTimeMillis()
            remote = connect(request.host, request.port)

            if (remote == null) {
                failed.incrementAndGet()
                log { "${request.host}:${request.port}: can't connect (${System.currentTimeMillis() - started} ms)" }
                writeQuietly(clientOut, BAD_GATEWAY)
                return close(client)
            }

            val input: InputStream = head.leftover?.let { java.io.SequenceInputStream(it.inputStream(), clientIn) } ?: clientIn
            val stats = ConnStats("${request.host}:${request.port}", started, System.currentTimeMillis() - started, remote.inetAddress)

            if (request.isConnect) {
                clientOut.write(ESTABLISHED)
                clientOut.flush()
                client.soTimeout = 0

                val strategy = strategy

                if (strategy != null && request.port == HTTPS_PORT && hosts.matches(request.host)) {
                    stats.strategy = strategy
                    remote = bypass(input, clientOut, remote, request, strategy, stats) ?: return close(client)
                }
            } else {
                // Plain HTTP via proxy: the request is forwarded as is
                client.soTimeout = 0
                remote.getOutputStream().write(head.bytes)
                remote.getOutputStream().flush()
            }

            log {
                "${stats.name} via ${remote.inetAddress?.hostAddress} [${stats.strategy?.name ?: "pipe"}]: open, connect ${stats.connectMs} ms" +
                        (if (stats.firstDownMs >= 0) ", answer in ${stats.firstDownMs} ms" else "")
            }

            pipeBoth(client, input, remote, stats)
        } catch (e: Throwable) {
            log { "error: $e" }
            remote?.let { close(it) }
            close(client)
        }
    }

    /**
     * Reads the first TLS record from the client and sends it cut by the strategy.<br/>
     * The answer of the server is awaited: if there is no answer (DPI drops the connection silently)
     * or the connection is reset, it's made again and the ClientHello is sent cut by another strategy.
     * The strategy that got the answer is used first for the address next time.
     * @return the connection with the answer already passed to the client or null
     */
    private fun bypass(input: InputStream, clientOut: OutputStream, first: Socket, request: Request, chosen: DpiStrategy, stats: ConnStats): Socket? {
        val header = ByteArray(ClientHello.RECORD_HEADER_SIZE)

        if (!readFully(input, header)) {
            close(first)
            return null
        }

        if (!ClientHello.isHandshake(header)) {
            first.getOutputStream().write(header)
            return first
        }

        val body = ByteArray(ClientHello.recordLength(header))

        if (!readFully(input, body)) {
            close(first)
            return null
        }

        if (!ClientHello.isClientHello(body)) {
            first.getOutputStream().write(header)
            first.getOutputStream().write(body)
            return first
        }

        val buffer = ByteArray(BUFFER_SIZE)
        var socket: Socket? = first
        var tried = 0
        val order = ArrayList<DpiStrategy>()

        val auto = isAutoFallback
        val maxAttempts = if (auto) MAX_ATTEMPTS else 1

        while (tried < maxAttempts) {
            val remote = socket ?: connect(request.host, request.port) ?: break
            socket = null
            val address = remote.inetAddress
            stats.address = address

            if (order.isEmpty()) {
                // The strategy that worked for the address goes first, then the chosen one, then the fallbacks
                if (auto) {
                    workedStrategies[address]?.takeIf { it.second > System.currentTimeMillis() }?.let { order.add(it.first) }
                    learned?.let { order.add(it) }
                    // The rest: the best answering first (a stable sort keeps the chosen first among the equal)
                    order.addAll((listOf(chosen) + FALLBACKS).sortedByDescending { rate(it) })
                } else {
                    order.add(chosen)
                }
            }

            val strategy = order.distinct()[tried]
            tried++
            val sentAt = System.currentTimeMillis()

            try {
                sendHello(remote, header, body, strategy)
                remote.soTimeout = ANSWER_TIMEOUT_MS
                val read = remote.getInputStream().read(buffer)

                if (read > 0) {
                    remote.soTimeout = 0
                    clientOut.write(buffer, 0, read)
                    clientOut.flush()
                    stats.strategy = strategy
                    stats.onDown(read)
                    bypassed.incrementAndGet()

                    if (strategy != chosen) {
                        workedStrategies[address] = strategy to System.currentTimeMillis() + WORKED_STRATEGY_MS
                    }

                    if (auto) {
                        updateRate(strategy, true)
                        updateLearned(strategy, chosen)
                    }

                    if (tried > 1) {
                        log { "${stats.name} via ${address?.hostAddress}: answered to ${strategy.name}, attempt $tried" }
                    }

                    return remote
                }

                log { "${stats.name} via ${address?.hostAddress} [${strategy.name}]: closed without answer" }
            } catch (e: java.net.SocketTimeoutException) {
                log { "${stats.name} via ${address?.hostAddress} [${strategy.name}]: no answer in ${System.currentTimeMillis() - sentAt} ms" }
            } catch (e: IOException) {
                log { "${stats.name} via ${address?.hostAddress} [${strategy.name}]: $e" }
            }

            close(remote)
            workedStrategies.remove(address)

            if (auto) {
                updateRate(strategy, false)
            }
        }

        failed.incrementAndGet()
        log { "${stats.name}: no answer to any strategy" }

        return null
    }

    private fun rate(strategy: DpiStrategy): Double = rates[strategy] ?: DEFAULT_RATE

    private fun updateRate(strategy: DpiStrategy, answered: Boolean) {
        synchronized(rates) {
            rates[strategy] = rate(strategy) * (1 - RATE_WEIGHT) + (if (answered) RATE_WEIGHT else 0.0)
        }
    }

    /** The strategy that answered becomes the first one if it's steadily better than the current first one */
    private fun updateLearned(answered: DpiStrategy, chosen: DpiStrategy) {
        val current = learned ?: chosen

        if (answered == current || rate(answered) < rate(current) + RATE_MARGIN) {
            return
        }

        val newLearned = if (answered == chosen) null else answered
        learned = newLearned
        log { "learned strategy: ${newLearned?.name ?: "the chosen one"} (rate ${"%.2f".format(rate(answered))} vs ${current.name} ${"%.2f".format(rate(current))})" }
        learnedListener?.onLearned(newLearned)
    }

    private fun sendHello(remote: Socket, header: ByteArray, body: ByteArray, strategy: DpiStrategy) {
        val out = remote.getOutputStream()

        for (segment in HelloSplitter.split(header, body, strategy)) {
            val lowTtl = segment.lowTtl && SocketTtl.set(remote, LOW_TTL)

            try {
                out.write(segment.data)
                out.flush()

                if (segment.urgentAfter) {
                    remote.sendUrgentData(OOB_BYTE)
                }
            } finally {
                if (lowTtl) {
                    SocketTtl.set(remote, SocketTtl.DEFAULT)
                }
            }
        }
    }

    /**
     * Some addresses of the host may be blocked (no answer to SYN). The addresses are tried in a race:
     * if the current one doesn't answer in [STAGGER_MS], the next one is started too, the first connected wins.
     * The addresses that didn't answer are tried last for [BAD_ADDRESS_MS].
     */
    private fun connect(host: String, port: Int): Socket? {
        val resolved = try {
            InetAddress.getAllByName(host)
        } catch (e: IOException) {
            log { "can't resolve $host: $e" }
            return null
        }

        val now = System.currentTimeMillis()
        val candidates = resolved.sortedBy { if ((badAddresses[it] ?: 0) > now) 1 else 0 }.take(MAX_ADDRESSES)
        val pool = executor ?: return null
        val results = LinkedBlockingQueue<Pair<Socket, IOException?>>()
        val started = ArrayList<Socket>()
        val deadline = now + CONNECT_TIMEOUT_MS
        var next = 0
        var pending = 0

        fun launch() {
            val address = candidates[next++]
            val socket = Socket()
            sockets.add(socket)
            started.add(socket)
            pending++

            try {
                pool.execute {
                    try {
                        socket.tcpNoDelay = true
                        socket.connect(InetSocketAddress(address, port), CONNECT_TIMEOUT_MS)
                        results.put(socket to null)
                    } catch (e: IOException) {
                        if (!socket.isClosed) {
                            // Not aborted by us: the address doesn't answer
                            badAddresses[address] = System.currentTimeMillis() + BAD_ADDRESS_MS
                            log { "$host ($address): $e" }
                        }
                        results.put(socket to e)
                    }
                }
            } catch (e: RejectedExecutionException) {
                results.put(socket to IOException(e))
            }
        }

        launch()
        var winner: Socket? = null

        while (winner == null) {
            val left = deadline - System.currentTimeMillis()

            if (left <= 0) {
                break
            }

            val wait = if (next < candidates.size) minOf(STAGGER_MS, left) else left
            val result = results.poll(wait, TimeUnit.MILLISECONDS)

            if (result == null) {
                // The current addresses don't answer yet: start the next one
                if (next < candidates.size) {
                    launch()
                }
                continue
            }

            pending--

            if (result.second == null) {
                winner = result.first
            } else {
                close(result.first)

                if (next < candidates.size) {
                    launch()
                } else if (pending == 0) {
                    break
                }
            }
        }

        // Abort the losers
        for (socket in started) {
            if (socket !== winner) {
                close(socket)
            }
        }

        if (winner != null && winner !== started[0]) {
            log { "$host: connected via ${winner.inetAddress} (attempt ${started.indexOf(winner) + 1})" }
        }

        return winner
    }

    private fun pipeBoth(client: Socket, clientIn: InputStream, remote: Socket, stats: ConnStats) {
        val pipes = AtomicInteger(2)
        val done = Runnable {
            if (pipes.decrementAndGet() == 0) {
                close(client)
                close(remote)
                log { stats.summary() }
            }
        }

        try {
            executor?.execute { pipe(remote.getInputStream(), remote, client, done) { stats.onDown(it) } } ?: throw RejectedExecutionException()
        } catch (e: RejectedExecutionException) {
            close(remote)
            close(client)
            return
        }

        pipe(clientIn, client, remote, done) { stats.up.addAndGet(it.toLong()) }
    }

    private fun pipe(input: InputStream, source: Socket, target: Socket, done: Runnable, counter: (Int) -> Unit) {
        val buffer = ByteArray(BUFFER_SIZE)

        try {
            val out = target.getOutputStream()

            while (true) {
                val read = input.read(buffer)

                if (read < 0) {
                    break
                }

                counter(read)
                out.write(buffer, 0, read)
            }

            // Half close: the other direction may still be working
            target.shutdownOutput()
        } catch (e: IOException) {
            // One of the sides is closed: the other direction has no sense
            close(source)
            close(target)
        } finally {
            done.run()
        }
    }

    /** Diagnostics of one connection, logged when it's closed */
    private class ConnStats(val name: String, val started: Long, val connectMs: Long, @Volatile var address: InetAddress?) {
        @Volatile
        var strategy: DpiStrategy? = null
        val up = java.util.concurrent.atomic.AtomicLong()
        val down = java.util.concurrent.atomic.AtomicLong()
        @Volatile
        var firstDownMs = -1L

        fun onDown(bytes: Int) {
            if (firstDownMs < 0) {
                firstDownMs = System.currentTimeMillis() - started
            }
            down.addAndGet(bytes.toLong())
        }

        fun summary(): String {
            val answer = if (firstDownMs < 0) "NO ANSWER" else "answer in $firstDownMs ms"
            return "$name via ${address?.hostAddress} [${strategy?.name ?: "pipe"}]: connect $connectMs ms, $answer, " +
                    "up ${up.get()} B, down ${down.get()} B, ${System.currentTimeMillis() - started} ms"
        }
    }

    private fun close(socket: Socket) {
        sockets.remove(socket)
        closeQuietly(socket)
    }

    /** The message is built only when there is a logger */
    private inline fun log(message: () -> String) {
        logger?.log(message())
    }

    private class Head(val bytes: ByteArray, val text: String, val leftover: ByteArray?)

    private class Request(val method: String, val host: String, val port: Int) {
        val isConnect: Boolean
            get() = method == "CONNECT"

        companion object {
            fun parse(head: String): Request? {
                val firstLine = head.substringBefore("\r\n")
                val parts = firstLine.split(' ')

                if (parts.size < 2) {
                    return null
                }

                val method = parts[0].uppercase(Locale.US)

                if (method == "CONNECT") {
                    val (host, port) = splitHostPort(parts[1], HTTPS_PORT) ?: return null
                    return Request(method, host, port)
                }

                // Absolute URI: http://host:port/path, or the Host header
                val target = parts[1]
                val authority = if (target.contains("://")) {
                    target.substringAfter("://").substringBefore('/')
                } else {
                    head.split("\r\n").firstOrNull { it.startsWith("host:", ignoreCase = true) }?.substring(5)?.trim() ?: return null
                }
                val (host, port) = splitHostPort(authority, 80) ?: return null

                return Request(method, host, port)
            }

            private fun splitHostPort(value: String, defaultPort: Int): Pair<String, Int>? {
                if (value.startsWith("[")) {
                    val end = value.indexOf(']')

                    if (end < 0) {
                        return null
                    }

                    val port = value.substring(end + 1).removePrefix(":").toIntOrNull() ?: defaultPort
                    return value.substring(1, end) to port
                }

                val colon = value.lastIndexOf(':')

                if (colon < 0 || value.indexOf(':') != colon) {
                    return value to defaultPort
                }

                return value.substring(0, colon) to (value.substring(colon + 1).toIntOrNull() ?: defaultPort)
            }
        }
    }

    companion object {
        const val LOCALHOST = "127.0.0.1"
        private const val HTTPS_PORT = 443
        private const val BACKLOG = 64
        private const val BUFFER_SIZE = 32 * 1024
        private const val MAX_HEAD_SIZE = 16 * 1024
        private const val HEAD_TIMEOUT_MS = 30_000
        private const val CONNECT_TIMEOUT_MS = 7_000
        private const val MAX_ADDRESSES = 4
        private const val STAGGER_MS = 400L
        private const val BAD_ADDRESS_MS = 10 * 60_000L
        /** Time for the server to answer the ClientHello before the next strategy is tried */
        private const val ANSWER_TIMEOUT_MS = 3_000
        private const val MAX_ATTEMPTS = 3
        private const val WORKED_STRATEGY_MS = 10 * 60_000L
        private const val DEFAULT_RATE = 0.5
        private const val LEARNED_RATE = 0.8
        private const val WORSE_RATE = 0.35
        private const val RATE_WEIGHT = 0.3
        /** How much better the other strategy should answer to become the first one */
        private const val RATE_MARGIN = 0.15

        /** Tried after the chosen strategy, in this order */
        private val FALLBACKS = listOf(
            DpiStrategy.ALL_BYTES_DISORDER,
            DpiStrategy.ALL_BYTES,
            DpiStrategy.SNI_PAIRS_DISORDER,
            DpiStrategy.ALL_BYTES_SPLIT
        )
        private const val LOW_TTL = 1
        private const val OOB_BYTE = 'a'.code

        private val ESTABLISHED = "HTTP/1.1 200 Connection established\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
        private val BAD_GATEWAY = "HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.ISO_8859_1)

        private fun readHead(input: InputStream): Head? {
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(2048)

            while (buffer.size() < MAX_HEAD_SIZE) {
                val read = input.read(chunk)

                if (read < 0) {
                    return null
                }

                buffer.write(chunk, 0, read)
                val bytes = buffer.toByteArray()
                val end = indexOfHeadEnd(bytes)

                if (end >= 0) {
                    val headBytes = bytes.copyOfRange(0, end)
                    val leftover = if (end < bytes.size) bytes.copyOfRange(end, bytes.size) else null
                    return Head(headBytes, String(headBytes, Charsets.ISO_8859_1), leftover)
                }
            }

            return null
        }

        /** @return the index after \r\n\r\n or -1 */
        private fun indexOfHeadEnd(b: ByteArray): Int {
            for (i in 3 until b.size) {
                if (b[i] == '\n'.code.toByte() && b[i - 1] == '\r'.code.toByte() && b[i - 2] == '\n'.code.toByte() && b[i - 3] == '\r'.code.toByte()) {
                    return i + 1
                }
            }

            return -1
        }

        private fun readFully(input: InputStream, target: ByteArray): Boolean {
            var done = 0

            while (done < target.size) {
                val read = input.read(target, done, target.size - done)

                if (read < 0) {
                    return false
                }

                done += read
            }

            return true
        }

        private fun writeQuietly(out: OutputStream, data: ByteArray) {
            try {
                out.write(data)
                out.flush()
            } catch (e: IOException) {
                // ignore
            }
        }

        private fun closeQuietly(c: java.io.Closeable) {
            try {
                c.close()
            } catch (e: IOException) {
                // ignore
            }
        }
    }
}
