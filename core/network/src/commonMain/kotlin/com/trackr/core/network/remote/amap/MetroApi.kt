package com.trackr.core.network.remote.amap

import com.trackr.core.model.MetroCityLines

/**
 * 地铁图取数接口。业务侧（路线模块的地铁 ViewModel）只依赖这层，测试里用 Fake 实现：
 * feature 模块的宿主测试 classpath 带 Robolectric 的 android-all，直接构造 ktor HttpClient
 * 会触发 android.os.Build 的裸初始化（UnsatisfiedLinkError）并污染整个测试 JVM。
 */
interface MetroApi {
    /** 拉取一个城市的地铁线路，语义见 [AmapMetroApiClient.getMetroLines] */
    suspend fun getMetroLines(cityName: String, cityCode: String = ""): Result<MetroCityLines>
}
