package com.metrorush.game.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Subway
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.metrorush.game.model.LineColor
import com.metrorush.game.model.Tile
import com.metrorush.game.model.TileKind
import com.metrorush.game.ui.theme.*

@Composable
fun TileView(
    tile: Tile?,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    routeColor: Color? = null,
    crossVertColor: Color? = null,
    crossHorizColor: Color? = null,
    isCompact: Boolean = false,
    onClick: () -> Unit
) {
    if (tile == null) {
        Box(modifier = modifier.fillMaxSize().background(Color.Transparent))
        return
    }

    val isStation = tile.kind == TileKind.StationDepot || tile.kind == TileKind.StationFlag
    val isObstacle = tile.kind == TileKind.Obstacle

    val isRouteActive = routeColor != null

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val trainGlow by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "trainGlow"
    )

    val bgColor = when {
        isSelected -> SurfaceVariant
        isObstacle -> SurfaceContainer
        isStation -> when (tile.color) {
            LineColor.Blue -> LineCobalt
            LineColor.Orange -> LineTangerine
            LineColor.Green -> LineEmerald
            else -> SurfaceLowest
        }
        isRouteActive -> routeColor!!.copy(alpha = 0.18f)
        else -> SurfaceLowest
    }

    val borderColor = when {
        isSelected -> LineCobalt
        isObstacle -> Outline
        isStation -> bgColor
        isRouteActive -> routeColor!!
        else -> OutlineVariant
    }

    val borderWidth = if (isSelected) (if (isCompact) 2.5.dp else 3.dp) else if (isRouteActive) (if (isCompact) 2.dp else 2.5.dp) else 1.dp
    val cornerRadius = if (isCompact) 6.dp else 8.dp

    val animatedRotation by animateFloatAsState(
        targetValue = tile.initialRot.toFloat(),
        animationSpec = tween(durationMillis = 180),
        label = "tileRot"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .border(borderWidth, borderColor, RoundedCornerShape(cornerRadius))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (isStation) {
            val icon = if (tile.kind == TileKind.StationDepot) Icons.Default.Subway else Icons.Default.Flag
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.padding(if (isCompact) 6.dp else 10.dp)
            )
        } else if (isObstacle) {
            val icon = if (tile.icon == "park") Icons.Default.Park else Icons.Default.LocationCity
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OnSurfaceVariant,
                modifier = Modifier.padding(if (isCompact) 7.dp else 12.dp)
            )
        } else {
            // Draw transit rail tracks with live route colors when connected, neutral track color when unconnected
            val trackColor = routeColor ?: TrackDefault

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .rotate(animatedRotation),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val strokeW = if (isCompact) 7.5.dp.toPx() else 10.dp.toPx()
                    val strokeStyle = Stroke(width = strokeW, cap = StrokeCap.Round)
                    val coreW = if (isCompact) 2.4.dp.toPx() else 3.2.dp.toPx()
                    val coreColor = Color.White.copy(alpha = trainGlow)
                    val coreStyle = Stroke(width = coreW, cap = StrokeCap.Round)

                    when (tile.kind) {
                        TileKind.Straight -> {
                            drawLine(
                                color = trackColor,
                                start = Offset(cx, 0f),
                                end = Offset(cx, h),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Square
                            )
                            if (isRouteActive) {
                                drawLine(
                                    color = coreColor,
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, h),
                                    strokeWidth = coreW,
                                    cap = StrokeCap.Square
                                )
                            }
                        }
                        TileKind.Curve -> {
                            val path = Path().apply {
                                arcTo(
                                    rect = Rect(left = cx, top = -cy, right = w + cx, bottom = cy),
                                    startAngleDegrees = 90f,
                                    sweepAngleDegrees = 90f,
                                    forceMoveTo = true
                                )
                            }
                            drawPath(
                                path = path,
                                color = trackColor,
                                style = strokeStyle
                            )
                            if (isRouteActive) {
                                drawPath(
                                    path = path,
                                    color = coreColor,
                                    style = coreStyle
                                )
                            }
                        }
                        TileKind.Cross -> {
                            val vColor = crossVertColor ?: routeColor ?: TrackDefault
                            val hColor = crossHorizColor ?: routeColor ?: TrackDefault
                            val vActive = crossVertColor != null || isRouteActive
                            val hActive = crossHorizColor != null || isRouteActive

                            // Draw vertical track
                            drawLine(
                                color = vColor,
                                start = Offset(cx, 0f),
                                end = Offset(cx, h),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Square
                            )
                            if (vActive) {
                                drawLine(
                                    color = coreColor,
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, h),
                                    strokeWidth = coreW,
                                    cap = StrokeCap.Square
                                )
                            }

                            // Draw horizontal track
                            drawLine(
                                color = hColor,
                                start = Offset(0f, cy),
                                end = Offset(w, cy),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Square
                            )
                            if (hActive) {
                                drawLine(
                                    color = coreColor,
                                    start = Offset(0f, cy),
                                    end = Offset(w, cy),
                                    strokeWidth = coreW,
                                    cap = StrokeCap.Square
                                )
                            }

                            // Crossing bridge hub
                            drawCircle(
                                color = SurfaceLowest,
                                radius = strokeW * 0.45f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = if (vActive && hActive) Color.White else if (vActive) vColor else if (hActive) hColor else TrackDefault,
                                radius = strokeW * 0.22f,
                                center = Offset(cx, cy)
                            )
                        }
                        TileKind.Junction -> {
                            drawLine(
                                color = trackColor,
                                start = Offset(cx, 0f),
                                end = Offset(cx, h),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Square
                            )
                            drawLine(
                                color = trackColor,
                                start = Offset(cx, cy),
                                end = Offset(w, cy),
                                strokeWidth = strokeW,
                                cap = StrokeCap.Square
                            )
                            if (isRouteActive) {
                                drawLine(
                                    color = coreColor,
                                    start = Offset(cx, 0f),
                                    end = Offset(cx, h),
                                    strokeWidth = coreW,
                                    cap = StrokeCap.Square
                                )
                                drawLine(
                                    color = coreColor,
                                    start = Offset(cx, cy),
                                    end = Offset(w, cy),
                                    strokeWidth = coreW,
                                    cap = StrokeCap.Square
                                )
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}
