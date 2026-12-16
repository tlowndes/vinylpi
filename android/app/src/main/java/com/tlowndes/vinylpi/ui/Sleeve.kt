package com.tlowndes.vinylpi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tlowndes.vinylpi.ui.theme.Accent
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.Line
import com.tlowndes.vinylpi.ui.theme.Panel
import com.tlowndes.vinylpi.ui.theme.Surface
import com.tlowndes.vinylpi.ui.theme.Surface2
import com.tlowndes.vinylpi.ui.theme.TextDim
import com.tlowndes.vinylpi.ui.theme.TextPrimary

// Sleeve building blocks, drawn from the mockup: pill-ish buttons, dark panels, mono kicker labels.

// Primary = accent fill with dark text (the one action on a screen). Secondary = surface with a hairline.
@Composable
fun SleeveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val fill = if (primary) Accent else Surface
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(shape)
            .background(fill.copy(alpha = alpha))
            .then(if (primary) Modifier else Modifier.border(BorderStroke(1.dp, Line), shape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (primary) Base else TextPrimary
        CompositionLocalProvider(LocalContentColor provides ink.copy(alpha = alpha)) {
            content()
        }
    }
}

// A dark card with a hairline border.
@Composable
fun SleevePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Panel)
            .border(BorderStroke(1.dp, Line), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        content = content,
    )
}

// Small uppercase mono label, like the mockup's kicker.
@Composable
fun Kicker(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = modifier)
}

// Top bar: kicker on the left, an optional action on the right.
@Composable
fun SleeveTopBar(title: String, action: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Kicker(title)
        if (action != null) Row(verticalAlignment = Alignment.CenterVertically, content = action)
    }
}

// Square cover, or a dark disc placeholder when there is no art yet.
@Composable
fun CoverBox(modifier: Modifier = Modifier, content: @Composable (() -> Unit)? = null) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A3A55), Accent, Color(0xFF1B2433)))),
        contentAlignment = Alignment.Center,
    ) {
        content?.invoke()
    }
}

// Top bar for a screen: a 56 dp back target, and the title on the same line.
@Composable
fun SleeveBackBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(56.dp).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Text("←", color = TextPrimary, fontSize = 22.sp) }
        Text(title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
    }
}
