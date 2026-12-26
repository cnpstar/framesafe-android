package com.cnpstar.framesafe.ui.components

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cnpstar.framesafe.R
import com.cnpstar.framesafe.data.MediaSpecInfo
import com.cnpstar.framesafe.model.BoxCollisionResult
import com.cnpstar.framesafe.model.BracketStyle
import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlacementTestBox
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.UnitDisplayMode
import com.cnpstar.framesafe.ui.theme.CropAmber
import com.cnpstar.framesafe.ui.theme.DangerCoral
import com.cnpstar.framesafe.ui.theme.ObsidianBackground
import com.cnpstar.framesafe.ui.theme.SafeZoneMint
import com.cnpstar.framesafe.ui.theme.StudioBorder
import com.cnpstar.framesafe.ui.theme.StudioSurfaceContainer
import com.cnpstar.framesafe.viewmodel.SelectedMedia
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private const val HOOK_MARKER_MS = 3_000L
private const val FRAME_STEP_MS = 100L

@OptIn(UnstableApi::class)
@Composable
fun StudioPreviewStage(
    selectedMedia: SelectedMedia,
    profile: SafeZoneProfile,
    mediaSpec: MediaSpecInfo?,
    showUiSimulation: Boolean,
    visualMode: OverlayVisualMode,
    showFeed45Guide: Boolean,
    showGrid34Guide: Boolean,
    showCenterAxis: Boolean,
    showRuleOfThirds: Boolean,
    showSplit5050: Boolean,
    showDeviceCrop: Boolean,
    showDangerHeatmap: Boolean,
    showWipeSlider: Boolean,
    wipeFraction: Float,
    onWipeFractionChanged: (Float) -> Unit,
    fillViewport: Boolean,
    isGuidesHiddenForCompare: Boolean,
    onToggleGuidesCompare: () -> Unit,
    placementBoxes: List<PlacementTestBox>,
    selectedBoxId: String?,
    collisionResults: Map<String, BoxCollisionResult>,
    onSelectBox: (String) -> Unit,
    onUpdateBoxRect: (String, NormalizedRect) -> Unit,
    onHook3sChecked: () -> Unit,
    onVideoProgressChanged: (positionMs: Long, durationMs: Long) -> Unit,
    onMediaLoaded: () -> Unit,
    onMediaLoadError: (Int) -> Unit,
    safeAccentColor: Color = SafeZoneMint,
    dangerOpacity: Float = 0.26f,
    bracketStyle: BracketStyle = BracketStyle.VIEWFINDER,
    unitDisplayMode: UnitDisplayMode = UnitDisplayMode.PX,
    isFrameEditMode: Boolean = false,
    onEdgeRectChanged: (NormalizedRect) -> Unit = {},
    deviceVariant: DeviceVariant = DeviceVariant.STANDARD_9_16,
    isRtlLayout: Boolean = false,
    useRealisticUiSkin: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val videoUri = (selectedMedia as? SelectedMedia.Video)?.uri

    var userWantsPlay by remember(videoUri) { mutableStateOf(true) }
    var isPlaying by remember(videoUri) { mutableStateOf(true) }
    var isMuted by remember(videoUri) { mutableStateOf(true) }
    var isSlowMotion by remember(videoUri) { mutableStateOf(false) }
    var positionMs by remember(videoUri) { mutableLongStateOf(0L) }
    var durationMs by remember(videoUri) { mutableLongStateOf(0L) }
    var isScrubbing by remember(videoUri) { mutableStateOf(false) }
    var scrubFraction by remember(videoUri) { mutableFloatStateOf(0f) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val exoPlayer = remember(videoUri) {
        if (videoUri != null) {
            ExoPlayer.Builder(context).build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 0f
                playWhenReady = true
                setMediaItem(MediaItem.fromUri(videoUri))
                prepare()
            }
        } else {
            null
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) return@DisposableEffect onDispose {}

        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (dur > 0L) durationMs = dur
                if (playbackState == Player.STATE_READY) onMediaLoaded()
            }

            override fun onPlayerError(error: PlaybackException) {
                onMediaLoadError(R.string.error_video_playback)
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LifecycleResumeEffect(exoPlayer) {
        if (exoPlayer != null && userWantsPlay) {
            exoPlayer.play()
        }
        onPauseOrDispose {
            exoPlayer?.pause()
        }
    }

    LaunchedEffect(exoPlayer, isScrubbing) {
        if (exoPlayer == null) return@LaunchedEffect
        while (true) {
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (!isScrubbing) {
                durationMs = dur
                positionMs = pos
                onVideoProgressChanged(pos, dur)
            }
            delay(100L)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val aspect = SafeZoneProfiles.ASPECT_RATIO_9_16
            val stageModifier = if (maxW / maxH > aspect) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(aspect)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
            }

            BoxWithConstraints(
                modifier = stageModifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(ObsidianBackground)
                    .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                        )
                    }
                    .pointerInput(isFrameEditMode) {
                        if (!isFrameEditMode) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (zoomScale * zoom).coerceIn(1f, 3f)
                                val maxPanX = (size.width * (nextScale - 1f)) / 2f
                                val maxPanY = (size.height * (nextScale - 1f)) / 2f
                                zoomScale = nextScale
                                panOffset = if (nextScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                        y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                                    )
                                }
                            }
                        }
                    }
                    .testTag("preview_stage_9_16"),
            ) {
                val stageWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        },
                ) {
                    val contentScale = if (fillViewport) ContentScale.Crop else ContentScale.Fit

                    when (selectedMedia) {
                        SelectedMedia.Sample -> {
                            Image(
                                painter = painterResource(id = R.drawable.img_sample_creator_9x16_1797794478880),
                                contentDescription = stringResource(R.string.cd_sample_preview),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        is SelectedMedia.Image -> {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(selectedMedia.uri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = stringResource(R.string.cd_selected_image),
                                contentScale = contentScale,
                                onSuccess = { onMediaLoaded() },
                                onError = { onMediaLoadError(R.string.error_media_load) },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        is SelectedMedia.Video -> {
                            if (exoPlayer != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            useController = false
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                            )
                                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                        }
                                    },
                                    update = { view ->
                                        view.player = exoPlayer
                                        view.resizeMode = if (fillViewport) {
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        } else {
                                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        }
                                    },
                                    onRelease = { view -> view.player = null },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    // Safe-Zone Overlay (clipped on right side when A/B Wipe Slider is active)
                    if (!isGuidesHiddenForCompare) {
                        SafeZoneCanvasOverlay(
                            profile = profile,
                            showUiSimulation = showUiSimulation,
                            visualMode = visualMode,
                            showFeed45Guide = showFeed45Guide,
                            showGrid34Guide = showGrid34Guide,
                            showCenterAxis = showCenterAxis,
                            showRuleOfThirds = showRuleOfThirds,
                            showSplit5050 = showSplit5050,
                            showDeviceCrop = showDeviceCrop,
                            showDangerHeatmap = showDangerHeatmap,
                            wipeRightClipFraction = if (showWipeSlider) wipeFraction else null,
                            safeAccentColor = safeAccentColor,
                            dangerOpacity = dangerOpacity,
                            bracketStyle = bracketStyle,
                            unitDisplayMode = unitDisplayMode,
                            deviceVariant = deviceVariant,
                            isRtlLayout = isRtlLayout,
                            useRealisticUiSkin = useRealisticUiSkin,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Interactive 4-edge live safe-zone editor overlay
                    if (!isGuidesHiddenForCompare && isFrameEditMode && !showDangerHeatmap) {
                        FrameEdgeEditorOverlay(
                            profile = profile,
                            safeAccentColor = safeAccentColor,
                            unitDisplayMode = unitDisplayMode,
                            onEdgeRectChanged = onEdgeRectChanged,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    // Interactive draggable Hook / Caption / Logo test boxes
                    if (!isGuidesHiddenForCompare && !isFrameEditMode) {
                        PlacementBoxesOverlay(
                            boxes = placementBoxes,
                            selectedBoxId = selectedBoxId,
                            collisionResults = collisionResults,
                            onSelectBox = onSelectBox,
                            onUpdateBoxRect = onUpdateBoxRect,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Draggable A/B Wipe divider handle
                if (showWipeSlider && !isGuidesHiddenForCompare) {
                    val latestFraction by rememberUpdatedState(wipeFraction)
                    val dividerXPx = (wipeFraction * stageWidthPx).roundToInt()

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(dividerXPx - 20, 0) }
                            .width(40.dp)
                            .fillMaxHeight()
                            .pointerInput(stageWidthPx) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    onWipeFractionChanged(latestFraction + dragAmount / stageWidthPx)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .fillMaxHeight()
                                .background(SafeZoneMint),
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(ObsidianBackground.copy(alpha = 0.88f), CircleShape)
                                .border(2.dp, SafeZoneMint, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Code,
                                contentDescription = stringResource(R.string.cd_wipe_slider),
                                tint = SafeZoneMint,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                // Media Spec Check badge (warns if non-9:16 or <720p)
                if (mediaSpec != null && selectedMedia !is SelectedMedia.Sample) {
                    val hasWarning = !mediaSpec.isVertical916 || mediaSpec.isLowResolution
                    val specText = when {
                        !mediaSpec.isVertical916 ->
                            stringResource(R.string.spec_warn_ratio, mediaSpec.aspectRatioText)
                        mediaSpec.isLowResolution ->
                            stringResource(R.string.spec_warn_low_res, mediaSpec.width, mediaSpec.height)
                        else ->
                            stringResource(R.string.spec_badge_ok, mediaSpec.width, mediaSpec.height)
                    }
                    Surface(
                        color = ObsidianBackground.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 10.dp)
                            .border(
                                width = 1.dp,
                                color = if (hasWarning) CropAmber else StudioBorder,
                                shape = RoundedCornerShape(6.dp),
                            ),
                    ) {
                        Text(
                            text = specText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasWarning) CropAmber else SafeZoneMint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }

                // Bottom-end controls: 1x Zoom Reset (when zoomed) + Before / After compare peek pill
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (zoomScale > 1.02f) {
                        Surface(
                            color = ObsidianBackground.copy(alpha = 0.82f),
                            contentColor = SafeZoneMint,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, SafeZoneMint.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .clickable {
                                    zoomScale = 1f
                                    panOffset = Offset.Zero
                                }
                                .testTag("preview_zoom_reset"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_reset_zoom),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Surface(
                        color = ObsidianBackground.copy(alpha = 0.80f),
                        contentColor = if (isGuidesHiddenForCompare) CropAmber else SafeZoneMint,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.dp,
                                color = if (isGuidesHiddenForCompare) CropAmber.copy(alpha = 0.65f) else StudioBorder,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable(onClick = onToggleGuidesCompare)
                            .testTag("preview_compare_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isGuidesHiddenForCompare) {
                                    Icons.Rounded.Visibility
                                } else {
                                    Icons.Rounded.VisibilityOff
                                },
                                contentDescription = stringResource(
                                    if (isGuidesHiddenForCompare) R.string.cd_show_guides else R.string.cd_hide_guides,
                                ),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (isGuidesHiddenForCompare) R.string.action_show_guides else R.string.action_compare_raw,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Video transport bar with 3s Hook Jump, -0.1s/+0.1s frame step & 0.5x/1.0x speed
        if (exoPlayer != null && videoUri != null) {
            Spacer(modifier = Modifier.height(6.dp))
            VideoTransportBar(
                isPlaying = isPlaying,
                isMuted = isMuted,
                isSlowMotion = isSlowMotion,
                positionMs = if (isScrubbing && durationMs > 0L) (scrubFraction * durationMs).toLong() else positionMs,
                durationMs = durationMs,
                onJumpToStart = {
                    exoPlayer.seekTo(0L)
                    positionMs = 0L
                    onVideoProgressChanged(0L, durationMs)
                },
                onJumpToHook = {
                    val target = HOOK_MARKER_MS.coerceAtMost(durationMs.coerceAtLeast(HOOK_MARKER_MS))
                    exoPlayer.seekTo(target)
                    positionMs = target
                    onHook3sChecked()
                    onVideoProgressChanged(target, durationMs)
                },
                onStepFrame = { deltaMs ->
                    userWantsPlay = false
                    exoPlayer.pause()
                    val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
                    exoPlayer.seekTo(target)
                    positionMs = target
                    onVideoProgressChanged(target, durationMs)
                },
                onToggleSpeed = {
                    val nextSlow = !isSlowMotion
                    isSlowMotion = nextSlow
                    exoPlayer.setPlaybackSpeed(if (nextSlow) 0.5f else 1.0f)
                },
                onTogglePlayPause = {
                    if (exoPlayer.isPlaying) {
                        userWantsPlay = false
                        exoPlayer.pause()
                    } else {
                        userWantsPlay = true
                        exoPlayer.play()
                    }
                },
                onToggleMute = {
                    val nextMuted = !isMuted
                    isMuted = nextMuted
                    exoPlayer.volume = if (nextMuted) 0f else 1f
                },
                onScrubChange = { fraction ->
                    isScrubbing = true
                    scrubFraction = fraction
                },
                onScrubFinished = {
                    val targetMs = (scrubFraction * durationMs).toLong().coerceIn(0L, durationMs.coerceAtLeast(0L))
                    exoPlayer.seekTo(targetMs)
                    positionMs = targetMs
                    isScrubbing = false
                    onVideoProgressChanged(targetMs, durationMs)
                },
            )
        }
    }
}

@Composable
private fun VideoTransportBar(
    isPlaying: Boolean,
    isMuted: Boolean,
    isSlowMotion: Boolean,
    positionMs: Long,
    durationMs: Long,
    onJumpToStart: () -> Unit,
    onJumpToHook: () -> Unit,
    onStepFrame: (Long) -> Unit,
    onToggleSpeed: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val currentFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val showHookMarker = durationMs >= HOOK_MARKER_MS
    val hookFraction = (HOOK_MARKER_MS.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = StudioSurfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onJumpToStart,
                    modifier = Modifier.size(40.dp).testTag("video_jump_start_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_jump_start),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(40.dp).testTag("video_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause_video else R.string.cd_play_video,
                        ),
                        tint = SafeZoneMint,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (showHookMarker) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                                .padding(horizontal = 10.dp),
                        ) {
                            val markerX = size.width * hookFraction
                            drawLine(
                                color = CropAmber,
                                start = Offset(markerX, 2.dp.toPx()),
                                end = Offset(markerX, size.height - 2.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    }

                    Slider(
                        value = currentFraction,
                        enabled = durationMs > 0L,
                        onValueChange = onScrubChange,
                        onValueChangeFinished = onScrubFinished,
                        colors = SliderDefaults.colors(
                            thumbColor = SafeZoneMint,
                            activeTrackColor = SafeZoneMint,
                            inactiveTrackColor = StudioBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .testTag("video_scrubber_slider"),
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.size(40.dp).testTag("video_mute_button"),
                ) {
                    Icon(
                        imageVector = if (isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = stringResource(
                            if (isMuted) R.string.cd_unmute_video else R.string.cd_mute_video,
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Compact Pro Video Transport row: Timecode, -0.1s, +0.1s, 3.0s Hook, 0.5x/1.0x Speed
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.video_timecode_format,
                        formatTimecode(positionMs),
                        formatTimecode(durationMs),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiniTransportChip(
                        label = stringResource(R.string.action_step_back),
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onStepFrame(-FRAME_STEP_MS) },
                    )
                    MiniTransportChip(
                        label = stringResource(R.string.action_step_forward),
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onStepFrame(FRAME_STEP_MS) },
                    )
                    if (showHookMarker) {
                        MiniTransportChip(
                            label = stringResource(R.string.label_hook_3s),
                            accent = CropAmber,
                            onClick = onJumpToHook,
                        )
                    }
                    MiniTransportChip(
                        label = if (isSlowMotion) stringResource(R.string.speed_half) else stringResource(R.string.speed_normal),
                        accent = if (isSlowMotion) SafeZoneMint else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = onToggleSpeed,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTransportChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Surface(
        color = ObsidianBackground.copy(alpha = 0.7f),
        shape = RoundedCornerShape(6.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

private fun formatTimecode(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
