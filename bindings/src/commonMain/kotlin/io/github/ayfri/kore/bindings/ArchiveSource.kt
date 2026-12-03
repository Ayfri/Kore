package io.github.ayfri.kore.bindings

import io.github.ayfri.kore.generation.zip.readZipFiles

/**
 * A datapack fully materialized in memory, keyed by normalized relative path
 * (forward slashes, no leading slash) to its UTF-8 text content.
 */
class InMemoryDatapack(val files: Map<String, String>)

/**
 * Reads a zip-format datapack from raw bytes into memory through Kore's multiplatform [readZipFiles] (native
 * `java.util.zip` inflate on the JVM, pure Kotlin on JS), no filesystem access involved.
 */
fun readZipDatapack(bytes: ByteArray) = InMemoryDatapack(readZipFiles(bytes))
