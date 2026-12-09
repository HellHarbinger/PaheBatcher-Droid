package com.pahebatcher.app.ui.common

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pahebatcher.app.ui.theme.StitchTonal
import com.pahebatcher.app.ui.theme.telemetry
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Shared Stitch building blocks — the approved OLED design system expressed as
 * reusable Compose components (task §8). Screens compose these instead of
 * re-implementing bars/cards/chips per file, so colour, radius, typography and
 * touch-target rules stay identical everywhere.
 *
 * Tokens (mockup tailwind config — the canonical palette):
 *   spacing  xs 4 · sm 8 · md 12 · lg 16 · xl 20 · 2xl 24 · 3xl 32 · section 48
 *   radius   xs 4 · sm 8 · md 12 · lg 16 · xl 24 · full pill
 *   type     MaterialTheme.typography.* already mirrors the type scale 1:1
 *            (Theme.kt §1.3) — see [StitchType] for the token → style map.
 */

/**
 * Design-system spacing scale (dp).
 *
 * [section] is the documented `section: 48px` rhythm token
 * (`pahebatcher_design_system.md`); no current screen needs a full section
 * break, so it stays as a RESERVED design-system token rather than being
 * re-derived as a literal at its first use site (audit L-7).
 */
internal object StitchSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val section = 48.dp
}

/**
 * Design-system corner radii (dp) — mockup `borderRadius` table.
 *
 * [xl] is the documented `24px` token the design system assigns to modal
 * bottom sheets; no such surface exists yet, so it stays RESERVED rather than
 * being deleted and re-invented later (audit L-7).
 */
internal object StitchShape {
    val xs: RoundedCornerShape = RoundedCornerShape(4.dp)
    val sm: RoundedCornerShape = RoundedCornerShape(8.dp)
    val md: RoundedCornerShape = RoundedCornerShape(12.dp)
    val lg: RoundedCornerShape = RoundedCornerShape(16.dp)
    val xl: RoundedCornerShape = RoundedCornerShape(24.dp)
    val full: RoundedCornerShape = CircleShape
}

/**
 * True when the platform has animations disabled (Accessibility → Remove
 * animations, `ANIMATOR_DURATION_SCALE == 0`). The mockups honour
 * `prefers-reduced-motion` for every sweep/pulse; this is the Android-native
 * equivalent and is consulted by [SweepTrack] / [Modifier.skeletonPulse].
 *
 * The value lives in `Settings.Global`, so reading it is a binder call: the
 * lookup runs on [Dispatchers.IO] inside a [LaunchedEffect] — never directly
 * during the composition pass — and a [ContentObserver] re-reads it when the
 * system animator scale changes (audit L-9). Until the first background read
 * lands the state is `false`, i.e. motion is assumed allowed for the few
 * frames before the answer arrives, which keeps the normal path latency-free.
 *
 * [LocalReduceMotionOverride] lets previews and tests force the value without
 * touching device settings; it exists only for those seams and production
 * never provides it.
 */
internal val LocalReduceMotionOverride = staticCompositionLocalOf<Boolean?> { null }

@Composable
internal fun rememberReduceMotion(): Boolean {
    LocalReduceMotionOverride.current?.let { return it }
    val context = LocalContext.current
    var reduceMotion by remember(context) { mutableStateOf(false) }
    LaunchedEffect(context) {
        val resolver = context.contentResolver
        fun read(): Boolean = runCatching {
            Settings.Global.getFloat(
                resolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)

        reduceMotion = withContext(Dispatchers.IO) { read() }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                // Animator-scale changes are rare; re-read off the main thread
                // and publish back on the effect's scope.
                launch {
                    reduceMotion = withContext(Dispatchers.IO) { read() }
                }
            }
        }
        resolver.registerContentObserver(uri, false, observer)
        try {
            awaitCancellation()
        } finally {
            resolver.unregisterContentObserver(observer)
        }
    }
    return reduceMotion
}

/**
 * The mockups' `.animate-sweep`: a 1/3-width `primary-70` bar travelling
 * `-100% → 300%` over 1.8s (`cubic-bezier(0.2,0,0,1)` == Material standard
 * easing) inside a `surface-4` track. Default track height is 1dp (the
 * loading search bar); pass 6dp where the mockup uses a fat sweep.
 */
@Composable
internal fun SweepTrack(
    modifier: Modifier = Modifier,
    height: Dp = 1.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    barColor: Color = StitchTonal.Primary70,
) {
    val reduceMotion = rememberReduceMotion()
    // Audit L-9: reduced motion never creates the infinite transition (no
    // animation clock at all), not merely a visually parked bar. The branch
    // structure is stable per recomposition, so flipping the setting simply
    // disposes or creates the transition.
    val progress = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "stitch_sweep")
        transition
            .animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                ),
                label = "stitch_sweep_progress",
            ).value
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor)
            .drawBehind {
                val barWidth = size.width / 3f
                val x = if (reduceMotion) 0f else (-1f + 4f * progress) * barWidth
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            },
    )
}

/**
 * The mockups' `.animate-skeleton`: opacity 0.55 → 0.9 → 0.55 over 2s.
 * Static when the platform disables animations.
 */
@Composable
internal fun Modifier.skeletonPulse(): Modifier {
    // Audit L-9: no transition (and therefore no animation clock) on the
    // reduced-motion path — the placeholder is simply static.
    val reduceMotion = rememberReduceMotion()
    if (reduceMotion) return this
    val transition = rememberInfiniteTransition(label = "stitch_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "stitch_pulse_alpha",
    )
    // Read in the layer block so the pulse never triggers recomposition.
    return this.graphicsLayer { alpha = pulseAlpha }
}

/** Plain skeleton bar (surface-3) used inside placeholder rows/cards. */
@Composable
internal fun SkeletonLine(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = StitchShape.xs,
) {
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape),
    )
}

/**
 * Responsive skeleton bar: [fraction] of the available width (the search
 * result card's text lines shrink with the card instead of a fixed dp). Same
 * surface-3 placeholder treatment as [SkeletonLine]; pulse both through
 * [skeletonPulse] so every screen's loading state animates identically.
 */
@Composable
internal fun SkeletonBar(
    fraction: Float,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(fraction)
            .height(height)
            .clip(StitchShape.xs)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/**
 * 56dp top app bar (`h-14`, `surface-1`, 1dp divider bottom) shared by every
 * non-player screen.
 *
 * - [onBack] renders the 48dp back affordance (CD "Back" — pinned by
 *   [com.pahebatcher.app.ui.TouchTargetAndFocusTest]).
 * - [brand] renders the 28dp `primary-container` tile + `layers` glyph used on
 *   Home, followed by the brand title.
 * - [subtitle] adds the second line the two-line contextual bars use
 *   (batch selection, stream resolution).
 * - Title grows past 56dp with system font scale instead of clipping.
 */
@Composable
internal fun StitchTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    subtitleStyle: TextStyle = MaterialTheme.telemetry.small.copy(
        color = MaterialTheme.colorScheme.outline,
    ),
    brand: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val horizontalPadding = if (onBack != null) StitchSpacing.xs else StitchSpacing.lg
    val dividerColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, size.height - stroke / 2f),
                    end = Offset(size.width, size.height - stroke / 2f),
                    strokeWidth = stroke,
                )
            }
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(StitchSpacing.xs))
        }
        if (brand) {
            BrandTile()
            Spacer(Modifier.width(StitchSpacing.sm))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = titleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = subtitleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}

/** Home brand mark: 28dp `primary-container` tile, 40% primary hairline, `layers`. */
@Composable
private fun BrandTile() {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(StitchShape.xs)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), StitchShape.xs),
        contentAlignment = Alignment.Center,
    ) {
        LayersGlyph(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * `layers` glyph (the mockup's brand icon) drawn on canvas — the core icon set
 * has no `Layers`, and the app logo asset is multi-colour artwork that cannot
 * be tinted into the approved tile.
 */
@Composable
private fun LayersGlyph(modifier: Modifier = Modifier, color: Color) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Diamond: (12,2) (22,7) (12,12) (2,7) on the 24dp grid.
        val diamond = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.5f * w, 0.083f * h)
            lineTo(0.917f * w, 0.292f * h)
            lineTo(0.5f * w, 0.5f * h)
            lineTo(0.083f * w, 0.292f * h)
            close()
        }
        drawPath(diamond, color)
        val stroke = w * 0.09f
        // Chevron 1: (2,12) (12,17) (22,12)
        val chevron1 = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.083f * w, 0.5f * h)
            lineTo(0.5f * w, 0.708f * h)
            lineTo(0.917f * w, 0.5f * h)
        }
        drawPath(
            chevron1,
            color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
        // Chevron 2: (2,17) (12,22) (22,17)
        val chevron2 = androidx.compose.ui.graphics.Path().apply {
            moveTo(0.083f * w, 0.708f * h)
            lineTo(0.5f * w, 0.917f * h)
            lineTo(0.917f * w, 0.708f * h)
        }
        drawPath(
            chevron2,
            color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

/**
 * Section heading — mockup `label-md uppercase tracking-wider`.
 * [color] defaults to `text-tertiary` (Quick routes); Settings group headers
 * pass `primary-80`.
 *
 * Audit L-3: the heading WRAPS instead of being ellipsised. At the platform's
 * 2.0 font scale a long heading ("DOWNLOAD ENGINE", "DIAGNOSTICS") would
 * otherwise be silently truncated on one line; at 1x every current heading
 * still fits on one line, so the mockup's single-line editorial look is
 * unchanged. Uppercase + tracking are preserved.
 */
@Composable
internal fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
        color = color,
        modifier = modifier,
    )
}

/**
 * Card surface — mockup `bg-surface-2 border border-divider rounded-md`.
 * [contentPadding] mirrors the per-mockup padding (12 = `p-md`, 16 = `p-lg`).
 */
@Composable
internal fun StitchCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    shape: RoundedCornerShape = StitchShape.md,
    contentPadding: PaddingValues = PaddingValues(StitchSpacing.md),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(containerColor, shape)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

/**
 * Full-height button — mockup `h-12 px-md rounded-sm` + `label-lg`, ≥48dp
 * touch target. Callers supply the mockup's variant colours (primary /
 * secondary-container / error chip / surface).
 */
@Composable
internal fun StitchButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    borderColor: Color? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(StitchShape.sm)
            .background(containerColor)
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor, StitchShape.sm)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick, role = Role.Button)
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(StitchSpacing.xs))
        }
        Text(
            text = text,
            style = style,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Static pill — mockup status/filter chip (`h-8 px-md rounded-full border`).
 * Display-only; interactive chips use [StitchChipButton].
 *
 * [shape] lets a mockup use a tighter radius (the Downloads row chips are
 * `rounded-xs`); [announce] puts a polite live region on the chip TEXT node so
 * terminal state transitions are reported by TalkBack (SPEC §21.2 — only
 * terminal concepts ever announce; progress ticks never do).
 */
@Composable
internal fun StatusChip(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    leadingIcon: (@Composable () -> Unit)? = null,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    shape: RoundedCornerShape = StitchShape.full,
    announce: Boolean = false,
) {
    Row(
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.xs),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(StitchSpacing.xs))
        }
        Text(
            text = label,
            style = style,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (announce) {
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            } else {
                Modifier
            },
        )
    }
}

/**
 * Interactive chip — mockup `button min-h-48 min-w-48 > span h-8 …` pattern:
 * a 48dp transparent hit area wrapping a visible 32dp pill.
 *
 * - [selected] non-null → toggle semantics (`aria-pressed` / `selected`),
 *   pill switches to the selected colours.
 * - [selected] null → plain button semantics.
 */
@Composable
internal fun StitchChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    selectedContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedBorder: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
    selectedContent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    unselectedContainer: Color = MaterialTheme.colorScheme.surfaceVariant,
    unselectedBorder: Color = MaterialTheme.colorScheme.outlineVariant,
    unselectedContent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    style: TextStyle = MaterialTheme.typography.labelMedium,
    testTag: String? = null,
) {
    val isSelected = selected == true
    val container = if (isSelected) selectedContainer else unselectedContainer
    val border = if (isSelected) selectedBorder else unselectedBorder
    val content = if (isSelected) selectedContent else unselectedContent
    val interactionModifier = if (selected != null) {
        Modifier.selectable(
            selected = isSelected,
            enabled = enabled,
            onClick = onClick,
            role = Role.Button,
        )
    } else {
        Modifier.clickable(enabled = enabled, onClick = onClick, role = Role.Button)
    }
    Box(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(StitchShape.full)
            // Interaction bounds first so the effective target stays 48dp tall.
            .then(interactionModifier)
            .padding(vertical = StitchSpacing.sm, horizontal = StitchSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .clip(StitchShape.full)
                .background(container)
                .border(1.dp, border, StitchShape.full)
                .padding(horizontal = StitchSpacing.md, vertical = StitchSpacing.xs),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.width(StitchSpacing.xs))
            }
            Text(
                text = text,
                style = style,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Poster slot — honest title-initial monogram. Since R-1 this is both the
 * standalone placeholder (a slot whose source carries no poster URL) and the
 * underlay/fallback of [PosterImage] (visible while a real poster loads and
 * when its load fails). Announces `"<title> poster"` exactly as the pinned
 * accessibility contract requires; the glyph itself is not separately spoken.
 */
@Composable
internal fun PosterThumb(
    title: String,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
    monogramStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(StitchShape.xs)
            .background(MaterialTheme.colorScheme.surfaceVariant, StitchShape.xs)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, StitchShape.xs)
            .clearAndSetSemantics { contentDescription = "$title poster" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
            style = monogramStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Roboto Mono telemetry line (`tnum` via the theme's telemetry styles). */
@Composable
internal fun TelemetryText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    style: TextStyle = MaterialTheme.telemetry.medium,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Tinted circle container for empty/error-state glyphs (`w-12 h-12 rounded-full`). */
@Composable
internal fun IconCircle(
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Small rounded icon tile for Settings section headers (`w-8 h-8 rounded-xs`). */
@Composable
internal fun IconTile(
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    shape: RoundedCornerShape = StitchShape.xs,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Convenience: telemetry text in Roboto Mono at `telemetry-sm`. */
@Composable
internal fun TelemetrySmall(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
    maxLines: Int = Int.MAX_VALUE,
) {
    TelemetryText(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.telemetry.small,
        maxLines = maxLines,
    )
}

/**
 * H3 — the same telemetry line with a per-segment colour: the reference
 * renders the SCORE alone in `text-info` (`#4DE4E8` = the `tertiary` token)
 * while the rest of the line stays secondary. It is still ONE text node, so
 * the pinned single-node telemetry contract and every existing text assertion
 * keep holding.
 */
@Composable
internal fun TelemetrySmall(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outline,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        style = MaterialTheme.telemetry.small,
        color = color,
        modifier = modifier,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
