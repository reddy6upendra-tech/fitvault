package com.fitvault.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import coil3.compose.AsyncImage
import com.fitvault.app.data.local.db.ClothingItemEntity
import com.fitvault.app.ui.theme.BrutalColors
import com.fitvault.app.ui.theme.BrutalDimens
import java.io.File

fun Modifier.brutalShadow(
    offsetX: Dp = BrutalDimens.ShadowOffset,
    offsetY: Dp = BrutalDimens.ShadowOffset,
    cornerRadius: Dp = BrutalDimens.CornerCard,
    shadowColor: Color = BrutalColors.Hairline
): Modifier = this

@Composable
fun BrutalCard(
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalColors.White,
    borderWidth: Dp = BrutalDimens.BorderThick,
    cornerRadius: Dp = BrutalDimens.CornerCard,
    shadowOffset: Dp = BrutalDimens.ShadowOffset,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor, shape)
            .border(borderWidth, BrutalColors.Hairline, shape)
            .let { base ->
                if (onClick != null) {
                    base.clickable(onClick = onClick)
                } else {
                    base
                }
            }
            .padding(contentPadding)
    ) {
        Column(content = content)
    }
}

@Composable
fun BrutalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = BrutalColors.Lime,
    contentColor: Color = BrutalColors.Black,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
    cornerRadius: Dp = BrutalDimens.CornerTight
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (enabled) containerColor else BrutalColors.SoftGrey
    val fg = if (enabled) contentColor else BrutalColors.MutedText

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, if (enabled) BrutalColors.Black.copy(alpha = 0.28f) else BrutalColors.Hairline, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (compact) 12.dp else 18.dp,
                vertical = if (compact) 10.dp else 14.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text.uppercase(),
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BrutalTagChip(
    label: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    selectedColor: Color = BrutalColors.Yellow,
    unselectedColor: Color = BrutalColors.White,
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    val bg = if (selected) selectedColor else unselectedColor

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, if (selected) BrutalColors.Black.copy(alpha = 0.45f) else BrutalColors.Hairline, shape)
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = BrutalColors.Black,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = BrutalColors.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BrutalStatusBadge(
    text: String,
    backgroundColor: Color,
    textColor: Color = BrutalColors.Black,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(1.dp, BrutalColors.Hairline, shape)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BrutalTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = BrutalColors.MutedText,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
        val shape = RoundedCornerShape(BrutalDimens.CornerTight)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(BrutalColors.White, shape)
                .border(1.dp, BrutalColors.Hairline, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText.copy(alpha = 0.68f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    cursorBrush = SolidColor(BrutalColors.Black),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingContent()
            }
        }
    }
}

@Composable
fun BrutalTopBar(
    title: String,
    subtitle: String? = null,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrutalColors.Cream)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navigationIcon != null) {
                navigationIcon()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = BrutalColors.MutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BrutalColors.Hairline)
        )
    }
}

data class BrutalNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val activeColor: Color
)

@Composable
fun BrutalBottomNavBar(
    tabs: List<BrutalNavTab>,
    currentRoute: String?,
    onSelect: (BrutalNavTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrutalColors.White)
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BrutalColors.Hairline)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val shape = RoundedCornerShape(14.dp)
                val bg = if (selected) tab.activeColor else Color.Transparent

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(bg, shape)
                        .let { m -> if (selected) m.border(1.dp, BrutalColors.Hairline, shape) else m }
                        .clickable { onSelect(tab) }
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) BrutalColors.Black else BrutalColors.MutedText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) BrutalColors.Black else BrutalColors.MutedText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun BrutalLoadingCard(
    title: String,
    subtitle: String? = null,
    progressFraction: Float? = null,
    accentColor: Color = BrutalColors.Lime,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "brutalBlocks")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chunkyPhase"
    )

    BrutalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = BrutalColors.White
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleMedium
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = BrutalColors.MutedText
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
                .background(BrutalColors.Cream, RoundedCornerShape(4.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            val totalBlocks = 8
            val activeCount = progressFraction?.let { (it * totalBlocks).toInt().coerceIn(0, totalBlocks) }
            val activeIdx = phase.toInt() % totalBlocks
            for (i in 0 until totalBlocks) {
                val filled = if (activeCount != null) {
                    i < activeCount
                } else {
                    i == activeIdx || i == (activeIdx + 1) % totalBlocks
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(
                            if (filled) accentColor else BrutalColors.SoftGrey,
                            RoundedCornerShape(2.dp)
                        )
                        .border(1.5.dp, BrutalColors.Black, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
fun BrutalSectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleMedium
        )
        if (trailing != null) trailing()
    }
}

@Composable
fun BrutalColorSwatch(
    colorName: String,
    hexColor: String? = null,
    modifier: Modifier = Modifier
) {
    val parsedColor = remember(colorName, hexColor) {
        parseBrutalColor(hexColor, colorName)
    }
    Row(
        modifier = modifier
            .background(BrutalColors.White, RoundedCornerShape(4.dp))
            .border(2.dp, BrutalColors.Black, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(parsedColor, CircleShape)
                .border(1.5.dp, BrutalColors.Black, CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = colorName,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
fun OutfitFlatLayCollage(
    items: List<ClothingItemEntity>,
    onItemClick: ((ClothingItemEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val fullBody = items.firstOrNull { it.category in listOf("FULL_BODY", "ETHNIC") }
    val topItem = items.firstOrNull { it.category == "TOP" }
    val bottomItem = items.firstOrNull { it.category == "BOTTOM" && it != fullBody }
    val outerItem = items.firstOrNull { it.category == "OUTERWEAR" }
    val footItem = items.firstOrNull { it.category == "FOOTWEAR" }
    val accItems = items.filter { it.category == "ACCESSORY" }

    val orderedItems = remember(items) {
        buildList {
            fullBody?.let { add(it) }
            topItem?.let { add(it) }
            bottomItem?.let { add(it) }
            outerItem?.let { add(it) }
            footItem?.let { add(it) }
            accItems.forEach { add(it) }
            items.forEach { if (!contains(it)) add(it) }
        }.take(6)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFDFBF7), Color(0xFFF4EDE3))
                )
            )
            .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onItemClick != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FLAT-LAY CARD",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = BrutalColors.MutedText
                )
                Box(
                    modifier = Modifier
                        .background(BrutalColors.White, RoundedCornerShape(20.dp))
                        .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(20.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "TAP PIECE TO SWAP",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = BrutalColors.MutedText
                    )
                }
            }
        }

        val rows = remember(orderedItems) { orderedItems.chunked(2) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { item ->
                        val imgPath = listOf(item.cutoutImagePath, item.originalImagePath)
                            .firstOrNull { File(it).exists() }
                        val cardHeight = when {
                            rowItems.size == 1 && rows.size == 1 -> 206.dp
                            rowItems.size == 1 -> 122.dp
                            else -> 144.dp
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(cardHeight)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrutalColors.White)
                                .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(12.dp))
                                .let { m -> if (onItemClick != null) m.clickable { onItemClick(item) } else m }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (imgPath != null) {
                                    AsyncImage(
                                        model = File(imgPath),
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrutalColors.MutedText
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = BrutalColors.MutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BrutalColors.Hairline)
        )

        Text(
            text = items.joinToString("  ·  ") { it.name },
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic
            ),
            color = BrutalColors.MutedText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LookbookMagazineSpreadCard(
    items: List<ClothingItemEntity>,
    title: String,
    occasion: String,
    subtitle: String? = null,
    wornBadge: String? = null,
    modifier: Modifier = Modifier
) {
    val swatches = remember(items) {
        items.distinctBy { it.primaryColor }.take(4)
    }
    val topPiece = items.firstOrNull { it.category in listOf("TOP", "ETHNIC", "FULL_BODY", "OUTERWEAR") } ?: items.firstOrNull()
    val bottomPiece = items.firstOrNull { it.category == "BOTTOM" && it != topPiece } ?: items.getOrNull(1)
    val footPiece = items.firstOrNull { it.category == "FOOTWEAR" && it != topPiece && it != bottomPiece } ?: items.getOrNull(2)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BrutalColors.Cream)
            .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CRINKLE  •  LOOKBOOK EDIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrutalColors.MutedText
                )
                Text(
                    text = "TODAY'S EDIT.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = BrutalColors.Black
                )
            }
            BrutalStatusBadge(text = occasion.uppercase(), backgroundColor = BrutalColors.Yellow)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BrutalColors.Black.copy(alpha = 0.25f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left vertical color-palette swatch rail
            Column(
                modifier = Modifier.width(46.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                swatches.forEach { piece ->
                    val swatchColor = runCatching {
                        Color(android.graphics.Color.parseColor(piece.colorHex))
                    }.getOrElse { BrutalColors.Yellow }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.dp, BrutalColors.Black.copy(alpha = 0.45f), CircleShape)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = piece.primaryColor.uppercase().take(7),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = BrutalColors.MutedText,
                            maxLines = 1
                        )
                    }
                }
            }

            // Right asymmetrical magazine spread frame
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .height(248.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrutalColors.White)
                    .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(14.dp))
                    .padding(8.dp)
            ) {
                val cw = maxWidth
                val ch = maxHeight

                @Composable
                fun spreadTile(piece: ClothingItemEntity?, xFrac: Float, yFrac: Float, wFrac: Float, hFrac: Float) {
                    if (piece == null) return
                    val path = listOf(piece.cutoutImagePath, piece.originalImagePath).firstOrNull { File(it).exists() }
                    Box(
                        modifier = Modifier
                            .offset(x = cw * xFrac, y = ch * yFrac)
                            .size(width = cw * wFrac, height = ch * hFrac)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(10.dp))
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (path != null) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = piece.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(piece.name, style = MaterialTheme.typography.labelSmall, color = Color.DarkGray)
                        }
                    }
                }

                spreadTile(topPiece, 0.02f, 0.02f, 0.56f, 0.56f)
                spreadTile(footPiece, 0.62f, 0.04f, 0.36f, 0.38f)
                spreadTile(bottomPiece, 0.30f, 0.42f, 0.66f, 0.56f)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(BrutalColors.Yellow)
                .border(1.dp, BrutalColors.Hairline, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = items.joinToString("  ·  ") { it.name.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = BrutalColors.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = BrutalColors.MutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!wornBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                BrutalStatusBadge(text = wornBadge, backgroundColor = BrutalColors.Lime)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TryOnHandoffBottomSheet(
    title: String,
    subtitle: String,
    promptPreview: String,
    imageCountLabel: String,
    onShareToGeminiApp: () -> Unit,
    onOpenGeminiWeb: () -> Unit,
    onImportResultImage: () -> Unit,
    onDirectApiTryOn: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BrutalColors.Cream
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BrutalStatusBadge("FREE PERSONAL GEMINI TRY-ON", BrutalColors.Lime)
            Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = BrutalColors.MutedText)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrutalColors.White, RoundedCornerShape(6.dp))
                    .border(2.dp, BrutalColors.Black, RoundedCornerShape(6.dp))
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("AUTO-COPIED PROMPT ($imageCountLabel)", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = promptPreview,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            BrutalButton(
                text = "Open Gemini App (Attach Photos)",
                icon = Icons.Default.Share,
                containerColor = BrutalColors.Lime,
                modifier = Modifier.fillMaxWidth(),
                onClick = onShareToGeminiApp
            )
            BrutalButton(
                text = "Copy Prompt & Open Gemini Web",
                icon = Icons.Default.OpenInBrowser,
                containerColor = BrutalColors.Yellow,
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenGeminiWeb
            )
            BrutalButton(
                text = "Save Result Photo Back Here",
                icon = Icons.Default.PhotoLibrary,
                containerColor = BrutalColors.Lilac,
                modifier = Modifier.fillMaxWidth(),
                onClick = onImportResultImage
            )
            if (onDirectApiTryOn != null) {
                BrutalButton(
                    text = "Or Use Billed Gemini Image API",
                    icon = Icons.Default.AutoAwesome,
                    compact = true,
                    containerColor = BrutalColors.White,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDirectApiTryOn
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun BrutalEmptyState(
    title: String,
    body: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    accentColor: Color = BrutalColors.Yellow,
    modifier: Modifier = Modifier
) {
    BrutalCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = accentColor
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.headlineSmall
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium
        )
        if (!actionText.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(12.dp))
            BrutalButton(
                text = actionText,
                onClick = onAction,
                containerColor = BrutalColors.White
            )
        }
    }
}

fun parseBrutalColor(hexColor: String?, colorName: String): Color {
    if (!hexColor.isNullOrBlank()) {
        runCatching {
            return Color(android.graphics.Color.parseColor(hexColor))
        }
    }
    val lower = colorName.lowercase()
    return when {
        "olive" in lower -> Color(0xFF556B2F)
        "sage" in lower -> Color(0xFF8F9779)
        "emerald" in lower || "forest" in lower -> Color(0xFF1B5E20)
        "green" in lower -> Color(0xFF2E7D32)
        "navy" in lower -> Color(0xFF1E3A8A)
        "cobalt" in lower || "royal" in lower -> Color(0xFF2563EB)
        "blue" in lower || "denim" in lower -> Color(0xFF3B82F6)
        "burgundy" in lower || "maroon" in lower || "wine" in lower -> Color(0xFF7F1D1D)
        "terracotta" in lower || "rust" in lower -> Color(0xFFC2410C)
        "coral" in lower || "salmon" in lower -> Color(0xFFFF5C8D)
        "red" in lower -> Color(0xFFDC2626)
        "mustard" in lower || "ochre" in lower || "gold" in lower -> Color(0xFFD97706)
        "yellow" in lower -> Color(0xFFFFD600)
        "cream" in lower || "ecru" in lower || "ivory" in lower || "off-white" in lower -> Color(0xFFF5F0DC)
        "beige" in lower || "sand" in lower || "khaki" in lower || "tan" in lower -> Color(0xFFD2B48C)
        "brown" in lower || "espresso" in lower || "chocolate" in lower -> Color(0xFF5D4037)
        "charcoal" in lower -> Color(0xFF374151)
        "grey" in lower || "gray" in lower -> Color(0xFF9CA3AF)
        "black" in lower -> Color(0xFF111111)
        "white" in lower -> Color(0xFFFFFFFF)
        "lavender" in lower || "lilac" in lower -> Color(0xFFC4B5FD)
        "purple" in lower || "plum" in lower -> Color(0xFF7E22CE)
        "pink" in lower -> Color(0xFFF472B6)
        "orange" in lower -> Color(0xFFF97316)
        "teal" in lower -> Color(0xFF0F766E)
        else -> Color(0xFFE5E7EB)
    }
}
