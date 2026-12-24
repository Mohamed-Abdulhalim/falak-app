package pro.halim.falak

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pro.halim.falak.data.Download
import pro.halim.falak.data.Entry
import pro.halim.falak.data.FaultStore
import pro.halim.falak.data.Pack
import pro.halim.falak.data.Progress
import pro.halim.falak.data.Scheduler
import pro.halim.falak.data.UpdateResult

enum class Stage { Idle, Running, Broken, Fixed }

class Night(stage: Stage) {
    var stage by mutableStateOf(stage)
    var tapped by mutableStateOf<Char?>(null)
    var began by mutableLongStateOf(0L)
}

class FalakViewModel(application: Application) : AndroidViewModel(application) {
    private val store = FaultStore(application) { Download.text(BuildConfig.FAULTS_URL) }
    private val nights = mutableMapOf<String, Night>()

    var pack: Pack by mutableStateOf(store.load())
        private set
    var progress: Progress by mutableStateOf(
        store.loadProgress().let { if (it.placed) Scheduler.open(it, pack.faults, today()) else it },
    )
        private set
    var updating by mutableStateOf(false)
        private set
    var updateNote by mutableStateOf<String?>(null)
        private set

    init {
        store.saveProgress(progress)
    }

    fun refreshDay() {
        if (progress.placed && progress.day != today()) {
            nights.clear()
            change(Scheduler.open(progress, pack.faults, today()))
        }
    }

    fun place(level: Int) {
        nights.clear()
        change(Scheduler.place(progress, pack.faults, level, today()))
    }

    fun retest() = change(progress.copy(placed = false))

    fun visit(position: Int) = change(progress.copy(position = position))

    fun resize(size: Int) = change(progress.copy(size = size))

    fun night(entry: Entry, visiting: Boolean): Night = nights.getOrPut("${entry.id} ${entry.recall} $visiting") {
        Night(
            when {
                !visiting && entry.id in progress.solved -> Stage.Fixed
                entry.recall -> Stage.Broken
                else -> Stage.Idle
            },
        )
    }

    fun leave(id: String) {
        nights.remove("$id false true")
    }

    fun run(night: Night) {
        night.tapped = null
        night.began = System.nanoTime()
        night.stage = Stage.Running
    }

    fun tap(entry: Entry, night: Night, star: Char) {
        val fault = pack.byId.getValue(entry.id)
        if (night.stage != Stage.Broken) return
        if (star == fault.fix) {
            night.tapped = null
            night.began = System.nanoTime()
            night.stage = Stage.Fixed
            if (nights["${entry.id} false false"] !== night) nights.remove("${entry.id} false false")
            change(Scheduler.solve(progress, entry.id, entry.recall, today()))
        } else {
            night.tapped = star
            if (entry.recall) change(Scheduler.miss(progress, entry.id))
        }
    }

    fun update() {
        if (updating) return
        updating = true
        updateNote = null
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { store.update(pack) }
            updateNote = when (result) {
                is UpdateResult.Updated -> {
                    pack = result.pack
                    nights.clear()
                    change(Scheduler.open(progress, result.pack.faults, today()))
                    when (result.added) {
                        0 -> "Faults revised. No new ones this time."
                        1 -> "1 new fault. Find it on the map."
                        else -> "${result.added} new faults. Find them on the map."
                    }
                }
                UpdateResult.Current -> "You already have the latest faults."
                UpdateResult.Offline -> "Couldn’t reach the update. Everything you have still works offline."
                UpdateResult.Rejected -> "The new faults failed a check, so your current ones were kept."
            }
            updating = false
        }
    }

    private fun change(next: Progress) {
        if (next == progress) return
        progress = next
        store.saveProgress(next)
    }

    private fun today() = LocalDate.now().toEpochDay()
}
