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

            val step = 28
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

            // Ruined town sectors
            for ((tx, tz) in terrain.townCenters) {
                val p = toScreen(tx, tz)
                drawRect(Color(0x99707476), Offset(p.x - 5.5f, p.y - 5.5f), Size(11f, 11f))
            }

            // Zombie spawn hives (glowing toxic red-green beacons)
            for ((zx, zz) in terrain.zombieSpawnPositions) {
                val p = toScreen(zx, zz)
                drawCircle(Color(0xAA111A0E), 4.6f, p)
                drawCircle(Color(0xFF7BE842), 3.0f, p)
            }

            for (f in snapshot.flags) {
                val p = toScreen(f.x, f.z)
                val col = when (f.owner) {
                    Team.PLAYER -> FriendlyEmerald
                    Team.ENEMY -> EnemyCrimson
                    Team.NEUTRAL -> TacticalAmber
                }
                drawCircle(Color.Black, 4.0f, p)
                drawCircle(col, 2.8f, p)
            }

            for (b in snapshot.buildings) {
                if (!b.revealed) continue
                val p = toScreen(b.x, b.z)
                val col = if (b.team == Team.PLAYER) FriendlyEmerald else EnemyCrimson
                val sz = if (b.type.isWall) 2.8f else 4.8f
                drawRect(col, Offset(p.x - sz * 0.5f, p.y - sz * 0.5f), Size(sz, sz))
            }

            for (u in snapshot.units) {
                val p = toScreen(u.x, u.z)
                val isBoss = u.type == com.example.game.data.UnitType.ZOMBIE_BOSS
                val col = when {
                    u.team == Team.PLAYER -> Color(0xFF8FF0A4)
                    isBoss -> Color(0xFFA0FF55)
                    else -> Color(0xFFFF6B5B)
                }
                drawCircle(col, if (isBoss) 4.0f else if (u.selected) 2.8f else 1.8f, p)
            }

            // Live scaled camera viewport rectangle for the giant map
            val zoomFrac = (camDistance / (half * 0.55f)).coerceIn(0.14f, 0.85f)
            val cp = toScreen(camTargetX, camTargetZ)
            val boxW = (w * zoomFrac * 0.92f).coerceAtLeast(10f)
            val boxH = (h * zoomFrac * 0.65f).coerceAtLeast(7f)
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
