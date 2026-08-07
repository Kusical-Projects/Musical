

package iad1tya.kusical.music.models

import com.music.innertube.models.YTItem
import iad1tya.kusical.music.db.entities.LocalItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<YTItem>,
)
