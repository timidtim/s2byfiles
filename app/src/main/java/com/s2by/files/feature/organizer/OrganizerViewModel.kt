package com.s2by.files.feature.organizer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.s2by.files.R
import com.s2by.files.core.fs.Conflict
import com.s2by.files.core.fs.FileOperations
import com.s2by.files.core.fs.OpProgress
import com.s2by.files.core.i18n.tr
import com.s2by.files.core.i18n.trPlural
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.organize.FolderOrganizer
import com.s2by.files.core.organize.OrganizeRule
import com.s2by.files.core.organize.Organizer
import com.s2by.files.core.organize.OrganizerStore
import com.s2by.files.core.organize.PlannedMove
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class OrganizerPlan(val organizer: FolderOrganizer, val moves: List<PlannedMove>)

data class OrganizerUiState(
    val organizers: List<FolderOrganizer> = emptyList(),
    val editing: FolderOrganizer? = null,
    val plan: OrganizerPlan? = null,
    val planning: Boolean = false,
    val working: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val message: String? = null,
    val undoable: Int = 0,
)

class OrganizerViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(OrganizerUiState(organizers = OrganizerStore.load(app)))
    val state: StateFlow<OrganizerUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var lastRun: List<Pair<String, String>> = emptyList()
    private var opened = false

    /** Coming from a folder's menu: preview its organiser, or start a new one for it. */
    fun openFor(source: String?) {
        if (opened || source == null) return
        opened = true
        val existing = _state.value.organizers.firstOrNull { it.source == source }
        if (existing != null) preview(existing) else edit(FolderOrganizer(source = source, rules = Organizer.DEFAULT_RULES))
    }

    private fun persist(list: List<FolderOrganizer>) {
        OrganizerStore.save(getApplication(), list)
        _state.update { it.copy(organizers = list) }
    }

    fun edit(o: FolderOrganizer) = _state.update { it.copy(editing = o) }
    fun newOrganizer() = edit(FolderOrganizer(rules = Organizer.DEFAULT_RULES))
    fun closeEditor() = _state.update { it.copy(editing = null) }
    fun update(change: (FolderOrganizer) -> FolderOrganizer) = _state.update { s -> s.copy(editing = s.editing?.let(change)) }

    fun updateRule(index: Int, change: (OrganizeRule) -> OrganizeRule) = update { o ->
        o.copy(rules = o.rules.mapIndexed { i, r -> if (i == index) change(r) else r })
    }

    fun addRule() = update { it.copy(rules = it.rules + OrganizeRule()) }
    fun removeRule(index: Int) = update { o -> o.copy(rules = o.rules.filterIndexed { i, _ -> i != index }) }
    fun addDefaultRules() = update { o ->
        val have = o.rules.map { it.name.lowercase() }.toSet()
        o.copy(rules = o.rules + Organizer.DEFAULT_RULES.filter { it.name.lowercase() !in have })
    }

    fun save() {
        val o = _state.value.editing ?: return
        if (o.source.isBlank()) {
            _state.update { it.copy(message = tr(R.string.org_no_source)) }
            return
        }
        val list = _state.value.organizers
        persist(if (list.any { it.id == o.id }) list.map { if (it.id == o.id) o else it } else list + o)
        _state.update { it.copy(editing = null) }
    }

    fun delete(o: FolderOrganizer) {
        persist(_state.value.organizers.filter { it.id != o.id })
        _state.update { it.copy(editing = null) }
    }

    fun preview(o: FolderOrganizer) {
        job?.cancel()
        _state.update { it.copy(planning = true) }
        job = viewModelScope.launch {
            val moves = Organizer.plan(o)
            _state.update {
                if (moves.isEmpty()) it.copy(planning = false, message = tr(R.string.org_nothing))
                else it.copy(planning = false, plan = OrganizerPlan(o, moves))
            }
        }
    }

    fun dismissPlan() = _state.update { it.copy(plan = null) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun run() {
        val plan = _state.value.plan ?: return
        _state.update { it.copy(plan = null, working = true, done = 0, total = plan.moves.size, undoable = 0) }
        job?.cancel()
        job = viewModelScope.launch {
            val moved = ArrayList<Pair<String, String>>()
            var failed = 0
            withContext(Dispatchers.IO) {
                for ((i, m) in plan.moves.withIndex()) {
                    File(m.destDir).mkdirs()
                    FileOperations.move(listOf(FileItem.of(File(m.path))), m.destDir, plan.organizer.conflict).collect { p ->
                        if (p is OpProgress.Finished) {
                            val created = p.created.firstOrNull()
                            if (created != null) moved += m.path to created
                            if (p.failed.isNotEmpty()) failed++
                        }
                    }
                    _state.update { it.copy(done = i + 1) }
                }
            }
            lastRun = moved
            val text = trPlural(R.plurals.org_done, moved.size, moved.size) +
                if (failed > 0) " · " + tr(R.string.org_failed, failed) else ""
            _state.update { it.copy(working = false, message = text, undoable = moved.size) }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.update { it.copy(working = false, planning = false, undoable = lastRun.size) }
    }

    fun undo() {
        val back = lastRun
        if (back.isEmpty()) return
        lastRun = emptyList()
        _state.update { it.copy(working = true, done = 0, total = back.size, undoable = 0) }
        viewModelScope.launch {
            var ok = 0
            withContext(Dispatchers.IO) {
                for ((i, pair) in back.asReversed().withIndex()) {
                    val (original, now) = pair
                    val parent = File(original).parent ?: continue
                    if (!File(now).exists()) continue
                    FileOperations.move(listOf(FileItem.of(File(now))), parent, Conflict.KEEP_BOTH).collect { p ->
                        if (p is OpProgress.Finished && p.created.isNotEmpty()) ok++
                    }
                    _state.update { it.copy(done = i + 1) }
                }
            }
            _state.update { it.copy(working = false, message = trPlural(R.plurals.org_undone, ok, ok)) }
        }
    }
}
