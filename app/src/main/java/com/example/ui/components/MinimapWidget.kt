package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.game.data.RenderSnapshot
import com.example.game.data.Team
import com.example.game.sim.TerrainMap
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.SlateOliveBorderStrong
import com.example.ui.theme.TacticalAmber

@Composable
fun MinimapWidget(
    snapshot: RenderSnapshot,
    terrain: TerrainMap,
    camTargetX: Float,
    camTargetZ: Float,
    camDistance: Float = 40f,
    zoomed: Boolean,
    onJump: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val sizeDp = if (zoomed) 146.dp else 104.dp
    val half = snapshot.mapHalfSize

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xDD1A221B))
            .border(1.5.dp, SlateOliveBorderStrong, RoundedCornerShape(8.dp))
            .pointerInput(half) {
                detectTapGestures { offset ->
                    val wx = ((offset.x / size.width) * 2f - 1f) * half
                    val wz = ((offset.y / size.height) * 2f - 1f) * half
                    onJump(wx, wz)
                }
            }
            .pointerInput(half) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val wx = ((change.position.x / size.width) * 2f - 1f) * half
                    val wz = ((change.position.y / size.height) * 2f - 1f) * half
                    onJump(wx, wz)
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val c = terrain.campaign

            val step = 18
            val cellW = w / step
            val cellH = h / step
            for (gz in 0 until step) {
                for (gx in 0 until step) {
                    val wx = ((gx + 0.5f) / step * 2f - 1f) * half
                    val wz = ((gz + 0.5f) / step * 2f - 1f) * half
                    val col = when {
                        terrain.isBridge(wx, wz) -> Color(0xFFA29274)
                        terrain.isWater(wx, wz) -> Color(c.riverColorR, c.riverColorG, c.riverColorB)
                        terrain.roadAt(wx, wz) > 0.35f -> Color(c.dirtColorR, c.dirtColorG, c.dirtColorB)
                        terrain.isHighGround(wx, wz) -> Color(
                            (c.grassColorR + 0.14f).coerceAtMost(1f),
                            (c.grassColorG + 0.13f).coerceAtMost(1f),
                            (c.grassColorB + 0.08f).coerceAtMost(1f)
                        )
                        else -> Color(c.grassColorR, c.grassColorG, c.grassColorB)
                    }
                    drawRect(col, Offset(gx * cellW, gz * cellH), Size(cellW + 0.6f, cellH + 0.6f))
                }
            }

            fun toScreen(wx: Float, wz: Float): Offset = Offset(
                ((wx / half) * 0.5f + 0.5f) * w,
                ((wz / half) * 0.5f + 0.5f) * h
            )

            for (f in snapshot.flags) {
                val p = toScreen(f.x, f.z)
                val col = when (f.owner) {
                    Team.PLAYER -> FriendlyEmerald
                    Team.ENEMY -> EnemyCrimson
                    Team.NEUTRAL -> TacticalAmber
                }
                drawCircle(Color.Black, 4.5f, p)
                drawCircle(col, 3.2f, p)
            }

            for (b in snapshot.buildings) {
                if (!b.revealed) continue
                val p = toScreen(b.x, b.z)
                val col = if (b.team == Team.PLAYER) FriendlyEmerald else EnemyCrimson
                drawRect(col, Offset(p.x - 2.6f, p.y - 2.6f), Size(5.2f, 5.2f))
            }

            for (u in snapshot.units) {
                val p = toScreen(u.x, u.z)
                val col = if (u.team == Team.PLAYER) Color(0xFF8FF0A4) else Color(0xFFFF7A6B)
                drawCircle(col, if (u.selected) 2.8f else 2.0f, p)
            }

            // Live scaled camera viewport rectangle
            val zoomFrac = (camDistance / 42f).coerceIn(0.45f, 1.85f)
            val cp = toScreen(camTargetX, camTargetZ)
            val boxW = w * 0.28f * zoomFrac
            val boxH = h * 0.20f * zoomFrac
            drawRect(
                color = TacticalAmber.copy(alpha = 0.14f),
                topLeft = Offset(cp.x - boxW * 0.5f, cp.y - boxH * 0.5f),
                size = Size(boxW, boxH)
            )
            drawRect(
                color = TacticalAmber,
                topLeft = Offset(cp.x - boxW * 0.5f, cp.y - boxH * 0.5f),
                size = Size(boxW, boxH),
                style = Stroke(1.8f)
            )
        }
    }
}
