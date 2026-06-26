package com.github.api

import io.ktor.client.HttpClient

class ReleaseService(
    private val client: HttpClient
) {
    suspend fun getReleases(): List<Release> {
        return emptyList()
    }

    suspend fun getLatestReleaseApkUrl(flavorName: String, includePrerelease: Boolean = false): String? {
        val releases = getReleases()

        val latestRelease = releases.firstOrNull { !it.draft && (includePrerelease || !it.prerelease) } ?: return null

        val matchedAsset = latestRelease.assets.find { asset ->
            asset.name.contains(flavorName, ignoreCase = true) && asset.name.endsWith(".apk")
        }

        return matchedAsset?.browserDownloadUrl
    }
}
