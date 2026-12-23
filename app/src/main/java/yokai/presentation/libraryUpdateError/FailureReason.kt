package yokai.presentation.libraryUpdateError

import dev.icerock.moko.resources.StringResource
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.i18n.MR

/** Why a title failed. [text] says it in words, and what the extension said goes in [detail] when there's more to it */
internal data class FailureReason(val text: StringResource?, val detail: String? = null)

/** Said by the sources made with Madara when the page of the title leads somewhere else */
private const val MADARA_PAGE_GONE = "post ID from redirection"

private val httpCodeRegex = Regex("""\bHTTP (?:error )?(\d{3})\b""")

internal fun failureReason(kind: LibraryUpdateErrorKind, message: String?): FailureReason {
    val httpCode = message?.let(httpCodeRegex::find)?.groupValues?.get(1)?.toInt()

    fun says(vararg parts: String) = parts.any { message?.contains(it, ignoreCase = true) == true }

    return when {
        kind == LibraryUpdateErrorKind.SOURCE_NOT_INSTALLED -> FailureReason(MR.strings.reason_source_missing)
        kind == LibraryUpdateErrorKind.NO_MATCH -> FailureReason(MR.strings.reason_no_match)
        httpCode == 404 || httpCode == 410 -> FailureReason(MR.strings.reason_page_gone)
        kind == LibraryUpdateErrorKind.NOT_FOUND -> FailureReason(MR.strings.reason_no_chapters)
        httpCode == 401 -> FailureReason(MR.strings.reason_login)
        httpCode == 403 || says("cloudflare") -> FailureReason(MR.strings.reason_blocked)
        httpCode == 429 -> FailureReason(MR.strings.reason_too_many)
        httpCode in 500..599 -> FailureReason(MR.strings.reason_site_down, httpCode.toString())
        says("timeout", "timed out") -> FailureReason(MR.strings.reason_timeout)
        says("unable to resolve host", "failed to connect") -> FailureReason(MR.strings.reason_no_connection)
        says(MADARA_PAGE_GONE) -> FailureReason(MR.strings.reason_page_gone)
        kind == LibraryUpdateErrorKind.SOURCE_UNREACHABLE && message != null -> FailureReason(null, message)
        else -> FailureReason(MR.strings.reason_unreadable, message)
    }
}
