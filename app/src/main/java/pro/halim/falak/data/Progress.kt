package pro.halim.falak.data

import org.json.JSONArray
import org.json.JSONObject

data class Entry(val id: String, val recall: Boolean)

data class Review(val step: Int, val due: Long)

data class Progress(
    val placed: Boolean = false,
    val day: Long = -1,
    val deck: List<Entry> = emptyList(),
    val position: Int = 0,
    val learned: Map<String, Review> = emptyMap(),
    val known: Set<String> = emptySet(),
    val solved: Set<String> = emptySet(),
    val missed: Set<String> = emptySet(),
    val size: Int = 3,
) {
    val lit: Set<String> get() = learned.keys + known
}

object Scheduler {
    val sizes = listOf(1, 2, 3, 5)
    private val gaps = listOf(3L, 7L, 21L, 60L)
    private const val RETURNING = 2

    fun open(progress: Progress, faults: List<Fault>, today: Long): Progress {
        val ids = faults.map { it.id }
        if (progress.day == today) {
            val deck = progress.deck.filter { it.id in ids }
            return progress.copy(deck = deck, position = progress.position.coerceIn(0, deck.size))
        }
        val fresh = ids.filter { it !in progress.lit }.take(progress.size)
        val due = progress.learned
            .filter { (id, review) -> id in ids && review.due <= today }
            .entries.sortedBy { it.value.due }
            .take(RETURNING + progress.size - fresh.size)
            .map { it.key }
        return progress.copy(
            day = today,
            deck = due.map { Entry(it, true) } + fresh.map { Entry(it, false) },
            position = 0,
            solved = emptySet(),
            missed = emptySet(),
        )
    }

    fun place(progress: Progress, faults: List<Fault>, level: Int, today: Long): Progress {
        val known = faults.filter { it.sky.ordinal < level && it.id !in progress.learned }.map { it.id }.toSet()
        return open(progress.copy(placed = true, known = known, day = -1), faults, today)
    }

    fun miss(progress: Progress, id: String): Progress =
        if (id in progress.solved || Entry(id, true) !in progress.deck) progress else progress.copy(missed = progress.missed + id)

    fun solve(progress: Progress, id: String, recall: Boolean, today: Long): Progress {
        if (id in progress.solved) return progress
        val review = progress.learned[id]
        val next = when {
            review == null -> Review(0, today + gaps[0])
            !recall -> review
            id in progress.missed -> Review(0, today + 1)
            else -> (review.step + 1).coerceAtMost(gaps.lastIndex).let { Review(it, today + gaps[it]) }
        }
        val solved = if (review != null && !recall) progress.solved else progress.solved + id
        return progress.copy(learned = progress.learned + (id to next), known = progress.known - id, solved = solved)
    }
}

object ProgressCodec {
    fun encode(p: Progress): String = JSONObject()
        .put("placed", p.placed)
        .put("day", p.day)
        .put("deck", JSONArray(p.deck.map { JSONObject().put("id", it.id).put("recall", it.recall) }))
        .put("position", p.position)
        .put("learned", JSONObject().apply {
            p.learned.forEach { (id, r) -> put(id, JSONObject().put("step", r.step).put("due", r.due)) }
        })
        .put("known", JSONArray(p.known.toList()))
        .put("solved", JSONArray(p.solved.toList()))
        .put("missed", JSONArray(p.missed.toList()))
        .put("size", p.size)
        .toString()

    fun decode(text: String?): Progress {
        if (text == null) return Progress()
        return try {
            val o = JSONObject(text)
            val deck = o.getJSONArray("deck")
            val learned = o.getJSONObject("learned")
            Progress(
                placed = o.getBoolean("placed"),
                day = o.getLong("day"),
                deck = (0 until deck.length()).map {
                    val e = deck.getJSONObject(it)
                    Entry(e.getString("id"), e.getBoolean("recall"))
                },
                position = o.getInt("position"),
                learned = learned.keys().asSequence().associateWith {
                    val r = learned.getJSONObject(it)
                    Review(r.getInt("step"), r.getLong("due"))
                },
                known = o.strings("known"),
                solved = o.strings("solved"),
                missed = o.strings("missed"),
                size = o.getInt("size").takeIf { it in Scheduler.sizes } ?: 3,
            )
        } catch (e: Exception) {
            Progress()
        }
    }

    private fun JSONObject.strings(key: String): Set<String> =
        getJSONArray(key).let { list -> (0 until list.length()).map { list.getString(it) }.toSet() }
}
