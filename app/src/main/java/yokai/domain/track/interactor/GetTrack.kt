package yokai.domain.track.interactor

import yokai.domain.track.TrackRepository

class GetTrack(
    private val trackRepository: TrackRepository,
) {
    suspend fun awaitAllByMangaId(mangaId: Long?) = mangaId?.let { trackRepository.getAllByMangaId(it) } ?: listOf()

    /** The trackers of every title, for when most of them are needed */
    suspend fun awaitAllByManga() = trackRepository.getAll().groupBy { it.manga_id }
}
