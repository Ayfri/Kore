package io.github.ayfri.kore.gradle.internal

import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Thrown when the server refuses the password or answers with something unusable. */
class RconException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Minimal Source RCON client, enough to send a single command such as `reload` to a running Minecraft server.
 *
 * Protocol: https://developer.valvesoftware.com/wiki/Source_RCON_Protocol
 */
object Rcon {
	private const val TYPE_AUTH = 3
	private const val TYPE_AUTH_RESPONSE = 2
	private const val TYPE_COMMAND = 2

	/** Header is 4 bytes id + 4 bytes type, body is null-terminated and followed by an empty null-terminated string. */
	private const val HEADER_SIZE = 8
	private const val TRAILER_SIZE = 2

	private const val AUTH_ID = 1
	private const val COMMAND_ID = 2
	private const val AUTH_FAILURE_ID = -1

	/** The server answers any type it doesn't know with a single "Unknown request" packet carrying the request id. */
	private const val SENTINEL_ID = 3
	private const val TYPE_SENTINEL = 100

	/** The server splits an answer into packets of 4,096 characters, the last one being shorter. */
	private const val RESPONSE_CHUNK_CHARS = 4_096

	/** A packet holds at most 3 UTF-8 bytes per character, so a larger one is almost certainly a desynchronized stream. */
	private const val MAX_PACKET_SIZE = RESPONSE_CHUNK_CHARS * 3 + HEADER_SIZE + TRAILER_SIZE

	fun send(host: String, port: Int, password: String, command: String, timeoutMillis: Int): String {
		require(password.isNotEmpty()) { "An RCON password is required, the server rejects empty ones." }

		Socket().use { socket ->
			socket.connect(InetSocketAddress(host, port), timeoutMillis)
			socket.soTimeout = timeoutMillis

			val output = DataOutputStream(socket.getOutputStream())
			val input = DataInputStream(socket.getInputStream())

			write(output, AUTH_ID, TYPE_AUTH, password)
			val (authId, authType) = readHeader(input)
			if (authId == AUTH_FAILURE_ID) throw RconException("RCON authentication failed for $host:$port, check the password.")
			if (authType != TYPE_AUTH_RESPONSE) throw RconException("Unexpected RCON auth response type $authType from $host:$port.")

			write(output, COMMAND_ID, TYPE_COMMAND, command)
			return readAnswer(input, output)
		}
	}

	private fun write(output: DataOutputStream, id: Int, type: Int, body: String) {
		val payload = body.toByteArray(Charsets.UTF_8)
		val buffer = ByteBuffer.allocate(4 + HEADER_SIZE + payload.size + TRAILER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
		buffer.putInt(HEADER_SIZE + payload.size + TRAILER_SIZE)
		buffer.putInt(id)
		buffer.putInt(type)
		buffer.put(payload)
		buffer.put(0)
		buffer.put(0)
		output.write(buffer.array())
		output.flush()
	}

	/** Reads one packet and returns its id and type, discarding the body. */
	private fun readHeader(input: DataInputStream): Pair<Int, Int> {
		val payload = readPacket(input)
		val buffer = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
		return buffer.int to buffer.int
	}

	/**
	 * Reads the answer to the command just sent. A first packet shorter than a full chunk is the whole answer. A full one
	 * may be followed by more, so a sentinel request is sent and the packets are read up to its reply, the server
	 * answering in order. The sentinel isn't sent along with the command: the server reads one request per socket read
	 * and drops the connection when two arrive together.
	 */
	private fun readAnswer(input: DataInputStream, output: DataOutputStream): String {
		val first = bodyOf(readPacket(input))
		if (first.length < RESPONSE_CHUNK_CHARS) return first

		write(output, SENTINEL_ID, TYPE_SENTINEL, "")
		return buildString {
			append(first)
			while (true) {
				val payload = readPacket(input)
				if (ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN).int == SENTINEL_ID) break
				append(bodyOf(payload))
			}
		}
	}

	/** Returns the body of a packet, stripping the two trailing null bytes. */
	private fun bodyOf(payload: ByteArray) = String(payload, HEADER_SIZE, payload.size - HEADER_SIZE - TRAILER_SIZE, Charsets.UTF_8)

	private fun readPacket(input: DataInputStream): ByteArray {
		val lengthBytes = ByteArray(4)
		input.readFully(lengthBytes)
		val length = ByteBuffer.wrap(lengthBytes).order(ByteOrder.LITTLE_ENDIAN).int

		if (length < HEADER_SIZE + TRAILER_SIZE || length > MAX_PACKET_SIZE) {
			throw RconException("Received an out-of-range RCON packet of $length bytes.")
		}

		return ByteArray(length).also(input::readFully)
	}
}
