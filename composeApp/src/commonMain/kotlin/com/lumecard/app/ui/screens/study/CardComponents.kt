package com.lumecard.app.ui.screens.study

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumecard.app.i18n.I18nManager
import com.lumecard.app.font.FontRegistry
import com.lumecard.app.i18n.I18nStrings
import com.lumecard.app.platform.ImageRef
import com.lumecard.app.platform.MEDIA_TARGET_KEY
import com.lumecard.app.platform.MediaTarget
import com.lumecard.app.platform.matchesFace
import com.lumecard.app.platform.parseImageRefs
import com.lumecard.app.ui.components.MarkdownText
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import com.lumecard.shared.model.hasVisibleCardText
import com.lumecard.app.ui.screens.settings.AnswerDisplayMode
import org.koin.compose.koinInject

private const val FLIP_DURATION_MS = 500
@Composable
internal fun CardContent(
    card: Card,
    isFlipped: Boolean,
    displayMode: AnswerDisplayMode,
    horizontalCenter: Boolean = false,
    verticalCenter: Boolean = false,
    fontSize: Int = 16,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
    onConfirmChoice: ((Boolean?) -> Unit)? = null,
    onImageViewerChanged: (Boolean) -> Unit = {},
    viewportHeightPx: Float = 0f,
    judgmentAnswer: Boolean? = null,
) {
    val strings = koinInject<I18nManager>().strings
    // Viewer state lives here, outside key(card.id)/FlipCard, so it survives card flips and
    // recomposition. The Dialog is an independent layer and never enters the 3D/mirror subtree.
    var viewerTarget by remember(card.id) { mutableStateOf<Pair<ImageRef, androidx.compose.ui.graphics.ImageBitmap>?>(null) }
    LaunchedEffect(viewerTarget) { onImageViewerChanged(viewerTarget != null) }
    val imageRefs = remember(card.media, card.metadata[MEDIA_TARGET_KEY]) {
        parseImageRefs(card)
    }
    val onOpenViewer: (ImageRef, androidx.compose.ui.graphics.ImageBitmap) -> Unit = { ref, bitmap ->
        viewerTarget = ref to bitmap
    }
    val splitJudgment = displayMode == AnswerDisplayMode.SPLIT && card.type == CardType.TRUE_FALSE
    val judgmentContent = remember(card) { card.judgmentContent() }
    var selectedOptions by remember(card.id, card.type, card.back, judgmentContent) { mutableStateOf(emptySet<Int>()) }
    fun selectedJudgment() =
        if (card.type == CardType.TRUE_FALSE) selectedOptions.singleOrNull()?.let { it == 0 } else null
    val front: @Composable (Boolean) -> Unit = { readOnly ->
        CardFace(
            card, showBack = false,
            onConfirmChoice = onConfirmChoice?.takeUnless { readOnly }?.let { confirm ->
                { confirm(selectedJudgment()) }
            },
            horizontalCenter = horizontalCenter, fontSize = fontSize, fontFamily = fontFamily,
            selectedOptions = selectedOptions,
            onToggleChoice = { index ->
                selectedOptions = when {
                    card.type == CardType.TRUE_FALSE -> setOf(index)
                    index in selectedOptions -> selectedOptions - index
                    else -> selectedOptions + index
                }
            },
            showJudgmentOptions = !readOnly || displayMode == AnswerDisplayMode.FLIP,
        )
    }
    val back: @Composable (Boolean) -> Unit = { showQuestion ->
        CardFace(
            card, showBack = true, horizontalCenter = horizontalCenter, fontSize = fontSize, fontFamily = fontFamily,
            showChoiceQuestion = showQuestion, judgmentAnswer = judgmentAnswer ?: selectedJudgment(),
        )
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        when (displayMode) {
            AnswerDisplayMode.FLIP -> {
                key(card.id) {
                    FlipCard(
                        isFlipped = isFlipped,
                        front = { front(isFlipped) },
                        back = { back(true) }
                    )
                }
            }
            AnswerDisplayMode.SPLIT -> {
                if (isFlipped) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                    strings.studyQuestion,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            Spacer(Modifier.weight(1f))
                            Text(
                                cardTypeName(card.type),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.6f)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                    ) {
                        front(true)
                    }
                } else {
                    front(false)
                }
                if (splitJudgment) {
                    // Keep front/both images in the same composition before and after reveal.
                    val frontImages = remember(imageRefs) { imageRefs.filter { it.matchesFace(isFront = true) } }
                    CardImageBlock(frontImages, strings, onOpenViewer)
                }
                if (isFlipped) {
                    Spacer(Modifier.height(16.dp))
                    val answerHeading = remember(card.id) { BringIntoViewRequester() }
                    var headingPlaced by remember(card.id) { mutableStateOf(false) }
                    if (headingPlaced && viewportHeightPx > 0f) {
                        LaunchedEffect(answerHeading) {
                            // Include the following answer so a long question scrolls past the heading.
                            answerHeading.bringIntoView(Rect(0f, 0f, 1f, viewportHeightPx))
                        }
                    }
                    Surface(
                        modifier = Modifier.bringIntoViewRequester(answerHeading).onPlaced { headingPlaced = true },
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                    strings.studyAnswer,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            Spacer(Modifier.weight(1f))
                            Text(
                                    strings.studyRevealed,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                                )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.2f)
                    ) {
                        back(false)
                    }
                    if (splitJudgment) {
                        val answerImages = remember(imageRefs) { imageRefs.filter { it.target == MediaTarget.BACK } }
                        CardImageBlock(answerImages, strings, onOpenViewer)
                    }
                }
            }
        }
        // Images are rendered outside FlipCard: no mirroring, no 3D layer, no subtree rebuild.
        if (!splitJudgment) {
            val visible = remember(imageRefs, displayMode, isFlipped) {
                imageRefs.filter { ref ->
                    when (displayMode) {
                        AnswerDisplayMode.SPLIT -> isFlipped || ref.matchesFace(isFront = true)
                        AnswerDisplayMode.FLIP -> ref.matchesFace(isFront = !isFlipped)
                    }
                }
            }
            CardImageBlock(visible, strings, onOpenViewer)
        }
    }
    viewerTarget?.let { (ref, bitmap) ->
        ImageViewerDialog(
            ref = ref,
            bitmap = bitmap,
            strings = strings,
            onDismiss = { viewerTarget = null }
        )
    }
}

@Composable
internal fun FlipCard(
    isFlipped: Boolean,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit
) {
    val rotation = remember { Animatable(if (isFlipped) 180f else 0f) }
    var cardWidth by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(isFlipped) {
        rotation.animateTo(
            targetValue = if (isFlipped) 180f else 0f,
            animationSpec = tween(FLIP_DURATION_MS)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { cardWidth = it.width.coerceAtLeast(1).toFloat() }
            .graphicsLayer {
                rotationY = rotation.value
                cameraDistance = cardWidth * 8f
            }
    ) {
        if (rotation.value < 90f) {
            front()
        } else {
            Box(modifier = Modifier.graphicsLayer { scaleX = -1f }) {
                back()
            }
        }
    }
}

@Composable
internal fun CardFace(
    card: Card,
    showBack: Boolean,
    onConfirmChoice: (() -> Unit)? = null,
    horizontalCenter: Boolean = false,
    fontSize: Int = 16,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
    selectedOptions: Set<Int> = emptySet(),
    onToggleChoice: (Int) -> Unit = {},
    showChoiceQuestion: Boolean = true,
    showJudgmentOptions: Boolean = true,
    judgmentAnswer: Boolean? = null,
) {
    val clozeRegex = remember { Regex("\\{\\{c\\d+::([^}]+)\\}\\}") }
    val clozeHintRegex = remember { Regex("\\{\\{c\\d+::([^}]+)::([^}]+)\\}\\}") }

    val strings = koinInject<I18nManager>().strings
    val align = if (horizontalCenter) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (horizontalCenter) TextAlign.Center else TextAlign.Start
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        when (card.type) {
            CardType.BASIC, CardType.REVERSED -> {
                val fontId = card.metadata["fontFamily"] ?: ""
                val ff = fontFamily ?: com.lumecard.app.font.FontRegistry.resolveFontFamily(
                    if (fontId.isNotBlank()) fontId else com.lumecard.app.font.FontRegistry.defaultFontId
                )
                Text(
                    text = if (showBack) card.back else card.front,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = textAlign,
                    fontSize = fontSize.sp,
                    fontFamily = ff,
                )
            }
            CardType.RICH_TEXT -> {
                val html = if (showBack) card.back else card.front
                RichTextCardFace(html = html, horizontalCenter = horizontalCenter)
            }
            CardType.MARKDOWN, CardType.AI_GENERATED -> {
                MarkdownText(
                    markdown = if (showBack) card.back else card.front,
                    modifier = Modifier.fillMaxWidth(),
                    center = true,
                )
            }
            CardType.CLOZE -> {
                if (!showBack) {
                    val displayText = remember(card.front) { card.front.replace(clozeHintRegex, "____").replace(clozeRegex, "____") }
                    Text(displayText, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = textAlign, fontSize = fontSize.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(strings.studyClozeHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                } else {
                    val annotated = buildAnnotatedString {
                        var pos = 0
                        for (match in clozeRegex.findAll(card.front)) {
                            if (pos < match.range.first) {
                                append(card.front.substring(pos, match.range.first))
                            }
                            withStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = Color.Red)) {
                                append(match.groupValues[1].substringBefore("::"))
                            }
                            pos = match.range.last + 1
                        }
                        if (pos < card.front.length) {
                            append(card.front.substring(pos))
                        }
                    }
                    Text(annotated, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = textAlign, fontSize = fontSize.sp)
                }
            }
            CardType.TRUE_FALSE -> {
                JudgmentFace(
                    card, showBack, showChoiceQuestion, showJudgmentOptions, judgmentAnswer,
                    selectedOptions.singleOrNull(), onToggleChoice, onConfirmChoice, strings,
                )
            }
            CardType.MULTIPLE_CHOICE -> {
                val question = card.front
                // 先 trim 再过滤空串，避免行尾空白/空白选项导致 index 与展示不一致。
                val options = remember(card.back) { card.back.split("\n").map { it.trim() }.filter { it.isNotBlank() } }
                val cleanOptions = remember(options) { options.map { it.removePrefix("+").trim() } }
                val correctIndices = remember(options) {
                    options.mapIndexedNotNull { i, opt -> if (opt.startsWith("+")) i else null }.toSet()
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f),
                    shape = RoundedCornerShape(12.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (showChoiceQuestion) {
                            Text(
                                question,
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                        if (!showBack) {
                            cleanOptions.forEachIndexed { idx, displayOpt ->
                                val isSelected = idx in selectedOptions
                                FilterChip(
                                    selected = isSelected,
                                    enabled = onConfirmChoice != null,
                                    onClick = { onToggleChoice(idx) },
                                    label = { Text(displayOpt) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    ),
                                )
                            }
                            if (onConfirmChoice != null) {
                                Spacer(Modifier.height(16.dp))
                                Button(
                                    onClick = onConfirmChoice,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                    enabled = selectedOptions.isNotEmpty(),
                                ) {
                                    Text(strings.studyShowAnswer)
                                }
                            }
                        } else {
                            cleanOptions.forEachIndexed { idx, displayOpt ->
                                val isCorrect = idx in correctIndices
                                val indicator = if (isCorrect) "\u2713 " else ""
                                val color = if (isCorrect) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(indicator, fontWeight = FontWeight.Bold, color = color)
                                    Spacer(Modifier.width(4.dp))
                                    FilterChip(
                                        selected = isCorrect,
                                        onClick = {},
                                        label = {
                                            Text(displayOpt, fontWeight = FontWeight.Bold, color = color)
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFE8F5E9),
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showBack) {
            CardExplanation(card.explanation, card.type, strings.studyExplanation, horizontalCenter, fontSize, fontFamily)
        }
    }
}

@Composable
private fun JudgmentFace(
    card: Card,
    showBack: Boolean,
    showQuestion: Boolean,
    showOptions: Boolean,
    submittedAnswer: Boolean?,
    selected: Int?,
    onSelect: (Int) -> Unit,
    onConfirm: (() -> Unit)?,
    strings: I18nStrings,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f),
    ) {
        Column(Modifier.padding(16.dp)) {
            if (showQuestion) Text(card.front, style = MaterialTheme.typography.titleMedium)
            if (showBack) {
                if (showQuestion) Spacer(Modifier.height(12.dp))
                JudgmentResult(card.back.toBooleanStrictOrNull(), submittedAnswer, strings)
            } else if (showOptions) {
                Column(Modifier.selectableGroup().padding(top = 8.dp)) {
                    listOf(strings.trueFalseTrue, strings.trueFalseFalse).forEachIndexed { index, option ->
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = index == selected,
                                enabled = onConfirm != null,
                                role = Role.RadioButton,
                                onClick = { onSelect(index) },
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = index == selected, enabled = onConfirm != null, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(option)
                        }
                    }
                }
                if (onConfirm != null) {
                    Button(
                        onClick = onConfirm,
                        enabled = selected != null,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                    ) {
                        Text(strings.studyShowAnswer)
                    }
                }
            }
        }
    }
}

@Composable
private fun JudgmentResult(correctAnswer: Boolean?, submittedAnswer: Boolean?, strings: I18nStrings) {
    val colors = MaterialTheme.colorScheme
    val darkSurface = colors.surface.luminance() < 0.5f
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (option in listOf(true, false)) {
            val correct = option == correctAnswer
            val selectedWrong = correctAnswer != null && !correct && option == submittedAnswer
            val foreground = when {
                correct -> if (darkSurface) Color(0xFFA5D6A7) else Color(0xFF1B5E20)
                selectedWrong -> if (darkSurface) Color(0xFFFFB4AB) else Color(0xFFB3261E)
                else -> colors.onSurfaceVariant
            }
            val background = when {
                correct -> if (darkSurface) Color(0xFF15351B) else Color(0xFFE8F5E9)
                selectedWrong -> if (darkSurface) Color(0xFF491311) else Color(0xFFFCE8E6)
                else -> colors.surfaceVariant
            }
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    if (correct || selectedWrong) {
                        Icon(
                            imageVector = if (correct) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = if (correct) strings.studyCorrectAnswer else strings.studyYourAnswer,
                            tint = foreground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = background,
                    contentColor = foreground,
                ) {
                    Text(
                        text = if (option) strings.trueFalseTrue else strings.trueFalseFalse,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (correct || selectedWrong) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CardExplanation(
    explanation: String,
    type: CardType,
    label: String,
    horizontalCenter: Boolean,
    fontSize: Int,
    fontFamily: FontFamily?,
) {
    if (!remember(explanation) { hasVisibleCardText(explanation) }) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (horizontalCenter) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        val renderAsHtml = type == CardType.RICH_TEXT && remember(explanation) { hasRichExplanationMarkup(explanation) }
        if (renderAsHtml) {
            RichTextCardFace(html = explanation, horizontalCenter = horizontalCenter, explanationLabel = label)
        } else {
            ExplanationHeading(label)
            when (type) {
                CardType.MARKDOWN, CardType.AI_GENERATED -> MarkdownText(
                    markdown = explanation,
                    modifier = Modifier.fillMaxWidth(),
                    center = true,
                )
                CardType.MULTIPLE_CHOICE, CardType.TRUE_FALSE -> Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                else -> Text(
                    text = explanation,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = if (horizontalCenter) TextAlign.Center else TextAlign.Start,
                    fontSize = (fontSize - 2).coerceAtLeast(12).sp,
                    fontFamily = fontFamily ?: FontRegistry.resolveFontFamily(FontRegistry.defaultFontId),
                )
            }
        }
    }
}

@Composable
private fun ExplanationHeading(label: String) {
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
}

@Composable
internal fun cardTypeName(type: CardType): String {
    val strings = koinInject<I18nManager>().strings
    return when (type) {
        CardType.BASIC -> strings.studyCardTypeBasic
        CardType.REVERSED -> strings.studyCardTypeReversed
        CardType.CLOZE -> strings.studyCardTypeCloze
        CardType.MULTIPLE_CHOICE -> strings.studyCardTypeChoice
        CardType.TRUE_FALSE -> strings.cardTypeTrueFalse
        CardType.MARKDOWN -> strings.studyCardTypeMarkdown
        CardType.AI_GENERATED -> strings.studyCardTypeAi
        CardType.RICH_TEXT -> strings.studyCardTypeRichText
    }
}

@Composable
internal fun RichTextCardFace(html: String, horizontalCenter: Boolean = false, explanationLabel: String? = null) {
    if (html.isBlank()) return
    // 以 html 为 key：切卡时整段 state 重建，避免复用上一张卡的富文本状态。
    key(html) {
        // 用 Compose Rich Editor 的 setHtml 解析 HTML 得到 AnnotatedString（含加粗/颜色/字号等 SpanStyle），
        // 但渲染改用 compose 原生 BasicText —— 绕开 richeditor 1.0.0 的 BasicRichText 渲染 bug
        // （它在渲染 colorSpace=Uninitialized 的 Color 时当成透明，导致无显式颜色的文字不可见）。
        val state = rememberRichTextState()
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(html) {
            state.setHtml(html)
            ready = true
        }
        // setHtml 完成前只渲染空 Box，避免首帧显示上一张卡解析后的旧内容。
        if (!ready) {
            Box(Modifier.fillMaxWidth())
        } else {
            // setHtml 对「无显式 color」的文字会写入一个完全透明（alpha=0）的 Color，
            // BasicText 把它当成透明 → 不可见；而显式设了颜色的（如红色）正常。
            // 这里把 alpha==0 的 span 颜色替换为 Color.Unspecified，让 BasicText 正确
            // 回退到样式基础色，加粗/颜色/字号等 SpanStyle 正常显示。
            val annotated = remember(state.annotatedString, horizontalCenter) {
                val src = state.annotatedString
                val builder = AnnotatedString.Builder()
                builder.append(src.text)
                for (range in src.spanStyles) {
                    if (range.start >= range.end) continue
                    val item = range.item
                    val fixed = if (item.color.alpha == 0f) {
                        item.copy(color = Color.Unspecified)
                    } else item
                    builder.addStyle(fixed, range.start, range.end)
                }
                // 段落样式（如标题对齐/行高）一并保留，避免 h1-h6 等结构信息丢失。
                // 若开启了卡片级水平居中，则强制覆盖每个段落的对齐为 Center，
                // 保证「水平居中」开关对所有段落（含 HTML 内单独设了左对齐的）都生效。
                for (range in src.paragraphStyles) {
                    if (range.start >= range.end) continue
                    val item = if (horizontalCenter) range.item.copy(textAlign = TextAlign.Center) else range.item
                    builder.addStyle(item, range.start, range.end)
                }
                builder.toAnnotatedString()
            }
            if (explanationLabel == null || remember(annotated.text) { hasVisibleCardText(annotated.text) }) {
                if (explanationLabel != null) ExplanationHeading(explanationLabel)
                BasicText(
                    text = annotated,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        textAlign = if (horizontalCenter) TextAlign.Center else TextAlign.Unspecified
                    ),
                )
            }
        }
    }
}

@Composable
internal fun CompletionStat(
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun formatElapsedTime(totalSeconds: Int, strings: I18nStrings): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes > 0) {
        if (minutes >= 60) {
            val hours = minutes / 60
            val mins = minutes % 60
            StringBuilder().append(hours).append(strings.timeHours).append(mins).append(strings.timeMinutes).toString()
        } else {
            StringBuilder().append(minutes).append(strings.timeMinutes).append(seconds).append(strings.timeSeconds).toString()
        }
    } else {
        StringBuilder().append(seconds).append(strings.timeSeconds).toString()
    }
}

// The explanation editor accepts plain text even on rich-text cards. Match explicit HTML markup
// so type parameters such as List<T> and ordinary line breaks keep their literal meaning.
private val richExplanationMarkup = Regex(
    """</(?:p|div|span|a|b|strong|i|em|u|s|del|strike|sub|sup|code|pre|h[1-6]|li|ul|ol|blockquote|font|table|tr|td|th|body|html)\s*>|<(?:br|hr|img)(?=[\s/>])[^<>]*>""",
    RegexOption.IGNORE_CASE,
)

internal fun hasRichExplanationMarkup(text: String): Boolean = richExplanationMarkup.containsMatchIn(text)
