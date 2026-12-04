package bo.resolve.pruebagemmaembeding2.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import bo.resolve.pruebagemmaembeding2.ai.OnDeviceAiEngine
import bo.resolve.pruebagemmaembeding2.data.ClusterEntity
import bo.resolve.pruebagemmaembeding2.data.GalleryDatabase
import bo.resolve.pruebagemmaembeding2.data.MediaEntity
import bo.resolve.pruebagemmaembeding2.data.MediaFolder
import bo.resolve.pruebagemmaembeding2.data.MediaFolderScanner
import bo.resolve.pruebagemmaembeding2.domain.HybridSearchUseCase
import bo.resolve.pruebagemmaembeding2.domain.SearchMatch
import bo.resolve.pruebagemmaembeding2.domain.SubjectClusterManager
import bo.resolve.pruebagemmaembeding2.worker.GalleryIndexerWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryTab(val title: String) {
    ALL("Todas"),
    SCREENSHOTS("Capturas"),
    PEOPLE("Personas")
}

data class IndexingUiState(
    val isRunning: Boolean = false,
    val stage: String = "",
    val processed: Int = 0,
    val total: Int = 0
)

data class MediaDisplayItem(
    val media: MediaEntity,
    val matchScore: Float? = null,
    val matchedLexically: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        private const val INDEX_WORK_NAME = "gallery_indexing_work"
    }

    private val dao = GalleryDatabase.getInstance(app).dao()
    private val aiEngine = OnDeviceAiEngine.getInstance(app)
    private val searchUseCase = HybridSearchUseCase(dao, aiEngine)
    private val workManager = WorkManager.getInstance(app)

    val selectedTab = MutableStateFlow(GalleryTab.ALL)
    val searchQuery = MutableStateFlow("")
    val selectedClusterId = MutableStateFlow<Long?>(null)
    val selectedMediaDetail = MutableStateFlow<MediaDisplayItem?>(null)

    private val _folders = MutableStateFlow<List<MediaFolder>>(emptyList())
    val folders: StateFlow<List<MediaFolder>> = _folders.asStateFlow()

    private val _isLoadingFolders = MutableStateFlow(false)
    val isLoadingFolders: StateFlow<Boolean> = _isLoadingFolders.asStateFlow()

    private val _selectedBucketIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedBucketIds: StateFlow<Set<Long>> = _selectedBucketIds.asStateFlow()

    private val _isFolderSheetOpen = MutableStateFlow(false)
    val isFolderSheetOpen: StateFlow<Boolean> = _isFolderSheetOpen.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val searchResults = MutableStateFlow<List<SearchMatch>?>(null)

    val indexedCount: StateFlow<Int> = dao.observeIndexedCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val peopleClusters: StateFlow<List<ClusterEntity>> = dao
        .observeClustersByType(SubjectClusterManager.TYPE_PERSON)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val indexingState: StateFlow<IndexingUiState> = workManager
        .getWorkInfosForUniqueWorkFlow(INDEX_WORK_NAME)
        .map { workInfos ->
            val active = workInfos.firstOrNull { info ->
                info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED
            }
            if (active == null) {
                IndexingUiState(isRunning = false)
            } else {
                val progress = active.progress
                IndexingUiState(
                    isRunning = true,
                    stage = progress.getString(GalleryIndexerWorker.KEY_STAGE)
                        ?: GalleryIndexerWorker.STAGE_INITIALIZING,
                    processed = progress.getInt(GalleryIndexerWorker.KEY_PROCESSED, 0),
                    total = progress.getInt(GalleryIndexerWorker.KEY_TOTAL, 0)
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), IndexingUiState())

    private val selectedClusterMedia: Flow<List<MediaEntity>> = selectedClusterId
        .flatMapLatest { clusterId ->
            if (clusterId == null) flowOf(emptyList()) else dao.observeMediaByCluster(clusterId)
        }

    val displayedItems: StateFlow<List<MediaDisplayItem>> = combine(
        selectedTab,
        selectedClusterId,
        searchResults,
        dao.observeAllMedia(),
        dao.observeScreenshots(),
        selectedClusterMedia
    ) { values ->
        val tab = values[0] as GalleryTab
        val clusterId = values[1] as Long?
        @Suppress("UNCHECKED_CAST")
        val searched = values[2] as List<SearchMatch>?
        @Suppress("UNCHECKED_CAST")
        val all = values[3] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val screenshots = values[4] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val clusterPhotos = values[5] as List<MediaEntity>

        when {
            searched != null -> searched.map {
                MediaDisplayItem(
                    media = it.media,
                    matchScore = it.score,
                    matchedLexically = it.matchedLexically
                )
            }
            tab == GalleryTab.PEOPLE && clusterId != null -> clusterPhotos.map { MediaDisplayItem(it) }
            tab == GalleryTab.SCREENSHOTS -> screenshots.map { MediaDisplayItem(it) }
            else -> all.map { MediaDisplayItem(it) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    fun refreshFolders() {
        if (_isLoadingFolders.value) return
        viewModelScope.launch {
            _isLoadingFolders.value = true
            try {
                val loaded = MediaFolderScanner.loadFolders(getApplication())
                _folders.value = loaded
                val validIds = loaded.map { it.bucketId }.toHashSet()
                _selectedBucketIds.value = _selectedBucketIds.value.intersect(validIds)
            } finally {
                _isLoadingFolders.value = false
            }
        }
    }

    fun openFolderSelector() {
        refreshFolders()
        _isFolderSheetOpen.value = true
    }

    fun closeFolderSelector() {
        _isFolderSheetOpen.value = false
    }

    fun toggleFolder(bucketId: Long) {
        val current = _selectedBucketIds.value
        _selectedBucketIds.value = if (bucketId in current) {
            current - bucketId
        } else {
            current + bucketId
        }
    }

    fun selectAllFolders() {
        _selectedBucketIds.value = _folders.value.map { it.bucketId }.toSet()
    }

    fun clearFolderSelection() {
        _selectedBucketIds.value = emptySet()
    }

    fun startSelectedFoldersAnalysis() {
        val selected = _selectedBucketIds.value
        if (selected.isEmpty()) {
            openFolderSelector()
            return
        }

        _isFolderSheetOpen.value = false
        val inputData = workDataOf(
            GalleryIndexerWorker.KEY_SELECTED_BUCKET_IDS to selected.toLongArray()
        )
        val request = OneTimeWorkRequestBuilder<GalleryIndexerWorker>()
            .setInputData(inputData)
            .build()

        workManager.enqueueUniqueWork(INDEX_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    fun stopIndexing() {
        workManager.cancelUniqueWork(INDEX_WORK_NAME)
    }

    fun onQueryChanged(newQuery: String) {
        searchQuery.value = newQuery
        searchJob?.cancel()
        if (newQuery.isBlank()) {
            _isSearching.value = false
            searchResults.value = null
            return
        }

        searchJob = viewModelScope.launch {
            delay(300)
            _isSearching.value = true
            try {
                searchResults.value = searchUseCase.search(newQuery)
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun selectTab(tab: GalleryTab) {
        selectedTab.value = tab
        if (tab != GalleryTab.PEOPLE) {
            selectedClusterId.value = null
        }
        searchQuery.value = ""
        _isSearching.value = false
        searchResults.value = null
    }

    fun selectCluster(clusterId: Long) {
        selectedClusterId.value = if (selectedClusterId.value == clusterId) null else clusterId
    }

    fun openMediaDetail(item: MediaDisplayItem) {
        selectedMediaDetail.value = item
    }

    fun closeMediaDetail() {
        selectedMediaDetail.value = null
    }
}
