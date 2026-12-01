package com.spellquest.app.core.recognition

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.Base64
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream
import kotlin.math.hypot

data class InkSample(val x: Float, val y: Float, val time: Long, val pressure: Float = 1f)
data class InkStroke(val points: List<InkSample>)
data class InkPage(val width: Float = 0f, val height: Float = 0f, val strokes: List<InkStroke> = emptyList())

data class InkDocument(
    val pages: List<InkPage> = listOf(InkPage()),
    val current: Int = 0,
    val cells: Boolean = false,
    val typed: String = "",
    val keyboard: Boolean = false,
) {
    val page get() = pages[current]
    val hasInk get() = pages.any { it.strokes.isNotEmpty() }
    fun replace(page: InkPage) = copy(pages = pages.toMutableList().apply { set(current, page) })
    fun addPage() = copy(pages = pages + InkPage(), current = pages.size)
}

fun InkStroke.touches(x: Float, y: Float, radius: Float): Boolean {
    if (points.isEmpty()) return false
    var a = points.first()
    return points.any { b ->
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = dx * dx + dy * dy
        val t = if (len == 0f) 0f else (((x - a.x) * dx + (y - a.y) * dy) / len).coerceIn(0f, 1f)
        val distance = hypot(x - a.x - t * dx, y - a.y - t * dy)
        a = b
        distance <= radius
    }
}

/** Compact, versioned per-question draft. Stroke coordinates retain their original area. */
object DraftCodec {
    fun encode(doc: InkDocument): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(DeflaterOutputStream(bytes)).use { out ->
            out.writeByte(1)
            out.writeBoolean(doc.keyboard)
            out.writeUTF(doc.typed)
            out.writeBoolean(doc.cells)
            out.writeInt(doc.current)
            out.writeInt(doc.pages.size)
            for (page in doc.pages) {
                out.writeFloat(page.width)
                out.writeFloat(page.height)
                out.writeInt(page.strokes.size)
                for (stroke in page.strokes) {
                    out.writeInt(stroke.points.size)
                    for (p in stroke.points) {
                        out.writeFloat(p.x)
                        out.writeFloat(p.y)
                        out.writeLong(p.time)
                        out.writeFloat(p.pressure)
                    }
                }
            }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    fun decode(value: String): InkDocument? = runCatching {
        require(value.isNotBlank())
        DataInputStream(InflaterInputStream(ByteArrayInputStream(Base64.getDecoder().decode(value)))).use { data ->
            require(data.readUnsignedByte() == 1)
            val keyboard = data.readBoolean()
            val typed = data.readUTF()
            val cells = data.readBoolean()
            val current = data.readInt()
            val pageCount = data.readInt().also { require(it in 1..128) }
            val pages = List(pageCount) {
                val width = data.readFloat()
                val height = data.readFloat()
                val strokes = List(data.readInt().also { require(it in 0..10000) }) {
                    InkStroke(List(data.readInt().also { require(it in 1..100000) }) {
                        InkSample(data.readFloat(), data.readFloat(), data.readLong(), data.readFloat())
                    })
                }
                InkPage(width, height, strokes)
            }
            require(current in pages.indices)
            InkDocument(pages, current, cells, typed, keyboard)
        }
    }.getOrNull()
}

