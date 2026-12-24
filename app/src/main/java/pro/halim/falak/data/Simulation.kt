package pro.halim.falak.data

import kotlin.math.hypot

data class Place(
    val x: Float,
    val y: Float,
    val dx: Float = 0f,
    val dy: Float = 0f,
    val moving: Float = 0f,
    val waiting: Char? = null,
    val arrived: Char? = null,
    val since: Float = 0f,
)

object Simulation {
    private const val SPEED = 190f
    private const val REST = 0.9f
    private const val EMPTY = 3.4f

    fun duration(scene: Scene): Float =
        (scene.signals.maxOfOrNull { it.at + travel(scene, it) } ?: (EMPTY - REST)) + REST

    fun at(scene: Scene, signal: Signal, time: Float): Place? {
        var t = time - signal.at
        if (t < 0f) return null
        for (i in 0 until signal.path.lastIndex) {
            val a = scene.byId.getValue(signal.path[i])
            val b = scene.byId.getValue(signal.path[i + 1])
            val hold = signal.hold[a.id] ?: 0f
            if (t < hold) return Place(a.x, a.y, waiting = a.id)
            t -= hold
            val distance = distance(a, b)
            val leg = distance / SPEED
            val reach = if (i == signal.path.lastIndex - 1) signal.stop else 1f
            if (t < leg * reach) {
                val f = t / leg
                return Place(
                    a.x + (b.x - a.x) * f,
                    a.y + (b.y - a.y) * f,
                    (b.x - a.x) / distance,
                    (b.y - a.y) / distance,
                    moving = (t * 5f).coerceAtMost(1f),
                )
            }
            if (reach < 1f) return Place(a.x + (b.x - a.x) * reach, a.y + (b.y - a.y) * reach)
            t -= leg
        }
        val end = scene.byId.getValue(signal.path.last())
        return Place(end.x, end.y, arrived = end.id, since = t)
    }

    fun mirror(scene: Scene): Scene = scene.copy(stars = scene.stars.map { it.copy(x = 390f - it.x) })

    fun labelAbove(star: Star, scene: Scene): Boolean {
        val pull = scene.links.sumOf { link ->
            val other = when (star.id) {
                link.from -> scene.byId.getValue(link.to)
                link.to -> scene.byId.getValue(link.from)
                else -> return@sumOf 0.0
            }
            ((other.y - star.y) / distance(star, other)).toDouble()
        }
        return pull > 0.25
    }

    private fun travel(scene: Scene, signal: Signal): Float =
        signal.path.zipWithNext().withIndex().sumOf { (i, pair) ->
            val a = scene.byId.getValue(pair.first)
            val reach = if (i == signal.path.lastIndex - 1) signal.stop else 1f
            ((signal.hold[a.id] ?: 0f) + distance(a, scene.byId.getValue(pair.second)) / SPEED * reach).toDouble()
        }.toFloat()

    private fun distance(a: Star, b: Star) = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1f)
}
