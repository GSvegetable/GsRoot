package com.gongshui.timerrootassistant.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.gongshui.timerrootassistant.glassmenu.GlassMenuAndroidView
import com.gongshui.timerrootassistant.glassmenu.records.GlassMenuItemRecord

/**
 * The three-dot control, drawn by the glass menu of rit3zh's module.
 *
 * The trigger is a real Android View, not a Compose surface: the overlay has
 * to sample the trigger's own pixels and stretch its glass into the menu, and
 * that only works with a View it can record.  Everything else in the row is
 * still Compose.
 */
@Composable
internal fun GsGlassMenuTrigger(
    dark: Boolean,
    actions: GsRootActions,
    modifier: Modifier = Modifier,
) {
    val menuItems = remember {
        listOf(
            GlassMenuItemRecord(id = "share", title = "分享诊断报告", icon = "share"),
            GlassMenuItemRecord(id = "root", title = "检查 Root 通道", icon = "clock"),
            GlassMenuItemRecord(id = "developer", title = "开发者", icon = "ellipsis"),
        )
    }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            GlassMenuAndroidView(context).apply {
                glass = true
                cornerRadius = 22f
                alignment = "end"
                menuWidth = 238f
                this.items = menuItems
            }
        },
        update = { view ->
            val scheme = if (dark) "dark" else "light"
            if (view.colorScheme != scheme) view.colorScheme = scheme
            if (view.items !== menuItems) view.items = menuItems
            view.onItemSelect = { item, _ ->
                when (item.id) {
                    "share" -> actions.shareReport()
                    "root" -> actions.checkRootChannel()
                    "developer" -> actions.openDeveloper()
                }
            }
        },
    )
}
