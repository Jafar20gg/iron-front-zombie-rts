package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.data.ProjectedItem
import com.example.game.data.Team
import com.example.game.data.UnitType
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.HighGroundCyan
import com.example.ui.theme.TacticalAmber

@Composable
fun BattlefieldOverlayCanvas(
    items: List<ProjectedItem>,
    selectionBox: Rect?,
    showHpBars: Boolean,
    showUnitIcons: Boolean,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        for (item in items) {
            val sx = item.screenX
            val sy = item.screenY

            // Floating damage / resource popup
            if (item.popupText != null) {
                val style = TextStyle(
                    color = Color(item.popupColorHex).copy(alpha = item.popupAlpha),
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                val layout = measurer.measure(item.popupText, style)
                drawText(
                    layout,
                    topLeft = Offset(sx - layout.size.width * 0.5f, sy - layout.size.height * 0.5f)
                )
                continue
            }

            // Capture flag progress ring
            if (item.isFlag) {
                val ringCol = when (item.team) {
                    Team.PLAYER -> FriendlyEmerald
                    Team.ENEMY -> EnemyCrimson
                    Team.NEUTRAL -> TacticalAmber
                }
                drawCircle(Color(0xBB101612), radius = 14f, center = Offset(sx, sy))
                drawCircle(ringCol.copy(alpha = 0.35f), radius = 14f, center = Offset(sx, sy), style = Stroke(3f))
                val sweep = kotlin.math.abs(item.flagProgress) * 360f
                if (sweep > 2f) {
                    drawArc(
                        color = ringCol,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(sx - 14f, sy - 14f),
                        size = Size(28f, 28f),
                        style = Stroke(3.2f, cap = StrokeCap.Round)
                    )
                }
                continue
            }

            // Unit / Building HP bar
            if (showHpBars && (item.hpRatio < 0.99f || item.selected || item.buildingType != null)) {
                val barW = if (item.buildingType != null) 46f else 32f
                val barH = if (item.selected) 6f else 4.5f
                val bx = sx - barW * 0.5f
                val by = sy - 8f
                drawRect(Color(0xCC0D120E), Offset(bx - 1f, by - 1f), Size(barW + 2f, barH + 2f))
                val fillCol = when {
                    item.team == Team.ENEMY -> EnemyCrimson
                    item.hpRatio > 0.55f -> FriendlyEmerald
                    item.hpRatio > 0.28f -> TacticalAmber
                    else -> EnemyCrimson
                }
                drawRect(fillCol, Offset(bx, by), Size(barW * item.hpRatio, barH))
                if (item.selected) {
                    drawRect(TacticalAmber, Offset(bx - 1f, by - 1f), Size(barW + 2f, barH + 2f), style = Stroke(1.2f))
                }
            }

            // Compact unit class icon dot / chevron & badges
            if (showUnitIcons && item.unitType != null) {
                val badgeY = sy - 19f
                val col = if (item.team == Team.PLAYER) FriendlyEmerald else EnemyCrimson
                val label = when (item.unitType) {
                    UnitType.INFANTRY_AT -> "AT"
                    UnitType.SCOUT_TRUCK -> "S"
                    UnitType.LIGHT_TANK -> "L"
                    UnitType.MEDIUM_TANK -> "M"
                    UnitType.KATYUSHA -> "K"
                    UnitType.COMMANDER -> "★"
                    UnitType.SPECIAL_HEAVY -> "H"
                    UnitType.ZOMBIE_WALKER -> "W"
                    UnitType.ZOMBIE_RUNNER -> "R"
                    UnitType.ZOMBIE_BRUTE -> "B"
                    UnitType.ZOMBIE_BOSS -> "☠"
                }
                val isBoss = item.unitType == UnitType.ZOMBIE_BOSS
                val ringRadius = if (isBoss) 13f else 9.5f
                drawCircle(Color(0xC8161D18), radius = ringRadius, center = Offset(sx, badgeY))
                drawCircle(if (isBoss) Color(0xFF8EF04E) else col, radius = ringRadius, center = Offset(sx, badgeY), style = Stroke(if (isBoss) 2.4f else 1.6f))
                val measured = measurer.measure(
                    label,
                    TextStyle(
                        color = if (item.unitType == UnitType.COMMANDER) TacticalAmber else if (isBoss) Color(0xFF9BFF5A) else Color(0xFFF2EFE6),
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isBoss) 11.sp else 8.5.sp
                    )
                )
                drawText(measured, topLeft = Offset(sx - measured.size.width * 0.5f, badgeY - measured.size.height * 0.5f))

                // High-ground indicator triangle
                if (item.onHighGround) {
                    drawCircle(HighGroundCyan, radius = 3.5f, center = Offset(sx + 13f, badgeY))
                }
                // Control group badge
                if (item.controlGroup >= 0 && item.team == Team.PLAYER) {
                    val gText = measurer.measure(
                        item.controlGroup.toString(),
                        TextStyle(color = TacticalAmber, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.Bold, fontSize = 8.sp)
                    )
                    drawText(gText, topLeft = Offset(sx - 18f, badgeY - 5f))
                }
            }
        }

        // Rubber-band box selection rectangle
        if (selectionBox != null && selectionBox.width > 4f && selectionBox.height > 4f) {
            drawRect(
                color = TacticalAmber.copy(alpha = 0.16f),
                topLeft = selectionBox.topLeft,
                size = selectionBox.size
            )
            drawRect(
                color = TacticalAmber,
                topLeft = selectionBox.topLeft,
                size = selectionBox.size,
                style = Stroke(2f)
            )
        }
    }
}
