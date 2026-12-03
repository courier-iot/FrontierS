package com.courieriot.frontier.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// =====================================================================
//  Shared popups: one framed dialog, closed by tapping outside it
// =====================================================================

@Composable
fun Popup(
    onDismiss: () -> Unit,
    border: Color = Pal.Line,
    maxWidth: Dp = 460.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val screenH = LocalConfiguration.current.screenHeightDp
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(0.72f)
                .heightIn(max = (screenH * 0.9f).dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Pal.Panel)
                .border(1.dp, border, RoundedCornerShape(10.dp))
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            content = content,
        )
    }
}

/** Header row used by most popups: big title, small subtitle, close button. */
@Composable
fun PopupTitle(title: String, sub: String, color: Color, onClose: () -> Unit, leading: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        leading()
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            T(title, color, 15.sp, bold = true)
            if (sub.isNotEmpty()) T(sub, Pal.Dim, 11.sp)
        }
        PixelButton("✕", Pal.Dim, small = true) { onClose() }
    }
}

/**
 * Quantity picker: − [ number ] + and MAX. The number can also be typed.
 * The value always stays between 1 and [max].
 */
@Composable
fun QtyStepper(value: Int, max: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cap = max.coerceAtLeast(1)
    val v = value.coerceIn(1, cap)
    var text by remember(v) { mutableStateOf(v.toString()) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PixelButton("−", Pal.Cyan, enabled = v > 1, small = true) { onChange((v - 1).coerceAtLeast(1)) }
        BasicTextField(
            value = text,
            onValueChange = { s ->
                val digits = s.filter { it.isDigit() }.take(7)
                val n = digits.toIntOrNull()
                text = if (n != null && n > cap) cap.toString() else digits
                if (n != null) onChange(n.coerceIn(1, cap))
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = Pal.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(Pal.Gold),
            modifier = Modifier
                .width(64.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Pal.Panel2)
                .border(1.dp, Pal.Line, RoundedCornerShape(6.dp))
                .padding(vertical = 6.dp),
        )
        PixelButton("+", Pal.Cyan, enabled = v < cap, small = true) { onChange((v + 1).coerceAtMost(cap)) }
        PixelButton("MAX", Pal.Dim, enabled = v < cap, small = true) { onChange(cap) }
    }
}

@Composable
fun PopupGap() = Spacer(Modifier.padding(top = 6.dp))
