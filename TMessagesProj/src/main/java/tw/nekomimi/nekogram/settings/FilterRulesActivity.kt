package tw.nekomimi.nekogram.settings

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.telegram.messenger.AndroidUtilities
import org.telegram.messenger.LocaleController
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.AlertDialog
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.ActionBar.Theme
import org.telegram.ui.Cells.HeaderCell
import org.telegram.ui.Cells.TextDetailSettingsCell
import org.telegram.ui.Cells.TextInfoPrivacyCell
import org.telegram.ui.Cells.TextSettingsCell
import org.telegram.ui.Components.BulletinFactory
import org.telegram.ui.Components.EditTextBoldCursor
import org.telegram.ui.Components.LayoutHelper
import org.telegram.ui.Components.RecyclerListView
import tw.nekomimi.nekogram.helpers.MessageFilterRules
import java.util.UUID
import java.util.regex.Pattern

/**
 * 消息过滤规则管理界面（移植自 Nnngram 的 FilterRulesActivity）。
 * 支持新增/编辑/启用停用/排序/删除，以及 JSON 导入导出。
 */
@SuppressLint("NotifyDataSetChanged")
class FilterRulesActivity : BaseFragment() {

    private val rules = mutableListOf<MessageFilterRules.Rule>()
    private var listView: RecyclerListView? = null
    private var adapter: ListAdapter? = null

    private var headerRow = -1
    private var addRow = -1
    private var rulesStartRow = -1
    private var rulesEndRow = -1
    private var hintRow = -1
    private var rowCount = 0

    override fun onFragmentCreate(): Boolean {
        rules.clear()
        rules.addAll(MessageFilterRules.loadRaw())
        updateRows()
        return super.onFragmentCreate()
    }

    override fun createView(context: Context): View {
        actionBar.setBackButtonImage(R.drawable.ic_ab_back)
        actionBar.setAllowOverlayTitle(true)
        actionBar.setTitle(LocaleController.getString(R.string.FilterRulesTitle))
        actionBar.setActionBarMenuOnItemClick(object : ActionBar.ActionBarMenuOnItemClick() {
            override fun onItemClick(id: Int) {
                if (id == -1) {
                    finishFragment()
                }
            }
        })
        val menu = actionBar.createMenu()
        menu.addItem(1, R.drawable.msg_add).setOnClickListener { showEditDialog(null) }
        menu.addItem(2, R.drawable.ic_ab_other).setOnClickListener { showImportExportMenu() }

        val container = FrameLayout(context)
        container.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray, resourcesProvider))

        val lv = RecyclerListView(context)
        lv.layoutManager = LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false)
        lv.setPadding(0, 0, 0, AndroidUtilities.dp(12f))
        lv.setClipToPadding(false)
        adapter = ListAdapter(context)
        lv.adapter = adapter
        lv.setOnItemClickListener { _, position -> onItemClick(position) }
        lv.setOnItemLongClickListener { _, position -> onItemLongClick(position) }
        container.addView(lv, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT.toFloat()))
        listView = lv

        fragmentView = container
        return container
    }

    private fun updateRows() {
        headerRow = 0
        addRow = 1
        rulesStartRow = 2
        rowCount = rulesStartRow + rules.size
        rulesEndRow = rowCount
        hintRow = rowCount
        rowCount += 1
        adapter?.notifyDataSetChanged()
    }

    private fun onItemClick(position: Int) {
        if (position == addRow) {
            showEditDialog(null)
        } else if (position in rulesStartRow until rulesEndRow) {
            showEditDialog(position - rulesStartRow)
        }
    }

    private fun onItemLongClick(position: Int): Boolean {
        if (position < rulesStartRow || position >= rulesEndRow) return false
        val idx = position - rulesStartRow
        val rule = rules[idx]
        val context = parentActivity ?: return false
        val toggleLabel = if (rule.enabled)
            LocaleController.getString(R.string.FilterRulesDisable)
        else
            LocaleController.getString(R.string.FilterRulesEnable)
        val deleteLabel = LocaleController.getString(R.string.Delete)
        val labels = mutableListOf<CharSequence>()
        val actions = mutableListOf<() -> Unit>()
        if (idx > 0) {
            labels.add(LocaleController.getString(R.string.FilterRulesMoveUp))
            actions.add {
                val tmp = rules[idx]; rules[idx] = rules[idx - 1]; rules[idx - 1] = tmp
                MessageFilterRules.save(rules)
                updateRows()
            }
        }
        if (idx < rules.size - 1) {
            labels.add(LocaleController.getString(R.string.FilterRulesMoveDown))
            actions.add {
                val tmp = rules[idx]; rules[idx] = rules[idx + 1]; rules[idx + 1] = tmp
                MessageFilterRules.save(rules)
                updateRows()
            }
        }
        labels.add(toggleLabel)
        actions.add {
            rules[idx] = rule.copy(enabled = !rule.enabled)
            MessageFilterRules.save(rules)
            adapter?.notifyItemChanged(position)
        }
        labels.add(deleteLabel)
        actions.add {
            AlertDialog.Builder(context, resourcesProvider).apply {
                setTitle(LocaleController.getString(R.string.FilterRulesDeleteTitle))
                setMessage(LocaleController.getString(R.string.FilterRulesDeleteConfirm))
                setPositiveButton(deleteLabel) { _, _ ->
                    rules.removeAt(idx)
                    MessageFilterRules.save(rules)
                    updateRows()
                }
                setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            }.show()
        }
        AlertDialog.Builder(context, resourcesProvider)
            .setItems(labels.toTypedArray()) { _, which -> actions[which].invoke() }
            .show()
        return true
    }

    private fun showImportExportMenu() {
        val context = parentActivity ?: return
        val exportLabel = LocaleController.getString(R.string.FilterRulesExport)
        val importLabel = LocaleController.getString(R.string.FilterRulesImport)
        AlertDialog.Builder(context, resourcesProvider)
            .setItems(arrayOf<CharSequence>(exportLabel, importLabel)) { _, which ->
                if (which == 0) exportRules() else showImportDialog()
            }.show()
    }

    private fun exportRules() {
        val context = parentActivity ?: return
        val json = JSONArray().apply { rules.forEach { put(it.toJson()) } }.toString(2)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Nekogram filter rules", json))
        BulletinFactory.of(this)
            .createSimpleBulletin(R.raw.copy, LocaleController.getString(R.string.FilterRulesExportCopied))
            .show()
    }

    private fun showImportDialog() {
        val context = parentActivity ?: return
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(24f), AndroidUtilities.dp(8f), AndroidUtilities.dp(24f), 0)
        }
        val edit = EditTextBoldCursor(context).apply {
            background = null
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f)
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
            setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
            setHintColor(Theme.getColor(Theme.key_dialogTextHint, resourcesProvider))
            setHintText(LocaleController.getString(R.string.FilterRulesImportHint))
            setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider),
            )
            maxLines = 12
            setHorizontallyScrolling(false)
        }
        container.addView(edit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT))

        AlertDialog.Builder(context, resourcesProvider)
            .setTitle(LocaleController.getString(R.string.FilterRulesImport))
            .setView(container)
            .setPositiveButton(LocaleController.getString(R.string.Save)) { _, _ ->
                val json = edit.text?.toString()?.trim().orEmpty()
                val parsed = runCatching {
                    val arr = JSONArray(json)
                    (0 until arr.length()).map { MessageFilterRules.Rule.fromJson(arr.getJSONObject(it)) }
                }.getOrNull()
                if (parsed == null) {
                    BulletinFactory.of(this)
                        .createErrorBulletin(LocaleController.getString(R.string.FilterRulesImportFailed))
                        .show()
                } else {
                    rules.clear()
                    rules.addAll(parsed)
                    MessageFilterRules.save(rules)
                    updateRows()
                }
            }
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .show()
    }

    private fun showEditDialog(editIndex: Int?) {
        val context = parentActivity ?: return
        val editing = editIndex?.let { rules[it] }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(AndroidUtilities.dp(24f), 0, AndroidUtilities.dp(24f), 0)
        }

        fun addLabel(text: String) {
            container.addView(TextView(context).apply {
                setText(text)
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f)
                setTextColor(Theme.getColor(Theme.key_dialogTextGray2, resourcesProvider))
                setPadding(0, AndroidUtilities.dp(12f), 0, AndroidUtilities.dp(4f))
            })
        }

        addLabel(LocaleController.getString(R.string.FilterRulesMatchType))
        val matchGroup = RadioGroup(context)
        val matchLabels = mapOf(
            MessageFilterRules.MATCH_CONTAINS to LocaleController.getString(R.string.FilterRulesMatchContains),
            MessageFilterRules.MATCH_REGEX to LocaleController.getString(R.string.FilterRulesMatchRegex),
            MessageFilterRules.MATCH_SENDER_ID to LocaleController.getString(R.string.FilterRulesMatchSenderId),
            MessageFilterRules.MATCH_VIA_BOT to LocaleController.getString(R.string.FilterRulesMatchViaBot),
        )
        matchLabels.forEach { (type, label) ->
            matchGroup.addView(RadioButton(context).apply {
                id = type + 1000
                text = label
                isChecked = (editing?.matchType ?: MessageFilterRules.MATCH_CONTAINS) == type
                setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
                buttonTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(
                        Theme.getColor(Theme.key_dialogRadioBackgroundChecked, resourcesProvider),
                        Theme.getColor(Theme.key_dialogRadioBackground, resourcesProvider),
                    ),
                )
            })
        }
        container.addView(matchGroup)

        addLabel(LocaleController.getString(R.string.FilterRulesMatchValue))
        val valueEdit = EditTextBoldCursor(context).apply {
            background = null
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
            setCursorColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
            setHintColor(Theme.getColor(Theme.key_dialogTextHint, resourcesProvider))
            setCursorSize(AndroidUtilities.dp(20f))
            setCursorWidth(1.5f)
            setLineColors(
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, resourcesProvider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, resourcesProvider),
                Theme.getColor(Theme.key_text_RedRegular, resourcesProvider),
            )
            setText(editing?.matchValue ?: "")
            setHintText(LocaleController.getString(R.string.FilterRulesMatchValueHint))
        }
        container.addView(valueEdit, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 40))

        val caseInsensitiveBox = CheckBox(context).apply {
            text = LocaleController.getString(R.string.FilterRulesCaseInsensitive)
            isChecked = editing?.caseInsensitive ?: false
            setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
            buttonTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(
                    Theme.getColor(Theme.key_dialogCheckboxSquareBackground, resourcesProvider),
                    Theme.getColor(Theme.key_dialogCheckboxSquareUnchecked, resourcesProvider),
                ),
            )
        }
        container.addView(caseInsensitiveBox)

        addLabel(LocaleController.getString(R.string.FilterRulesAction))
        val actionGroup = RadioGroup(context)
        val actionLabels = mapOf(
            MessageFilterRules.ACTION_HIDE to LocaleController.getString(R.string.FilterRulesActionHide),
            MessageFilterRules.ACTION_COLLAPSE to LocaleController.getString(R.string.FilterRulesActionCollapse),
            MessageFilterRules.ACTION_SPOILER to LocaleController.getString(R.string.FilterRulesActionSpoiler),
        )
        actionLabels.forEach { (act, label) ->
            actionGroup.addView(RadioButton(context).apply {
                id = act + 2000
                text = label
                isChecked = (editing?.action ?: MessageFilterRules.ACTION_HIDE) == act
                setTextColor(Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider))
                buttonTintList = ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(
                        Theme.getColor(Theme.key_dialogRadioBackgroundChecked, resourcesProvider),
                        Theme.getColor(Theme.key_dialogRadioBackground, resourcesProvider),
                    ),
                )
            })
        }
        container.addView(actionGroup)

        AlertDialog.Builder(context, resourcesProvider).apply {
            setTitle(
                if (editing == null)
                    LocaleController.getString(R.string.FilterRulesAdd)
                else
                    LocaleController.getString(R.string.FilterRulesEdit)
            )
            setView(container)
            setPositiveButton(LocaleController.getString(R.string.Save)) { _, _ ->
                val value = valueEdit.text?.toString()?.trim().orEmpty()
                if (value.isEmpty()) return@setPositiveButton
                val matchType = matchGroup.checkedRadioButtonId.takeIf { it != -1 }?.let { it - 1000 }
                    ?: MessageFilterRules.MATCH_CONTAINS
                val action = actionGroup.checkedRadioButtonId.takeIf { it != -1 }?.let { it - 2000 }
                    ?: MessageFilterRules.ACTION_HIDE
                if (matchType == MessageFilterRules.MATCH_REGEX) {
                    runCatching { Pattern.compile(value) }.onFailure {
                        BulletinFactory.of(this@FilterRulesActivity)
                            .createErrorBulletin(LocaleController.getString(R.string.InvalidPattern))
                            .show()
                        return@setPositiveButton
                    }
                }
                if (matchType == MessageFilterRules.MATCH_SENDER_ID && value.toLongOrNull() == null) {
                    BulletinFactory.of(this@FilterRulesActivity)
                        .createErrorBulletin(LocaleController.getString(R.string.FilterRulesSenderIdInvalid))
                        .show()
                    return@setPositiveButton
                }
                if (matchType == MessageFilterRules.MATCH_VIA_BOT
                    && value != "*" && value.toLongOrNull() == null
                ) {
                    BulletinFactory.of(this@FilterRulesActivity)
                        .createErrorBulletin(LocaleController.getString(R.string.FilterRulesViaBotInvalid))
                        .show()
                    return@setPositiveButton
                }
                val newRule = MessageFilterRules.Rule(
                    id = editing?.id ?: UUID.randomUUID().toString(),
                    matchType = matchType,
                    matchValue = value,
                    action = action,
                    enabled = editing?.enabled ?: true,
                    caseInsensitive = caseInsensitiveBox.isChecked,
                )
                if (editing == null) rules.add(newRule) else rules[editIndex!!] = newRule
                MessageFilterRules.save(rules)
                updateRows()
            }
            setNegativeButton(LocaleController.getString(R.string.Cancel), null)
        }.show()
    }

    private fun describeRule(r: MessageFilterRules.Rule): String {
        val actionLabel = when (r.action) {
            MessageFilterRules.ACTION_HIDE -> LocaleController.getString(R.string.FilterRulesActionHide)
            MessageFilterRules.ACTION_COLLAPSE -> LocaleController.getString(R.string.FilterRulesActionCollapse)
            MessageFilterRules.ACTION_SPOILER -> LocaleController.getString(R.string.FilterRulesActionSpoiler)
            else -> ""
        }
        val typeLabel = when (r.matchType) {
            MessageFilterRules.MATCH_CONTAINS -> LocaleController.getString(R.string.FilterRulesMatchContains)
            MessageFilterRules.MATCH_REGEX -> LocaleController.getString(R.string.FilterRulesMatchRegex)
            MessageFilterRules.MATCH_SENDER_ID -> LocaleController.getString(R.string.FilterRulesMatchSenderId)
            MessageFilterRules.MATCH_VIA_BOT -> LocaleController.getString(R.string.FilterRulesMatchViaBot)
            else -> ""
        }
        val base = "$typeLabel · $actionLabel"
        return if (r.enabled) base
        else base + " · " + LocaleController.getString(R.string.FilterRulesDisabled)
    }

    private inner class ListAdapter(context: Context) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private val mContext: Context = context

        init {
            setHasStableIds(false)
        }

        override fun getItemCount(): Int = rowCount

        override fun getItemViewType(position: Int): Int = when (position) {
            headerRow -> TYPE_HEADER
            addRow -> TYPE_SETTINGS
            hintRow -> TYPE_INFO_PRIVACY
            else -> TYPE_DETAIL
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view: View = when (viewType) {
                TYPE_HEADER -> HeaderCell(mContext)
                TYPE_SETTINGS -> TextSettingsCell(mContext)
                TYPE_DETAIL -> TextDetailSettingsCell(mContext)
                else -> TextInfoPrivacyCell(mContext)
            }
            view.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            return object : RecyclerView.ViewHolder(view) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder.itemViewType) {
                TYPE_HEADER -> (holder.itemView as HeaderCell)
                    .setText(LocaleController.getString(R.string.FilterRulesTitle))
                TYPE_SETTINGS -> {
                    val cell = holder.itemView as TextSettingsCell
                    cell.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlueText))
                    cell.setText(LocaleController.getString(R.string.FilterRulesAdd), true)
                }
                TYPE_DETAIL -> {
                    val cell = holder.itemView as TextDetailSettingsCell
                    val idx = position - rulesStartRow
                    val rule = rules[idx]
                    val title = if (rule.matchType == MessageFilterRules.MATCH_SENDER_ID)
                        rule.matchValue
                    else
                        rule.matchValue.take(40)
                    cell.setTextAndValue(title, describeRule(rule), position != rulesEndRow - 1)
                }
                else -> {
                    val cell = holder.itemView as TextInfoPrivacyCell
                    cell.setText(LocaleController.getString(R.string.FilterRulesHint))
                    cell.setBackground(
                        Theme.getThemedDrawable(
                            mContext,
                            R.drawable.greydivider_bottom,
                            Theme.key_windowBackgroundGrayShadow
                        )
                    )
                }
            }
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_SETTINGS = 1
        private const val TYPE_DETAIL = 2
        private const val TYPE_INFO_PRIVACY = 3
    }
}
