package yokai.presentation.settings.screen.about

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.toImmutableList
import yokai.i18n.MR
import yokai.presentation.component.preference.Preference
import yokai.presentation.settings.SettingsScaffold
import yokai.util.Screen

/** The apps this one was made from, from the first to the last, and the others it has code of */
class CreditsScreen : Screen() {

    @Composable
    override fun Content() {
        val uriHandler = LocalUriHandler.current
        SettingsScaffold(
            title = stringResource(MR.strings.credits),
            itemsProvider = {
                listOf(
                    projectsOf(stringResource(MR.strings.credits_lineage), LINEAGE),
                    projectsOf(stringResource(MR.strings.credits_other_projects), OTHER_PROJECTS),
                    Preference.PreferenceGroup(
                        title = stringResource(MR.strings.credits_thanks),
                        preferenceItems = listOf(
                            Preference.PreferenceItem.TextPreference(
                                title = stringResource(MR.strings.credits_license),
                                subtitle = stringResource(MR.strings.credits_license_summary),
                                onClick = { uriHandler.openUri("https://www.apache.org/licenses/LICENSE-2.0") },
                            ),
                        ).toImmutableList(),
                    ),
                )
            },
        )
    }

    @Composable
    private fun projectsOf(title: String, projects: List<Project>): Preference.PreferenceGroup {
        val uriHandler = LocalUriHandler.current
        return Preference.PreferenceGroup(
            title = title,
            preferenceItems = projects.map { project ->
                Preference.PreferenceItem.TextPreference(
                    title = project.name,
                    subtitle = "${project.author}\n${stringResource(project.contribution)}",
                    onClick = { uriHandler.openUri(project.url) },
                )
            }.toImmutableList(),
        )
    }

    private class Project(val name: String, val author: String, val contribution: StringResource, val url: String)

    private companion object {
        val LINEAGE = listOf(
            // Its repository is gone, but not the organization
            Project("Tachiyomi", "Javier Tomás, 2015", MR.strings.credits_tachiyomi, "https://github.com/tachiyomiorg"),
            Project("TachiyomiJ2K", "Jays2Kings, 2019", MR.strings.credits_j2k, "https://github.com/Jays2Kings/tachiyomiJ2K"),
            Project("Yōkai", "null2264, 2024", MR.strings.credits_yokai, "https://github.com/null2264/yokai"),
            Project("Rokku", "Thiago Rocha, 2026", MR.strings.credits_rokku, "https://github.com/rokku-app/rokku"),
        )
        val OTHER_PROJECTS = listOf(
            Project("Mihon", "Mihon Open Source Project", MR.strings.credits_mihon, "https://github.com/mihonapp/mihon"),
            Project("TachiyomiSY", "jobobby04", MR.strings.credits_sy, "https://github.com/jobobby04/TachiyomiSY"),
            Project("TachiyomiEH", "NerdNumber9", MR.strings.credits_eh, "https://github.com/NerdNumber9/TachiyomiEH"),
            Project("Komikku", "komikku-app", MR.strings.credits_komikku, "https://github.com/komikku-app/komikku"),
            Project("Neko", "nekomangaorg", MR.strings.credits_neko, "https://github.com/nekomangaorg/Neko"),
        )
    }
}
