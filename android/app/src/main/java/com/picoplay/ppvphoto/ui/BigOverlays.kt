package com.picoplay.ppvphoto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.picoplay.ppvphoto.data.I18n
import com.picoplay.ppvphoto.data.Suggestions
import com.picoplay.ppvphoto.model.FieldKey
import com.picoplay.ppvphoto.model.Lang
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Ô nhập phóng to đè lên khung camera (#bigEditWrap) để tránh bàn phím che panel phía dưới.
 * - Hỗ trợ gợi ý Project và cây 2 cấp Stage.
 * - Không tự bật bàn phím cho Project/Stage để không che chip gợi ý.
 * - Chạm ra ngoài vùng nhập = đóng và GIỮ nội dung đã gõ.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BigEditOverlay(
    activeField: FieldKey?,
    value: String,
    lang: Lang,
    onChange: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    if (activeField == null) return

    val strings = I18n.of(lang)
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var stageView by remember(activeField) {
        val initial = if (activeField == FieldKey.STAGE) {
            val root = value.split(Suggestions.STAGE_SPLIT).firstOrNull()?.trim().orEmpty()
            val node = Suggestions.findStageNode(root)
            if (node != null) Suggestions.STAGE_TREE.indexOf(node) else -1
        } else {
            -1
        }
        mutableIntStateOf(initial)
    }

    val hasSuggestions = activeField == FieldKey.PROJECT || activeField == FieldKey.STAGE
    val placeholder = when (activeField) {
        FieldKey.ITEM -> strings.phItem
        FieldKey.PROJECT -> strings.phProject
        FieldKey.TEAM -> strings.phTeam
        FieldKey.STAGE -> strings.phStage
    }

    LaunchedEffect(activeField) {
        if (activeField == FieldKey.ITEM || activeField == FieldKey.TEAM) {
            delay(40)
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                focusManager.clearFocus()
                keyboardController?.hide()
                onConfirm()
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 18.dp, end = 18.dp)
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { /* Chặn click xuyên ra ngoài */ },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Ô nhập lớn có màu nền gradient khớp với ô nhỏ
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(FieldColors.brushFor(activeField))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 48.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { next ->
                        if (next.length <= 40) onChange(next)
                    },
                    singleLine = true,
                    cursorBrush = SolidColor(Color.White),
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onConfirm()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.Center) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic,
                                    textAlign = TextAlign.Center
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (value.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 0.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable {
                                onChange("")
                                if (activeField == FieldKey.STAGE) stageView = -1
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Danh sách chip gợi ý lớn (>= 44dp)
            if (hasSuggestions) {
                val activeStageNode =
                    if (activeField == FieldKey.STAGE && stageView in Suggestions.STAGE_TREE.indices) {
                        Suggestions.STAGE_TREE[stageView]
                    } else {
                        null
                    }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeField == FieldKey.PROJECT) {
                            Suggestions.PROJECT_SUGGESTIONS.forEach { proj ->
                                SuggestChip(label = proj) { onChange(proj) }
                            }
                        } else if (activeField == FieldKey.STAGE && activeStageNode == null) {
                            Suggestions.STAGE_TREE.forEachIndexed { idx, node ->
                                val label = Suggestions.stageText(node.name, lang)
                                SuggestChip(label = label) {
                                    onChange(label + Suggestions.STAGE_SEP)
                                    stageView = idx
                                }
                            }
                        } else if (activeField == FieldKey.STAGE && activeStageNode != null) {
                            // Chip quay lại màu cam nổi bật
                            SuggestBackChip(
                                label = "‹ ${Suggestions.stageText(activeStageNode.name, lang)}"
                            ) {
                                stageView = -1
                            }
                            val parentText = Suggestions.stageText(activeStageNode.name, lang)
                            activeStageNode.kids.forEach { kid ->
                                val kidText = Suggestions.stageText(kid, lang)
                                SuggestChip(label = kidText) {
                                    onChange(parentText + Suggestions.STAGE_SEP + kidText)
                                }
                            }
                        }
                    }
                }

                // Dòng gợi ý đỏ / chữ vàng nổi bật
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFC62828))
                        .border(1.5.dp, Color(0x8CFFD84D), RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = strings.bigEditHint,
                        color = Color(0xFFFFD84D),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Hai nút Huỷ / Đồng ý
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                OverlayActionButton(
                    text = "✕ ${strings.cancelLabel}",
                    background = Color(0x9E461414),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onCancel()
                    }
                )
                OverlayActionButton(
                    text = "✓ ${strings.confirmLabel}",
                    background = Color(0xA6145A37),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onConfirm()
                    }
                )
            }
        }
    }
}

@Composable
private fun SuggestChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xB8146E50))
            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SuggestBackChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(FieldColors.orangeChipBrush)
            .border(1.5.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/**
 * Khối phóng to cho Progress (%): ô nhập số lớn đồng bộ 2 chiều với thanh trượt.
 * Cho phép xoá trắng khi gõ số mới mượt mà trên bàn phím số Android.
 */
@Composable
fun BigProgressOverlay(
    open: Boolean,
    value: Int,
    lang: Lang,
    palette: AppPalette,
    onChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    if (!open) return

    val strings = I18n.of(lang)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var textValue by remember(open) { mutableStateOf(value.toString()) }

    LaunchedEffect(value) {
        val parsed = textValue.toIntOrNull()
        if (textValue.isNotEmpty() && parsed != value) {
            textValue = value.toString()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Không tự đóng khi chạm ra ngoài để kéo thanh trượt mượt mà */ }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 20.dp, end = 20.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(FieldColors.progressBrush)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.phProgress,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    BasicTextField(
                        value = textValue,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            textValue = digits
                            if (digits.isEmpty()) {
                                onChange(0)
                            } else {
                                val clamped = digits.toIntOrNull()?.coerceIn(0, 100) ?: 0
                                onChange(clamped)
                                if (clamped.toString() != digits && digits.toIntOrNull() != null && digits.toInt() > 100) {
                                    textValue = "100"
                                }
                            }
                        },
                        singleLine = true,
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onConfirm()
                            }
                        ),
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 46.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.width(108.dp)
                    )
                    Text(
                        text = "%",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Slider(
                    value = value.toFloat(),
                    onValueChange = { v ->
                        val pct = v.roundToInt().coerceIn(0, 100)
                        textValue = pct.toString()
                        onChange(pct)
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = palette.sliderTrack
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OverlayActionButton(
                    text = "✕ ${strings.cancelLabel}",
                    background = Color(0x9E461414),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onCancel()
                    }
                )
                OverlayActionButton(
                    text = "✓ ${strings.confirmLabel}",
                    background = Color(0xA6145A37),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onConfirm()
                    }
                )
            }
        }
    }
}

@Composable
private fun OverlayActionButton(
    text: String,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
