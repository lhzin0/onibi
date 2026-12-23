package yokai.presentation.settings.screen.about

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.navigator.LocalNavigator
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.util.htmlReadyLicenseContent
import dev.icerock.moko.resources.compose.stringResource
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.util.compose.LocalBackPress
import eu.kanade.tachiyomi.util.compose.currentOrThrow
import yokai.i18n.MR
import yokai.presentation.AppBarType
import yokai.presentation.YokaiScaffold
import yokai.presentation.core.pinnedAppBarScrollBehavior
import yokai.util.Screen

class AboutLicenseScreen : Screen() {
    @Composable
    override fun Content() {
        val libraries by produceLibraries(R.raw.aboutlibraries)
        val navigator = LocalNavigator.currentOrThrow
        val backPress = LocalBackPress.currentOrThrow

        YokaiScaffold(
            onNavigationIconClicked = backPress,
            title = stringResource(MR.strings.open_source_licenses),
            appBarType = AppBarType.SMALL,
            scrollBehavior = pinnedAppBarScrollBehavior(),
        ) { innerPadding ->
            LazyColumn(contentPadding = innerPadding) {
                items(libraries?.libraries.orEmpty(), key = { it.uniqueId }) { library ->
                    LibraryRow(library) {
                        navigator.push(
                            AboutLibraryLicenseScreen(
                                library.name,
                                library.website,
                                library.licenses.firstOrNull()?.htmlReadyLicenseContent.orEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun LibraryRow(library: Library, onClick: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = dimensionResource(R.dimen.row_side_margin), vertical = 10.dp),
        ) {
            Text(
                text = library.name,
                fontSize = 15.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = (listOfNotNull(library.artifactVersion) + library.licenses.map { it.name }).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 0.sp,
                color = colorResource(R.color.panel_secondary_text),
            )
        }
    }
}
