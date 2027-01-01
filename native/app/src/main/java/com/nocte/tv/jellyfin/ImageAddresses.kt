package com.nocte.tv.jellyfin

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Pictures' addresses as Jellyfin's SDK writes them, without the SDK's work for each one. The SDK builds every address
 * through okhttp's HttpUrl, parsed and canonicalised whole, three for each title (its poster, backdrop and logo): most
 * of what a grid's reading of its shelf cost in the background (the emulator's sampler on Películas, 29 December 2026,
 * with the genres' names). Each shape (a kind of picture at a size) is written once by the SDK itself, with stand-ins
 * for the id and the tag, which each title's own then take the place of: the same address, character for character.
 * A tag that is not plain letters and digits, or a shape where a stand-in is not there exactly once, goes to the SDK.
 */
internal class ImageAddresses {
    private val shapes = ConcurrentHashMap<String, Shape>()

    /** [itemId]'s picture with [tag], at [shape] (its kind, size, blur); [write] is the SDK's own way of writing it. */
    fun of(shape: String, itemId: UUID, tag: String, write: (UUID, String) -> String): String =
        shapes.getOrPut(shape) { Shape.of(write(STAND_IN_ID, STAND_IN_TAG)) }.fill(itemId, tag) ?: write(itemId, tag)

    /** A shape's address in its three parts round the id and the tag ([idFirst]: in that order); [parts] null: the SDK's. */
    private class Shape(private val parts: Array<String>?, private val idFirst: Boolean, private val dashed: Boolean) {
        fun fill(itemId: UUID, tag: String): String? {
            val parts = parts ?: return null
            if (tag.isEmpty() || tag.any { !(it in '0'..'9' || it in 'a'..'z' || it in 'A'..'Z') }) return null
            val id = if (dashed) itemId.toString() else itemId.toString().replace("-", "")
            val first = if (idFirst) id else tag
            val second = if (idFirst) tag else id
            return StringBuilder(parts[0].length + parts[1].length + parts[2].length + id.length + tag.length)
                .append(parts[0]).append(first).append(parts[1]).append(second).append(parts[2]).toString()
        }

        companion object {
            private val NONE = Shape(null, idFirst = true, dashed = true)

            fun of(written: String): Shape {
                val dashed = STAND_IN_ID.toString()
                val plain = dashed.replace("-", "")
                val id = when {
                    once(written, dashed) -> dashed
                    once(written, plain) -> plain
                    else -> return NONE
                }
                if (!once(written, STAND_IN_TAG)) return NONE
                val idAt = written.indexOf(id)
                val tagAt = written.indexOf(STAND_IN_TAG)
                val firstAt = minOf(idAt, tagAt)
                val firstEnd = firstAt + (if (idAt < tagAt) id.length else STAND_IN_TAG.length)
                val secondAt = maxOf(idAt, tagAt)
                val secondEnd = secondAt + (if (idAt < tagAt) STAND_IN_TAG.length else id.length)
                if (firstEnd > secondAt) return NONE
                val parts = arrayOf(written.substring(0, firstAt), written.substring(firstEnd, secondAt), written.substring(secondEnd))
                return Shape(parts, idFirst = idAt < tagAt, dashed = id == dashed)
            }

            private fun once(text: String, part: String): Boolean {
                val at = text.indexOf(part)
                return at >= 0 && text.indexOf(part, at + 1) < 0
            }
        }
    }

    private companion object {
        /** No title's: a picture's id and tag in a shape's address as the SDK writes it, then replaced. */
        val STAND_IN_ID: UUID = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef")
        const val STAND_IN_TAG = "nocteTagStandIn"
    }
}
