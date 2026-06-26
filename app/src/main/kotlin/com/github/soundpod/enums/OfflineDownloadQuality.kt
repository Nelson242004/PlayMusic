package com.github.soundpod.enums

import androidx.annotation.StringRes
import com.github.soundpod.R

enum class OfflineDownloadQuality(
    @get:StringRes val resourceId: Int
) {
    Standard(R.string.offline_quality_standard),
    High(R.string.offline_quality_high)
}
