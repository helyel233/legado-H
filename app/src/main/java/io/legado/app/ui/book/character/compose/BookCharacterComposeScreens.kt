package io.legado.app.ui.book.character.compose

import android.widget.ImageView
import androidx.activity.OnBackPressedCallback
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogTextField
import io.legado.app.ui.widget.compose.AppElevationTokens
import io.legado.app.ui.widget.compose.releaseComposeImage
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.data.entities.BookCharacter
import io.legado.app.data.entities.BookCharacterRelation
import io.legado.app.help.character.BookCharacterProfileMeta
import io.legado.app.help.readaloud.speech.SpeechEmotion
import io.legado.app.help.readaloud.speech.SpeechRoute
import io.legado.app.help.readaloud.speech.SpeechVoiceEngineGroup
import io.legado.app.help.readaloud.speech.SpeechVoiceOption
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.ImageLoader
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.composeActionRadius
import io.legado.app.lib.theme.composePanelRadius
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.ui.book.read.config.SpeechVoiceRoutePickerDialog
import io.legado.app.ui.book.read.config.speechRouteSummary
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.LegadoMiuixSlider
import io.legado.app.utils.ColorUtils
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import splitties.init.appCtx
import io.legado.app.ui.widget.compose.AppStrokeTokens

@Immutable
data class CharacterColors(
    val accent: Color,
    val page: Color,
    val card: Color,
    val cardAlt: Color,
    val text: Color,
    val subText: Color,
    val stroke: Color,
    val danger: Color
)

@Immutable
data class CharacterStyle(
    val colors: CharacterColors,
    val radius: androidx.compose.ui.unit.Dp = 22.dp,
    val smallRadius: androidx.compose.ui.unit.Dp = 14.dp
)

@Stable
@Composable
fun rememberCharacterStyle(): CharacterStyle {
    val tokens = io.legado.app.ui.widget.compose.LocalLegadoTokens.current
        ?: io.legado.app.lib.theme.rememberResolvedThemeTokens()
    return remember(tokens.signature) {
        val c = tokens.colors
        val cardAlt = if (tokens.env.isEInk) c.cardArgb else ColorUtils.blendColors(c.cardArgb, c.accentArgb, if (tokens.env.isNight) 0.18f else 0.08f)
        CharacterStyle(
            colors = CharacterColors(
                accent = Color(c.accentArgb),
                page = Color(c.backgroundArgb),
                card = Color(c.cardArgb),
                cardAlt = Color(cardAlt),
                text = Color(c.primaryTextArgb),
                subText = Color(c.secondaryTextArgb),
                stroke = Color(c.borderArgb ?: c.dividerArgb),
                danger = Color(c.dangerArgb)
            ),
            radius = tokens.corners.panelRadiusDp.dp,
            smallRadius = tokens.corners.actionRadiusDp.dp
        )
    }
}

private fun CharacterStyle.toCharacterMiuixPalette(): LegadoMiuixPalette {
    return LegadoMiuixPalette(
        accent = colors.accent,
        surface = colors.page,
        surfaceVariant = colors.cardAlt,
        primaryText = colors.text,
        secondaryText = colors.subText,
        danger = colors.danger
    )
}

data class CharacterEditDraft(
    val name: String = "",
    val avatar: String = "",
    val gender: String = BookCharacter.GENDER_UNKNOWN,
    val age: String = "",
    val roleLevel: Int = BookCharacter.ROLE_NORMAL,
    val identity: String = "",
    val skills: String = "",
    val attributes: String = "",
    val appearance: String = "",
    val personality: String = "",
    val biography: String = "",
    val speechRouteJson: String = ""
)

data class CharacterSpeechEngineUi(
    val group: SpeechVoiceEngineGroup
) {
    val key: String get() = group.key
    val name: String get() = group.title
    val subtitle: String get() = group.subtitle
    val engineType: String get() = group.engineType
    val engineValue: String get() = group.engineValue
    val options: List<SpeechVoiceOption> get() = group.options
    val emotions: List<SpeechEmotion> get() = group.emotions
}

data class RelationEditDraft(
    val id: Long = 0L,
    val fromCharacterId: Long = 0L,
    val toCharacterId: Long = 0L,
    val relationName: String = "",
    val relationType: String = "",
    val description: String = "",
    val strength: Int = 50,
    val sortOrder: Int = 0
)

fun BookCharacter.toDraft(): CharacterEditDraft = CharacterEditDraft(
    name = name,
    avatar = avatar,
    gender = gender,
    age = BookCharacterProfileMeta.ageOf(this),
    roleLevel = roleLevel,
    identity = identity,
    skills = skills,
    attributes = BookCharacterProfileMeta.attributesWithoutAge(attributes),
    appearance = appearance,
    personality = personality,
    biography = biography,
    speechRouteJson = speechRouteJson
)

fun BookCharacter.summaryText(): String = listOf(
    identity,
    skills,
    BookCharacterProfileMeta.attributesWithoutAge(attributes)
)
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .joinToString(" · ")
    .ifBlank { appCtx.getString(R.string.bchar_tap_view_character_card) }

@Composable
fun CharacterScaffold(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable () -> Unit
) {
    val style = rememberCharacterStyle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(style.colors.page)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegadoMiuixActionButton(text = appCtx.getString(R.string.text_return), palette = style.toCharacterMiuixPalette(), minWidth = 0.dp, onClick = onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = style.colors.text,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = style.colors.subText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), content = actions)
        }
        content()
    }
}

@Composable
fun CharacterManageScreen(
    bookName: String,
    characters: List<BookCharacter>,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenCard: (BookCharacter) -> Unit,
    onEdit: (BookCharacter) -> Unit,
    onDelete: (BookCharacter) -> Unit,
    onOpenRelations: () -> Unit
) {
    val style = rememberCharacterStyle()
    val roleSections = remember(characters) { characterRoleSections(characters) }
    var selectedRoleLevel by remember(characters) {
        mutableStateOf(
            roleSections.firstOrNull { it.items.isNotEmpty() }?.roleLevel
                ?: BookCharacter.ROLE_MAIN
        )
    }
    val selectedSection = roleSections.firstOrNull { it.roleLevel == selectedRoleLevel }
        ?: roleSections.first()
    CharacterScaffold(
        title = appCtx.getString(R.string.bchar_character_profile),
        subtitle = bookName,
        onBack = onBack,
        actions = {
            LegadoMiuixActionButton(text = appCtx.getString(R.string.bchar_relationship_graph), palette = style.toCharacterMiuixPalette(), prominentOutline = true, minWidth = 0.dp, onClick = onOpenRelations)
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp, 10.dp, 18.dp, 112.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    CharacterSummaryHeader(
                        count = characters.size,
                        onAdd = onAdd
                    )
                }
                if (characters.isEmpty()) {
                    item { EmptyCharacterCard(appCtx.getString(R.string.bchar_no_characters_yet_add_protagonist)) }
                } else if (selectedSection.items.isEmpty()) {
                    item(key = "section_${selectedSection.roleLevel}") {
                        CharacterRoleSectionHeader(selectedSection.title, 0)
                    }
                    item { EmptyCharacterCard(appCtx.getString(R.string.bchar_no_characters_this_category_yet)) }
                } else {
                    item(key = "section_${selectedSection.roleLevel}") {
                        CharacterRoleSectionHeader(selectedSection.title, selectedSection.items.size)
                    }
                    items(selectedSection.items, key = { it.id }) { character ->
                        CharacterListCard(
                            character = character,
                            onClick = { onOpenCard(character) },
                            onEdit = { onEdit(character) },
                            onDelete = { onDelete(character) }
                        )
                    }
                }
            }
            CharacterRoleBottomTabs(
                sections = roleSections,
                selectedRoleLevel = selectedRoleLevel,
                onSelect = { selectedRoleLevel = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

private data class CharacterRoleSection(
    val roleLevel: Int,
    val title: String,
    val items: List<BookCharacter>
)

private fun characterRoleSections(characters: List<BookCharacter>): List<CharacterRoleSection> {
    return listOf(
        CharacterRoleSection(
            BookCharacter.ROLE_MAIN,
            appCtx.getString(R.string.bchar_label_protagonist),
            characters.filter { it.roleLevel == BookCharacter.ROLE_MAIN }
        ),
        CharacterRoleSection(
            BookCharacter.ROLE_IMPORTANT,
            appCtx.getString(R.string.bchar_label_important_character),
            characters.filter { it.roleLevel == BookCharacter.ROLE_IMPORTANT }
        ),
        CharacterRoleSection(
            BookCharacter.ROLE_NORMAL,
            appCtx.getString(R.string.bchar_label_minor_character),
            characters.filter { it.roleLevel != BookCharacter.ROLE_MAIN && it.roleLevel != BookCharacter.ROLE_IMPORTANT }
        )
    )
}

@Composable
private fun CharacterRoleBottomTabs(
    sections: List<CharacterRoleSection>,
    selectedRoleLevel: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .shadow(AppElevationTokens.Overlay, RoundedCornerShape(style.radius), clip = false),
        color = style.colors.card,
        shape = RoundedCornerShape(style.radius)
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sections.forEach { section ->
                val selected = section.roleLevel == selectedRoleLevel
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(style.smallRadius))
                        .clickable { onSelect(section.roleLevel) },
                    color = if (selected) style.colors.accent.copy(alpha = 0.16f) else Color.Transparent,
                    shape = RoundedCornerShape(style.smallRadius)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = section.title,
                            color = if (selected) style.colors.accent else style.colors.text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${section.items.size}",
                            color = style.colors.subText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterRoleSectionHeader(title: String, count: Int) {
    val style = rememberCharacterStyle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = style.colors.text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(appCtx.getString(R.string.bchar_text, count), color = style.colors.subText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CharacterSummaryHeader(count: Int, onAdd: () -> Unit) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(AppElevationTokens.Floating, RoundedCornerShape(style.radius), clip = false),
        color = style.colors.cardAlt,
        shape = RoundedCornerShape(style.radius)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(appCtx.getString(R.string.bchar_characters_this_book), color = style.colors.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    text = if (count == 0) appCtx.getString(R.string.bchar_character_cards_bound_current_book) else appCtx.getString(R.string.bchar_characters_recorded, count),
                    color = style.colors.subText,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            LegadoMiuixActionButton(
                text = appCtx.getString(R.string.add),
                palette = style.toCharacterMiuixPalette(),
                primary = true,
                onClick = onAdd
            )
        }
    }
}

@Composable
fun CharacterListCard(
    character: BookCharacter,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.radius))
            .clickable(onClick = onClick),
        color = style.colors.card,
        shape = RoundedCornerShape(style.radius),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CharacterAvatar(character.avatar, character.displayName(), 64)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = character.displayName(),
                        color = style.colors.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    RolePill(character.roleLabel(), compact = true)
                }
                Text(
                    text = character.summaryText(),
                    color = style.colors.subText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 7.dp)
                )
                val age = BookCharacterProfileMeta.ageOf(character)
                val meta = listOf(character.genderLabel(), age, character.roleLabel())
                    .filter { it.isNotBlank() && it != "未知" }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        color = style.colors.subText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }
            var expanded by remember { mutableStateOf(false) }
            LegadoMiuixActionButton(text = appCtx.getString(R.string.more), palette = style.toCharacterMiuixPalette(), minWidth = 0.dp, onClick = { expanded = true })
            if (expanded) {
                CharacterMoreDialog(
                    character = character,
                    onDismiss = { expanded = false },
                    onEdit = {
                        expanded = false
                        onEdit()
                    },
                    onDelete = {
                        expanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun CharacterMoreDialog(
    character: BookCharacter,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val style = rememberCharacterStyle()
    val palette = style.toCharacterMiuixPalette()
    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = character.displayName(),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MoreActionRow(appCtx.getString(R.string.bchar_edit_character), appCtx.getString(R.string.bchar_change_avatar_identity_skills_biography), onEdit)
                    MoreActionRow(appCtx.getString(R.string.bchar_delete_character), appCtx.getString(R.string.bchar_also_delete_relations_linked_this), onDelete, danger = true)
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = appCtx.getString(R.string.jf_convert_o),
                    palette = palette,
                    primary = true,
                    onClick = onDismiss
                )
            }
        )
}

@Composable
private fun MoreActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (danger) style.colors.danger.copy(alpha = 0.09f) else style.colors.page,
        shape = RoundedCornerShape(style.smallRadius)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, color = if (danger) style.colors.danger else style.colors.text, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = style.colors.subText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
fun CharacterCardScreen(
    character: BookCharacter?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    speechEngines: List<CharacterSpeechEngineUi> = emptyList(),
    onSpeechRouteChange: (String) -> Unit = {}
) {
    val style = rememberCharacterStyle()
    CharacterScaffold(
        title = appCtx.getString(R.string.bchar_character_card),
        subtitle = character?.displayName().orEmpty(),
        onBack = onBack,
        actions = {
            LegadoMiuixActionButton(text = appCtx.getString(R.string.edit), palette = style.toCharacterMiuixPalette(), prominentOutline = character != null, enabled = character != null, minWidth = 0.dp, onClick = onEdit)
        }
    ) {
        if (character == null) {
            EmptyCharacterCard(appCtx.getString(R.string.bchar_character_not_found))
            return@CharacterScaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp, 10.dp, 18.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { CharacterHeroCard(character, speechEngines, onSpeechRouteChange) }
            item { CharacterSection(appCtx.getString(R.string.bchar_identity), character.identity) }
            item { CharacterSection(appCtx.getString(R.string.bchar_skills), character.skills, minHeight = 112.dp) }
            item { CharacterSection(appCtx.getString(R.string.bchar_attributes), character.attributes, minHeight = 112.dp) }
            item { CharacterSection(appCtx.getString(R.string.bchar_appearance), character.appearance) }
            item { CharacterSection(appCtx.getString(R.string.bchar_personality), character.personality) }
            item { CharacterSection(appCtx.getString(R.string.bchar_biography), character.biography) }
        }
    }
}

@Composable
private fun CharacterHeroCard(
    character: BookCharacter,
    speechEngines: List<CharacterSpeechEngineUi>,
    onSpeechRouteChange: (String) -> Unit
) {
    val style = rememberCharacterStyle()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(style.radius))
            .background(
                Brush.linearGradient(
                    listOf(
                        style.colors.cardAlt,
                        style.colors.card,
                        style.colors.page
                    )
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = style.colors.page.copy(alpha = 0.72f),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, style.colors.stroke)
                ) {
                    CharacterAvatar(character.avatar, character.displayName(), 96)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)
                ) {
                    Text(
                        text = character.displayName(),
                        color = style.colors.text,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RolePill(character.roleLabel(), compact = false)
                        InfoPill(character.genderLabel(), maxWidth = 72.dp)
                        BookCharacterProfileMeta.ageOf(character).takeIf { it.isNotBlank() }?.let {
                            InfoPill(it, maxWidth = 88.dp)
                        }
                        character.identity.takeIf { it.isNotBlank() }?.let {
                            InfoPill(it, maxWidth = 150.dp)
                        }
                    }
                }
            }
            val highlights = listOf(
                appCtx.getString(R.string.bchar_skills) to character.skills,
                appCtx.getString(R.string.bchar_attributes) to BookCharacterProfileMeta.attributesWithoutAge(character.attributes)
            ).filter { it.second.isNotBlank() }
            if (highlights.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    highlights.forEach { (label, value) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            color = style.colors.page.copy(alpha = 0.58f),
                            shape = RoundedCornerShape(style.smallRadius),
                            border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, style.colors.stroke)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(label, color = style.colors.subText, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    value,
                                    color = style.colors.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
            CharacterSpeechRouteQuickSwitch(
                speechRouteJson = character.speechRouteJson,
                speechEngines = speechEngines,
                onChange = onSpeechRouteChange
            )
        }
    }
}

@Composable
private fun CharacterSpeechRouteQuickSwitch(
    speechRouteJson: String,
    speechEngines: List<CharacterSpeechEngineUi>,
    onChange: (String) -> Unit
) {
    val style = rememberCharacterStyle()
    val route = remember(speechRouteJson) { SpeechRoute.fromJson(speechRouteJson) }
    val groups = remember(speechEngines) { speechEngines.map { it.group } }
    var pickerVisible by remember { mutableStateOf(false) }
    Surface(
        color = style.colors.page.copy(alpha = 0.58f),
        shape = RoundedCornerShape(style.smallRadius),
        border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, style.colors.stroke)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(appCtx.getString(R.string.bchar_character_voice), color = style.colors.subText, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = speechRouteSummary(route, groups, defaultText = appCtx.getString(R.string.ra_cfg_use_default_read_aloud_engine)),
                    color = style.colors.text,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            SmallAction(appCtx.getString(R.string.toggle_search_scope), { pickerVisible = true })
        }
    }
    if (pickerVisible) {
        SpeechVoiceRoutePickerDialog(
            title = appCtx.getString(R.string.bchar_character_voice),
            groups = groups,
            currentRoute = route,
            onDismiss = { pickerVisible = false },
            onRouteSelected = { selectedRoute ->
                pickerVisible = false
                onChange(selectedRoute.toJson())
            }
        )
    }
}

@Composable
private fun InfoPill(text: String, maxWidth: androidx.compose.ui.unit.Dp) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier.widthIn(max = maxWidth),
        color = style.colors.page.copy(alpha = 0.60f),
        shape = RoundedCornerShape(style.smallRadius),
        border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, style.colors.stroke)
    ) {
        Text(
            text = text,
            color = style.colors.subText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun CharacterSection(
    label: String,
    value: String,
    minHeight: androidx.compose.ui.unit.Dp = 0.dp
) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        color = style.colors.card,
        shape = RoundedCornerShape(style.radius)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
            Text(
                text = value.ifBlank { appCtx.getString(R.string.bchar_not_set) },
                color = style.colors.text,
                style = MaterialTheme.typography.titleSmall,
                lineHeight = 22.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun CharacterEditScreen(
    title: String,
    draft: CharacterEditDraft,
    speechEngines: List<CharacterSpeechEngineUi>,
    onDraftChange: (CharacterEditDraft) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onPickLocalAvatar: () -> Unit,
    onPickOnlineAvatar: () -> Unit,
    onPickGalleryAvatar: () -> Unit,
    onRegenerateAvatar: () -> Unit,
    onClearAvatar: () -> Unit
) {
    val style = rememberCharacterStyle()
    CharacterScaffold(
        title = title,
        onBack = onBack,
        actions = {
            LegadoMiuixActionButton(text = appCtx.getString(R.string.action_save), palette = style.toCharacterMiuixPalette(), primary = true, minWidth = 0.dp, onClick = onSave)
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp, 10.dp, 18.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(color = style.colors.card, shape = RoundedCornerShape(style.radius)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CharacterAvatar(draft.avatar, draft.name, 82)
                        Column(modifier = Modifier.padding(start = 14.dp)) {
                            Text(appCtx.getString(R.string.bchar_character_avatar), color = style.colors.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier
                                    .padding(top = 8.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SmallAction(appCtx.getString(R.string.local), onPickLocalAvatar)
                                SmallAction(appCtx.getString(R.string.bchar_online), onPickOnlineAvatar)
                                SmallAction(appCtx.getString(R.string.gallery), onPickGalleryAvatar)
                                SmallAction(appCtx.getString(R.string.bchar_generate), onRegenerateAvatar)
                                SmallAction(appCtx.getString(R.string.clear), onClearAvatar, danger = true)
                            }
                        }
                    }
                }
            }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_name), draft.name, { onDraftChange(draft.copy(name = it)) }, singleLine = true) }
            item { RoleSelector(draft.roleLevel) { onDraftChange(draft.copy(roleLevel = it)) } }
            item { GenderSelector(draft.gender) { onDraftChange(draft.copy(gender = it)) } }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_age), draft.age, { onDraftChange(draft.copy(age = it)) }, singleLine = true) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_identity), draft.identity, { onDraftChange(draft.copy(identity = it)) }, singleLine = true) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_skills), draft.skills, { onDraftChange(draft.copy(skills = it)) }) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_attributes), draft.attributes, { onDraftChange(draft.copy(attributes = it)) }) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_appearance), draft.appearance, { onDraftChange(draft.copy(appearance = it)) }) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_character_personality), draft.personality, { onDraftChange(draft.copy(personality = it)) }) }
            item { CharacterTextField(appCtx.getString(R.string.bchar_biography), draft.biography, { onDraftChange(draft.copy(biography = it)) }, minLines = 5) }
            item {
                CharacterSpeechRouteEditor(
                    speechRouteJson = draft.speechRouteJson,
                    speechEngines = speechEngines,
                    onChange = { onDraftChange(draft.copy(speechRouteJson = it)) }
                )
            }
        }
    }
}

@Composable
private fun CharacterSpeechRouteEditor(
    speechRouteJson: String,
    speechEngines: List<CharacterSpeechEngineUi>,
    onChange: (String) -> Unit
) {
    val style = rememberCharacterStyle()
    val route = remember(speechRouteJson) { SpeechRoute.fromJson(speechRouteJson) }
    val groups = remember(speechEngines) { speechEngines.map { it.group } }
    var pickerVisible by remember { mutableStateOf(false) }
    Surface(color = style.colors.card, shape = RoundedCornerShape(style.radius)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(appCtx.getString(R.string.bchar_character_voice), color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
            Text(
                text = speechRouteSummary(route, groups, defaultText = appCtx.getString(R.string.bchar_use_book_or_global_default)),
                color = style.colors.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (groups.isEmpty()) {
                Text(
                    text = appCtx.getString(R.string.bchar_no_read_aloud_engines_available),
                    color = style.colors.subText,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SmallAction(appCtx.getString(R.string.ra_panel_select_speaker), { pickerVisible = true })
                SmallAction(appCtx.getString(R.string.bchar_use_default), { onChange("") })
            }
        }
    }
    if (pickerVisible) {
        SpeechVoiceRoutePickerDialog(
            title = appCtx.getString(R.string.bchar_character_voice),
            groups = groups,
            currentRoute = route,
            onDismiss = { pickerVisible = false },
            onRouteSelected = { selectedRoute ->
                pickerVisible = false
                onChange(selectedRoute.toJson())
            }
        )
    }
}

@Composable
private fun GenderSelector(gender: String, onGenderChange: (String) -> Unit) {
    val style = rememberCharacterStyle()
    val current = BookCharacter.normalizeGender(gender)
    Surface(color = style.colors.card, shape = RoundedCornerShape(style.radius)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(appCtx.getString(R.string.bchar_character_gender), color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    BookCharacter.GENDER_UNKNOWN to appCtx.getString(R.string.unknown),
                    BookCharacter.GENDER_MALE to appCtx.getString(R.string.bchar_label_male),
                    BookCharacter.GENDER_FEMALE to appCtx.getString(R.string.bchar_label_female)
                ).forEach { (value, label) ->
                    val selected = current == value
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(style.smallRadius))
                            .clickable { onGenderChange(value) },
                        color = if (selected) style.colors.accent.copy(alpha = 0.16f) else style.colors.page,
                        shape = RoundedCornerShape(style.smallRadius),
                        border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, if (selected) style.colors.accent else style.colors.stroke)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) style.colors.accent else style.colors.text,
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleSelector(role: Int, onRoleChange: (Int) -> Unit) {
    val style = rememberCharacterStyle()
    Surface(color = style.colors.card, shape = RoundedCornerShape(style.radius)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(appCtx.getString(R.string.bchar_character_type), color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    BookCharacter.ROLE_NORMAL to appCtx.getString(R.string.bchar_label_minor_character),
                    BookCharacter.ROLE_IMPORTANT to appCtx.getString(R.string.bchar_label_important_character),
                    BookCharacter.ROLE_MAIN to appCtx.getString(R.string.bchar_label_protagonist)
                ).forEach { (value, label) ->
                    val selected = role == value
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(style.smallRadius))
                            .clickable { onRoleChange(value) },
                        color = if (selected) style.colors.accent.copy(alpha = 0.16f) else style.colors.page,
                        shape = RoundedCornerShape(style.smallRadius),
                        border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, if (selected) style.colors.accent else style.colors.stroke)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) style.colors.accent else style.colors.text,
                                style = MaterialTheme.typography.labelMedium,
                                lineHeight = 18.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    singleLine: Boolean = false,
    minLines: Int = 2
) {
    AppDialogTextField(
        value = value,
        onValueChange = onChange,
        label = label,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun CharacterRelationScreen(
    characters: List<BookCharacter>,
    relations: List<BookCharacterRelation>,
    selectedCenterId: Long,
    selectedRelation: BookCharacterRelation?,
    editingRelation: RelationEditDraft?,
    onBack: () -> Unit,
    onAddRelation: () -> Unit,
    onEditRelation: (BookCharacterRelation) -> Unit,
    onDeleteRelation: (BookCharacterRelation) -> Unit,
    onSaveRelation: (RelationEditDraft) -> Unit,
    onDismissEdit: () -> Unit,
    onSelectCenter: (Long) -> Unit,
    onOpenCard: (BookCharacter) -> Unit,
    onSelectRelation: (BookCharacterRelation?) -> Unit
) {
    val style = rememberCharacterStyle()
    val relationCharacterIds = remember(relations) {
        relations.flatMap { listOf(it.fromCharacterId, it.toCharacterId) }.toSet()
    }
    val graphCharacters = remember(characters, relationCharacterIds) {
        characters.filter { it.id in relationCharacterIds }
    }
    val graphCenterId = remember(graphCharacters, selectedCenterId) {
        selectedCenterId.takeIf { id -> graphCharacters.any { it.id == id } }
            ?: graphCharacters.firstOrNull { it.roleLevel == BookCharacter.ROLE_MAIN }?.id
            ?: graphCharacters.firstOrNull { it.roleLevel == BookCharacter.ROLE_IMPORTANT }?.id
            ?: graphCharacters.firstOrNull()?.id
            ?: 0L
    }
    LaunchedEffect(graphCenterId, selectedCenterId) {
        if (graphCenterId > 0L && graphCenterId != selectedCenterId) {
            onSelectCenter(graphCenterId)
        }
    }
    val centerRelations = remember(relations, graphCenterId) {
        directRelationsForCenter(relations, graphCenterId)
    }
    CharacterScaffold(
        title = appCtx.getString(R.string.bchar_character_relationships),
        subtitle = appCtx.getString(R.string.bchar_protagonist_view_characters_relations, graphCharacters.size, relations.size),
        onBack = onBack,
        actions = {
            LegadoMiuixActionButton(text = appCtx.getString(R.string.bchar_add_relation), palette = style.toCharacterMiuixPalette(), prominentOutline = true, minWidth = 0.dp, onClick = onAddRelation)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            if (graphCharacters.isEmpty()) {
                EmptyCharacterCard(appCtx.getString(R.string.bchar_no_relations_yet_tap_top))
                Spacer(modifier = Modifier.weight(1f))
            } else {
                CharacterCenterSelector(graphCharacters, graphCenterId, onSelectCenter)
                CharacterGraph(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 14.dp, end = 14.dp),
                    characters = graphCharacters,
                    relations = centerRelations,
                    selectedCenterId = graphCenterId,
                    onCharacterClick = onOpenCard,
                    onRelationClick = onSelectRelation
                )
            }
            RelationListPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
                relations = centerRelations,
                characters = characters,
                onEdit = onEditRelation,
                onDelete = onDeleteRelation
            )
        }
    }
    selectedRelation?.let {
        RelationDetailDialog(
            relation = it,
            characters = characters,
            onDismiss = { onSelectRelation(null) },
            onEdit = {
                onSelectRelation(null)
                onEditRelation(it)
            }
        )
    }
    editingRelation?.let {
        RelationEditSheet(
            draft = it,
            characters = characters,
            onChange = onSaveRelation,
            onDismiss = onDismissEdit
        )
    }
}

@Composable
private fun CharacterCenterSelector(
    characters: List<BookCharacter>,
    selectedCenterId: Long,
    onSelect: (Long) -> Unit
) {
    val style = rememberCharacterStyle()
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        characters.forEach { character ->
            val selected = character.id == selectedCenterId
            Surface(
                color = if (selected) style.colors.accent.copy(alpha = 0.14f) else style.colors.card,
                shape = RoundedCornerShape(style.smallRadius),
                modifier = Modifier.clickable { onSelect(character.id) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CharacterAvatar(character.avatar, character.displayName(), 32)
                    Text(
                        text = character.displayName(),
                        color = if (selected) style.colors.accent else style.colors.text,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CharacterGraph(
    modifier: Modifier,
    characters: List<BookCharacter>,
    relations: List<BookCharacterRelation>,
    selectedCenterId: Long,
    onCharacterClick: (BookCharacter) -> Unit,
    onRelationClick: (BookCharacterRelation) -> Unit
) {
    val style = rememberCharacterStyle()
    val density = LocalDensity.current
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val visibleCharacters = remember(characters, relations, selectedCenterId) {
        buildVisibleCharacters(characters, relations, selectedCenterId)
    }
    val visibleIds = visibleCharacters.map { it.id }.toSet()
    val visibleRelations = remember(relations, visibleIds, selectedCenterId) {
        relations.filter {
            (it.fromCharacterId == selectedCenterId && it.toCharacterId in visibleIds) ||
                (it.toCharacterId == selectedCenterId && it.fromCharacterId in visibleIds)
        }
    }
    val visibleKey = remember(visibleCharacters) {
        visibleCharacters.joinToString("|") { it.id.toString() }
    }
    Surface(
        modifier = modifier.shadow(AppElevationTokens.Floating, RoundedCornerShape(style.radius), clip = false),
        color = style.colors.card,
        shape = RoundedCornerShape(style.radius)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val layout = remember(visibleCharacters, visibleRelations, selectedCenterId, widthPx, density) {
                buildGraphLayout(visibleCharacters, visibleRelations, selectedCenterId, widthPx, density.density)
            }
            val fitScale = remember(layout.canvasWidth, layout.canvasHeight, widthPx, heightPx) {
                graphFitScale(layout, widthPx, heightPx)
            }
            val minScale = remember(fitScale) {
                graphMinScale(fitScale)
            }
            LaunchedEffect(visibleKey, selectedCenterId, layout.canvasWidth, layout.canvasHeight) {
                scale = fitScale
                pan = Offset.Zero
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(visibleCharacters, selectedCenterId, layout.canvasWidth, layout.canvasHeight, minScale) {
                        detectTransformGestures { centroid, p, zoom, _ ->
                            val oldScale = scale.coerceAtLeast(0.01f)
                            val nextScale = (scale * zoom).coerceIn(minScale, 2.4f)
                            val viewportCenter = Offset(size.width / 2f, size.height / 2f)
                            val zoomPan = (centroid - viewportCenter - pan) * (1f - nextScale / oldScale)
                            scale = nextScale
                            pan = constrainGraphPan(
                                pan = pan + p + zoomPan,
                                width = size.width.toFloat(),
                                height = size.height.toFloat(),
                                layout = layout,
                                scale = nextScale
                            )
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val graphCenter = layout.nodes[selectedCenterId]?.center
                        ?.let { transformGraphPoint(it, layout, scale, pan, size.width, size.height) }
                        ?: Offset(size.width * 0.5f, size.height * 0.5f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                style.colors.accent.copy(alpha = 0.18f),
                                style.colors.accent.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            center = graphCenter,
                            radius = size.minDimension * 0.72f
                        )
                    )
                    layout.edges.sortedBy { it.relation.strength }.forEach { edge ->
                        val start = transformGraphPoint(edge.start, layout, scale, pan, size.width, size.height)
                        val end = transformGraphPoint(edge.end, layout, scale, pan, size.width, size.height)
                        val strength = edge.relation.strength.coerceIn(0, 100)
                        val strokeWidth = (1.4f + strength / 58f).dp.toPx()
                        val edgeColor = style.colors.accent.copy(alpha = 0.18f + strength / 380f)
                        drawLine(
                            color = edgeColor,
                            start = start,
                            end = end,
                            strokeWidth = strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawGraphArrowHead(
                            start = start,
                            end = end,
                            color = edgeColor,
                            strokeWidth = strokeWidth
                        )
                    }
                }
                layout.edges
                    .filter { it.showLabel }
                    .forEach { edge ->
                        val p = transformGraphPoint(edge.labelPoint, layout, scale, pan, widthPx, heightPx)
                        GraphRelationLabel(
                            relation = edge.relation,
                            onClick = { onRelationClick(edge.relation) },
                            modifier = Modifier.offset {
                                IntOffset(
                                    (p.x - 48.dp.toPx()).roundToInt(),
                                    (p.y - 14.dp.toPx()).roundToInt()
                                )
                            }
                        )
                    }
                visibleCharacters.forEach { character ->
                    val node = layout.nodes[character.id] ?: return@forEach
                    val p = transformGraphPoint(node.center, layout, scale, pan, widthPx, heightPx)
                    val avatarSize = when (character.id) {
                        selectedCenterId -> 82
                        else -> if (character.roleLevel == BookCharacter.ROLE_IMPORTANT) 64 else 56
                    }
                    val nodeWidth = 112.dp
                    val nodeWidthPx = with(density) { nodeWidth.toPx() }
                    val avatarSizePx = with(density) { avatarSize.dp.toPx() }
                    CharacterGraphNode(
                        character = character,
                        isCenter = character.id == selectedCenterId,
                        avatarSize = avatarSize,
                        onClick = { onCharacterClick(character) },
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (p.x - nodeWidthPx / 2f).roundToInt(),
                                    (p.y - avatarSizePx / 2f).roundToInt()
                                )
                            }
                            .width(nodeWidth)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawGraphArrowHead(
    start: Offset,
    end: Offset,
    color: Color,
    strokeWidth: Float
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = sqrt(dx * dx + dy * dy)
    if (length < 1f) return
    val angle = atan2(dy, dx)
    val arrowLength = max(10.dp.toPx(), strokeWidth * 4.2f)
    val spread = 0.55f
    val left = Offset(
        x = end.x - cos(angle - spread) * arrowLength,
        y = end.y - sin(angle - spread) * arrowLength
    )
    val right = Offset(
        x = end.x - cos(angle + spread) * arrowLength,
        y = end.y - sin(angle + spread) * arrowLength
    )
    drawLine(
        color = color,
        start = end,
        end = left,
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = end,
        end = right,
        strokeWidth = strokeWidth,
        cap = StrokeCap.Round
    )
}

@Composable
private fun GraphRelationLabel(
    relation: BookCharacterRelation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = rememberCharacterStyle()
    Text(
        text = relation.displayName(),
        color = style.colors.accent.copy(alpha = 0.92f),
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.labelSmall.copy(
            shadow = Shadow(
                color = style.colors.page.copy(alpha = 0.82f),
                offset = Offset(0f, 1.2f),
                blurRadius = 4f
            )
        ),
        modifier = modifier
            .widthIn(max = 96.dp)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .clickable(onClick = onClick)
    )
}

private fun buildVisibleCharacters(
    characters: List<BookCharacter>,
    relations: List<BookCharacterRelation>,
    centerId: Long
): List<BookCharacter> {
    if (characters.isEmpty()) return emptyList()
    val center = characters.firstOrNull { it.id == centerId } ?: characters.first()
    val byId = characters.associateBy { it.id }
    val directIds = relations
        .filter { it.fromCharacterId == center.id || it.toCharacterId == center.id }
        .sortedWith(compareByDescending<BookCharacterRelation> { it.strength }.thenBy { it.sortOrder }.thenBy { it.id })
        .mapNotNull {
            when (center.id) {
                it.fromCharacterId -> it.toCharacterId
                it.toCharacterId -> it.fromCharacterId
                else -> null
            }
        }
        .distinct()
        .take(8)
    return (listOf(center.id) + directIds)
        .mapNotNull { byId[it] }
        .ifEmpty { listOf(center) }
}

private fun directRelationsForCenter(
    relations: List<BookCharacterRelation>,
    centerId: Long
): List<BookCharacterRelation> {
    return relations
        .filter { it.fromCharacterId == centerId || it.toCharacterId == centerId }
        .sortedWith(compareByDescending<BookCharacterRelation> { it.strength }.thenBy { it.sortOrder }.thenBy { it.id })
}

@Composable
private fun CharacterGraphNode(
    character: BookCharacter,
    isCenter: Boolean,
    avatarSize: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = rememberCharacterStyle()
    Column(
        modifier = modifier.pointerInput(character.id) {
            detectTapGestures(onTap = { onClick() })
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.shadow(if (isCenter) AppElevationTokens.Overlay else AppElevationTokens.Floating, CircleShape, clip = false),
            shape = CircleShape,
            color = if (isCenter) style.colors.accent.copy(alpha = 0.18f) else style.colors.page.copy(alpha = 0.96f),
            border = androidx.compose.foundation.BorderStroke(
                if (isCenter) AppStrokeTokens.Emphasis else AppStrokeTokens.Standard,
                if (isCenter) style.colors.accent else style.colors.stroke
            )
        ) {
            Box(modifier = Modifier.padding(if (isCenter) 4.dp else 3.dp)) {
                CharacterAvatar(character.avatar, character.displayName(), avatarSize)
            }
        }
        Text(
            text = character.displayName(),
            color = if (isCenter) style.colors.accent else style.colors.text,
            fontWeight = if (isCenter) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            style = (if (isCenter) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelSmall).copy(
                shadow = Shadow(
                    color = style.colors.page.copy(alpha = 0.92f),
                    offset = Offset(0f, 1.2f),
                    blurRadius = 5f
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 4.dp, end = 4.dp)
        )
    }
}

private data class GraphLayout(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val center: Offset,
    val nodes: Map<Long, GraphNodeLayout>,
    val edges: List<GraphEdgeLayout>
)

private data class GraphNodeLayout(
    val character: BookCharacter,
    val center: Offset
)

private data class GraphEdgeLayout(
    val relation: BookCharacterRelation,
    val start: Offset,
    val end: Offset,
    val labelPoint: Offset,
    val showLabel: Boolean
)

private fun buildGraphLayout(
    characters: List<BookCharacter>,
    relations: List<BookCharacterRelation>,
    centerId: Long,
    width: Float,
    density: Float
): GraphLayout {
    val minCanvasWidth = 420f * density
    val baseWidth = max(width, minCanvasWidth)
    val canvasScale = when {
        characters.size <= 5 -> 1.08f
        characters.size <= 9 -> 1.28f
        else -> 1.55f
    }
    val canvasWidth = baseWidth * canvasScale
    val canvasHeight = baseWidth * when {
        characters.size <= 5 -> 1.10f
        characters.size <= 9 -> 1.32f
        else -> 1.58f
    }
    if (characters.isEmpty()) {
        val emptyCenter = Offset(canvasWidth / 2f, canvasHeight / 2f)
        return GraphLayout(canvasWidth, canvasHeight, emptyCenter, emptyMap(), emptyList())
    }
    val center = characters.firstOrNull { it.id == centerId } ?: characters.first()
    val others = characters.filter { it.id != center.id }
    val result = linkedMapOf<Long, GraphNodeLayout>()
    val centerPoint = Offset(
        x = canvasWidth * 0.5f,
        y = canvasHeight * 0.48f
    )
    result[center.id] = GraphNodeLayout(center, centerPoint)
    val relationStrength = relations.flatMap {
        listOf(it.fromCharacterId to it.strength, it.toCharacterId to it.strength)
    }.groupBy({ it.first }, { it.second }).mapValues { (_, values) -> values.maxOrNull() ?: 0 }
    val orderedOthers = others.sortedWith(
        compareByDescending<BookCharacter> { relationStrength[it.id] ?: 0 }
            .thenByDescending { it.roleLevel }
            .thenBy { it.sortOrder }
            .thenBy { it.id }
    )
    val slots = graphSlotRatios(orderedOthers.size)
    orderedOthers.forEachIndexed { index, character ->
        val slot = slots.getOrElse(index) { Offset(0.5f, 0.5f) }
        result[character.id] = GraphNodeLayout(
            character = character,
            center = Offset(
                x = canvasWidth * slot.x,
                y = canvasHeight * slot.y
            )
        )
    }
    val edges = buildGraphEdges(relations, result, center.id, density)
    return GraphLayout(canvasWidth, canvasHeight, centerPoint, result, edges)
}

private fun buildGraphEdges(
    relations: List<BookCharacterRelation>,
    nodes: Map<Long, GraphNodeLayout>,
    centerId: Long,
    density: Float
): List<GraphEdgeLayout> {
    val acceptedLabels = mutableListOf<Offset>()
    val minLabelDistance = 86f * density
    return relations
        .filter {
            it.fromCharacterId in nodes &&
                it.toCharacterId in nodes &&
                (it.fromCharacterId == centerId || it.toCharacterId == centerId)
        }
        .sortedWith(compareByDescending<BookCharacterRelation> { it.strength }.thenBy { it.sortOrder }.thenBy { it.id })
        .map { relation ->
            val startNode = nodes.getValue(relation.fromCharacterId)
            val endNode = nodes.getValue(relation.toCharacterId)
            val (start, end) = trimGraphEdge(
                start = startNode.center,
                end = endNode.center,
                startRadius = graphEdgeRadius(startNode.character, centerId, density),
                endRadius = graphEdgeRadius(endNode.character, centerId, density)
            )
            val labelPoint = Offset(
                x = (start.x + end.x) / 2f,
                y = (start.y + end.y) / 2f
            )
            val labelAllowed = acceptedLabels.none { distance(it, labelPoint) < minLabelDistance }
            if (labelAllowed) acceptedLabels += labelPoint
            GraphEdgeLayout(
                relation = relation,
                start = start,
                end = end,
                labelPoint = labelPoint,
                showLabel = labelAllowed
            )
        }
}

private fun graphEdgeRadius(character: BookCharacter, centerId: Long, density: Float): Float {
    val radiusDp = when {
        character.id == centerId -> 52f
        character.roleLevel == BookCharacter.ROLE_IMPORTANT -> 42f
        else -> 38f
    }
    return radiusDp * density
}

private fun trimGraphEdge(
    start: Offset,
    end: Offset,
    startRadius: Float,
    endRadius: Float
): Pair<Offset, Offset> {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val length = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    if (length <= startRadius + endRadius + 1f) return start to end
    val ux = dx / length
    val uy = dy / length
    return Offset(start.x + ux * startRadius, start.y + uy * startRadius) to
        Offset(end.x - ux * endRadius, end.y - uy * endRadius)
}

private fun distance(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return sqrt(dx * dx + dy * dy)
}

private fun graphFitScale(layout: GraphLayout, width: Float, height: Float): Float {
    if (width <= 0f || height <= 0f || layout.canvasWidth <= 0f || layout.canvasHeight <= 0f) {
        return 1f
    }
    val horizontal = width * 0.88f / layout.canvasWidth
    val vertical = height * 0.84f / layout.canvasHeight
    return minOf(horizontal, vertical).coerceIn(0.42f, 1f)
}

private fun graphMinScale(fitScale: Float): Float {
    return (fitScale * 0.72f).coerceIn(0.32f, fitScale)
}

private fun graphSlotRatios(count: Int): List<Offset> {
    return when (count) {
        0 -> emptyList()
        1 -> listOf(Offset(0.82f, 0.50f))
        2 -> listOf(Offset(0.18f, 0.50f), Offset(0.82f, 0.50f))
        3 -> listOf(Offset(0.50f, 0.10f), Offset(0.16f, 0.68f), Offset(0.84f, 0.68f))
        4 -> listOf(Offset(0.50f, 0.08f), Offset(0.86f, 0.50f), Offset(0.50f, 0.92f), Offset(0.14f, 0.50f))
        5 -> listOf(
            Offset(0.50f, 0.07f),
            Offset(0.86f, 0.32f),
            Offset(0.74f, 0.88f),
            Offset(0.26f, 0.88f),
            Offset(0.14f, 0.32f)
        )
        6 -> listOf(
            Offset(0.30f, 0.10f),
            Offset(0.70f, 0.10f),
            Offset(0.90f, 0.48f),
            Offset(0.70f, 0.90f),
            Offset(0.30f, 0.90f),
            Offset(0.10f, 0.48f)
        )
        7 -> listOf(
            Offset(0.50f, 0.06f),
            Offset(0.82f, 0.18f),
            Offset(0.92f, 0.50f),
            Offset(0.72f, 0.88f),
            Offset(0.28f, 0.88f),
            Offset(0.08f, 0.50f),
            Offset(0.18f, 0.18f)
        )
        else -> listOf(
            Offset(0.50f, 0.06f),
            Offset(0.82f, 0.18f),
            Offset(0.94f, 0.44f),
            Offset(0.80f, 0.74f),
            Offset(0.50f, 0.94f),
            Offset(0.20f, 0.74f),
            Offset(0.06f, 0.44f),
            Offset(0.18f, 0.18f)
        )
    }
}

private fun transformGraphPoint(
    point: Offset,
    layout: GraphLayout,
    scale: Float,
    pan: Offset,
    width: Float,
    height: Float
): Offset {
    val viewportCenter = Offset(width / 2f, height / 2f)
    return viewportCenter + (point - layout.center) * scale + pan
}

private fun constrainGraphPan(
    pan: Offset,
    width: Float,
    height: Float,
    layout: GraphLayout,
    scale: Float
): Offset {
    val margin = (minOf(width, height) * 0.18f).coerceIn(72f, 180f)
    val maxX = ((layout.canvasWidth * scale - width) / 2f + margin).coerceAtLeast(margin)
    val maxY = ((layout.canvasHeight * scale - height) / 2f + margin).coerceAtLeast(margin)
    return Offset(
        pan.x.coerceIn(-maxX, maxX),
        pan.y.coerceIn(-maxY, maxY)
    )
}

@Composable
private fun RelationListPanel(
    modifier: Modifier = Modifier,
    relations: List<BookCharacterRelation>,
    characters: List<BookCharacter>,
    onEdit: (BookCharacterRelation) -> Unit,
    onDelete: (BookCharacterRelation) -> Unit
) {
    val style = rememberCharacterStyle()
    var expanded by remember { mutableStateOf(false) }
    val panelHeight = if (expanded) 280.dp else 118.dp
    Surface(
        color = style.colors.page.copy(alpha = 0.96f),
        shape = RoundedCornerShape(style.radius),
        shadowElevation = AppElevationTokens.Floating,
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight)
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(appCtx.getString(R.string.bchar_relations), color = style.colors.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(appCtx.getString(R.string.bchar_text_2, relations.size), color = style.colors.subText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 12.dp))
                Text(if (expanded) appCtx.getString(R.string.collapse) else appCtx.getString(R.string.expand), color = style.colors.accent, style = MaterialTheme.typography.labelMedium)
            }
            if (!expanded) {
                val first = relations.firstOrNull()
                val summary = first?.let { relation ->
                    val from = characters.firstOrNull { it.id == relation.fromCharacterId }?.displayName().orEmpty()
                    val to = characters.firstOrNull { it.id == relation.toCharacterId }?.displayName().orEmpty()
                    "$from → $to · ${relation.displayName()}"
                } ?: appCtx.getString(R.string.bchar_no_relations_yet_tap_top_2)
                Text(
                    text = summary,
                    color = style.colors.subText,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(relations.take(12), key = { it.id }) { relation ->
                        val from = characters.firstOrNull { it.id == relation.fromCharacterId }?.displayName().orEmpty()
                        val to = characters.firstOrNull { it.id == relation.toCharacterId }?.displayName().orEmpty()
                        Surface(color = style.colors.card, shape = RoundedCornerShape(style.smallRadius)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("$from → $to", color = style.colors.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(relation.displayName(), color = style.colors.subText, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                LegadoMiuixActionButton(text = appCtx.getString(R.string.edit), palette = style.toCharacterMiuixPalette(), prominentOutline = true, minWidth = 0.dp, onClick = { onEdit(relation) })
                                LegadoMiuixActionButton(text = appCtx.getString(R.string.delete), palette = style.toCharacterMiuixPalette(), danger = true, minWidth = 0.dp, onClick = { onDelete(relation) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelationDetailDialog(
    relation: BookCharacterRelation,
    characters: List<BookCharacter>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit
) {
    val style = rememberCharacterStyle()
    val palette = style.toCharacterMiuixPalette()
    val from = characters.firstOrNull { it.id == relation.fromCharacterId }?.displayName().orEmpty()
    val to = characters.firstOrNull { it.id == relation.toCharacterId }?.displayName().orEmpty()
    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = relation.displayName(),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("$from → $to", color = style.colors.text)
                    Text(appCtx.getString(R.string.bchar_relation_attribute_value, relation.relationType.ifBlank { appCtx.getString(R.string.bchar_not_set) }), color = style.colors.subText)
                    Text(appCtx.getString(R.string.bchar_strength, relation.strength), color = style.colors.subText)
                    if (relation.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(relation.description, color = style.colors.text)
                    }
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = appCtx.getString(R.string.jf_convert_o),
                    palette = palette,
                    onClick = onDismiss
                )
                Spacer(Modifier.width(8.dp))
                LegadoMiuixActionButton(
                    text = appCtx.getString(R.string.edit),
                    palette = palette,
                    primary = true,
                    onClick = onEdit
                )
            }
        )
}

@Composable
private fun RelationEditSheet(
    draft: RelationEditDraft,
    characters: List<BookCharacter>,
    onChange: (RelationEditDraft) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember(draft) { mutableStateOf(draft) }
    var selectingTarget by remember { mutableStateOf<RelationSelectTarget?>(null) }
    val style = rememberCharacterStyle()
    val palette = style.toCharacterMiuixPalette()
    CharacterBackHandler {
        if (selectingTarget != null) {
            selectingTarget = null
        } else {
            onDismiss()
        }
    }
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (AppConfig.isNightTheme) 0.34f else 0.22f))
                .clickable(onClick = onDismiss)
        )
        LegadoMiuixCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .heightIn(max = 620.dp),
            color = style.colors.page,
            contentColor = style.colors.text,
            cornerRadius = style.radius,
            insidePadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        if (draft.id > 0) appCtx.getString(R.string.bchar_edit_relation) else appCtx.getString(R.string.bchar_add_relation),
                        color = style.colors.text,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                item {
                    CharacterSelectField(appCtx.getString(R.string.bchar_character), characters.firstOrNull { it.id == editing.fromCharacterId }) {
                        selectingTarget = RelationSelectTarget.FROM
                    }
                }
                item {
                    CharacterSelectField(appCtx.getString(R.string.bchar_character_b), characters.firstOrNull { it.id == editing.toCharacterId }) {
                        selectingTarget = RelationSelectTarget.TO
                    }
                }
                item { CharacterTextField(appCtx.getString(R.string.bchar_relation_name), editing.relationName, { editing = editing.copy(relationName = it) }, singleLine = true) }
                item { CharacterTextField(appCtx.getString(R.string.bchar_relation_attribute), editing.relationType, { editing = editing.copy(relationType = it) }, singleLine = true) }
                item {
                    Column {
                        Text(appCtx.getString(R.string.bchar_relation_strength, editing.strength), color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
                        LegadoMiuixSlider(
                            value = editing.strength.toFloat(),
                            onValueChange = { editing = editing.copy(strength = it.roundToInt().coerceIn(0, 100)) },
                            palette = palette,
                            valueRange = 0f..100f
                        )
                    }
                }
                item { CharacterTextField(appCtx.getString(R.string.bchar_relation_note), editing.description, { editing = editing.copy(description = it) }, minLines = 3) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegadoMiuixActionButton(
                            text = appCtx.getString(R.string.dialog_cancel),
                            palette = palette,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            cornerRadius = style.smallRadius
                        )
                        LegadoMiuixActionButton(
                            text = appCtx.getString(R.string.action_save),
                            palette = palette,
                            onClick = { onChange(editing) },
                            modifier = Modifier.weight(1f),
                            primary = true,
                            cornerRadius = style.smallRadius
                        )
                    }
                }
            }
        }
    }
    selectingTarget?.let { target ->
        CharacterSelectDialog(
            title = if (target == RelationSelectTarget.FROM) appCtx.getString(R.string.bchar_select_character) else appCtx.getString(R.string.bchar_select_character_b),
            characters = characters,
            selectedId = if (target == RelationSelectTarget.FROM) editing.fromCharacterId else editing.toCharacterId,
            onDismiss = { selectingTarget = null },
            onSelect = { id ->
                editing = if (target == RelationSelectTarget.FROM) {
                    editing.copy(fromCharacterId = id)
                } else {
                    editing.copy(toCharacterId = id)
                }
                selectingTarget = null
            }
        )
    }
}

@Composable
private fun CharacterBackHandler(onBack: () -> Unit) {
    val backDispatcherOwner = LocalView.current.findViewTreeOnBackPressedDispatcherOwner() ?: return
    val currentOnBack by rememberUpdatedState(onBack)
    DisposableEffect(backDispatcherOwner) {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                currentOnBack()
            }
        }
        backDispatcherOwner.onBackPressedDispatcher.addCallback(callback)
        onDispose {
            callback.remove()
        }
    }
}

@Composable
private fun CharacterSelectField(
    label: String,
    selected: BookCharacter?,
    onClick: () -> Unit
) {
    val style = rememberCharacterStyle()
    Column {
        Text(label, color = style.colors.subText, style = MaterialTheme.typography.labelMedium)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .clickable(onClick = onClick),
            color = style.colors.card,
            shape = RoundedCornerShape(style.smallRadius),
            border = androidx.compose.foundation.BorderStroke(AppStrokeTokens.Standard, style.colors.stroke)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected != null) {
                    CharacterAvatar(selected.avatar, selected.displayName(), 38)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (selected != null) 10.dp else 0.dp)
                ) {
                    Text(
                        text = selected?.displayName() ?: appCtx.getString(R.string.bchar_select_character_2),
                        color = style.colors.text,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    selected?.identity?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = style.colors.subText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(appCtx.getString(R.string.bchar_change), color = style.colors.accent, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private enum class RelationSelectTarget {
    FROM, TO
}

@Composable
private fun CharacterSelectDialog(
    title: String,
    characters: List<BookCharacter>,
    selectedId: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val style = rememberCharacterStyle()
    val palette = style.toCharacterMiuixPalette()
    AppDialogFrame(
        onDismissRequest = onDismiss,
        title = title,
            scrollContent = false,
            content = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(characters, key = { it.id }) { character ->
                        val selected = character.id == selectedId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(character.id) },
                            color = if (selected) style.colors.accent.copy(alpha = 0.14f) else style.colors.page,
                            shape = RoundedCornerShape(style.smallRadius),
                            border = androidx.compose.foundation.BorderStroke(
                                AppStrokeTokens.Standard,
                                if (selected) style.colors.accent else style.colors.stroke
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CharacterAvatar(character.avatar, character.displayName(), 44)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp)
                                ) {
                                    Text(
                                        character.displayName(),
                                        color = style.colors.text,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        character.identity.ifBlank { character.roleLabel() },
                                        color = style.colors.subText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) {
                                    Text(appCtx.getString(R.string.ra_panel_selected), color = style.colors.accent, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            actions = {
                LegadoMiuixActionButton(
                    text = appCtx.getString(R.string.jf_convert_o),
                    palette = palette,
                    primary = true,
                    onClick = onDismiss
                )
            }
        )
}

@Composable
private fun RolePill(text: String, compact: Boolean, modifier: Modifier = Modifier) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = modifier,
        color = style.colors.accent.copy(alpha = 0.13f),
        shape = RoundedCornerShape(style.smallRadius)
    ) {
        Text(
            text = text,
            color = style.colors.accent,
            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun SmallAction(text: String, onClick: () -> Unit, danger: Boolean = false) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = if (danger) style.colors.danger.copy(alpha = 0.10f) else style.colors.accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(style.smallRadius)
    ) {
        Text(
            text = text,
            color = if (danger) style.colors.danger else style.colors.accent,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun EmptyCharacterCard(text: String) {
    val style = rememberCharacterStyle()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
        color = style.colors.card,
        shape = RoundedCornerShape(style.radius)
    ) {
        Text(
            text = text,
            color = style.colors.subText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(22.dp)
        )
    }
}

@Composable
fun CharacterAvatar(
    path: String,
    contentDescription: String,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(rememberCharacterStyle().colors.card),
        factory = {
            ImageView(it).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                this.contentDescription = contentDescription
            }
        },
        update = { imageView ->
            val target = path.trim()
            if (imageView.tag != target) {
                imageView.tag = target
                ImageLoader.load(context, target.ifBlank { null })
                    .placeholder(R.drawable.ic_bottom_person)
                    .error(R.drawable.ic_bottom_person)
                    .into(imageView)
            }
        },
        onRelease = { it.releaseComposeImage() }
    )
}
