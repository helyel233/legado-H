package io.legado.app.ui.widget.compose

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.R

private const val MAX_SAVEABLE_MULTI_CHOICE_ITEMS = 128
private const val MAX_ACTION_LIST_ITEMS = 64

class ComposeMultiChoiceDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var onPositive: ((BooleanArray) -> Unit)? = null
    private var onItemCheckedChange: ((Int, Boolean) -> Unit)? = null
    private var onNeutral: (() -> Unit)? = null
    private var onDismissAction: (() -> Unit)? = null
    private var handledAction = false

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!handledAction) onDismissAction?.invoke()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                DismissWhenCallbackMissing(
                    missing = onPositive == null && onItemCheckedChange == null,
                    dismiss = ::dismissAllowingStateLoss
                )
                val style = rememberAppDialogStyle()
                val itemLabels = remember {
                    args.getStringArrayList(ARG_LABELS)?.toList().orEmpty()
                }
                val initialCheckedValues = remember(itemLabels) {
                    val initialChecked = args.getBooleanArray(ARG_CHECKED) ?: booleanArrayOf()
                    List(itemLabels.size) { index -> initialChecked.getOrNull(index) ?: false }
                }
                val saveCheckedState = itemLabels.size <= MAX_SAVEABLE_MULTI_CHOICE_ITEMS
                val saveableChecked = if (saveCheckedState) {
                    rememberSaveable(itemLabels) { mutableStateOf(initialCheckedValues) }
                } else {
                    null
                }
                val localChecked = if (saveCheckedState) {
                    null
                } else {
                    remember(itemLabels) {
                        mutableStateListOf<Boolean>().apply { addAll(initialCheckedValues) }
                    }
                }
                val positiveText = args.getString(ARG_POSITIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.ok) }
                val negativeText = args.getString(ARG_NEGATIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.cancel) }
                val neutralText = args.getString(ARG_NEUTRAL_TEXT)?.takeIf { it.isNotBlank() }
                val canSubmit = onPositive != null
                AppDialogFrame(
                    title = args.getString(ARG_TITLE).orEmpty(),
                    message = args.getString(ARG_MESSAGE),
                    scrollContent = false,
                    content = {
                        val palette = style.toMiuixPalette()
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(itemLabels) { index, label ->
                                LegadoMiuixChoiceRow(
                                    text = label,
                                    selected = saveableChecked?.value?.getOrNull(index)
                                        ?: localChecked?.getOrNull(index)
                                        ?: false,
                                    palette = palette,
                                    onClick = {
                                        if (index in itemLabels.indices) {
                                            val nextChecked = !(saveableChecked?.value?.getOrNull(index)
                                                ?: localChecked?.getOrNull(index)
                                                ?: false)
                                            val state = saveableChecked
                                            if (state != null) {
                                                state.value = state.value.toggleAt(index, itemLabels.size)
                                            } else {
                                                localChecked?.let { values ->
                                                    if (index in values.indices) {
                                                        values[index] = nextChecked
                                                    }
                                                }
                                            }
                                            onItemCheckedChange?.invoke(index, nextChecked)
                                        }
                                    },
                                    minHeight = 42.dp
                                )
                            }
                        }
                    },
                    actions = {
                        val palette = style.toMiuixPalette()
                        val neutralCallback = onNeutral
                        if (neutralText != null && neutralCallback != null) {
                            LegadoMiuixActionButton(
                                text = neutralText,
                                palette = palette,
                                onClick = {
                                    handledAction = true
                                    dismissAllowingStateLoss()
                                    neutralCallback.invoke()
                                },
                                cornerRadius = style.actionRadius
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        LegadoMiuixActionButton(
                            text = negativeText,
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() },
                            cornerRadius = style.actionRadius
                        )
                        if (canSubmit) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = positiveText,
                                palette = palette,
                                onClick = {
                                    val result = BooleanArray(itemLabels.size) { index ->
                                        saveableChecked?.value?.getOrNull(index)
                                            ?: localChecked?.getOrNull(index)
                                            ?: false
                                    }
                                    handledAction = true
                                    dismissAllowingStateLoss()
                                    onPositive?.invoke(result)
                                },
                                primary = true,
                                cornerRadius = style.actionRadius
                            )
                        }
                    }
                )
            }
        }
    }

    companion object {
        fun create(
            title: String,
            labels: List<String>,
            checked: BooleanArray,
            message: String? = null,
            positiveText: String,
            negativeText: String,
            neutralText: String? = null,
            onItemCheckedChange: ((Int, Boolean) -> Unit)? = null,
            onDismissAction: (() -> Unit)? = null,
            onNeutral: (() -> Unit)? = null,
            onPositive: ((BooleanArray) -> Unit)? = null
        ): ComposeMultiChoiceDialog {
            val safeLabels = labels.toList()
            return ComposeMultiChoiceDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putStringArrayList(ARG_LABELS, ArrayList(safeLabels))
                    putBooleanArray(ARG_CHECKED, checked.copyOf())
                    putString(ARG_MESSAGE, message)
                    putString(ARG_POSITIVE_TEXT, positiveText)
                    putString(ARG_NEGATIVE_TEXT, negativeText)
                    putString(ARG_NEUTRAL_TEXT, neutralText)
                }
                this.onPositive = onPositive
                this.onItemCheckedChange = onItemCheckedChange
                this.onNeutral = onNeutral
                this.onDismissAction = onDismissAction
            }
        }

        private const val ARG_TITLE = "title"
        private const val ARG_LABELS = "labels"
        private const val ARG_CHECKED = "checked"
        private const val ARG_MESSAGE = "message"
        private const val ARG_POSITIVE_TEXT = "positiveText"
        private const val ARG_NEGATIVE_TEXT = "negativeText"
        private const val ARG_NEUTRAL_TEXT = "neutralText"
    }
}

internal fun List<Boolean>.toggleAt(index: Int, size: Int): List<Boolean> {
    if (index !in 0 until size) return this
    return MutableList(size) { i -> getOrNull(i) ?: false }.apply {
        this[index] = !this[index]
    }
}

class ComposeConfirmDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Confirm

    private var onPositive: (() -> Unit)? = null
    private var onPositiveWithCheck: ((Boolean) -> Unit)? = null
    private var onNegative: (() -> Unit)? = null
    private var onNeutral: (() -> Unit)? = null
    private var onDismissAction: (() -> Unit)? = null
    private var handledAction = false

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (!handledAction) onDismissAction?.invoke()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val positiveText = args.getString(ARG_POSITIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.ok) }
                val negativeText = args.getString(ARG_NEGATIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.cancel) }
                val neutralText = args.getString(ARG_NEUTRAL_TEXT)?.takeIf { it.isNotBlank() }
                val dangerPositive = args.getBoolean(ARG_DANGER_POSITIVE)
                val positiveRequiresCallback = args.getBoolean(ARG_POSITIVE_REQUIRES_CALLBACK, true)
                val negativeRequiresCallback = args.getBoolean(ARG_NEGATIVE_REQUIRES_CALLBACK, false)
                val messageInContent = args.getBoolean(ARG_MESSAGE_IN_CONTENT)
                val showNegative = args.getBoolean(ARG_SHOW_NEGATIVE, true)
                val advancedToggleTitle = args.getString(ARG_ADVANCED_TOGGLE_TITLE)
                    ?.takeIf { it.isNotBlank() }
                val advancedCheckboxLabel = args.getString(ARG_ADVANCED_CHECKBOX_LABEL)
                    ?.takeIf { it.isNotBlank() }
                val advancedCheckboxDefault = args.getBoolean(ARG_ADVANCED_CHECKBOX_DEFAULT, false)
                val directCheckbox = args.getBoolean(ARG_DIRECT_CHECKBOX, false)
                var advancedExpanded by rememberSaveable { mutableStateOf(false) }
                var advancedChecked by rememberSaveable { mutableStateOf(advancedCheckboxDefault) }
                val hasPositiveCallback = onPositive != null || onPositiveWithCheck != null
                DismissWhenCallbackMissing(
                    missing = positiveRequiresCallback && !hasPositiveCallback ||
                        negativeRequiresCallback && onNegative == null,
                    dismiss = ::dismissAllowingStateLoss
                )
                AppDialogFrame(
                    title = args.getString(ARG_TITLE).orEmpty(),
                    message = args.getString(ARG_MESSAGE),
                    messageInContent = messageInContent,
                    content = {
                        if (advancedCheckboxLabel != null) {
                            val toggleTitle = advancedToggleTitle
                                ?: stringResource(R.string.restore_advanced_options)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            ) {
                                if (!directCheckbox) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(style.actionRadius))
                                            .clickable { advancedExpanded = !advancedExpanded }
                                            .padding(vertical = 6.dp, horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (advancedExpanded) "▾ $toggleTitle" else "▸ $toggleTitle",
                                            color = style.secondaryText,
                                            fontFamily = style.bodyFontFamily,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                if (directCheckbox || advancedExpanded) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(style.actionRadius))
                                            .clickable { advancedChecked = !advancedChecked }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = advancedChecked,
                                            onCheckedChange = { advancedChecked = it },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = style.accent,
                                                uncheckedColor = style.secondaryText,
                                                checkmarkColor = style.surface
                                            )
                                        )
                                        Text(
                                            text = advancedCheckboxLabel,
                                            color = style.primaryText,
                                            fontFamily = style.bodyFontFamily,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        val palette = style.toMiuixPalette()
                        var hasPriorAction = false
                        val neutralCallback = onNeutral
                        if (neutralText != null && neutralCallback != null) {
                            LegadoMiuixActionButton(
                                text = neutralText,
                                palette = palette,
                                onClick = {
                                    if (handledAction) return@LegadoMiuixActionButton
                                    handledAction = true
                                    dismissAllowingStateLoss()
                                    neutralCallback.invoke()
                                },
                                cornerRadius = style.actionRadius
                            )
                            hasPriorAction = true
                        }
                        val negativeCallback = onNegative
                        if (showNegative && (!negativeRequiresCallback || negativeCallback != null)) {
                            if (hasPriorAction) {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            LegadoMiuixActionButton(
                                text = negativeText,
                                palette = palette,
                                onClick = {
                                    if (handledAction) return@LegadoMiuixActionButton
                                    if (negativeCallback != null) handledAction = true
                                    dismissAllowingStateLoss()
                                    negativeCallback?.invoke()
                                },
                                cornerRadius = style.actionRadius
                            )
                            hasPriorAction = true
                        }
                        val positiveCallback = onPositive
                        val positiveWithCheckCallback = onPositiveWithCheck
                        if (!positiveRequiresCallback || positiveCallback != null || positiveWithCheckCallback != null) {
                            if (hasPriorAction) {
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            LegadoMiuixActionButton(
                                text = positiveText,
                                palette = palette,
                                onClick = {
                                    if (handledAction) return@LegadoMiuixActionButton
                                    handledAction = true
                                    dismissAllowingStateLoss()
                                    positiveWithCheckCallback?.invoke(advancedChecked)
                                        ?: positiveCallback?.invoke()
                                },
                                primary = !dangerPositive,
                                danger = dangerPositive,
                                cornerRadius = style.actionRadius
                            )
                        }
                    }
                )
            }
        }
    }

    companion object {
        /**
         * Lambda callbacks are intentionally transient. If Android recreates the dialog,
         * action buttons with lost callbacks are hidden instead of running stale work.
         */
        fun create(
            title: String,
            message: String? = null,
            positiveText: String,
            negativeText: String,
            neutralText: String? = null,
            dangerPositive: Boolean = false,
            positiveRequiresCallback: Boolean = true,
            negativeRequiresCallback: Boolean = false,
            messageInContent: Boolean = false,
            showNegative: Boolean = true,
            onPositive: (() -> Unit)? = null,
            onNegative: (() -> Unit)? = null,
            onNeutral: (() -> Unit)? = null,
            onDismissAction: (() -> Unit)? = null,
            advancedToggleTitle: CharSequence? = null,
            advancedCheckboxLabel: CharSequence? = null,
            advancedCheckboxDefault: Boolean = false,
            directCheckbox: Boolean = false,
            onPositiveWithCheck: ((Boolean) -> Unit)? = null
        ): ComposeConfirmDialog {
            return ComposeConfirmDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putString(ARG_MESSAGE, message)
                    putString(ARG_POSITIVE_TEXT, positiveText)
                    putString(ARG_NEGATIVE_TEXT, negativeText)
                    putString(ARG_NEUTRAL_TEXT, neutralText)
                    putBoolean(ARG_DANGER_POSITIVE, dangerPositive)
                    putBoolean(ARG_POSITIVE_REQUIRES_CALLBACK, positiveRequiresCallback)
                    putBoolean(ARG_NEGATIVE_REQUIRES_CALLBACK, negativeRequiresCallback)
                    putBoolean(ARG_MESSAGE_IN_CONTENT, messageInContent)
                    putBoolean(ARG_SHOW_NEGATIVE, showNegative)
                    putString(ARG_ADVANCED_TOGGLE_TITLE, advancedToggleTitle?.toString())
                    putString(ARG_ADVANCED_CHECKBOX_LABEL, advancedCheckboxLabel?.toString())
                    putBoolean(ARG_ADVANCED_CHECKBOX_DEFAULT, advancedCheckboxDefault)
                    putBoolean(ARG_DIRECT_CHECKBOX, directCheckbox)
                }
                this.onPositive = onPositive
                this.onPositiveWithCheck = onPositiveWithCheck
                this.onNegative = onNegative
                this.onNeutral = onNeutral
                this.onDismissAction = onDismissAction
            }
        }

        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"
        private const val ARG_POSITIVE_TEXT = "positiveText"
        private const val ARG_NEGATIVE_TEXT = "negativeText"
        private const val ARG_NEUTRAL_TEXT = "neutralText"
        private const val ARG_DANGER_POSITIVE = "dangerPositive"
        private const val ARG_POSITIVE_REQUIRES_CALLBACK = "positiveRequiresCallback"
        private const val ARG_NEGATIVE_REQUIRES_CALLBACK = "negativeRequiresCallback"
        private const val ARG_MESSAGE_IN_CONTENT = "messageInContent"
        private const val ARG_SHOW_NEGATIVE = "showNegative"
        private const val ARG_ADVANCED_TOGGLE_TITLE = "advancedToggleTitle"
        private const val ARG_ADVANCED_CHECKBOX_LABEL = "advancedCheckboxLabel"
        private const val ARG_ADVANCED_CHECKBOX_DEFAULT = "advancedCheckboxDefault"
        private const val ARG_DIRECT_CHECKBOX = "directCheckbox"
    }
}

class ComposeSingleChoiceDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var onPositive: ((Int) -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                DismissWhenCallbackMissing(
                    missing = onPositive == null,
                    dismiss = ::dismissAllowingStateLoss
                )
                val style = rememberAppDialogStyle()
                val itemLabels = remember {
                    args.getStringArrayList(ARG_LABELS)?.toList().orEmpty()
                }
                val itemDescriptions = remember {
                    args.getStringArrayList(ARG_DESCRIPTIONS)?.toList().orEmpty()
                }
                val allowNoSelection = args.getBoolean(ARG_ALLOW_NO_SELECTION)
                var selectedIndex by rememberSaveable {
                    mutableStateOf(args.getInt(ARG_SELECTED_INDEX).coerceIn(-1, itemLabels.lastIndex))
                }
                val positiveText = args.getString(ARG_POSITIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.ok) }
                val negativeText = args.getString(ARG_NEGATIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.cancel) }
                val canSubmit = onPositive != null &&
                    (allowNoSelection || selectedIndex in itemLabels.indices)
                AppDialogFrame(
                    title = args.getString(ARG_TITLE).orEmpty(),
                    message = args.getString(ARG_MESSAGE),
                    scrollContent = false,
                    content = {
                        val palette = style.toMiuixPalette()
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(itemLabels) { index, label ->
                                val itemDescription = itemDescriptions.getOrNull(index)?.takeIf { it.isNotBlank() }
                                LegadoMiuixChoiceRow(
                                    text = label,
                                    selected = selectedIndex == index,
                                    palette = palette,
                                    onClick = { selectedIndex = index },
                                    description = itemDescription,
                                    textAlign = if (itemDescriptions.isNotEmpty()) TextAlign.Start else TextAlign.Center,
                                    minHeight = 42.dp
                                )
                            }
                        }
                    },
                    actions = {
                        val palette = style.toMiuixPalette()
                        LegadoMiuixActionButton(
                            text = negativeText,
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() },
                            cornerRadius = style.actionRadius
                        )
                        if (canSubmit) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LegadoMiuixActionButton(
                                text = positiveText,
                                palette = palette,
                                onClick = {
                                    dismissAllowingStateLoss()
                                    onPositive?.invoke(selectedIndex)
                                },
                                primary = true,
                                cornerRadius = style.actionRadius
                            )
                        }
                    }
                )
            }
        }
    }

    companion object {
        /**
         * Lambda callbacks are intentionally transient. If Android recreates the dialog,
         * the confirm action is hidden unless a callback is still attached.
         */
        fun create(
            title: String,
            labels: List<String>,
            selectedIndex: Int,
            message: String? = null,
            descriptions: List<String> = emptyList(),
            positiveText: String,
            negativeText: String,
            allowNoSelection: Boolean = false,
            onPositive: (Int) -> Unit
        ): ComposeSingleChoiceDialog {
            val safeLabels = labels.toList()
            val safeDescriptions = descriptions.toList()
            return ComposeSingleChoiceDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putStringArrayList(ARG_LABELS, ArrayList(safeLabels))
                    putStringArrayList(ARG_DESCRIPTIONS, ArrayList(safeDescriptions))
                    putInt(ARG_SELECTED_INDEX, selectedIndex)
                    putString(ARG_MESSAGE, message)
                    putString(ARG_POSITIVE_TEXT, positiveText)
                    putString(ARG_NEGATIVE_TEXT, negativeText)
                    putBoolean(ARG_ALLOW_NO_SELECTION, allowNoSelection)
                }
                this.onPositive = onPositive
            }
        }

        private const val ARG_TITLE = "title"
        private const val ARG_LABELS = "labels"
        private const val ARG_DESCRIPTIONS = "descriptions"
        private const val ARG_SELECTED_INDEX = "selectedIndex"
        private const val ARG_MESSAGE = "message"
        private const val ARG_POSITIVE_TEXT = "positiveText"
        private const val ARG_NEGATIVE_TEXT = "negativeText"
        private const val ARG_ALLOW_NO_SELECTION = "allowNoSelection"
    }
}

class ComposeActionListDialog : ComposeDialogFragment() {

    override val dialogSize: AppDialogSize = AppDialogSize.Form

    private var onSelected: ((Int) -> Unit)? = null
    private var isChecked: ((Int) -> Boolean)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                DismissWhenCallbackMissing(
                    missing = onSelected == null,
                    dismiss = ::dismissAllowingStateLoss
                )
                val style = rememberAppDialogStyle()
                val itemLabels = remember {
                    args.getStringArrayList(ARG_LABELS)?.toList().orEmpty()
                }
                val itemDescriptions = remember {
                    args.getStringArrayList(ARG_DESCRIPTIONS)?.toList().orEmpty()
                }
                val dangerIndices = remember {
                    args.getIntegerArrayList(ARG_DANGER_INDICES)?.toSet().orEmpty()
                }
                val negativeText = args.getString(ARG_NEGATIVE_TEXT)
                    .orEmpty()
                    .ifBlank { stringResource(R.string.cancel) }
                val canSelect = onSelected != null
                val toggleIndices = remember {
                    args.getIntegerArrayList(ARG_TOGGLE_INDICES)?.toSet().orEmpty()
                }
                var checkedStates by remember {
                    mutableStateOf(itemLabels.indices.map { index -> isChecked?.invoke(index) ?: false })
                }
                AppDialogFrame(
                    title = args.getString(ARG_TITLE).orEmpty(),
                    message = args.getString(ARG_MESSAGE),
                    scrollContent = false,
                    content = {
                        val palette = style.toMiuixPalette()
                        if (canSelect) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(itemLabels) { index, label ->
                                    if (index in toggleIndices) {
                                        val checked = checkedStates.getOrNull(index) ?: false
                                        ComposeActionListToggleRow(
                                            label = label,
                                            description = itemDescriptions.getOrNull(index),
                                            checked = checked,
                                            palette = palette,
                                            cornerRadius = style.actionRadius,
                                            onToggle = {
                                                onSelected?.invoke(index)
                                                checkedStates = checkedStates.toMutableList().also {
                                                    it[index] = isChecked?.invoke(index) ?: !checked
                                                }
                                            }
                                        )
                                    } else {
                                        LegadoMiuixActionRow(
                                            text = label,
                                            palette = palette,
                                            onClick = {
                                                dismissAllowingStateLoss()
                                                onSelected?.invoke(index)
                                            },
                                            description = itemDescriptions.getOrNull(index),
                                            danger = index in dangerIndices,
                                            cornerRadius = style.actionRadius
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        val palette = style.toMiuixPalette()
                        LegadoMiuixActionButton(
                            text = negativeText,
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() },
                            cornerRadius = style.actionRadius
                        )
                    }
                )
            }
        }
    }

    companion object {
        fun create(
            title: String,
            labels: List<String>,
            message: String? = null,
            descriptions: List<String> = emptyList(),
            dangerIndices: Set<Int> = emptySet(),
            toggleIndices: Set<Int> = emptySet(),
            isChecked: ((Int) -> Boolean)? = null,
            negativeText: String,
            onSelected: (Int) -> Unit
        ): ComposeActionListDialog {
            require(labels.size <= MAX_ACTION_LIST_ITEMS) {
                "ComposeActionListDialog is for small action menus only."
            }
            val safeLabels = labels.toList()
            val safeDescriptions = List(safeLabels.size) { index ->
                descriptions.getOrNull(index).orEmpty()
            }
            val safeDangerIndices = dangerIndices.filterTo(linkedSetOf()) {
                it in safeLabels.indices
            }
            val safeToggleIndices = toggleIndices.filterTo(linkedSetOf()) {
                it in safeLabels.indices
            }
            return ComposeActionListDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putStringArrayList(ARG_LABELS, ArrayList(safeLabels))
                    putString(ARG_MESSAGE, message)
                    putStringArrayList(ARG_DESCRIPTIONS, ArrayList(safeDescriptions))
                    putIntegerArrayList(ARG_DANGER_INDICES, ArrayList(safeDangerIndices))
                    putIntegerArrayList(ARG_TOGGLE_INDICES, ArrayList(safeToggleIndices))
                    putString(ARG_NEGATIVE_TEXT, negativeText)
                }
                this.onSelected = onSelected
                this.isChecked = isChecked
            }
        }

        private const val ARG_TITLE = "title"
        private const val ARG_LABELS = "labels"
        private const val ARG_MESSAGE = "message"
        private const val ARG_DESCRIPTIONS = "descriptions"
        private const val ARG_DANGER_INDICES = "dangerIndices"
        private const val ARG_TOGGLE_INDICES = "toggleIndices"
        private const val ARG_NEGATIVE_TEXT = "negativeText"
    }
}

/**
 * 动作列表中的切换项：带开关状态，点击后不关闭弹窗，与普通动作项在 UI 上区分
 */
@Composable
private fun ComposeActionListToggleRow(
    label: String,
    description: String?,
    checked: Boolean,
    palette: LegadoMiuixPalette,
    cornerRadius: Dp,
    onToggle: () -> Unit
) {
    LegadoMiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        color = palette.surfaceVariant,
        contentColor = palette.primaryText,
        cornerRadius = cornerRadius,
        insidePadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = if (checked) palette.primaryText else palette.secondaryText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                description?.takeIf { it.isNotBlank() }?.let {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = it,
                        color = palette.secondaryText,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            LegadoMiuixSwitch(
                checked = checked,
                onCheckedChange = { onToggle() },
                palette = palette
            )
        }
    }
}
