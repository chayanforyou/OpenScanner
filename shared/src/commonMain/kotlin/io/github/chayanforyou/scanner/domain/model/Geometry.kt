package io.github.chayanforyou.scanner.domain.model

import kotlin.math.abs

/** A point in normalised image space: (0,0) is top-left, (1,1) bottom-right. */
data class NormPoint(val x: Float, val y: Float) {
    fun clamped() = NormPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
}

/** Page corners in clockwise order starting at the top-left. */
data class Quad(
    val topLeft: NormPoint,
    val topRight: NormPoint,
    val bottomRight: NormPoint,
    val bottomLeft: NormPoint,
) {
    val corners: List<NormPoint> get() = listOf(topLeft, topRight, bottomRight, bottomLeft)

    /** x and y of every corner, one after the other. */
    fun toFloatArray(): FloatArray = corners.flatMap { listOf(it.x, it.y) }.toFloatArray()

    fun withCorner(index: Int, point: NormPoint): Quad =
        fromCorners(corners.toMutableList().also { it[index] = point.clamped() })

    /** Moves the edge between corner [index] and the next one by the given delta. */
    fun withEdgeMoved(index: Int, dx: Float, dy: Float): Quad {
        val next = (index + 1) % 4
        return fromCorners(
            corners.mapIndexed { i, p ->
                if (i == index || i == next) NormPoint(p.x + dx, p.y + dy).clamped() else p
            },
        )
    }

    /** Turns the quad with its image by [quarterTurns] clockwise. */
    fun rotated(quarterTurns: Int): Quad {
        var pts = corners
        repeat(quarterTurns.mod(4)) {
            // (x, y) -> (1 - y, x); the old bottom-left becomes the new top-left.
            val turned = pts.map { NormPoint(1f - it.y, it.x) }
            pts = listOf(turned[3], turned[0], turned[1], turned[2])
        }
        return fromCorners(pts)
    }

    val area: Float
        get() {
            val c = corners
            var sum = 0f
            for (i in c.indices) {
                val a = c[i]
                val b = c[(i + 1) % 4]
                sum += a.x * b.y - b.x * a.y
            }
            return abs(sum) / 2f
        }

    /** True when the shape can be flattened into a page: convex, clockwise and not degenerate. */
    val isValid: Boolean
        get() {
            val c = corners
            val convex = c.indices.all { i ->
                val a = c[i]
                val b = c[(i + 1) % 4]
                val d = c[(i + 2) % 4]
                (b.x - a.x) * (d.y - b.y) - (b.y - a.y) * (d.x - b.x) > 1e-5f
            }
            return convex && area > MIN_AREA
        }

    /** Left and right half of the flat page that the quad shows in perspective. */
    fun halves(): Pair<Quad, Quad> {
        val (upper, lower) = middleOfTopAndBottom()
        return Quad(topLeft, upper, lower, bottomLeft) to Quad(upper, topRight, bottomRight, lower)
    }

    private fun middleOfTopAndBottom(): Pair<NormPoint, NormPoint> {
        val (p0, p1, p2, p3) = corners
        val (dx1, dy1) = p1.x - p2.x to p1.y - p2.y
        val (dx2, dy2) = p3.x - p2.x to p3.y - p2.y
        val (sx, sy) = p0.x - p1.x + p2.x - p3.x to p0.y - p1.y + p2.y - p3.y
        val det = dx1 * dy2 - dx2 * dy1
        // The projection of a unit square onto the quad, solved for the middle of two sides.
        val g = (sx * dy2 - dx2 * sy) / det
        val h = (dx1 * sy - sx * dy1) / det
        fun middle(down: Int): NormPoint {
            val depth = g / 2 + h * down + 1
            val x = (p1.x - p0.x + g * p1.x) / 2 + (p3.x - p0.x + h * p3.x) * down + p0.x
            val y = (p1.y - p0.y + g * p1.y) / 2 + (p3.y - p0.y + h * p3.y) * down + p0.y
            return NormPoint(x / depth, y / depth)
        }
        return middle(down = 0) to middle(down = 1)
    }

    companion object {
        private const val MIN_AREA = 0.002f

        val Full = Quad(NormPoint(0f, 0f), NormPoint(1f, 0f), NormPoint(1f, 1f), NormPoint(0f, 1f))

        fun fromValues(value: (index: Int) -> Float): Quad = fromCorners(List(4) { NormPoint(value(it * 2), value(it * 2 + 1)) })

        fun fromCorners(c: List<NormPoint>): Quad {
            require(c.size == 4) { "A quad needs 4 corners, got ${c.size}" }
            return Quad(c[0], c[1], c[2], c[3])
        }
    }
}
