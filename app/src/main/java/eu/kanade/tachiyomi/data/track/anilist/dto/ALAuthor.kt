package eu.kanade.tachiyomi.data.track.anilist.dto

import eu.kanade.tachiyomi.data.track.TrackFinder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ALAuthorResult(
    val data: ALAuthorPage,
)

@Serializable
data class ALAuthorPage(
    @SerialName("Page")
    val page: ALAuthorStaff,
)

@Serializable
data class ALAuthorStaff(
    val staff: List<ALAuthor>,
)

@Serializable
data class ALAuthor(
    val name: ALAuthorName,
    val staffMedia: ALAuthorMedia,
)

@Serializable
data class ALAuthorName(
    val full: String,
    val alternative: List<String> = emptyList(),
) {
    /** The search also brings names that only have a part in common */
    fun isLike(other: String) = (alternative + full).any { TrackFinder.isSamePerson(it, other) }
}

@Serializable
data class ALAuthorMedia(
    val nodes: List<ALSearchItem>,
)
