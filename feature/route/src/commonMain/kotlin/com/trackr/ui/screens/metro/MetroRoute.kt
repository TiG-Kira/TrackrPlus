package com.trackr.ui.screens.metro

import androidx.compose.runtime.Composable
import com.trackr.core.navigation.TrackrNavigator
import com.trackr.ui.navigation.LocalAppViewModelStoreOwner
import org.koin.compose.viewmodel.koinViewModel

/**
 * 地铁列表页组装。ViewModel 用带 key 的实例，按进入时的城市区分；返回交给 navigator。
 */
@Composable
fun MetroListRoute(
    cityName: String,
    navigator: TrackrNavigator,
    initialCity: String = ""
) {
    val appOwner = LocalAppViewModelStoreOwner.current
    val viewModel: MetroViewModel = koinViewModel(viewModelStoreOwner = appOwner)
    MetroListScreen(
        viewModel = viewModel,
        initialCity = initialCity,
        cityNameFromNav = cityName,
        onBack = { navigator.popChildPage() },
        onOpenLine = { city, line ->
            navigator.open(
                com.trackr.core.navigation.ScreenKey.MetroLineDetail(
                    cityName = city,
                    lineId = line.id,
                    lineName = line.name
                )
            )
        }
    )
}

/** 地铁线路详情组装。与列表页共用同一个 ViewModel（Activity 级），从缓存取线路数据。 */
@Composable
fun MetroLineDetailRoute(
    cityName: String,
    lineId: String,
    lineName: String,
    navigator: TrackrNavigator
) {
    val appOwner = LocalAppViewModelStoreOwner.current
    val viewModel: MetroViewModel = koinViewModel(viewModelStoreOwner = appOwner)
    MetroLineDetailScreen(
        viewModel = viewModel,
        cityName = cityName,
        lineId = lineId,
        lineNameFromNav = lineName,
        onBack = { navigator.popChildPage() }
    )
}
