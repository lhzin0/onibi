package eu.kanade.tachiyomi.widget

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import eu.kanade.tachiyomi.core.preference.Preference
import eu.kanade.tachiyomi.databinding.ExpandedFilterChipBinding
import eu.kanade.tachiyomi.databinding.ExpandedFilterItemBinding

/** Adds a title with a row of chips under it, of which only one can be selected */
fun ViewGroup.addChipGroup(title: CharSequence): ChipGroup {
    val group = ExpandedFilterItemBinding.inflate(LayoutInflater.from(context), this, false)
    group.filterTitle.text = title
    addView(group.root)
    return group.filterChips
}

fun ChipGroup.addChip(text: CharSequence): Chip {
    val chip = ExpandedFilterChipBinding.inflate(LayoutInflater.from(context), this, false).root
    chip.id = View.generateViewId()
    chip.text = text
    addView(chip)
    return chip
}

/** Adds a chip for each of [names]. The position of the selected one is the value of [pref] */
fun ChipGroup.bindToPreference(pref: Preference<Int>, names: List<CharSequence>, block: (() -> Unit)? = null) {
    isSelectionRequired = true
    names.forEachIndexed { index, name ->
        val chip = addChip(name)
        chip.isChecked = index == pref.get()
        chip.setOnClickListener {
            if (pref.get() == index) return@setOnClickListener
            pref.set(index)
            block?.invoke()
        }
    }
}
