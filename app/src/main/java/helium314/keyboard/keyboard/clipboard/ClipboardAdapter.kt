// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.keyboard.clipboard

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.ClipboardHistoryManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

class ClipboardAdapter(
       val clipboardLayoutParams: ClipboardLayoutParams,
       val keyEventListener: OnKeyEventListener
) : RecyclerView.Adapter<ClipboardAdapter.ViewHolder>() {

    var clipboardHistoryManager: ClipboardHistoryManager? = null

    var pinnedIconResId = 0
    var itemBackgroundId = 0
    var itemTypeFace: Typeface? = null
    var itemTextColor = 0
    var itemTextSize = 0f

    /** Ids of entries whose complete text is currently expanded. */
    val expandedIds = mutableSetOf<Long>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.clipboard_entry_key, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.setContent(getItemAt(position))
    }

    fun getItemAt(position: Int): ClipboardHistoryEntry? =
        if (position in 0 until itemCount) clipboardHistoryManager?.getHistoryEntry(position) else null

    override fun getItemCount() = clipboardHistoryManager?.getHistorySize() ?: 0

    inner class ViewHolder(
            view: View
    ) : RecyclerView.ViewHolder(view), View.OnClickListener, View.OnTouchListener, View.OnLongClickListener {

        private val pinnedIconView: ImageView
        private val contentTextView: TextView
        private val contentImageView: ImageView
        private val expandView: TextView
        private val deleteButton: ImageButton
        private var boundEntry: ClipboardHistoryEntry? = null

        init {
            view.apply {
                setOnClickListener(this@ViewHolder)
                setOnTouchListener(this@ViewHolder)
                setOnLongClickListener(this@ViewHolder)
                setBackgroundResource(itemBackgroundId)
                isHapticFeedbackEnabled = false
            }
            Settings.getValues().mColors.setBackground(view, ColorType.KEY_BACKGROUND)
            pinnedIconView = view.findViewById<ImageView>(R.id.clipboard_entry_pinned_icon).apply {
                visibility = View.GONE
                setImageResource(pinnedIconResId)
            }
            contentTextView = view.findViewById<TextView>(R.id.clipboard_entry_text_content).apply {
                typeface = itemTypeFace
                setTextColor(itemTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, itemTextSize)
            }
            contentImageView = view.findViewById(R.id.clipboard_entry_image_content)
            expandView = view.findViewById<TextView>(R.id.clipboard_entry_expand).apply {
                setTextColor(withAlpha(itemTextColor, 0xB8))
                setOnClickListener { toggleExpanded() }
            }
            deleteButton = view.findViewById<ImageButton>(R.id.clipboard_entry_delete).apply {
                setColorFilter(withAlpha(itemTextColor, 0x99))
                setOnClickListener { deleteBoundEntry() }
            }
            clipboardLayoutParams.setItemProperties(view)
            val colors = Settings.getValues().mColors
            colors.setColor(pinnedIconView, ColorType.CLIPBOARD_PIN)
        }

        fun setContent(historyEntry: ClipboardHistoryEntry?) {
            boundEntry = historyEntry
            if (historyEntry == null) {
                itemView.tag = null
                return
            }
            itemView.tag = historyEntry.id
            val isFile = historyEntry.filename != null
            if (isFile) {
                historyEntry.setImageAndDescription(contentImageView, contentTextView)
            } else {
                // Keep the complete text; the collapsed view only limits the displayed lines.
                contentTextView.text = historyEntry.text.orEmpty()
            }
            pinnedIconView.visibility = if (historyEntry.isPinned) View.VISIBLE else View.GONE
            contentImageView.visibility = if (isFile) View.VISIBLE else View.GONE
            contentTextView.visibility = if (contentTextView.text.isNullOrEmpty()) View.GONE else View.VISIBLE

            val text = historyEntry.text
            val expandable = !isFile && text != null
                    && (text.contains('\n') || text.length > COLLAPSED_MAX_CHARS)
            if (expandable) {
                val expanded = historyEntry.id in expandedIds
                contentTextView.maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_MAX_LINES
                contentTextView.ellipsize = if (expanded) null else TextUtils.TruncateAt.END
                expandView.visibility = View.VISIBLE
                expandView.setText(if (expanded) R.string.clipboard_entry_show_less
                        else R.string.clipboard_entry_show_more)
            } else {
                contentTextView.maxLines = COLLAPSED_MAX_LINES
                contentTextView.ellipsize = TextUtils.TruncateAt.END
                expandView.visibility = View.GONE
            }
        }

        private fun toggleExpanded() {
            val entry = boundEntry ?: return
            if (!expandedIds.remove(entry.id)) expandedIds.add(entry.id)
            val pos = bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) notifyItemChanged(pos) else setContent(entry)
        }

        private fun deleteBoundEntry() {
            val entry = boundEntry ?: return
            val pos = bindingAdapterPosition
            val removed = clipboardHistoryManager?.removeEntryById(entry.id) == true
            if (removed) {
                expandedIds.remove(entry.id)
                boundEntry = null
                if (pos != RecyclerView.NO_POSITION) notifyItemRemoved(pos)
            } else if (pos != RecyclerView.NO_POSITION) {
                notifyItemChanged(pos)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                keyEventListener.onKeyDown(view.tag as Long)
            }
            return false
        }

        override fun onClick(view: View) {
            keyEventListener.onKeyUp(view.tag as Long)
        }

        override fun onLongClick(view: View): Boolean {
            clipboardHistoryManager?.toggleClipPinned(view.tag as Long)
            return true
        }
    }

    private fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    private companion object {
        const val COLLAPSED_MAX_LINES = 5
        const val COLLAPSED_MAX_CHARS = 160
    }
}
