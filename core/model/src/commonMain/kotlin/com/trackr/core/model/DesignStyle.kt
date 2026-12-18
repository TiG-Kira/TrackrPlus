package com.trackr.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 组件槽位（历史配置字段名保留，供组件默认渲染与旧数据反序列化使用）。 */
@Serializable
enum class ComponentSlot {
    @SerialName("favorites") Favorites,
    @SerialName("nearby") Nearby,
    @SerialName("home_header") HomeHeader,
    @SerialName("quick_actions") QuickActions,
    @SerialName("transit_code") TransitCode,
    @SerialName("hero") Hero,
    @SerialName("top_bar") TopBar,
    @SerialName("action_bar") ActionBar,
    @SerialName("capsule") Capsule,
    @SerialName("switch") Switch,
    @SerialName("stop_board") StopBoard,
    @SerialName("line_panel") LinePanel,
    @SerialName("route_results") RouteResults,
    @SerialName("route_search") RouteSearch,
    @SerialName("route_editor") RouteEditor,
    @SerialName("route_legs") RouteLegs,
    @SerialName("favorite_editor") FavoriteEditor,
    @SerialName("display") Display,
    @SerialName("settings_rows") SettingsRows,
    @SerialName("schedule") Schedule,
    @SerialName("reminder_form") ReminderForm,
    @SerialName("city_picker") CityPicker,
}

@Serializable
enum class ComponentStyle {
    @SerialName("classic") Classic,
    @SerialName("bento") Bento,
}

/** 顶层导航底栏形态。 */
@Serializable
enum class TabBarStyle {
    @SerialName("classic_docked")
    ClassicDocked,

    @SerialName("floating_capsule")
    FloatingCapsule,
}

/** 线路详情走向条视觉样式。 */
@Serializable
enum class RouteRailStyle {
    @SerialName("continuous_line")
    ContinuousLine,

    @SerialName("dotted_matrix")
    DottedMatrix,
}

/** 图标风格。 */
@Serializable
enum class IconPackStyle {
    @SerialName("line_vector")
    LineVector,

    @SerialName("pixel_dot_matrix")
    PixelDotMatrix,
}
