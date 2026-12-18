// 根 Composable（重构计划 §2.2、§3.3）：KMP + Compose Multiplatform（仅 Android）。
// TrackrRoot()：主题、底栏（3 个页签）、NavDisplay，把各 feature 的 entry 和 Koin 模块组装起来。不依赖 :androidApp。
// androidMain 只放平台壳：权限申请、平台 Koin 模块；页面、导航与主题都在 commonMain。
plugins {
    alias(libs.plugins.trackr.kmp.library)
    alias(libs.plugins.trackr.kmp.compose)
    alias(libs.plugins.kotlin.plugin.serialization)
}

kotlin {
    android {
        namespace = "com.trackr.composeapp"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:bus"))
            implementation(project(":feature:search"))
            implementation(project(":feature:stop"))
            implementation(project(":feature:line"))
            implementation(project(":feature:route"))
            implementation(project(":feature:favorites"))
            implementation(project(":feature:me"))
            api(project(":core:navigation"))
            implementation(project(":core:model"))
            implementation(project(":core:domain"))
            implementation(project(":core:data"))
            implementation(project(":core:designsystem"))
            implementation(project(":core:ui"))
            implementation(libs.compose.mp.runtime)
            implementation(libs.compose.mp.foundation)
            implementation(libs.compose.mp.ui)
            implementation(libs.compose.mp.animation)
            implementation(libs.jetbrains.lifecycle.viewmodel)
            implementation(libs.jetbrains.lifecycle.runtime.compose)
            implementation(libs.jetbrains.lifecycle.viewmodel.compose)
            // iOS 底栏图标用设计系统的 Compose 资源（Android 仍用原来的 material 图标）
            implementation(libs.compose.mp.components.resources)
            implementation(libs.kotlinx.coroutines.core)
            implementation(project.dependencies.platform(libs.koin.bom))
            api(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            // 追客+：miuix 浮动导航栏 / 顶栏（TrackrRoot 与底栏实现）
            implementation(libs.miuix.ui)
            implementation(libs.miuix.material)
            implementation(libs.miuix.icons.symbol)
            // 玻璃底栏的取景层 / 渐进模糊（KMP 公共 API，Android + iOS 均有产物）
            implementation(libs.miuix.blur)
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui)
            implementation(libs.androidx.compose.material.icons.core)
            implementation(libs.androidx.compose.material.icons.extended)
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            // Android：真正的 miuix-glass 玻璃导航栏 / glassPanel
            implementation(libs.miuix.glass)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(project(":core:testing"))
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidHostTest").dependencies {
            implementation(kotlin("test-junit"))
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(project(":core:testing"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(project.dependencies.platform(libs.koin.bom))
            implementation(libs.koin.test)
            implementation(project.dependencies.platform(libs.androidx.compose.bom))
            implementation(libs.androidx.compose.ui.test.junit4)
            implementation(libs.androidx.compose.ui.test.manifest)
            runtimeOnly("org.robolectric:android-all:14-robolectric-10818077")
        }
    }

}
