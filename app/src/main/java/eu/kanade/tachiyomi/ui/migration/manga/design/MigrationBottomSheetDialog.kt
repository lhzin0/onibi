package eu.kanade.tachiyomi.ui.migration.manga.design

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.core.view.WindowInsetsCompat.Type.statusBars
import androidx.core.view.isVisible
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.databinding.MigrationBottomSheetBinding
import eu.kanade.tachiyomi.ui.migration.MigrationFlags
import eu.kanade.tachiyomi.util.system.rootWindowInsetsCompat
import eu.kanade.tachiyomi.util.system.toast
import eu.kanade.tachiyomi.util.view.expand
import eu.kanade.tachiyomi.widget.E2EBottomSheetDialog
import eu.kanade.tachiyomi.widget.addChip
import eu.kanade.tachiyomi.widget.addChipGroup
import uy.kohesive.injekt.injectLazy
import yokai.i18n.MR
import yokai.util.lang.getString

/** What a migration takes along and how it looks for the titles. Every change is applied right away */
class MigrationBottomSheetDialog(
    private val activity: Activity,
    private var extraSearchParam: String?,
    private val onChange: (extraSearchParam: String?) -> Unit,
) : E2EBottomSheetDialog<MigrationBottomSheetBinding>(activity) {

    private val preferences by injectLazy<PreferencesHelper>()

    override fun createBinding(inflater: LayoutInflater) = MigrationBottomSheetBinding.inflate(inflater)

    init {
        val statusBar = activity.window.decorView.rootWindowInsetsCompat?.getInsets(statusBars())?.top ?: 0
        sheetBehavior.maxHeight = availableHeight - statusBar
    }

    override fun onStart() {
        super.onStart()
        sheetBehavior.skipCollapsed = true
        sheetBehavior.expand()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.closeButton.setOnClickListener { dismiss() }
        addFlags()
        addSourceChoice()

        binding.extraSearchParam.isChecked = extraSearchParam != null
        binding.extraSearchParamLayout.isVisible = extraSearchParam != null
        binding.extraSearchParamText.setText(extraSearchParam)
        binding.extraSearchParam.setOnCheckedChangeListener { _, isChecked ->
            binding.extraSearchParamLayout.isVisible = isChecked
        }
        setOnDismissListener {
            extraSearchParam = binding.extraSearchParamText.text?.toString()
                ?.takeIf { it.isNotBlank() && binding.extraSearchParam.isChecked }
            onChange(extraSearchParam)
        }

        binding.skipStep.isChecked = preferences.skipPreMigration().get()
        binding.skipStep.setOnCheckedChangeListener { _, isChecked ->
            preferences.skipPreMigration().set(isChecked)
            if (isChecked) activity.toast(MR.strings.to_show_again_setting_sources, Toast.LENGTH_LONG)
        }
    }

    private fun addFlags() {
        val enabled = MigrationFlags.getEnabledFlags(preferences.migrateFlags().get()).toTypedArray()
        val group = binding.groups.addChipGroup(context.getString(MR.strings.data_to_include_in_migration))
        group.isSingleSelection = false
        MigrationFlags.titles.forEachIndexed { index, title ->
            val chip = group.addChip(context.getString(title))
            chip.isChecked = enabled[index]
            chip.setOnCheckedChangeListener { _, isChecked ->
                enabled[index] = isChecked
                preferences.migrateFlags().set(MigrationFlags.getFlagsFromPositions(enabled))
            }
        }
    }

    private fun addSourceChoice() {
        val pref = preferences.useSourceWithMost()
        val group = binding.groups.addChipGroup(context.getString(MR.strings.when_many_sources_have_it))
        group.isSelectionRequired = true
        mapOf(false to MR.strings.first_of_the_list, true to MR.strings.with_most_chapters).forEach { (value, name) ->
            val chip = group.addChip(context.getString(name))
            chip.isChecked = pref.get() == value
            chip.setOnClickListener { pref.set(value) }
        }
    }
}
