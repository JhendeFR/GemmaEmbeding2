package bo.resolve.pruebagemmaembeding2.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import bo.resolve.pruebagemmaembeding2.data.ClusterEntity
import bo.resolve.pruebagemmaembeding2.data.MediaFolder
import bo.resolve.pruebagemmaembeding2.worker.GalleryIndexerWorker
import coil.compose.AsyncImage
import kotlin.math.roundToInt

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun SmartGalleryScreen(
    viewModel: GalleryViewModel,
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit
) {
    val tab by viewModel.selectedTab.collectAsState()
    val query by viewModel.searchQuery.collectAsState()
    val activeClusterId by viewModel.selectedClusterId.collectAsState()
    val people by viewModel.peopleClusters.collectAsState()
    val items by viewModel.displayedItems.collectAsState()
    val indexing by viewModel.indexingState.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val indexedCount by viewModel.indexedCount.collectAsState()
    val selectedDetail by viewModel.selectedMediaDetail.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val isLoadingFolders by viewModel.isLoadingFolders.collectAsState()
    val selectedBucketIds by viewModel.selectedBucketIds.collectAsState()
    val isFolderSheetOpen by viewModel.isFolderSheetOpen.collectAsState()

    val selectedFolders = folders.filter { it.bucketId in selectedBucketIds }
    val selectedPhotosCount = selectedFolders.sumOf { it.imageCount }

    val spatialSizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.fastSpatialSpec()
    val spatialOffsetSpec: FiniteAnimationSpec<IntOffset> = MaterialTheme.motionScheme.fastSpatialSpec()
    val effectsFloatSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Galería Gemma 2",
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$indexedCount fotos indexadas offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = isSearching || indexing.isRunning,
                        enter = fadeIn(effectsFloatSpec) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
                        exit = fadeOut(effectsFloatSpec) + scaleOut(MaterialTheme.motionScheme.fastSpatialSpec())
                    ) {
                        LoadingIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SearchInputBar(
                    query = query,
                    onQueryChange = viewModel::onQueryChanged
                )

                Spacer(modifier = Modifier.height(12.dp))

                GalleryTabGroup(
                    selectedTab = tab,
                    onSelectTab = viewModel::selectTab
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .animateContentSize(animationSpec = spatialSizeSpec)
        ) {
            AnimatedVisibility(
                visible = !hasMediaPermission,
                enter = fadeIn(effectsFloatSpec),
                exit = fadeOut(effectsFloatSpec)
            ) {
                PermissionCalloutCard(onRequestPermission = onRequestPermission)
            }

            AnimatedVisibility(
                visible = hasMediaPermission,
                enter = fadeIn(effectsFloatSpec) + slideInVertically(spatialOffsetSpec) { -it / 3 },
                exit = fadeOut(effectsFloatSpec) + slideOutVertically(spatialOffsetSpec) { -it / 3 }
            ) {
                AnalysisControlCard(
                    selectedFoldersCount = selectedFolders.size,
                    selectedPhotosCount = selectedPhotosCount,
                    totalFoldersAvailable = folders.size,
                    indexing = indexing,
                    onOpenFolderSelector = viewModel::openFolderSelector,
                    onStartAnalysis = viewModel::startSelectedFoldersAnalysis,
                    onStopAnalysis = viewModel::stopIndexing
                )
            }

            AnimatedVisibility(
                visible = tab == GalleryTab.PEOPLE && query.isBlank(),
                enter = fadeIn(effectsFloatSpec) + slideInVertically(spatialOffsetSpec) { -it / 3 },
                exit = fadeOut(effectsFloatSpec) + slideOutVertically(spatialOffsetSpec) { -it / 3 }
            ) {
                PeopleClustersCarousel(
                    clusters = people,
                    activeClusterId = activeClusterId,
                    onClusterClick = viewModel::selectCluster
                )
            }

            AnimatedContent(
                targetState = items.isEmpty(),
                transitionSpec = { fadeIn(effectsFloatSpec) togetherWith fadeOut(effectsFloatSpec) },
                label = "gallery_content_state"
            ) { isEmpty ->
                if (isEmpty) {
                    EmptyGalleryPlaceholder(
                        hasSearchQuery = query.isNotBlank(),
                        isIndexing = indexing.isRunning,
                        hasSelectedFolders = selectedFolders.isNotEmpty()
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items, key = { it.media.mediaStoreId }) { item ->
                            MediaGridTile(
                                item = item,
                                onClick = { viewModel.openMediaDetail(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (isFolderSheetOpen) {
        FolderSelectorSheet(
            folders = folders,
            selectedBucketIds = selectedBucketIds,
            isLoading = isLoadingFolders,
            selectedPhotosCount = selectedPhotosCount,
            onToggleFolder = viewModel::toggleFolder,
            onSelectAll = viewModel::selectAllFolders,
            onClearAll = viewModel::clearFolderSelection,
            onStartAnalysis = viewModel::startSelectedFoldersAnalysis,
            onDismiss = viewModel::closeFolderSelector
        )
    }

    selectedDetail?.let { detail ->
        MediaDetailSheet(
            item = detail,
            onDismiss = viewModel::closeMediaDetail
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnalysisControlCard(
    selectedFoldersCount: Int,
    selectedPhotosCount: Int,
    totalFoldersAvailable: Int,
    indexing: IndexingUiState,
    onOpenFolderSelector: () -> Unit,
    onStartAnalysis: () -> Unit,
    onStopAnalysis: () -> Unit
) {
    val spatialSizeSpec: FiniteAnimationSpec<IntSize> = MaterialTheme.motionScheme.fastSpatialSpec()
    val effectsSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .animateContentSize(animationSpec = spatialSizeSpec)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val headline = when {
                        indexing.isRunning && indexing.stage == GalleryIndexerWorker.STAGE_INITIALIZING ->
                            "Preparando modelos..."
                        indexing.isRunning ->
                            "Analizando ${indexing.processed} / ${indexing.total} fotos"
                        selectedFoldersCount > 0 ->
                            "$selectedFoldersCount carpeta(s) · $selectedPhotosCount fotos"
                        else ->
                            "Selecciona carpetas a indexar"
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        indexing.isRunning -> "EmbeddingGemma 2 + OCR + MobileFaceNet en curso"
                        totalFoldersAvailable > 0 -> "$totalFoldersAvailable carpetas detectadas en tu galería"
                        else -> "Cargando carpetas del dispositivo..."
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalButton(
                    onClick = onOpenFolderSelector,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .height(48.dp)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Carpetas",
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = indexing.isRunning,
                transitionSpec = { fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec) },
                label = "analysis_action_button"
            ) { running ->
                if (running) {
                    FilledTonalButton(
                        onClick = onStopAnalysis,
                        shape = MaterialTheme.shapes.large,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Detener análisis",
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                } else {
                    Button(
                        onClick = onStartAnalysis,
                        enabled = selectedFoldersCount > 0,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedFoldersCount > 0) {
                                "Comenzar análisis ($selectedPhotosCount fotos)"
                            } else {
                                "Elige carpetas para comenzar"
                            },
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderSelectorSheet(
    folders: List<MediaFolder>,
    selectedBucketIds: Set<Long>,
    isLoading: Boolean,
    selectedPhotosCount: Int,
    onToggleFolder: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onStartAnalysis: () -> Unit,
    onDismiss: () -> Unit
) {
    val effectsSpec: FiniteAnimationSpec<Color> = MaterialTheme.motionScheme.defaultEffectsSpec()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Carpetas a indexar",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${selectedBucketIds.size} seleccionadas · $selectedPhotosCount fotos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    TextButton(
                        onClick = onSelectAll,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Todas",
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Limpiar",
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isLoading && folders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingIndicator(modifier = Modifier.size(44.dp))
                }
            } else if (folders.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No se encontraron carpetas con imágenes en el dispositivo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(folders, key = { it.bucketId }) { folder ->
                        val isSelected = folder.bucketId in selectedBucketIds
                        val cardColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            animationSpec = effectsSpec,
                            label = "folder_card_bg"
                        )
                        val coverShape = if (isSelected) {
                            MaterialShapes.Sunny.toShape()
                        } else {
                            MaterialShapes.Cookie9Sided.toShape()
                        }

                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = cardColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onToggleFolder(folder.bucketId) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                AsyncImage(
                                    model = folder.coverUri,
                                    contentDescription = folder.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(coverShape)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.titleMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${folder.imageCount} fotos",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleFolder(folder.bucketId) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onStartAnalysis,
                enabled = selectedBucketIds.isNotEmpty(),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedBucketIds.isNotEmpty()) {
                        "Comenzar análisis ($selectedPhotosCount fotos)"
                    } else {
                        "Selecciona al menos una carpeta"
                    },
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }
        }
    }
}

@Composable
private fun SearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Buscar por escena, texto OCR o etiquetas...",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpiar búsqueda"
                        )
                    }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GalleryTabGroup(
    selectedTab: GalleryTab,
    onSelectTab: (GalleryTab) -> Unit
) {
    val tabs = GalleryTab.entries
    ButtonGroup(
        overflowIndicator = { menuState ->
            ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
        },
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        tabs.forEachIndexed { index, item ->
            customItem(
                buttonGroupContent = {
                    val shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    }
                    ToggleButton(
                        checked = selectedTab == item,
                        onCheckedChange = { onSelectTab(item) },
                        shapes = shapes,
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                    ) {
                        val icon = when (item) {
                            GalleryTab.ALL -> Icons.Rounded.PhotoLibrary
                            GalleryTab.SCREENSHOTS -> Icons.Rounded.Screenshot
                            GalleryTab.PEOPLE -> Icons.Rounded.Face
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                menuContent = { _ -> }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionCalloutCard(onRequestPermission: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Permiso de galería requerido",
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Otorga acceso a tus fotos para elegir carpetas e indexarlas 100% offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            AssistChip(
                onClick = onRequestPermission,
                label = {
                    Text(
                        text = "Conceder permiso",
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PeopleClustersCarousel(
    clusters: List<ClusterEntity>,
    activeClusterId: Long?,
    onClusterClick: (Long) -> Unit
) {
    if (clusters.isEmpty()) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text(
                text = "Aún no se han agrupado rostros. Aparecerán aquí conforme avance el análisis.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val effectsSpec: FiniteAnimationSpec<Color> = MaterialTheme.motionScheme.defaultEffectsSpec()

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(clusters, key = { it.clusterId }) { cluster ->
            val isSelected = cluster.clusterId == activeClusterId
            val avatarShape = if (isSelected) {
                MaterialShapes.Sunny.toShape()
            } else {
                MaterialShapes.Cookie9Sided.toShape()
            }
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = effectsSpec,
                label = "cluster_border"
            )

            Surface(
                shape = MaterialTheme.shapes.large,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onClusterClick(cluster.clusterId) }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(88.dp)
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    AsyncImage(
                        model = cluster.coverUri,
                        contentDescription = cluster.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(avatarShape)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = cluster.label,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${cluster.itemCount} fotos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaGridTile(
    item: MediaDisplayItem,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .aspectRatio(1f)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.media.uri,
                contentDescription = item.media.categories.ifBlank { item.media.displayName },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            if (item.matchScore != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    val pct = (item.matchScore.coerceIn(0f, 1f) * 100f).roundToInt()
                    Text(
                        text = if (item.matchedLexically) "OCR · $pct%" else "$pct%",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyGalleryPlaceholder(
    hasSearchQuery: Boolean,
    isIndexing: Boolean,
    hasSelectedFolders: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(MaterialShapes.Clover4Leaf.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = when {
                        hasSearchQuery -> "Sin coincidencias"
                        isIndexing -> "Analizando carpetas..."
                        hasSelectedFolders -> "Listo para comenzar"
                        else -> "Elige qué carpetas analizar"
                    },
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        hasSearchQuery -> "Prueba con otra descripción visual o palabra clave del texto OCR."
                        isIndexing -> "Las fotos irán apareciendo aquí automáticamente a medida que se analicen."
                        hasSelectedFolders -> "Pulsa el botón Comenzar análisis arriba para procesar las carpetas elegidas."
                        else -> "Abre el selector de Carpetas arriba, marca las que quieras y pulsa Comenzar análisis."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
private fun MediaDetailSheet(
    item: MediaDisplayItem,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            AsyncImage(
                model = item.media.uri,
                contentDescription = item.media.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(MaterialTheme.shapes.large)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = item.media.displayName,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = listOfNotNull(
                    item.media.bucketName.takeIf { it.isNotBlank() },
                    if (item.media.isScreenshot) "Captura de pantalla" else null
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val tags = item.media.categories
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Etiquetas detectadas",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { tag ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (item.media.ocrText.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Texto OCR extraído",
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.media.ocrText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
