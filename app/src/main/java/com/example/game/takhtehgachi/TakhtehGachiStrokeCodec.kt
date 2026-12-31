package com.example.game.takhtehgachi

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * کدگذار کوانتیزه‌شده و بسیار فشرده حرکات گچ روی تخته (`[0..1000]` + ساده سازی RDP + رمزگذاری تفاضلی).
 *
 * تضمین بودجه بایت برای سقف `512 KiB` رله آنلاین (`JBRL`):
 * - حداکثر `180` حرکت در هر نوبت
 * - حداکثر `8,192` بایت (`8 KiB`) کل داده حرکت در هر نوبت
 * - برای بازی ۱۲ نفره × ۲ نوبت (۲۴ نوبت): حداکثر نظری `192 KiB` (< ۵۱۲ KiB با بیش از ۳۰۰ KiB حاشیه امن!)
 */
object TakhtehGachiStrokeCodec {

    const val COORD_MAX: Int = 1_000
    const val DEFAULT_RDP_EPSILON: Double = 4.0
    const val MAX_POINTS_PER_STROKE: Int = 128
    const val MAX_LIVE_DELTA_POINTS: Int = 24
    const val MAX_TURN_STROKES: Int = 180
    const val MAX_TURN_BYTES: Int = 8_192 // 8 KiB hard ceiling per turn
    const val MAX_COLOR_INDEX: Int = 6 // white + 6 chalk pastels
    const val MAX_WIDTH_INDEX: Int = 2 // fine, medium, bold

    private const val DELTA_ESCAPE_BYTE: Int = -128

    fun clampPoint(x: Float, y: Float): ChalkPoint = ChalkPoint(
        x = (x * COORD_MAX).roundToInt().coerceIn(0, COORD_MAX),
        y = (y * COORD_MAX).roundToInt().coerceIn(0, COORD_MAX)
    )

    fun clampNormalized(p: ChalkPoint): ChalkPoint = ChalkPoint(
        x = p.x.coerceIn(0, COORD_MAX),
        y = p.y.coerceIn(0, COORD_MAX)
    )

    /**
     * ساده‌سازی Ramer-Douglas-Peucker برای حذف نقاط هم‌خط اضافه (به‌طور معمول ۶۰ تا ۷۵٪ کاهش حجم).
     */
    fun simplifyRdp(
        rawPoints: List<ChalkPoint>,
        epsilon: Double = DEFAULT_RDP_EPSILON,
        maxPoints: Int = MAX_POINTS_PER_STROKE
    ): List<ChalkPoint> {
        if (rawPoints.isEmpty()) return emptyList()
        val deduped = ArrayList<ChalkPoint>(rawPoints.size)
        for (p in rawPoints) {
            val c = clampNormalized(p)
            if (deduped.isEmpty() || deduped.last() != c) {
                deduped += c
            }
        }
        if (deduped.size <= 2) return deduped

        val keep = BooleanArray(deduped.size)
        keep[0] = true
        keep[deduped.lastIndex] = true
        rdpRecursive(deduped, 0, deduped.lastIndex, epsilon, keep)

        val simplified = ArrayList<ChalkPoint>()
        for (i in deduped.indices) {
            if (keep[i]) simplified += deduped[i]
        }
        if (simplified.size <= maxPoints) return simplified

        // نمونه‌برداری یکنواخت در صورت تجاوز از سقف تعداد نقطه یک حرکت
        val downsampled = ArrayList<ChalkPoint>(maxPoints)
        val step = (simplified.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = if (i == maxPoints - 1) simplified.lastIndex else (i * step).roundToInt()
            downsampled += simplified[idx]
        }
        return downsampled
    }

    private fun rdpRecursive(
        pts: List<ChalkPoint>,
        start: Int,
        end: Int,
        epsilon: Double,
        keep: BooleanArray
    ) {
        if (end - start <= 1) return
        val a = pts[start]
        val b = pts[end]
        var maxDist = -1.0
        var maxIdx = start
        for (i in start + 1 until end) {
            val d = perpendicularDistance(pts[i], a, b)
            if (d > maxDist) {
                maxDist = d
                maxIdx = i
            }
        }
        if (maxDist > epsilon) {
            keep[maxIdx] = true
            rdpRecursive(pts, start, maxIdx, epsilon, keep)
            rdpRecursive(pts, maxIdx, end, epsilon, keep)
        }
    }

    private fun perpendicularDistance(p: ChalkPoint, a: ChalkPoint, b: ChalkPoint): Double {
        val dx = (b.x - a.x).toDouble()
        val dy = (b.y - a.y).toDouble()
        val len = hypot(dx, dy)
        if (len == 0.0) return hypot((p.x - a.x).toDouble(), (p.y - a.y).toDouble())
        val num = abs(dy * p.x - dx * p.y + b.x.toDouble() * a.y - b.y.toDouble() * a.x)
        return num / len
    }

    /**
     * رمزگذاری باینری یک حرکت بدون `strokeSeq` (با فرمت فشرده spec: header 1B + count 1B + x0/y0 4B + deltas).
     */
    fun encodeSingleStrokeBody(
        colorIndex: Int,
        widthIndex: Int,
        isEraser: Boolean,
        points: List<ChalkPoint>,
        flags: Int = 0
    ): ByteArray {
        val safePts = points.take(MAX_POINTS_PER_STROKE).map(::clampNormalized)
        require(safePts.isNotEmpty()) { "Cannot encode an empty chalk stroke" }
        val baos = ByteArrayOutputStream(8 + safePts.size * 2)
        DataOutputStream(baos).use { out ->
            val header = (colorIndex.coerceIn(0, MAX_COLOR_INDEX) and 0x07) or
                ((widthIndex.coerceIn(0, MAX_WIDTH_INDEX) and 0x03) shl 3) or
                (if (isEraser) (1 shl 5) else 0) or
                ((flags and 0x03) shl 6)
            out.writeByte(header)
            out.writeByte(safePts.size and 0xFF)
            var prevX = safePts[0].x
            var prevY = safePts[0].y
            out.writeShort(prevX)
            out.writeShort(prevY)
            for (i in 1 until safePts.size) {
                val curr = safePts[i]
                val dx = curr.x - prevX
                val dy = curr.y - prevY
                if (dx in -127..127 && dy in -127..127) {
                    out.writeByte(dx)
                    out.writeByte(dy)
                } else {
                    out.writeByte(DELTA_ESCAPE_BYTE)
                    out.writeShort(curr.x)
                    out.writeShort(curr.y)
                }
                prevX = curr.x
                prevY = curr.y
            }
        }
        return baos.toByteArray()
    }

    fun decodeSingleStrokeBody(bytes: ByteArray, strokeSeq: Int): ChalkStroke {
        require(bytes.size >= 6) { "Truncated stroke body (${bytes.size} bytes)" }
        val bais = ByteArrayInputStream(bytes)
        val input = DataInputStream(bais)
        val header = input.readUnsignedByte()
        val colorIndex = (header and 0x07).coerceIn(0, MAX_COLOR_INDEX)
        val widthIndex = ((header shr 3) and 0x03).coerceIn(0, MAX_WIDTH_INDEX)
        val isEraser = (header and (1 shl 5)) != 0
        val count = input.readUnsignedByte()
        require(count in 1..MAX_POINTS_PER_STROKE) { "Invalid chalk point count: $count" }
        var curX = input.readUnsignedShort()
        var curY = input.readUnsignedShort()
        require(curX in 0..COORD_MAX && curY in 0..COORD_MAX) { "Initial chalk point out of bounds" }
        val pts = ArrayList<ChalkPoint>(count)
        pts += ChalkPoint(curX, curY)
        for (i in 1 until count) {
            val first = input.readByte().toInt()
            if (first == DELTA_ESCAPE_BYTE) {
                curX = input.readUnsignedShort()
                curY = input.readUnsignedShort()
            } else {
                val dy = input.readByte().toInt()
                curX += first
                curY += dy
            }
            require(curX in 0..COORD_MAX && curY in 0..COORD_MAX) { "Decoded chalk point out of bounds: ($curX,$curY)" }
            pts += ChalkPoint(curX, curY)
        }
        require(bais.available() == 0) { "Trailing bytes in chalk stroke body (${bais.available()})" }
        return ChalkStroke(
            strokeSeq = strokeSeq,
            colorIndex = colorIndex,
            widthIndex = widthIndex,
            isEraser = isEraser,
            points = pts
        )
    }

    /**
     * رمزگذاری یک دسته حرکت برای ثبت در Raft (`JBTG`) همراه با `strokeSeq` هر حرکت.
     */
    fun encodeStrokeBatch(strokes: List<ChalkStroke>): ByteArray {
        val baos = ByteArrayOutputStream(2 + strokes.size * 48)
        DataOutputStream(baos).use { out ->
            out.writeShort(strokes.size)
            for (s in strokes) {
                val body = encodeSingleStrokeBody(s.colorIndex, s.widthIndex, s.isEraser, s.points)
                out.writeInt(s.strokeSeq)
                out.writeShort(body.size)
                out.write(body)
            }
        }
        return baos.toByteArray()
    }

    fun decodeStrokeBatch(bytes: ByteArray): List<ChalkStroke> {
        require(bytes.size >= 2) { "Truncated stroke batch" }
        val bais = ByteArrayInputStream(bytes)
        val input = DataInputStream(bais)
        val count = input.readUnsignedShort()
        require(count in 0..MAX_TURN_STROKES) { "Invalid stroke batch count: $count" }
        val out = ArrayList<ChalkStroke>(count)
        repeat(count) {
            val seq = input.readInt()
            val bodyLen = input.readUnsignedShort()
            require(bodyLen in 6..bais.available()) { "Invalid stroke body length: $bodyLen" }
            val body = ByteArray(bodyLen)
            input.readFully(body)
            out += decodeSingleStrokeBody(body, strokeSeq = seq)
        }
        require(bais.available() == 0) { "Trailing bytes in stroke batch (${bais.available()})" }
        return out
    }

    /**
     * محاسبه دقیق هزینه بایت یک دسته حرکت هنگام اعتبارسنجی سقف `8 KiB/turn`.
     */
    fun encodedByteSize(strokes: List<ChalkStroke>): Int {
        if (strokes.isEmpty()) return 0
        return encodeStrokeBatch(strokes).size
    }

    /**
     * رمزگذاری و رمزگشایی بسته زنده کوتاه‌عمر `JBSM` (`OP_LIVE_CANVAS_DELTA`, حداکثر ۲۴ نقطه در فریم).
     */
    fun encodeLiveDeltaPoints(
        colorIndex: Int,
        widthIndex: Int,
        isEraser: Boolean,
        points: List<ChalkPoint>,
        isStrokeEnd: Boolean
    ): ByteArray {
        val capped = points.take(MAX_LIVE_DELTA_POINTS)
        return encodeSingleStrokeBody(
            colorIndex = colorIndex,
            widthIndex = widthIndex,
            isEraser = isEraser,
            points = capped,
            flags = if (isStrokeEnd) 1 else 0
        )
    }

    fun decodeLiveDeltaPayload(bytes: ByteArray): Pair<ChalkStroke, Boolean> {
        require(bytes.size >= 6) { "Truncated live canvas delta" }
        val isStrokeEnd = ((bytes[0].toInt() and 0xFF) and (1 shl 6)) != 0
        val stroke = decodeSingleStrokeBody(bytes, strokeSeq = -1)
        return stroke to isStrokeEnd
    }
}
