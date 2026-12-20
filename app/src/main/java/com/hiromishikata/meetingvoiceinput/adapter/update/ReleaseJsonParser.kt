package com.hiromishikata.meetingvoiceinput.adapter.update

import com.hiromishikata.meetingvoiceinput.domain.ReleaseAsset
import com.hiromishikata.meetingvoiceinput.domain.ReleaseWithAsset
import com.hiromishikata.meetingvoiceinput.domain.ReleaseAssetSelector
import org.json.JSONArray

object ReleaseJsonParser {
    fun parse(json: String): List<ReleaseWithAsset> = JSONArray(json).let { releases ->
        (0 until releases.length()).mapNotNull { index ->
            releases.optJSONObject(index)?.let { release ->
                val assets = release.optJSONArray("assets")?.let { assetArray ->
                    (0 until assetArray.length()).mapNotNull { assetIndex ->
                        assetArray.optJSONObject(assetIndex)?.let { asset ->
                            ReleaseAsset(asset.optString("name"), asset.optString("url"))
                        }
                    }
                }.orEmpty()
                ReleaseAssetSelector.selectRelease(
                    release.optString("tag_name"),
                    release.optString("body"),
                    assets
                )
            }
        }
    }
}
