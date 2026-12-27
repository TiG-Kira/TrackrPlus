// 业务通用组件：KMP + Compose Multiplatform（仅 Android）。
// 被两个以上 feature 用的东西放这里（重构计划 §2.2）：组件和轮询协调器等纯逻辑都在 commonMain；
// androidMain 只放平台实现（剪贴板），androidMain 另有 LiveUpdateSettings 接口。
plugins {
    alias(libs.plugins.trackr.kmp.library)
    alias(libs.plugins.trackr.kmp.compose)
}

kotlin {
    android {
        // Compose 资源（页面文案）在 Android 上走 Android 资源 / assets 打进 APK。
        androidResources.enable = true
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:model"))
            implementation(project(":core:domain"))
            implementation(project(":core:designsystem"))
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.animation)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            // :core:designsystem 的图标（Res.drawable.*，第 19 步乘车码按钮等 commonMain 组件用）
            implementation(libs.compose.mp.components.resources)
            implementation(libs.jetbrains.lifecycle.viewmodel)
            implementation(libs.jetbrains.lifecycle.runtime.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.atomicfu)
            // 追客+：miuix 控件（PullToRefresh / FloatingActionButton / Glass 按钮等）
            implementation(libs.miuix.ui)
            implementation(libs.miuix.material)
            implementation(libs.miuix.icons.symbol)
            // 玻璃按钮的取景层类型 / 采样（KMP 公共 API）
            implementation(libs.miuix.blur)
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui)
            implementation(libs.androidx.compose.material.icons.core)
            implementation(libs.androidx.compose.material.icons.extended)
            implementation(libs.androidx.core.ktx)
            // Android：glassPanel 玻璃表面
            implementation(libs.miuix.glass)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(kotlin("test-junit"))
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.compose.ui.test.manifest)
            // elder 通知对话框（miuix OverlayDialog）测试：手动提供 NavigationEventDispatcherOwner
            implementation(libs.androidx.navigationevent.compose)
            runtimeOnly("org.robolectric:android-all:14-robolectric-10818077")
        }
    }
}

compose.resources {
    // 生成的 Res 类：com.trackr.core.ui.resources.Res，其他模块也能用这些共享文案（同 :core:designsystem）。
    publicResClass = true
    packageOfResClass = "com.trackr.core.ui.resources"
}
