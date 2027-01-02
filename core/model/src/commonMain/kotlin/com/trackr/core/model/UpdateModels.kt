package com.trackr.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 选定安装包的地址与完整性元数据。 */
data class SelectedUpdateDownload(
    val url: String,
    val sizeBytes: Long = 0L,
    val sha256: String = ""
)

/**
 * 远程版本更新信息
 */
@Serializable
data class AppUpdateInfo(
    @SerialName("versionCode")
    val versionCode: Int,
    @SerialName("versionName")
    val versionName: String,
    @SerialName("minSupportedVersionCode")
    val minSupportedVersionCode: Int = 1,
    @SerialName("changelog")
    val changelog: String,
    @SerialName("downloadUrl")
    val downloadUrl: String,
    /** 按 ABI 细分的安装包地址，键与 `Build.SUPPORTED_ABIS` 里的值一致，如 "arm64-v8a" */
    @SerialName("downloadUrls")
    val downloadUrls: Map<String, String> = emptyMap(),
    /** 与 [downloadUrl] 对应安装包的字节数；为 0 表示服务端未提供，不校验大小 */
    @SerialName("sizeBytes")
    val sizeBytes: Long = 0L,
    /** 与 [downloadUrl] 对应安装包的 SHA-256（64 位十六进制，不区分大小写）；为空表示未提供 */
    @SerialName("sha256")
    val sha256: String = "",
    /** 按 ABI 细分的安装包字节数，键与 [downloadUrls] 一致 */
    @SerialName("downloadSizes")
    val downloadSizes: Map<String, Long> = emptyMap(),
    /** 按 ABI 细分的安装包 SHA-256，键与 [downloadUrls] 一致 */
    @SerialName("downloadSha256")
    val downloadSha256: Map<String, String> = emptyMap(),
    @SerialName("publishTime")
    val publishTime: String? = null,
    @SerialName("forceUpdate")
    val forceUpdate: Boolean = false
) {
    /**
     * 按设备 ABI 优先级选安装包地址，并同时带出该安装包自己的大小和 SHA-256；
     * 没有匹配项时回退到 [downloadUrl] 及顶层 [sizeBytes] / [sha256]。
     */
    fun pickDownload(supportedAbis: List<String>): SelectedUpdateDownload {
        for (abi in supportedAbis) {
            val url = downloadUrls[abi]?.trim().orEmpty()
            if (url.isNotEmpty()) {
                return SelectedUpdateDownload(
                    url = url,
                    sizeBytes = (downloadSizes[abi] ?: 0L).coerceAtLeast(0L),
                    sha256 = downloadSha256[abi].orEmpty().trim().lowercase()
                )
            }
        }
        return SelectedUpdateDownload(
            url = downloadUrl,
            sizeBytes = sizeBytes.coerceAtLeast(0L),
            sha256 = sha256.trim().lowercase()
        )
    }

    /** 按设备 ABI 优先级选安装包地址；没有匹配项时回退到 [downloadUrl]。 */
    fun pickDownloadUrl(supportedAbis: List<String>): String = pickDownload(supportedAbis).url
}

/**
 * 应用内下载安装的进度（只有 Android 有）
 */
sealed interface AppUpdateInstallState {
    /** 没有在下载，等用户点「下载并安装」 */
    data object Idle : AppUpdateInstallState

    /**
     * 正在下载安装包。
     * @param downloadedBytes 已下载字节数
     * @param totalBytes 安装包总字节数；服务器没给时为 0
     */
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : AppUpdateInstallState

    /** 安装包已下载好，但系统尚未允许本应用安装应用（Android 8+ 的「安装未知应用」） */
    data object AwaitingPermission : AppUpdateInstallState

    /** 已调起系统安装界面，等用户在那里确认 */
    data object Launched : AppUpdateInstallState

    /** 下载或安装失败，[message] 直接展示给用户 */
    data class Failed(val message: String) : AppUpdateInstallState
}

/**
 * 版本更新检测结果
 */
sealed interface UpdateCheckResult {
    /**
     * 发现新版本
     */
    data class HasUpdate(
        val updateInfo: AppUpdateInfo,
        val isForceUpdate: Boolean
    ) : UpdateCheckResult

    /**
     * 当前已是最新版本
     */
    data class UpToDate(
        val currentVersionName: String
    ) : UpdateCheckResult

    /**
     * 检查更新失败
     */
    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : UpdateCheckResult
}
