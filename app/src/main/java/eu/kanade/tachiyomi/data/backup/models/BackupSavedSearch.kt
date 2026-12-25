package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber
import yokai.domain.source.browse.filter.models.RawSavedSearch

/** Same field numbers as TachiyomiSY */
@Serializable
data class BackupSavedSearch(
    @ProtoNumber(1) val name: String,
    @ProtoNumber(2) val query: String = "",
    @ProtoNumber(3) val filterList: String = "",
    @ProtoNumber(4) val source: Long = 0,
) {
    companion object {
        fun copyFrom(search: RawSavedSearch) = BackupSavedSearch(
            name = search.name,
            query = search.query.orEmpty(),
            filterList = search.filtersJson.orEmpty(),
            source = search.sourceId,
        )
    }
}
