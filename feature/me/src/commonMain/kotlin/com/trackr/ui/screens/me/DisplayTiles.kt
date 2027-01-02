package com.trackr.ui.screens.me

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import com.trackr.core.designsystem.ui.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.trackr.core.designsystem.component.TrackrSwitch
import com.trackr.core.designsystem.component.dashboard.*
import com.trackr.core.designsystem.resources.Res
import com.trackr.core.designsystem.resources.ic_back
import com.trackr.core.designsystem.theme.TrackrTheme
import com.trackr.core.model.RailMode

@Composable
internal fun DisplayTiles(state: MeUiState, send: (MeEvent) -> Unit) {
    val vertical = state.railMode == RailMode.Vertical
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DashRow(gap = 12) {
            SwitchTile("竖向走向条", "竖排显示线路站点", vertical, Modifier.weight(1f).testTag("me_rail_tile")) {
                send(MeEvent.SetRailMode(if (it) RailMode.Vertical else RailMode.Horizontal))
            }
            SwitchTile("长辈版", "大字大按钮，简化操作", state.elderMode, Modifier.weight(1f).testTag("me_elder_tile")) {
                send(MeEvent.SetElderMode(it))
            }
        }
    }
}

@Composable
private fun SwitchTile(
    label: String, title: String, checked: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit,
) {
    DashTile(modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange), gap = 10) {
        InstrumentLabel(label, size = 11)
        DashTitle(title)
        TrackrSwitch(checked, onCheckedChange = null)
    }
}
