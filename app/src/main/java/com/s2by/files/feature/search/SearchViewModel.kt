package com.s2by.files.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.s2by.files.core.search.DateFilter
import com.s2by.files.core.search.NameMatchMode
import com.s2by.files.core.search.SearchEngine
import com.s2by.files.core.search.SearchEvent
import com.s2by.files.core.search.SearchQuery
import com.s2by.files.core.search.SearchResult
import com.s2by.files.core.search.SizeFilter
import com.s2by.files.core.util.FileKind
import java.util.Calendar
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TypeFilter { ALL, FILES, DIRS }

enum class SearchCategory(val kinds: Set<FileKind>) {
    IMAGES(setOf(FileKind.IMAGE)),
    VIDEOS(setOf(FileKind.VIDEO)),
    AUDIO(setOf(FileKind.AUDIO)),
    DOCUMENTS(setOf(FileKind.DOCUMENT, FileKind.PDF, FileKind.TEXT)),
    ARCHIVES(setOf(FileKind.ARCHIVE)),
    APKS(setOf(FileKind.APK)),
}

enum class DatePreset { ANY, TODAY, WEEK, MONTH, YEAR, OLDER }

private const val MB = 1024L * 1024L

private fun mbToBytes(text: String): Long? {
    val v = text.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return if (v < 0) null else (v * MB).toLong()
}

private fun dateFilterFor(preset: DatePreset): DateFilter {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return when (preset) {
        DatePreset.ANY -> DateFilter()
        DatePreset.TODAY -> DateFilter(after = cal.timeInMillis)
        DatePreset.WEEK -> DateFilter(after = cal.apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis)
        DatePreset.MONTH -> DateFilter(after = cal.apply { add(Calendar.DAY_OF_YEAR, -30) }.timeInMillis)
        DatePreset.YEAR -> DateFilter(after = cal.apply { set(Calendar.DAY_OF_YEAR, 1) }.timeInMillis)
        DatePreset.OLDER -> DateFilter(before = cal.apply { add(Calendar.YEAR, -1) }.timeInMillis)
    }
}

data class SearchUiState(
    val root: String = "",
    val namePattern: String = "",
    val nameMode: NameMatchMode = NameMatchMode.GLOB,
    val content: String = "",
    val contentRegex: Boolean = false,
    val caseSensitive: Boolean = false,
    val includeSubdirs: Boolean = true,
    val includeHidden: Boolean = false,
    val typeFilter: TypeFilter = TypeFilter.ALL,
    val categories: Set<SearchCategory> = emptySet(),
    val minSizeMb: String = "",
    val maxSizeMb: String = "",
    val datePreset: DatePreset = DatePreset.ANY,
    val running: Boolean = false,
    val scanned: Int = 0,
    val results: List<SearchResult> = emptyList(),
    val finished: Boolean = false,
    val stoppedEarly: Boolean = false,
)

class SearchViewModel : ViewModel() {

    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun initRoot(root: String) {
        if (_state.value.root.isEmpty()) _state.update { it.copy(root = root) }
    }

    fun setNamePattern(v: String) = _state.update { it.copy(namePattern = v) }
    fun setNameMode(v: NameMatchMode) = _state.update { it.copy(nameMode = v) }
    fun setContent(v: String) = _state.update { it.copy(content = v) }
    fun setContentRegex(v: Boolean) = _state.update { it.copy(contentRegex = v) }
    fun setCaseSensitive(v: Boolean) = _state.update { it.copy(caseSensitive = v) }
    fun setIncludeSubdirs(v: Boolean) = _state.update { it.copy(includeSubdirs = v) }
    fun setIncludeHidden(v: Boolean) = _state.update { it.copy(includeHidden = v) }
    fun setTypeFilter(v: TypeFilter) = _state.update { it.copy(typeFilter = v) }
    fun toggleCategory(c: SearchCategory) = _state.update {
        it.copy(categories = if (c in it.categories) it.categories - c else it.categories + c)
    }
    fun setMinSize(v: String) = _state.update { it.copy(minSizeMb = v) }
    fun setMaxSize(v: String) = _state.update { it.copy(maxSizeMb = v) }
    fun setDatePreset(v: DatePreset) = _state.update { it.copy(datePreset = v) }

    fun start() {
        val s = _state.value
        if (s.root.isEmpty()) return
        job?.cancel()
        val minSize = mbToBytes(s.minSizeMb)
        val maxSize = mbToBytes(s.maxSizeMb)
        val kinds = s.categories.flatMapTo(HashSet()) { it.kinds }
        val filesOnly = kinds.isNotEmpty() || minSize != null || maxSize != null
        val query = SearchQuery(
            root = s.root,
            namePattern = s.namePattern.trim(),
            nameMode = s.nameMode,
            caseSensitive = s.caseSensitive,
            includeSubdirs = s.includeSubdirs,
            includeHidden = s.includeHidden,
            onlyFiles = filesOnly || s.typeFilter == TypeFilter.FILES,
            onlyDirs = !filesOnly && s.typeFilter == TypeFilter.DIRS,
            size = SizeFilter(min = minSize, max = maxSize),
            date = dateFilterFor(s.datePreset),
            kinds = kinds,
            content = s.content,
            contentRegex = s.contentRegex,
        )
        _state.update { it.copy(running = true, results = emptyList(), scanned = 0, finished = false, stoppedEarly = false) }
        job = viewModelScope.launch {
            val acc = ArrayList<SearchResult>()
            SearchEngine.search(query).collect { event ->
                when (event) {
                    is SearchEvent.Progress -> _state.update { it.copy(scanned = event.scanned) }
                    is SearchEvent.Found -> {
                        acc.add(event.result)
                        if (acc.size <= 20 || acc.size % 20 == 0) {
                            _state.update { it.copy(results = acc.toList()) }
                        }
                    }
                    is SearchEvent.Finished -> _state.update {
                        it.copy(results = acc.toList(), running = false, finished = true, stoppedEarly = event.stoppedEarly)
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        _state.update { it.copy(running = false, finished = true) }
    }

    override fun onCleared() {
        job?.cancel()
    }
}
