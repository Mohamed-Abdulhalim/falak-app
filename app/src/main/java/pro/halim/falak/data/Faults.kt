package pro.halim.falak.data

import org.json.JSONArray
import org.json.JSONObject

enum class Sky(val key: String, val label: String) {
    City("city", "City sky"),
    Town("town", "Town sky"),
    Village("village", "Village sky"),
    Desert("desert", "Desert sky");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

data class Star(val id: Char, val x: Float, val y: Float, val name: String)

data class Link(val from: Char, val to: Char)

data class Signal(
    val at: Float,
    val path: String,
    val hold: Map<Char, Float>,
    val bad: Boolean,
    val stay: Boolean,
    val stop: Float,
)

data class Scene(val stars: List<Star>, val links: List<Link>, val signals: List<Signal>) {
    val byId = stars.associateBy { it.id }
}

data class Fault(
    val id: String,
    val sky: Sky,
    val name: String,
    val title: String,
    val body: String,
    val seen: String,
    val done: String,
    val fix: Char,
    val sick: Char,
    val added: Char?,
    val wrong: Map<Char, String>,
    val broken: Scene,
    val fixed: Scene,
    val idea: String,
    val why: String,
    val tool: String,
    val trap: String,
    val skip: String,
    val source: String,
)

data class Question(val sky: Sky, val text: String, val options: List<String>, val answer: Int)

data class Pack(val version: Int, val faults: List<Fault>, val test: List<Question>) {
    val byId = faults.associateBy { it.id }
}

class BadPack(message: String) : Exception(message)

object PackParser {
    const val SCHEMA = 1

    fun parse(text: String): Pack {
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw BadPack("not valid JSON")
        }
        if (root.optInt("schema") != SCHEMA) throw BadPack("schema ${root.optInt("schema")}")
        val version = root.optInt("version")
        if (version < 1) throw BadPack("no version")
        val faults = root.objects("faults", "the pack").map(::fault)
        if (faults.isEmpty()) throw BadPack("empty pack")
        if (faults.map { it.id }.toSet().size != faults.size) throw BadPack("duplicate ids")
        return Pack(version, faults, root.objects("test", "the pack").map(::question))
    }

    private fun fault(o: JSONObject): Fault {
        val id = o.text("id", "a fault")
        val stars = o.objects("stars", id).map { star(it, id) }
        val names = stars.map { it.id }.toSet()
        if (names.size != stars.size || stars.size < 2) throw BadPack("$id: stars")
        val first = o.optJSONObject("broken") ?: throw BadPack("$id: broken")
        val second = o.optJSONObject("fixed") ?: throw BadPack("$id: fixed")
        val added = second.optJSONObject("star")?.let { star(it, id) }
        if (added != null && added.id in names) throw BadPack("$id: added star")
        val wrong = o.optJSONObject("wrong") ?: throw BadPack("$id: wrong")
        val fix = o.letter("fix", id)
        val answers = (names - fix).associateWith { wrong.text(it.toString(), id) }
        val sick = first.letter("sick", id)
        if (fix !in names || sick !in names) throw BadPack("$id: fix or sick")
        return Fault(
            id = id,
            sky = Sky.of(o.text("sky", id)) ?: throw BadPack("$id: sky"),
            name = o.text("name", id),
            title = o.text("title", id),
            body = o.text("body", id),
            seen = o.text("seen", id),
            done = o.text("done", id),
            fix = fix,
            sick = sick,
            added = added?.id,
            wrong = answers,
            broken = scene(stars, o, first, id),
            fixed = scene(stars + listOfNotNull(added), second, second, id),
            idea = o.text("idea", id),
            why = o.text("why", id),
            tool = o.text("tool", id),
            trap = o.text("trap", id),
            skip = o.text("skip", id),
            source = o.text("source", id),
        )
    }

    private fun star(o: JSONObject, owner: String): Star {
        val x = o.optDouble("x")
        val y = o.optDouble("y")
        if (!(x in 0.0..390.0) || !(y in 100.0..420.0)) throw BadPack("$owner: star position")
        return Star(o.letter("id", owner), x.toFloat(), y.toFloat(), o.text("name", owner))
    }

    private fun scene(stars: List<Star>, linked: JSONObject, moving: JSONObject, owner: String): Scene {
        val names = stars.map { it.id }.toSet()
        val list = linked.optJSONArray("links") ?: throw BadPack("$owner: links")
        val links = (0 until list.length()).map {
            val pair = list.optString(it)
            if (pair.length != 2 || pair[0] !in names || pair[1] !in names) throw BadPack("$owner: link $pair")
            Link(pair[0], pair[1])
        }
        val joined = links.flatMap { listOf(it.from to it.to, it.to to it.from) }.toSet()
        val signals = moving.objects("packets", owner).map { p ->
            val path = p.text("path", owner)
            if (path.length < 2 || path.zipWithNext().any { it !in joined }) throw BadPack("$owner: path $path")
            val hold = p.optJSONObject("hold")
            Signal(
                at = p.optDouble("at", 0.0).toFloat().coerceIn(0f, 20f),
                path = path,
                hold = hold?.keys()?.asSequence()?.associate { it[0] to hold.optDouble(it, 0.0).toFloat().coerceIn(0f, 10f) }.orEmpty(),
                bad = p.optBoolean("bad"),
                stay = p.optBoolean("stay"),
                stop = p.optDouble("stop", 1.0).toFloat().coerceIn(0.05f, 1f),
            )
        }
        return Scene(stars, links, signals)
    }

    private fun question(o: JSONObject): Question {
        val options = o.optJSONArray("options") ?: throw BadPack("test options")
        val list = (0 until options.length()).map { options.optString(it) }
        val answer = o.optInt("answer", -1)
        if (list.size < 2 || list.any { it.isBlank() } || answer !in list.indices) throw BadPack("test answer")
        return Question(Sky.of(o.text("sky", "test")) ?: throw BadPack("test sky"), o.text("question", "test"), list, answer)
    }

    private fun JSONObject.objects(key: String, owner: String): List<JSONObject> {
        val list: JSONArray = optJSONArray(key) ?: throw BadPack("$owner: $key")
        return (0 until list.length()).map { list.optJSONObject(it) ?: throw BadPack("$owner: $key $it") }
    }

    private fun JSONObject.letter(key: String, owner: String): Char =
        text(key, owner).singleOrNull() ?: throw BadPack("$owner: $key")

    private fun JSONObject.text(key: String, owner: String): String {
        val value = opt(key) as? String
        if (value.isNullOrBlank()) throw BadPack("$owner: $key")
        return value
    }
}
