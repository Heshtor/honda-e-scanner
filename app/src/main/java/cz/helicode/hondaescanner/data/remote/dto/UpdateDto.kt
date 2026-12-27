package cz.helicode.hondaescanner.data.remote.dto

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

data class ReleaseAssetCandidate(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class UpdateCheckResponse(
    val updateInfo: AppUpdateInfo?,
    val cachedTag: String? = null,
    val rawJson: String? = null,
    val shouldCacheAndCooldown: Boolean = true
)
