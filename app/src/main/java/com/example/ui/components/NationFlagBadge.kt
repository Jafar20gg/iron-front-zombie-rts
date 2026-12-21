package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.data.NationId

@Composable
fun NationFlagBadge(
    nationId: NationId,
    modifier: Modifier = Modifier,
    width: Dp = 30.dp,
    height: Dp = 20.dp
) {
    Canvas(
        modifier = modifier
            .size(width, height)
            .clip(RoundedCornerShape(3.dp))
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(3.dp))
    ) {
        val w = size.width
        val h = size.height
        when (nationId) {
            NationId.USA -> {
                for (i in 0 until 7) {
                    drawRect(
                        color = if (i % 2 == 0) Color(0xFFB22234) else Color.White,
                        topLeft = Offset(0f, i * h / 7f),
                        size = Size(w, h / 7f + 1f)
                    )
                }
                drawRect(Color(0xFF3C3B6E), Offset.Zero, Size(w * 0.45f, h * 0.57f))
                drawCircle(Color.White, radius = h * 0.08f, center = Offset(w * 0.22f, h * 0.28f))
            }
            NationId.UK -> {
                drawRect(Color(0xFF012169))
                drawRect(Color.White, Offset(w * 0.40f, 0f), Size(w * 0.20f, h))
                drawRect(Color.White, Offset(0f, h * 0.36f), Size(w, h * 0.28f))
                drawRect(Color(0xFFC8102E), Offset(w * 0.44f, 0f), Size(w * 0.12f, h))
                drawRect(Color(0xFFC8102E), Offset(0f, h * 0.42f), Size(w, h * 0.16f))
            }
            NationId.FRANCE -> {
                drawRect(Color(0xFF0055A4), Offset.Zero, Size(w / 3f, h))
                drawRect(Color.White, Offset(w / 3f, 0f), Size(w / 3f, h))
                drawRect(Color(0xFFEF4135), Offset(w * 2f / 3f, 0f), Size(w / 3f, h))
            }
            NationId.RUSSIA -> {
                drawRect(Color(0xFFCC1F1F))
                drawCircle(Color(0xFFE5A93C), radius = h * 0.16f, center = Offset(w * 0.28f, h * 0.35f))
            }
            NationId.GERMANY -> {
                drawRect(Color(0xFF1F2224), Offset.Zero, Size(w, h / 3f))
                drawRect(Color(0xFFCE1126), Offset(0f, h / 3f), Size(w, h / 3f))
                drawRect(Color(0xFFFFCE00), Offset(0f, h * 2f / 3f), Size(w, h / 3f))
            }
            NationId.JAPAN -> {
                drawRect(Color(0xFFF7F4EC))
                drawCircle(Color(0xFFBC002D), radius = h * 0.28f, center = Offset(w * 0.5f, h * 0.5f))
            }
            NationId.HUNGARY -> {
                drawRect(Color(0xFFCE2939), Offset.Zero, Size(w, h / 3f))
                drawRect(Color.White, Offset(0f, h / 3f), Size(w, h / 3f))
                drawRect(Color(0xFF477050), Offset(0f, h * 2f / 3f), Size(w, h / 3f))
            }
            NationId.ROMANIA -> {
                drawRect(Color(0xFF002B7F), Offset.Zero, Size(w / 3f, h))
                drawRect(Color(0xFFFCD116), Offset(w / 3f, 0f), Size(w / 3f, h))
                drawRect(Color(0xFFCE1126), Offset(w * 2f / 3f, 0f), Size(w / 3f, h))
            }
            NationId.CZECHOSLOVAKIA -> {
                drawRect(Color.White, Offset.Zero, Size(w, h / 2f))
                drawRect(Color(0xFFD7141A), Offset(0f, h / 2f), Size(w, h / 2f))
                val tri = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.48f, h * 0.5f)
                    lineTo(0f, h)
                    close()
                }
                drawPath(tri, Color(0xFF11457E))
            }
        }
    }
}
