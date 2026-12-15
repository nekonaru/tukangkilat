package id.tukangkilat.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.tukangkilat.app.R
import id.tukangkilat.app.ui.theme.TKColor
import id.tukangkilat.app.ui.theme.TKShape
import id.tukangkilat.app.ui.theme.TKSpacing

/** Legacy names delegate to the design system so every screen inherits the new theme. */
@Composable
fun TKPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    TKButton(text, onClick, modifier, TKButtonVariant.Filled, enabled, loading)
}

@Composable
fun TKSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    TKButton(text, onClick, modifier, TKButtonVariant.Tonal, enabled, loading)
}

@Composable
fun TKTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TKButton(text, onClick, modifier, TKButtonVariant.Text)
}

@Composable
fun TKCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    cornerRadius: Int = 16,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = when (cornerRadius) {
        8 -> TKShape.Field
        12 -> TKShape.Media
        24 -> TKShape.Sheet
        else -> TKShape.Card
    }
    val pressSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .background(color)
            .let {
                if (onClick != null) {
                    it.clickable(interactionSource = pressSource, onClick = onClick)
                        .tkPressScale(pressSource, pressedScale = 0.99f)
                } else {
                    it
                }
            }
            .padding(TKSpacing.Sm),
        content = content
    )
}

@Composable
fun LoadingView(
    modifier: Modifier = Modifier,
    label: String = "Memuat data...",
    onTimeout: (() -> Unit)? = null
) {
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(8_000)
        timedOut = true
    }
    val reduceMotion = rememberReduceMotion()
    val pulseScale = if (reduceMotion) {
        1f
    } else {
        val infinite = rememberInfiniteTransition(label = "loadingPulse")
        val pulse by infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                tween(700, easing = TKMotionEasing.Standard),
                RepeatMode.Reverse
            ),
            label = "pulse"
        )
        pulse
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (!timedOut) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(56.dp)
                        .graphicsLayer { scaleX = pulseScale; scaleY = pulseScale }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.tertiary,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.height(12.dp))
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Text(
                    "Data belum muncul. Periksa koneksi lalu coba lagi.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                if (onTimeout != null) {
                    Spacer(Modifier.height(TKSpacing.Sm))
                    TKButton("Coba lagi", { timedOut = false; onTimeout() }, variant = TKButtonVariant.Tonal)
                }
            }
        }
    }
}

@Composable
fun EmptyView(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit = {
        Icon(Icons.Filled.Inbox, contentDescription = "Belum ada data", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
    }
) {
    Column(
        modifier = modifier.fillMaxSize().padding(TKSpacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.tkPopIn()) { icon() }
        Spacer(Modifier.height(TKSpacing.Sm))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(TKSpacing.Xs))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ErrorView(modifier: Modifier = Modifier, message: String = "Terjadi kesalahan", onRetry: (() -> Unit)? = null) {
    Column(
        modifier = modifier.fillMaxSize().padding(TKSpacing.Lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.tkPopIn()) {
            Icon(Icons.Filled.CloudOff, contentDescription = "Gagal memuat", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(TKSpacing.Sm))
        Text("Ada kendala sebentar", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(TKSpacing.Xs))
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (onRetry != null) {
            Spacer(Modifier.height(TKSpacing.Sm))
            TKButton("Coba lagi", onRetry, modifier = Modifier.width(200.dp), variant = TKButtonVariant.Tonal)
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(vertical = TKSpacing.Xs)
    )
}

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null
) {
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = TKSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(TKSpacing.MinTouch)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Kembali", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                trailing?.invoke(this)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
fun ModeTukangChip(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(TKShape.Pill)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = TKSpacing.Xs, vertical = 3.dp)
    ) {
        Text("MODE TUKANG", color = MaterialTheme.colorScheme.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
    }
}

@Composable
fun AvatarCircle(name: String, size: Int = 44, photoUrl: String? = null) {
    val initials = name.trim().split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        modifier = Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(initials, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = (size / 2.5).sp)
    }
}

@Composable
fun RatingStars(rating: Double, modifier: Modifier = Modifier, starSize: Int = 18) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..5) {
            val filled = rating >= i - 0.25
            Icon(
                if (filled) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = "Rating $i dari 5",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(starSize.dp)
            )
        }
        Spacer(Modifier.width(TKSpacing.Xs))
        Text("%.1f".format(rating), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun TextFieldDark(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    label: String? = null,
    accessibilityLabel: String? = null,
    minLines: Int = 1,
    singleLine: Boolean = true,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default
) {
    TKOutlinedField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        accessibilityLabel = accessibilityLabel,
        modifier = modifier,
        placeholder = placeholder,
        error = isError,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else minLines.coerceAtLeast(2),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions
    )
}

/** Two-tone brand wordmark: "Tukang" in the given base color, "Kilat" in amber. */
@Composable
fun TKWordmark(
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 20.sp
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = baseColor, fontWeight = FontWeight.ExtraBold)) { append("Tukang") }
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.ExtraBold)) { append("Kilat") }
        },
        modifier = modifier,
        fontSize = fontSize,
        style = MaterialTheme.typography.titleMedium
    )
}

/** One settings/account row: icon in a soft tile, title, subtitle, optional chevron or trailing slot. */
@Composable
fun TKListRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (destructive) scheme.error else scheme.onSurface
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
            .let {
                if (onClick != null) {
                    it.clickable(interactionSource = pressSource, onClick = onClick)
                        .tkPressScale(pressSource, pressedScale = 0.99f)
                } else {
                    it
                }
            }
            .padding(horizontal = TKSpacing.Sm, vertical = TKSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                Modifier.size(40.dp).clip(TKShape.Media)
                    .background(if (destructive) scheme.errorContainer else scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (destructive) scheme.error else scheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(TKSpacing.Sm))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = tint, fontWeight = FontWeight.W600)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2)
            }
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** Titled group card for settings/account lists: flat surface, 1dp border, rows divided by hairlines. */
@Composable
fun TKGroupedSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier) {
        SectionLabel(title)
        Column(
            Modifier.fillMaxWidth().clip(TKShape.Card)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TKShape.Card)
                .background(MaterialTheme.colorScheme.surfaceContainer),
            content = content
        )
    }
}

/** Hairline used between rows inside a TKGroupedSection. */
@Composable
fun TKRowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = TKSpacing.Sm))
}

/** Segmented control for in-screen filters: one row, selected segment raised on a white pill. */
@Composable
fun TKSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val duration = rememberMotionDuration(TKMotionDurations.Short)
    Row(
        modifier.fillMaxWidth().clip(TKShape.Pill).background(scheme.surfaceVariant).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            TKSegmentItem(
                label = label,
                selected = index == selectedIndex,
                onSelect = { onSelect(index) },
                modifier = Modifier.weight(1f),
                durationMillis = duration
            )
        }
    }
}

@Composable
private fun TKSegmentItem(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Int
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
        animationSpec = tween(durationMillis, easing = TKMotionEasing.Standard),
        label = "segmentBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = tween(durationMillis, easing = TKMotionEasing.Standard),
        label = "segmentFg"
    )
    val pressSource = remember { MutableInteractionSource() }
    Box(
        modifier.heightIn(min = TKSpacing.MinTouch).clip(TKShape.Pill)
            .background(bg)
            .clickable(interactionSource = pressSource) { onSelect() }
            .tkPressScale(pressSource, pressedScale = 0.96f)
            .semantics { this.selected = selected; this.role = Role.Tab }
            .padding(horizontal = TKSpacing.Xs, vertical = TKSpacing.Xs),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.W600,
            maxLines = 1
        )
    }
}

/** Underline tabs for top-level sections of a screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TKUnderlineTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val tabs: @Composable () -> Unit = {
        options.forEachIndexed { index, label ->
            Tab(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                text = {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (index == selectedIndex) scheme.onSurface else scheme.onSurfaceVariant
                    )
                },
                selectedContentColor = scheme.onSurface,
                unselectedContentColor = scheme.onSurfaceVariant
            )
        }
    }
    if (scrollable) {
        ScrollableTabRow(
            selectedTabIndex = selectedIndex,
            modifier = modifier.fillMaxWidth(),
            containerColor = scheme.surface,
            contentColor = scheme.onSurface,
            divider = { HorizontalDivider(color = scheme.outlineVariant) },
            indicator = { positions ->
                if (positions.isNotEmpty()) {
                    val safeIndex = selectedIndex.coerceIn(0, positions.lastIndex)
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.align(Alignment.BottomStart)
                                .offset(x = positions[safeIndex].left)
                                .width(positions[safeIndex].width)
                                .height(3.dp)
                                .background(scheme.primary)
                        )
                    }
                }
            },
            tabs = tabs
        )
    } else {
        TabRow(
            selectedTabIndex = selectedIndex,
            modifier = modifier.fillMaxWidth(),
            containerColor = scheme.surface,
            contentColor = scheme.onSurface,
            divider = { HorizontalDivider(color = scheme.outlineVariant) },
            indicator = { positions ->
                if (positions.isNotEmpty()) {
                    val safeIndex = selectedIndex.coerceIn(0, positions.lastIndex)
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.align(Alignment.BottomStart)
                                .offset(x = positions[safeIndex].left)
                                .width(positions[safeIndex].width)
                                .height(3.dp)
                                .background(scheme.primary)
                        )
                    }
                }
            },
            tabs = tabs
        )
    }
}
