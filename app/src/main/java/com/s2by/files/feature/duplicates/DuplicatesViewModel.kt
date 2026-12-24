package com.s2by.files.feature.duplicates

import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.s2by.files.R
import com.s2by.files.core.fs.OpProgress
import com.s2by.files.core.i18n.separator
import com.s2by.files.core.i18n.tr
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.search.DuplicateFinder
import com.s2by.files.core.search.DuplicateGroup
import com.s2by.files.core.trash.RecycleBin
import com.s2by.files.feature.explorer.TaskState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DuplicatesUiState(
    val root: String = "",
    val includeHidden: Boolean = false,
    val running: Boolean = false,
    val scanned: Int = 0,
    val fraction: Float = -1f,
    val hashing: String = "",
    val groups: List<DuplicateGroup> = emptyList(),
    val finished: Boolean = false,
    val selected: Set<String> = emptySet(),
    val task: TaskState? = null,
    val message: String? = null,
) {
    val reclaimable: Long get() = groups.sumOf { it.wasted }
    val selectedSize: Long get() = groups.sumOf { g -> g.files.filter { it.path in selected }.sumOf { it.size } }
}

class DuplicatesViewModel : ViewModel() {

    private val _state = MutableStateFlow(DuplicatesUiState())
    val state: StateFlow<DuplicatesUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun initRoot(root: String) {
        if (_state.value.root.isEmpty()) _state.update { it.copy(root = root) }
    }

    fun setIncludeHidden(v: Boolean) = _state.update { it.copy(includeHidden = v) }

    fun start() {
        val s = _state.value
        if (s.root.isEmpty()) return
        job?.cancel()
        _state.update {
            it.copy(running = true, finished = false, groups = emptyList(), selected = emptySet(), scanned = 0, fraction = -1f, hashing = "")
        }
        job = viewModelScope.launch {
            DuplicateFinder.find(s.root, s.includeHidden).collect { e ->
                when (e) {
                    is DuplicateFinder.Event.Scanning -> _state.update { it.copy(scanned = e.files) }
                    is DuplicateFinder.Event.Hashing -> _state.update { it.copy(fraction = e.fraction, hashing = e.name) }
                    is DuplicateFinder.Event.Done -> _state.update { it.copy(groups = e.groups, running = false, finished = true) }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        _state.update { it.copy(running = false) }
    }

    /** Ticks a file. At least one copy in every group always stays unticked. */
    fun toggle(item: FileItem) = _state.update { s ->
        if (item.path in s.selected) return@update s.copy(selected = s.selected - item.path)
        val group = s.groups.firstOrNull { g -> g.files.any { it.path == item.path } } ?: return@update s
        val ticked = group.files.count { it.path in s.selected }
        if (ticked + 1 >= group.files.size) s else s.copy(selected = s.selected + item.path)
    }

    /** Ticks every copy except one per group: the oldest if [keepOldest], else the newest. */
    fun selectAllBut(keepOldest: Boolean) = _state.update { s ->
        s.copy(
            selected = s.groups.flatMap { g ->
                val keep = if (keepOldest) g.files.first() else g.files.last()
                g.files.filter { it.path != keep.path }.map { it.path }
            }.toSet(),
        )
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun deleteSelected() {
        val s = _state.value
        val items = s.groups.flatMap { it.files }.filter { it.path in s.selected }
        if (items.isEmpty()) return
        val bin = RecycleBin.forStorage(Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0")
        val title = tr(R.string.dup_task_binning)
        viewModelScope.launch {
            _state.update { it.copy(task = TaskState(title, indeterminate = true)) }
            bin.moveToTrash(items).collect { p ->
                when (p) {
                    is OpProgress.Running -> _state.update {
                        it.copy(
                            task = TaskState(
                                title = title,
                                detail = p.currentName,
                                fraction = if (p.totalFiles > 0) p.doneFiles.toFloat() / p.totalFiles else 0f,
                                indeterminate = p.totalFiles <= 0,
                            ),
                        )
                    }
                    is OpProgress.Finished -> {
                        val msg = buildList {
                            add(tr(R.string.dup_moved_to_bin, p.okCount))
                            if (p.failed.isNotEmpty()) add(tr(R.string.trash_done_failed, p.failed.size, p.failed.first()))
                        }.joinToString(separator())
                        val alive = withContext(Dispatchers.IO) {
                            _state.value.groups.flatMap { it.files }.filter { File(it.path).exists() }.map { it.path }.toSet()
                        }
                        _state.update { st ->
                            st.copy(
                                groups = st.groups
                                    .map { g -> g.copy(files = g.files.filter { it.path in alive }) }
                                    .filter { it.files.size > 1 },
                                selected = emptySet(),
                                task = null,
                                message = msg,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        job?.cancel()
    }
}
