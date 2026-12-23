package eu.kanade.tachiyomi.ui.category

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.ItemTouchHelper
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.database.models.Category
import eu.kanade.tachiyomi.databinding.CategoriesItemBinding
import eu.kanade.tachiyomi.ui.base.holder.BaseFlexibleViewHolder
import eu.kanade.tachiyomi.ui.category.CategoryPresenter.Companion.CREATE_CATEGORY_ORDER
import eu.kanade.tachiyomi.ui.security.CategoryLock
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import eu.kanade.tachiyomi.util.system.getResourceColor
import yokai.i18n.MR
import yokai.util.lang.getString
import java.util.*

/**
 * Holder used to display category items.
 *
 * @param view The view used by category items.
 * @param adapter The adapter containing this holder.
 */
class CategoryHolder(view: View, val adapter: CategoryAdapter) : BaseFlexibleViewHolder(view, adapter) {

    private val binding = CategoriesItemBinding.bind(view)
    init {
        binding.editButton.setOnClickListener {
            submitChanges()
        }
        binding.lockButton.setOnClickListener {
            adapter.categoryItemListener.onItemLock(flexibleAdapterPosition)
        }
    }

    private val canLock = itemView.context.isAuthenticationSupported()

    var createCategory = false
    private var regularDrawable: Drawable? = null

    /**
     * Binds this holder with the given category.
     *
     * @param category The category to bind.
     */
    fun bind(category: Category, titleCount: Int) {
        // Set capitalized title.
        binding.title.text = category.name.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        binding.editText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitChanges()
            }
            true
        }
        createCategory = category.order == CREATE_CATEGORY_ORDER
        val isLocked = CategoryLock.isLocked(category.id)
        binding.lockButton.setImageResource(if (isLocked) R.drawable.ic_lock_24dp else R.drawable.ic_lock_open_24dp)
        binding.lockButton.imageTintList = ColorStateList.valueOf(
            if (isLocked) {
                itemView.context.getResourceColor(R.attr.colorSecondary)
            } else {
                itemView.context.getColor(R.color.panel_secondary_text)
            },
        )
        binding.lockButton.contentDescription = itemView.context.getString(
            if (isLocked) MR.strings.remove_category_lock else MR.strings.lock_with_fingerprint,
        )
        // Until there's a new one being named, its row only says what can be done with the others
        binding.title.isVisible = !createCategory
        binding.subtitle.text = if (createCategory) {
            itemView.context.getString(MR.strings.drag_to_sort_categories)
        } else {
            itemView.context.getString(MR.plurals.titles_plural, titleCount, titleCount)
        }
        if (createCategory) {
            regularDrawable = ContextCompat.getDrawable(
                itemView.context,
                R.drawable
                    .ic_add_24dp,
            )
            binding.editButton.setImageDrawable(null)
            binding.editText.setText("")
            binding.editText.hint = binding.title.text
        } else {
            regularDrawable = ContextCompat.getDrawable(
                itemView.context,
                R.drawable
                    .ic_drag_handle_24dp,
            )
            binding.editText.setText(binding.title.text)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun isEditing(editing: Boolean) {
        itemView.isActivated = editing
        binding.textLayout.isInvisible = editing
        binding.reorder.isVisible = editing || !createCategory
        binding.editButton.isVisible = editing || !createCategory
        binding.lockButton.isVisible = !editing && !createCategory && canLock
        binding.editText.visibility = if (!editing) View.INVISIBLE else View.VISIBLE
        if (editing) {
            binding.editText.requestFocus()
            binding.editText.selectAll()
            binding.editButton.setImageDrawable(ContextCompat.getDrawable(itemView.context, R.drawable.ic_check_24dp))
            binding.editButton.imageTintList =
                ColorStateList.valueOf(itemView.context.getResourceColor(R.attr.colorSecondary))
            showKeyboard()
            if (!createCategory) {
                binding.reorder.setImageDrawable(
                    ContextCompat.getDrawable(
                        itemView.context,
                        R.drawable.ic_delete_24dp,
                    ),
                )
                binding.reorder.setOnClickListener {
                    adapter.categoryItemListener.onItemDelete(flexibleAdapterPosition)
                }
            }
        } else {
            if (!createCategory) {
                setDragHandleView(binding.reorder)
                binding.editButton.setImageDrawable(
                    ContextCompat.getDrawable(itemView.context, R.drawable.ic_edit_24dp),
                )
            } else {
                binding.editButton.setImageDrawable(null)
                binding.reorder.setOnTouchListener { _, _ -> true }
            }
            binding.editText.clearFocus()
            binding.editButton.imageTintList = itemView.context.getColorStateList(R.color.panel_secondary_text)
            binding.reorder.setImageDrawable(regularDrawable)
        }
    }

    private fun submitChanges() {
        if (binding.editText.visibility == View.VISIBLE) {
            if (adapter.categoryItemListener
                    .onCategoryRename(flexibleAdapterPosition, binding.editText.text.toString())
            ) {
                isEditing(false)
                if (!createCategory) {
                    binding.title.text = binding.editText.text.toString()
                }
            }
        } else {
            itemView.performClick()
        }
    }

    private fun showKeyboard() {
        val inputMethodManager: InputMethodManager =
            itemView.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.showSoftInput(
            binding.editText,
            InputMethodManager.SHOW_IMPLICIT,
        )
    }

    override fun onActionStateChanged(position: Int, actionState: Int) {
        super.onActionStateChanged(position, actionState)
        if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
            binding.root.isDragged = true
        }
    }

    override fun onItemReleased(position: Int) {
        super.onItemReleased(position)
        adapter.categoryItemListener.onItemReleased(position)
        binding.root.isDragged = false
    }
}
