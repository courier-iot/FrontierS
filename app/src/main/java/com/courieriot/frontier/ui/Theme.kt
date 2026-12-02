package com.courieriot.frontier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Pal {
    val Bg = Color(0xFF070A18)
    val Panel = Color(0xFF10152B)
    val Panel2 = Color(0xFF1A2142)
    val Line = Color(0xFF2C3566)
    val Text = Color(0xFFE6ECFF)
    val Dim = Color(0xFF8A93B8)
    val Cyan = Color(0xFF3DE0FF)
    val Gold = Color(0xFFFFD25A)
    val Violet = Color(0xFFB57BFF)
    val Red = Color(0xFFFF4D6D)
    val Green = Color(0xFF4DFFA6)
    val Pink = Color(0xFFFF5BE1)
}

val Mono = FontFamily.Monospace

@Composable
fun FrontierTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Pal.Cyan,
            secondary = Pal.Violet,
            background = Pal.Bg,
            surface = Pal.Panel,
            onSurface = Pal.Text,
            onBackground = Pal.Text,
        ),
        content = content,
    )
}

@Composable
fun T(
    text: String,
    color: Color = Pal.Text,
    size: TextUnit = 13.sp,
    bold: Boolean = false,
    modifier: Modifier = Modifier,
    center: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text,
        color = color,
        fontSize = size,
        fontFamily = Mono,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
        maxLines = maxLines,
        lineHeight = (size.value + 3).sp,
    )
}

@Composable
fun PixelButton(
    text: String,
    color: Color = Pal.Cyan,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    sub: String? = null,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    val c = if (enabled) color else Pal.Dim.copy(alpha = 0.5f)
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .background(c.copy(alpha = if (enabled) 0.16f else 0.06f))
            .border(1.5.dp, c, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (small) 8.dp else 10.dp, vertical = if (small) 4.dp else 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T(text, c, if (small) 11.sp else 12.sp, bold = true, center = true, maxLines = 1)
            if (sub != null) T(sub, c.copy(alpha = 0.85f), 10.sp, center = true, maxLines = 1)
        }
    }
}

@Composable
fun Bar(frac: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(2.dp))
            .background(Pal.Panel2),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(frac.coerceIn(0f, 1f))
                .background(color),
        )
    }
}

@Composable
fun ItemIcon(color: Long, letter: String, size: Dp = 30.dp) {
    val c = Color(color)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(5.dp))
            .background(c.copy(alpha = 0.22f))
            .border(1.5.dp, c, RoundedCornerShape(5.dp)),
        contentAlignment = Alignment.Center,
    ) {
        T(letter, c, (size.value * 0.42f).sp, bold = true)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, border: Color = Pal.Line, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Pal.Panel)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(8.dp),
    ) { content() }
}
