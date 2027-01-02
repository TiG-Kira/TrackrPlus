package com.trackr.core.model

/**
 * 应用内字号缩放（「我的」里的全局设置），在系统字体倍率之上再乘一次。
 * 没存过或认不出按 [Standard]（1.0，完全跟系统）。
 */
enum class FontScale(val scale: Float) {
    Standard(1.0f),
    Large(1.15f),
    ExtraLarge(1.3f),
    Huge(1.5f)
}
