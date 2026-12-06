package com.dochai.domain.device

/** Facts about this installed build, read from the package manager at runtime (never hardcoded). */
data class AppInfo(
    val versionName: String,
    val versionCode: Long,
    val debuggable: Boolean,
    /** Every permission the installed manifest requests. Phase 1 expects none. */
    val requestedPermissions: List<String>,
) {
    val internetDeclared: Boolean get() = "android.permission.INTERNET" in requestedPermissions
}

interface AppInfoProvider {
    fun info(): AppInfo
}
