package com.dynamicisland.ui

import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dynamicisland.animation.AnimationEngine
import com.dynamicisland.battery.Policy
import com.dynamicisland.core.IslandAction
import com.dynamicisland.core.IslandActivity
import com.dynamicisland.core.Kind
import com.dynamicisland.gesture.islandGestures
import com.dynamicisland.overlay.Geometry
import com.dynamicisland.settings.IslandSettings
import com.dynamicisland.util.TimeFormat
import kotlinx.coroutines.delay
import kotlin.math.ceil

private val Gray = Color(0xFF98989F)
private val Green = Color(0xFF30D158)
private val Red = Color(0xFFFF453A)
private val Orange = Color(0xFFFF9F0A)
private val Chip = Color(0xFF2C2C2E)

class IslandCallbacks(
    val onWindow: (expanded: Boolean, heightDp: Int) -> Unit = { _, _ -> },
    val onOpen: (IslandActivity) -> Unit = {},
    val onAction: (IslandAction) -> Unit = {},
    val onDismiss: (IslandActivity) -> Unit = {},
    val onMuteApp: (IslandActivity) -> Unit = {}
)

private data class ContentKey(val expanded: Boolean, val id: String, val extras: Boolean)

/** 1 Hz tick that exists only while [active]; returns a changing value so callers recompose. */
@Composable
fun rememberTick(active: Boolean): Long {
    val state = produceState(0L, active) {
        if (!active) return@produceState
        while (true) {
            delay(1000L - (System.currentTimeMillis() % 1000L))
            value = System.currentTimeMillis()
        }
    }
    return state.value
}

/**
 * The island. State machine: compact <-> expanded (+ extras row on long press).
 * Sizes are animated with springs from [AnimationEngine]; with battery saver they snap.
 */
@Composable
fun IslandContent(
    items: List<IslandActivity>,
    settings: IslandSettings,
    policy: Policy,
    geo: Geometry,
    cb: IslandCallbacks,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var extras by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    val active = items.isNotEmpty()
    val last = remember { arrayOfNulls<IslandActivity>(1) }
    val byId = remember { HashMap<String, IslandActivity>() }
    items.forEach { byId[it.id] = it }
    val current: IslandActivity? = items.firstOrNull { it.id == selectedId } ?: items.firstOrNull() ?: last[0]
    if (items.isNotEmpty()) last[0] = current
    if (byId.size > 12) byId.keys.retainAll(items.map { it.id }.toSet() + setOfNotNull(current?.id))

    LaunchedEffect(active) { if (!active) { expanded = false; extras = false; selectedId = null } }
    // A manually picked activity is held while expanded and for 8 s after collapsing.
    LaunchedEffect(selectedId, expanded) {
        if (selectedId != null && !expanded) { delay(8000); selectedId = null }
    }
    // Auto-collapse transient items so the island never stays open uninvited.
    LaunchedEffect(expanded, extras, selectedId, current?.kind) {
        val k = current?.kind
        if (expanded && k != Kind.MEDIA && k != Kind.CALL && k != Kind.CALL_INCOMING) {
            delay(12_000); expanded = false; extras = false; selectedId = null
        }
    }

    val compactW = IslandMetrics.compactWidthDp(geo, settings)
    val compactH = IslandMetrics.compactHeightDp(geo)
    val expW = IslandMetrics.expandedWidthDp(geo, settings)
    val showExpanded = expanded && active && current != null
    val expH = current?.let { IslandMetrics.expandedHeightDp(it, extras) } ?: compactH
    val shown = active && appeared

    LaunchedEffect(showExpanded, expH) { cb.onWindow(showExpanded, ceil(expH).toInt()) }

    val targetW = when { !shown -> geo.holeWidthDp + 2f; showExpanded -> expW; else -> compactW }
    val targetH = if (showExpanded) expH else compactH
    val targetR = if (showExpanded) minOf(36f, expH / 2f) else compactH / 2f
    val w by animateDpAsState(targetW.dp, AnimationEngine.morph(settings, policy), label = "w")
    val h by animateDpAsState(targetH.dp, AnimationEngine.morph(settings, policy), label = "h")
    val r by animateDpAsState(targetR.dp, AnimationEngine.morph(settings, policy), label = "r")

    fun collapse() { expanded = false; extras = false; selectedId = null }

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .size(w, h)
                .clip(RoundedCornerShape(r))
                .background(Color.Black)
                .islandGestures(
                    settings = settings,
                    onTap = {
                        if (current != null) {
                            if (!expanded) { selectedId = current.id; expanded = true; extras = false } else collapse()
                        }
                    },
                    onLongPress = {
                        if (current != null) { selectedId = current.id; expanded = true; extras = !extras }
                    },
                    onSwipeHorizontal = { dir ->
                        if (items.size > 1 && current != null) {
                            val idx = items.indexOfFirst { it.id == current.id }.coerceAtLeast(0)
                            selectedId = items[(idx + dir + items.size) % items.size].id
                            extras = false
                        }
                    },
                    onSwipeUp = {
                        if (expanded) collapse()
                        else current?.let { cb.onDismiss(it); selectedId = null }
                    }
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            if (active && current != null) {
                Crossfade(
                    targetState = ContentKey(showExpanded, current.id, extras),
                    animationSpec = AnimationEngine.fade(settings, policy),
                    label = "content"
                ) { key ->
                    val act = byId[key.id] ?: current
                    if (key.expanded) {
                        ExpandedContent(
                            a = act,
                            width = expW,
                            height = IslandMetrics.expandedHeightDp(act, key.extras),
                            extras = key.extras,
                            policy = policy,
                            cb = cb,
                            collapse = ::collapse
                        )
                    } else {
                        CompactContent(act, geo, settings, compactW, compactH)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ compact

@Composable
private fun CompactContent(a: IslandActivity, geo: Geometry, settings: IslandSettings, width: Float, height: Float) {
    val side = IslandMetrics.sideWidthDp(settings).dp
    val tick = rememberTick(a.showChrono)
    Row(
        Modifier.requiredSize(width.dp, height.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(side).fillMaxHeight().padding(start = 9.dp), Alignment.CenterStart) {
            Avatar(a, 24.dp)
        }
        Spacer(Modifier.width((geo.holeWidthDp + 10f).dp))
        Box(Modifier.width(side).fillMaxHeight().padding(end = 9.dp), Alignment.CenterEnd) {
            Trailing(a, tick)
        }
    }
}

@Composable
private fun Trailing(a: IslandActivity, tick: Long) {
    when {
        a.kind == Kind.MEDIA ->
            if (a.isPlaying) MediaGlyph(GlyphType.BARS, Modifier.size(16.dp, 14.dp), Green)
            else MediaGlyph(GlyphType.PAUSE, Modifier.size(11.dp), Gray)
        a.showChrono -> {
            @Suppress("UNUSED_VARIABLE") val t = tick
            Text(
                chronoText(a), color = if (a.kind == Kind.TIMER) Orange else Green,
                fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1
            )
        }
        a.progress != null -> ProgressRing(a.progress, Modifier.size(20.dp))
        a.trailingText != null -> Text(
            a.trailingText, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

private fun chronoText(a: IslandActivity): String =
    TimeFormat.clock(TimeFormat.chronoSeconds(a.chronoBase, a.chronoCountDown, System.currentTimeMillis()))

// ------------------------------------------------------------------ expanded

@Composable
private fun ExpandedContent(
    a: IslandActivity, width: Float, height: Float, extras: Boolean,
    policy: Policy, cb: IslandCallbacks, collapse: () -> Unit
) {
    Column(Modifier.requiredSize(width.dp, height.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (a.kind) {
                Kind.MEDIA -> MediaExpanded(a, policy)
                Kind.CALL, Kind.CALL_INCOMING -> CallExpanded(a, cb, collapse)
                Kind.SYSTEM -> SystemExpanded(a, policy)
                else -> GenericExpanded(a, policy, cb, collapse)
            }
        }
        if (extras) {
            Row(
                Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 14.dp).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExtraChip("Open", Modifier.weight(1f)) { cb.onOpen(a); collapse() }
                ExtraChip("Dismiss", Modifier.weight(1f)) { cb.onDismiss(a); collapse() }
                if (a.packageName.isNotEmpty()) ExtraChip("Mute app", Modifier.weight(1f)) { cb.onMuteApp(a); collapse() }
            }
        }
    }
}

@Composable
private fun ExtraChip(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(Chip).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1) }
}

@Composable
private fun MediaExpanded(a: IslandActivity, policy: Policy) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(a, 54.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(a.subtitle, color = Gray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (a.icon != null && a.appIcon != null) {
                val badge = remember(a.appIcon) { a.appIcon.asImageBitmap() }
                Image(badge, null, Modifier.size(22.dp).clip(CircleShape))
            }
        }
        MediaProgress(a, policy.tickMediaProgress)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(GlyphType.PREV) { a.transport?.previous?.invoke() }
            GlyphButton(if (a.isPlaying) GlyphType.PAUSE else GlyphType.PLAY, big = true) {
                if (a.isPlaying) a.transport?.pause?.invoke() else a.transport?.play?.invoke()
            }
            GlyphButton(GlyphType.NEXT) { a.transport?.next?.invoke() }
        }
    }
}

@Composable
private fun GlyphButton(type: GlyphType, big: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(if (big) 48.dp else 44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { MediaGlyph(type, Modifier.size(if (big) 24.dp else 20.dp)) }
}

@Composable
private fun MediaProgress(a: IslandActivity, tickAllowed: Boolean) {
    if (a.durationMs <= 0L) return
    val tick = rememberTick(a.isPlaying && tickAllowed)
    @Suppress("UNUSED_VARIABLE") val t = tick
    val pos = TimeFormat.mediaPosition(a.positionMs, a.positionUpdatedAt, a.speed, a.isPlaying, a.durationMs, SystemClock.elapsedRealtime())
    val frac = (pos.toFloat() / a.durationMs).coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(TimeFormat.clock(pos / 1000), color = Gray, fontSize = 11.sp)
        Box(
            Modifier.weight(1f).height(20.dp).padding(horizontal = 8.dp)
                .pointerInput(a.id, a.durationMs) {
                    detectTapGestures { o -> a.transport?.seekTo?.invoke((o.x / size.width * a.durationMs).toLong()) }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            ProgressBar(frac, false, false)
        }
        Text("-" + TimeFormat.clock((a.durationMs - pos) / 1000), color = Gray, fontSize = 11.sp)
    }
}

@Composable
private fun CallExpanded(a: IslandActivity, cb: IslandCallbacks, collapse: () -> Unit) {
    val tick = rememberTick(a.showChrono)
    @Suppress("UNUSED_VARIABLE") val t = tick
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(a, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title.ifEmpty { a.appName }, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (a.showChrono) chronoText(a) else a.subtitle.ifEmpty { "Incoming call" },
                    color = Green, fontSize = 13.sp, maxLines = 1
                )
            }
        }
        if (a.actions.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                a.actions.take(3).forEach { act -> ActionPill(act, Modifier.weight(1f)) { cb.onAction(act); collapse() } }
            }
        }
    }
}

private val declineRx = Regex("decline|reject|hang|\\bend\\b|dismiss|رفض|إنهاء|انهاء|إغلاق", RegexOption.IGNORE_CASE)
private val acceptRx = Regex("answer|accept|pick|رد|قبول|إجابة|اجابة", RegexOption.IGNORE_CASE)

@Composable
private fun ActionPill(action: IslandAction, modifier: Modifier, onClick: () -> Unit) {
    val bg = when {
        declineRx.containsMatchIn(action.label) -> Red
        acceptRx.containsMatchIn(action.label) -> Green
        else -> Chip
    }
    Box(
        modifier.height(40.dp).clip(RoundedCornerShape(20.dp)).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(action.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp)) }
}

@Composable
private fun SystemExpanded(a: IslandActivity, policy: Policy) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.glyph ?: "•", fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.subtitle.isNotEmpty()) Text(a.subtitle, color = Gray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            a.trailingText?.let { Text(it, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
        }
        if (a.progress != null) {
            Spacer(Modifier.height(10.dp))
            ProgressBar(a.progress, false, policy.animations, color = Green)
        }
    }
}

@Composable
private fun GenericExpanded(a: IslandActivity, policy: Policy, cb: IslandCallbacks, collapse: () -> Unit) {
    val tick = rememberTick(a.showChrono)
    @Suppress("UNUSED_VARIABLE") val t = tick
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(a, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (a.appName.isNotEmpty()) Text(a.appName, color = Gray, fontSize = 12.sp, maxLines = 1)
                Text(a.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (a.subtitle.isNotEmpty()) Text(
                    a.subtitle, color = Gray, fontSize = 13.sp,
                    maxLines = if (a.kind == Kind.MESSAGE) 2 else 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (a.showChrono) Text(chronoText(a), color = if (a.kind == Kind.TIMER) Orange else Green, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            else a.trailingText?.let { Text(it, color = Color.White, fontSize = 14.sp, maxLines = 1) }
        }
        if (a.progress != null || a.indeterminate) {
            Spacer(Modifier.height(6.dp))
            ProgressBar(a.progress, a.indeterminate, policy.animations)
        }
        if (a.actions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.actions.take(2).forEach { act -> ActionPill(act, Modifier.weight(1f)) { cb.onAction(act); collapse() } }
            }
        }
    }
}

// ------------------------------------------------------------------ shared pieces

@Composable
private fun Avatar(a: IslandActivity, size: Dp) {
    val bmp = a.icon ?: a.appIcon
    val img = remember(bmp) { bmp?.asImageBitmap() }
    val shape = if (a.kind == Kind.MEDIA) RoundedCornerShape(size * 0.22f) else CircleShape
    Box(Modifier.size(size).clip(shape).background(Chip), contentAlignment = Alignment.Center) {
        when {
            img != null -> Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            a.kind == Kind.CALL || a.kind == Kind.CALL_INCOMING ->
                Icon(Icons.Filled.Call, null, tint = Green, modifier = Modifier.size(size * 0.5f))
            a.glyph != null -> Text(a.glyph, fontSize = (size.value * 0.5f).sp)
            else -> Text(a.title.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.45f).sp)
        }
    }
}

@Composable
private fun ProgressBar(
    progress: Float?, indeterminate: Boolean, animate: Boolean,
    modifier: Modifier = Modifier, color: Color = Color.White
) {
    Box(modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x33FFFFFF))) {
        when {
            progress != null -> Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(color))
            indeterminate && animate -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val t = rememberInfiniteTransition(label = "ind")
                val x by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "x")
                Box(Modifier.offset(x = maxWidth * (x * 1.3f - 0.3f)).width(maxWidth * 0.3f).fillMaxHeight().background(color))
            }
            indeterminate -> Box(Modifier.fillMaxWidth(0.3f).fillMaxHeight().background(color))
        }
    }
}
