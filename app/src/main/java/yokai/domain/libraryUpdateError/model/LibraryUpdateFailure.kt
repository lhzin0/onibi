package yokai.domain.libraryUpdateError.model

/**
 * @property id what is saved in the database, so it can't change
 */
enum class LibraryUpdateErrorKind(val id: Long) {
    SOURCE_NOT_INSTALLED(3),
    NOT_FOUND(1),

    /** Migrating was tried, but no other source had it */
    NO_MATCH(4),
    SOURCE_UNREACHABLE(2),
    OTHER(0),
    ;

    companion object {
        fun of(id: Long) = entries.find { it.id == id } ?: OTHER
    }
}

data class LibraryUpdateFailure(val kind: LibraryUpdateErrorKind, val message: String?)
