package io.github.ayfri.kore.website.externals

import org.w3c.dom.clipboard.Clipboard
import kotlin.js.Json
import kotlin.js.Promise

/** Missing from Kotlin's DOM declarations, a value can be a `Promise` of a `Blob`, which keeps the click's clipboard access while it loads. */
external class ClipboardItem(items: Json)

/** Kotlin's `Clipboard.write` still takes the `DataTransfer` of an old draft of the API. */
fun Clipboard.writeItems(vararg items: ClipboardItem): Promise<Unit> = asDynamic().write(items).unsafeCast<Promise<Unit>>()
