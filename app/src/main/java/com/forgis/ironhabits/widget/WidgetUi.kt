package com.forgis.ironhabits.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.forgis.ironhabits.ui.theme.IronPalette

internal object WidgetStyle {
    val title = TextStyle(color = ColorProvider(IronPalette.TextSecondary), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val primary = TextStyle(color = ColorProvider(IronPalette.TextPrimary), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val secondary = TextStyle(color = ColorProvider(IronPalette.TextSecondary), fontSize = 12.sp)
    val big = TextStyle(color = ColorProvider(IronPalette.TextPrimary), fontSize = 20.sp, fontWeight = FontWeight.Bold)
}

/** Rounded charcoal card filling the widget, with a small header. */
@Composable
internal fun WidgetFrame(title: String, onOpen: Action, content: @Composable () -> Unit) {
    Column(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(IronPalette.Surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(title.uppercase(), style = WidgetStyle.title, modifier = GlanceModifier.fillMaxWidth().clickable(onOpen))
        Spacer(GlanceModifier.height(6.dp))
        content()
    }
}

@Composable
internal fun WidgetMessage(text: String) {
    Text(text, style = WidgetStyle.secondary)
}

/** Square tap target used for `+` / `−`. A disabled button is drawn dim and has no action. */
@Composable
internal fun WidgetButton(label: String, color: Color, action: Action?, contentDescription: String) {
    val base = GlanceModifier.size(40.dp).cornerRadius(12.dp)
        .background(if (action != null) color else IronPalette.SurfaceHigh)
        .semantics { this.contentDescription = contentDescription }
    Box(
        modifier = if (action != null) base.clickable(action) else base,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(
                color = ColorProvider(if (action != null) Color.White else IronPalette.TextTertiary),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}
