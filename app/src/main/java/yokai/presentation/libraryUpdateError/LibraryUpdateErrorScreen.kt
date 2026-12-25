package yokai.presentation.libraryUpdateError

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Deselect
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.rememberScreenModel
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.pluralStringResource
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.library.LibraryCheck
import eu.kanade.tachiyomi.data.library.LibraryUpdateJob
import eu.kanade.tachiyomi.ui.manga.MangaDetailsController
import eu.kanade.tachiyomi.ui.migration.manga.design.PreMigrationController
import eu.kanade.tachiyomi.util.compose.LocalBackPress
import eu.kanade.tachiyomi.util.compose.LocalRouter
import eu.kanade.tachiyomi.util.compose.currentOrThrow
import eu.kanade.tachiyomi.util.isTablet
import eu.kanade.tachiyomi.util.view.withFadeTransaction
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.manga.models.MangaCover
import yokai.i18n.MR
import yokai.presentation.AppBarType
import yokai.presentation.YokaiScaffold
import yokai.presentation.component.AlertDialog
import yokai.presentation.component.EmptyScreen
import yokai.presentation.component.LabeledCheckbox
import yokai.presentation.component.glass
import yokai.presentation.component.glassBackdrop
import yokai.presentation.manga.components.MangaCoverRatio
import yokai.util.Screen
import yokai.presentation.manga.components.MangaCover as Cover

class LibraryUpdateErrorScreen : Screen() {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val onBackPress = LocalBackPress.currentOrThrow
        val router = LocalRouter.currentOrThrow

        val screenModel = rememberScreenModel { LibraryUpdateErrorScreenModel() }
        val state by screenModel.state.collectAsState()
        val check by LibraryUpdateJob.checkFlow.collectAsState()
        var isRemoving by rememberSaveable { mutableStateOf(false) }

        YokaiScaffold(
            onNavigationIconClicked = onBackPress,
            title = stringResource(MR.strings.titles_with_problems),
            appBarType = AppBarType.SMALL,
            actions = {
                if (state.groups.isNotEmpty()) {
                    val allIds = state.allIds
                    val isAllSelected = state.selected.size == allIds.size
                    IconButton(onClick = { screenModel.toggle(allIds) }) {
                        Icon(
                            imageVector = if (isAllSelected) Icons.Outlined.Deselect else Icons.Outlined.SelectAll,
                            contentDescription = stringResource(
                                if (isAllSelected) MR.strings.clear_selection else MR.strings.select_all,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            if (state.isLoading) return@YokaiScaffold

            if (state.groups.isEmpty()) {
                EmptyScreen(
                    modifier = Modifier.padding(innerPadding),
                    image = Icons.Filled.CheckCircle,
                    message = stringResource(MR.strings.no_titles_with_problems),
                    isTablet = isTablet(),
                )
                return@YokaiScaffold
            }

            val backdrop = rememberGraphicsLayer()
            val hasSelection = state.selected.isNotEmpty()
            Box(modifier = Modifier.padding(top = innerPadding.calculateTopPadding())) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().glassBackdrop(backdrop),
                    contentPadding = PaddingValues(
                        bottom = innerPadding.calculateBottomPadding() + if (hasSelection) 104.dp else 16.dp,
                    ),
                ) {
                    val failedUpdates = state.failedUpdateIds.size
                    if (failedUpdates > 0) {
                        item(key = "retry") {
                            RetryAll(
                                count = failedUpdates,
                                check = check as? LibraryCheck.Running,
                                onRetry = { screenModel.retryAll(context.applicationContext) },
                                onCancel = { LibraryUpdateJob.stop(context) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    state.groups.forEach { (kind, items) ->
                        val ids = items.map { it.error.mangaId }
                        item(key = kind.name) {
                            GroupHeader(kind, ids, state.selected, Modifier.animateItem()) { screenModel.toggle(ids) }
                        }
                        items(items, key = { it.error.mangaId }) { item ->
                            TitleRow(
                                item = item,
                                isSelected = item.error.mangaId in state.selected,
                                onToggle = { screenModel.toggle(listOf(item.error.mangaId)) },
                                onClick = {
                                    router.pushController(
                                        MangaDetailsController(item.error.mangaId).withFadeTransaction(),
                                    )
                                },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = hasSelection,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            horizontal = dimensionResource(R.dimen.floating_nav_side_margin),
                            vertical = dimensionResource(R.dimen.floating_nav_bottom_margin),
                        )
                        .glass(backdrop, RoundedCornerShape(32.dp)),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Actions(
                        onRetry = { screenModel.retrySelected(context.applicationContext) },
                        onRemove = { isRemoving = true },
                        onDismiss = screenModel::dismissSelected,
                        onMigrate = {
                            PreMigrationController.navigateToMigration(
                                skipPre = false,
                                router = router,
                                mangaIds = state.selected.toList(),
                            )
                        },
                    )
                }
            }
        }

        if (isRemoving) {
            RemoveDialog(
                count = state.selected.size,
                onDismiss = { isRemoving = false },
                onConfirm = { deleteDownloads ->
                    isRemoving = false
                    screenModel.removeSelectedFromLibrary(deleteDownloads)
                },
            )
        }
    }
}

private val LibraryUpdateErrorKind.title: StringResource
    get() = when (this) {
        LibraryUpdateErrorKind.SOURCE_NOT_INSTALLED -> MR.strings.problem_source_missing
        LibraryUpdateErrorKind.NOT_FOUND -> MR.strings.problem_not_found
        LibraryUpdateErrorKind.NO_MATCH -> MR.strings.problem_no_match
        LibraryUpdateErrorKind.SOURCE_UNREACHABLE -> MR.strings.problem_unreachable
        LibraryUpdateErrorKind.OTHER -> MR.strings.problem_other
    }

private val LibraryUpdateErrorKind.hint: StringResource
    get() = when (this) {
        LibraryUpdateErrorKind.SOURCE_NOT_INSTALLED -> MR.strings.problem_source_missing_hint
        LibraryUpdateErrorKind.NOT_FOUND -> MR.strings.problem_not_found_hint
        LibraryUpdateErrorKind.NO_MATCH -> MR.strings.problem_no_match_hint
        LibraryUpdateErrorKind.SOURCE_UNREACHABLE -> MR.strings.problem_unreachable_hint
        LibraryUpdateErrorKind.OTHER -> MR.strings.problem_other_hint
    }

/** Updates only the titles that failed, and then shows how it's going */
@Composable
private fun RetryAll(
    count: Int,
    check: LibraryCheck.Running?,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = dimensionResource(R.dimen.row_side_margin)
    val buttonModifier = modifier.fillMaxWidth().padding(start = margin, top = 8.dp, end = margin).heightIn(min = 50.dp)
    if (check == null) {
        FilledTonalButton(
            onClick = onRetry,
            modifier = buttonModifier,
            // The same colors as the buttons that are views
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Icon(imageVector = Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = pluralStringResource(MR.plurals.update_x_failed_titles, count, count),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        return
    }
    Row(modifier = buttonModifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (check.total == 0) {
                stringResource(MR.strings.checking)
            } else {
                stringResource(MR.strings.checking_n_of_n, check.done + 1, check.total)
            },
            modifier = Modifier.weight(1f),
            fontSize = 15.sp,
            letterSpacing = 0.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        TextButton(onClick = onCancel) { Text(stringResource(MR.strings.cancel)) }
    }
}

@Composable
private fun GroupHeader(
    kind: LibraryUpdateErrorKind,
    ids: List<Long>,
    selected: Set<Long>,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val title = stringResource(kind.title)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = dimensionResource(R.dimen.row_side_margin), top = 16.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "$title  ${ids.size}",
                fontSize = 15.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(kind.hint),
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 0.sp,
                color = colorResource(R.color.panel_secondary_text),
            )
        }
        val count = ids.count(selected::contains)
        TriStateCheckbox(
            state = when (count) {
                0 -> ToggleableState.Off
                ids.size -> ToggleableState.On
                else -> ToggleableState.Indeterminate
            },
            onClick = onToggle,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Composable
private fun FailureReason.asString(): String = when {
    text == null -> detail.orEmpty()
    detail == null -> stringResource(text)
    text == MR.strings.reason_site_down -> stringResource(text, detail)
    else -> "${stringResource(text)} ($detail)"
}

@Composable
private fun TitleRow(
    item: LibraryUpdateErrorItem,
    isSelected: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = item.error
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = dimensionResource(R.dimen.row_side_margin), top = 6.dp, end = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(
            data = MangaCover(
                mangaId = error.mangaId,
                sourceId = error.mangaSource,
                url = error.mangaThumbnailUrl.orEmpty(),
                lastModified = 0L,
                inLibrary = true,
            ),
            ratio = MangaCoverRatio.BOOK,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.width(44.dp),
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                text = error.mangaTitle,
                fontSize = 15.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.sourceName,
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 0.sp,
                color = colorResource(R.color.panel_secondary_text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = failureReason(error.kind, error.message?.takeIf { it.isNotBlank() }).asString(),
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 0.sp,
                color = MaterialTheme.colorScheme.error,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggle() },
            modifier = Modifier.semantics { contentDescription = error.mangaTitle },
        )
    }
}

@Composable
private fun Actions(
    onRetry: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    onMigrate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 6.dp, end = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Action(MR.strings.retry_short, Icons.Outlined.Refresh, onRetry)
        Action(MR.strings.remove, Icons.Outlined.Delete, onRemove)
        Action(MR.strings.dismiss, Icons.Outlined.Close, onDismiss)
        Button(
            onClick = onMigrate,
            modifier = Modifier.weight(1f).height(50.dp).padding(start = 4.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
            Text(text = stringResource(MR.strings.migrate), maxLines = 1)
        }
    }
}

@Composable
private fun Action(label: StringResource, icon: ImageVector, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(min = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground)
        Text(
            text = stringResource(label),
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun RemoveDialog(count: Int, onDismiss: () -> Unit, onConfirm: (deleteDownloads: Boolean) -> Unit) {
    var deleteDownloads by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = pluralStringResource(MR.plurals.remove_x_titles, count, count)) },
        text = {
            LabeledCheckbox(
                label = stringResource(MR.strings.also_remove_downloads),
                checked = deleteDownloads,
                onCheckedChange = { deleteDownloads = it },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(deleteDownloads) }) { Text(stringResource(MR.strings.remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(MR.strings.cancel)) }
        },
    )
}
