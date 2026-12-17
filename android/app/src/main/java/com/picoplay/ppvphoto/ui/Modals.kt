package com.picoplay.ppvphoto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.picoplay.ppvphoto.data.I18n
import com.picoplay.ppvphoto.model.GalleryItem
import com.picoplay.ppvphoto.model.Lang
import com.picoplay.ppvphoto.model.PendingPreview
import com.picoplay.ppvphoto.model.UploadBatchItem
import kotlinx.coroutines.launch

/**
 * Popup xem trước ảnh sau khi chụp hoặc tải lên 1 ảnh (#previewModal).
 */
@Composable
fun PreviewModal(
    pending: PendingPreview?,
    lang: Lang,
    palette: AppPalette,
    onShootAgain: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    if (pending == null) return
    val strings = I18n.of(lang)
    val titleSuffix =
        if (pending.total != null && pending.total > 1 && pending.index != null) {
            " (${pending.index}/${pending.total})"
        } else {
            ""
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.modalOverlay)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Giữ nguyên không đóng nhầm */ }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.modalBg)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp))
            ) {
                Text(
                    text = strings.modalTitle + titleSuffix,
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = pending.file,
                        contentDescription = strings.altPhoto,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModalButton(
                    text = strings.modalCancel,
                    textColor = palette.text,
                    bgColor = Color(0x2E8C8C96),
                    borderColor = palette.glassBorder,
                    modifier = Modifier.weight(1f),
                    onClick = onShootAgain
                )
                ModalButton(
                    text = strings.modalOk,
                    textColor = Color.White,
                    brush = FieldColors.okBtnBrush,
                    modifier = Modifier.weight(1f),
                    onClick = onSave
                )
                ModalButton(
                    text = strings.modalShare,
                    textColor = Color.White,
                    brush = FieldColors.shareBtnBrush,
                    modifier = Modifier.weight(1f),
                    onClick = onShare
                )
            }
        }
    }
}

/**
 * Modal Thư viện "Ảnh đã chụp" trong ngày (lưới 3 cột + chọn nhiều) và Lightbox xem phóng to.
 */
@Composable
fun GalleryModal(
    open: Boolean,
    items: List<GalleryItem>,
    selectedIds: Set<String>,
    lightboxItem: GalleryItem?,
    lang: Lang,
    palette: AppPalette,
    onClose: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onDeleteOne: (String) -> Unit,
    onDeleteSelected: () -> Unit,
    onDownloadSelected: () -> Unit,
    onShareSelected: () -> Unit,
    onOpenLightbox: (String) -> Unit,
    onCloseLightbox: () -> Unit,
    onLightboxDelete: (String) -> Unit,
    onLightboxDownload: (GalleryItem) -> Unit,
    onLightboxShare: (GalleryItem) -> Unit
) {
    if (!open && lightboxItem == null) return
    val strings = I18n.of(lang)
    val selectedCount = selectedIds.size
    val allSelected = items.isNotEmpty() && selectedCount == items.size

    if (open) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.modalOverlay)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onClose() }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.modalBg)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* Chặn click xuyên */ }
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedCount > 0) {
                            "${strings.galleryTitle} ($selectedCount/${items.size})"
                        } else {
                            "${strings.galleryTitle} (${items.size})"
                        },
                        color = palette.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .alpha(if (items.isEmpty()) 0.45f else 1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(FieldColors.orangeChipBrush)
                                .clickable(enabled = items.isNotEmpty(), onClick = onToggleSelectAll)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allSelected) strings.galleryDeselectAll else strings.gallerySelectAll,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0x338C8C96))
                                .clickable(onClick = onClose),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✕",
                                color = palette.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Lưới 3 cột
                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.galleryEmpty,
                            color = palette.muted,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        items(items, key = { it.id }) { item ->
                            val isSelected = item.id in selectedIds
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black)
                                    .border(
                                        width = 2.dp,
                                        color = if (isSelected) FieldColors.selectedBlue else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onOpenLightbox(item.id) }
                            ) {
                                AsyncImage(
                                    model = item.file,
                                    contentDescription = strings.altPhoto,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Nút xoá góc trên trái
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(5.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                        .clickable { onDeleteOne(item.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                // Nút chọn góc trên phải
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) FieldColors.selectedBlue
                                            else Color.Black.copy(alpha = 0.45f)
                                        )
                                        .border(
                                            1.5.dp,
                                            if (isSelected) FieldColors.selectedBlue else Color.White.copy(alpha = 0.8f),
                                            CircleShape
                                        )
                                        .clickable { onToggleSelect(item.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Thanh hành động dưới cùng
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(width = 0.5.dp, color = palette.glassBorder)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModalButton(
                        text = strings.galleryDelete,
                        textColor = if (palette.isDark) FieldColors.dangerText else FieldColors.dangerTextLight,
                        bgColor = FieldColors.dangerBg,
                        borderColor = FieldColors.dangerBorder,
                        enabled = selectedCount > 0,
                        modifier = Modifier.weight(1f),
                        onClick = onDeleteSelected
                    )
                    ModalButton(
                        text = strings.galleryDownload,
                        textColor = palette.text,
                        bgColor = Color(0x2E8C8C96),
                        borderColor = palette.glassBorder,
                        enabled = selectedCount > 0,
                        modifier = Modifier.weight(1f),
                        onClick = onDownloadSelected
                    )
                    ModalButton(
                        text = strings.modalShare,
                        textColor = Color.White,
                        brush = FieldColors.shareBtnBrush,
                        enabled = selectedCount > 0,
                        modifier = Modifier.weight(1f),
                        onClick = onShareSelected
                    )
                }
            }
        }
    }

    // Lightbox xem to 1 ảnh
    if (lightboxItem != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.80f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onCloseLightbox() }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.modalBg)
                    .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { /* Chặn đóng */ }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .background(Color.Black)
                ) {
                    AsyncImage(
                        model = lightboxItem.file,
                        contentDescription = strings.altPhoto,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 480.dp)
                            .align(Alignment.Center)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(onClick = onCloseLightbox),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✕", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModalButton(
                        text = strings.galleryDelete,
                        textColor = if (palette.isDark) FieldColors.dangerText else FieldColors.dangerTextLight,
                        bgColor = FieldColors.dangerBg,
                        borderColor = FieldColors.dangerBorder,
                        modifier = Modifier.weight(1f),
                        onClick = { onLightboxDelete(lightboxItem.id) }
                    )
                    ModalButton(
                        text = strings.galleryDownload,
                        textColor = palette.text,
                        bgColor = Color(0x2E8C8C96),
                        borderColor = palette.glassBorder,
                        modifier = Modifier.weight(1f),
                        onClick = { onLightboxDownload(lightboxItem) }
                    )
                    ModalButton(
                        text = strings.modalShare,
                        textColor = Color.White,
                        brush = FieldColors.shareBtnBrush,
                        modifier = Modifier.weight(1f),
                        onClick = { onLightboxShare(lightboxItem) }
                    )
                }
            }
        }
    }
}

/**
 * Màn hình duyệt nhiều ảnh tải lên từ album (#uploadReviewModal) và trình xem phóng to (#uploadViewer)
 * hỗ trợ vuốt trái/phải mượt mà bằng HorizontalPager.
 */
@Composable
fun UploadReviewModal(
    items: List<UploadBatchItem>,
    viewerIndex: Int?,
    lang: Lang,
    palette: AppPalette,
    onOpenViewer: (Int) -> Unit,
    onCloseViewer: () -> Unit,
    onChangeViewerIndex: (Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onDiscard: () -> Unit,
    onConfirm: () -> Unit,
    onShare: () -> Unit
) {
    if (items.isEmpty()) return
    val strings = I18n.of(lang)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.modalOverlay)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Màn hình duyệt không đóng khi chạm ra ngoài */ }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.modalBg)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.uploadReviewTitle,
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(FieldColors.okBtnBrush)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = strings.uploadCountLabel.replace("{n}", items.size.toString()),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Text(
                text = strings.uploadHint,
                color = palette.muted,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black)
                            .clickable { onOpenViewer(idx) }
                    ) {
                        AsyncImage(
                            model = item.file,
                            contentDescription = strings.altPhoto,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Số thứ tự góc dưới trái
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.Black.copy(alpha = 0.62f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = (idx + 1).toString(),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        // Nút bỏ ảnh góc trên trái
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                .clickable { onRemoveItem(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 0.5.dp, color = palette.glassBorder)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModalButton(
                    text = strings.uploadDiscard,
                    textColor = palette.text,
                    bgColor = Color(0x2E8C8C96),
                    borderColor = palette.glassBorder,
                    modifier = Modifier.weight(1f),
                    onClick = onDiscard
                )
                ModalButton(
                    text = strings.modalShare,
                    textColor = Color.White,
                    brush = FieldColors.shareBtnBrush,
                    modifier = Modifier.weight(1f),
                    onClick = onShare
                )
                ModalButton(
                    text = "${strings.uploadConfirm} (${items.size})",
                    textColor = Color.White,
                    brush = FieldColors.okBtnBrush,
                    modifier = Modifier.weight(1.25f),
                    onClick = onConfirm
                )
            }
        }
    }

    // Trình xem phóng to từng ảnh có vuốt ngang + nút ‹ ›
    if (viewerIndex != null && viewerIndex in items.indices) {
        val pagerState = rememberPagerState(
            initialPage = viewerIndex.coerceIn(0, items.lastIndex),
            pageCount = { items.size }
        )
        val scope = rememberCoroutineScope()

        LaunchedEffect(pagerState.currentPage) {
            if (pagerState.currentPage != viewerIndex) {
                onChangeViewerIndex(pagerState.currentPage)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(FieldColors.okBtnBrush)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${items.size}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onCloseViewer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✕", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val item = items.getOrNull(page)
                    if (item != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = item.file,
                                contentDescription = strings.altPhoto,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Nút ‹ trước
                val canPrev = pagerState.currentPage > 0
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .size(48.dp)
                        .alpha(if (canPrev) 1f else 0.25f)
                        .clip(CircleShape)
                        .background(Color(0x9E141418))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable(enabled = canPrev) {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("‹", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }

                // Nút › sau
                val canNext = pagerState.currentPage < items.lastIndex
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .size(48.dp)
                        .alpha(if (canNext) 1f else 0.25f)
                        .clip(CircleShape)
                        .background(Color(0x9E141418))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable(enabled = canNext) {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(items.lastIndex))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("›", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModalButton(
                    text = strings.uploadRemove,
                    textColor = FieldColors.dangerText,
                    bgColor = FieldColors.dangerBg,
                    borderColor = FieldColors.dangerBorder,
                    modifier = Modifier.weight(1f),
                    onClick = { onRemoveItem(pagerState.currentPage) }
                )
                ModalButton(
                    text = strings.uploadDone,
                    textColor = Color.White,
                    brush = FieldColors.okBtnBrush,
                    modifier = Modifier.weight(1f),
                    onClick = onCloseViewer
                )
            }
        }
    }
}

@Composable
fun ModalButton(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    bgColor: Color? = null,
    brush: Brush? = null,
    borderColor: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    var mod = modifier
        .defaultMinSize(minHeight = 46.dp)
        .alpha(if (enabled) 1f else 0.45f)
        .clip(shape)

    mod = when {
        brush != null -> mod.background(brush)
        bgColor != null -> mod.background(bgColor)
        else -> mod
    }
    if (borderColor != null) {
        mod = mod.border(1.dp, borderColor, shape)
    }

    Box(
        modifier = mod
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
