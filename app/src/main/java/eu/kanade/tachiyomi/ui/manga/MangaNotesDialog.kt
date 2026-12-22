package eu.kanade.tachiyomi.ui.manga

import android.app.Dialog
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import eu.kanade.tachiyomi.databinding.DialogTextInputBinding
import eu.kanade.tachiyomi.ui.base.controller.DialogController
import eu.kanade.tachiyomi.util.system.materialAlertDialog
import eu.kanade.tachiyomi.util.view.setNegativeButton
import eu.kanade.tachiyomi.util.view.setPositiveButton
import eu.kanade.tachiyomi.util.view.setTitle
import yokai.i18n.MR
import yokai.util.lang.getString
import android.R as AR

/** Edits what the user wrote about a manga */
class MangaNotesDialog : DialogController {

    private var binding: DialogTextInputBinding? = null

    constructor(target: MangaDetailsController) : super() {
        targetController = target
    }

    @Suppress("unused")
    constructor(bundle: Bundle) : super(bundle)

    override fun onCreateDialog(savedViewState: Bundle?): Dialog {
        val activity = activity!!
        val controller = targetController as? MangaDetailsController
        val binding = DialogTextInputBinding.inflate(activity.layoutInflater)
        this.binding = binding
        binding.textField.hint = activity.getString(MR.strings.notes_hint)
        binding.textField.editText?.apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters = arrayOf(InputFilter.LengthFilter(MAX_LENGTH))
            gravity = Gravity.TOP or Gravity.START
            minLines = 4
            maxLines = 10
            setText(savedViewState?.getString(KEY_NOTES) ?: controller?.presenter?.notes)
            setSelection(length())
            requestFocus()
        }
        return activity.materialAlertDialog()
            .setTitle(MR.strings.notes)
            .setView(binding.root)
            .setNegativeButton(AR.string.cancel, null)
            .setPositiveButton(MR.strings.save) { _, _ ->
                controller?.presenter?.saveNotes(binding.textField.editText?.text?.toString().orEmpty())
            }
            .create()
            .apply {
                // Touching outside by accident would throw away what was written
                setCanceledOnTouchOutside(false)
                window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            }
    }

    override fun onSaveViewState(view: View, outState: Bundle) {
        super.onSaveViewState(view, outState)
        outState.putString(KEY_NOTES, binding?.textField?.editText?.text?.toString())
    }

    override fun onDestroyView(view: View) {
        super.onDestroyView(view)
        binding = null
    }

    private companion object {
        const val KEY_NOTES = "notes"
        const val MAX_LENGTH = 10_000
    }
}
