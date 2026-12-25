package yokai.presentation.libraryUpdateError

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.i18n.MR

class FailureReasonTest {

    @Test
    fun `what the sources say is put in words`() {
        mapOf(
            "HTTP error 401" to MR.strings.reason_login,
            "HTTP error 404" to MR.strings.reason_page_gone,
            "HTTP error 429" to MR.strings.reason_too_many,
            "timeout" to MR.strings.reason_timeout,
            "Unable to resolve host \"example.org\"" to MR.strings.reason_no_connection,
            "Missing Madara post ID from redirection" to MR.strings.reason_page_gone,
        ).forEach { (message, text) ->
            failureReason(LibraryUpdateErrorKind.OTHER, message) shouldBe FailureReason(text)
        }
        failureReason(LibraryUpdateErrorKind.OTHER, "HTTP error 503") shouldBe
            FailureReason(MR.strings.reason_site_down, "503")
    }

    @Test
    fun `what isn't known is shown as it came`() {
        failureReason(LibraryUpdateErrorKind.OTHER, "Oops") shouldBe FailureReason(MR.strings.reason_unreadable, "Oops")
        failureReason(LibraryUpdateErrorKind.SOURCE_UNREACHABLE, "Skipped") shouldBe FailureReason(null, "Skipped")
    }

    @Test
    fun `an error of a source keeps its own words only when there are no better ones`() {
        sourceErrorReason("HTTP error 503") shouldBe FailureReason(MR.strings.reason_site_down, "503")
        sourceErrorReason("No chapters found") shouldBe FailureReason(MR.strings.no_chapters_error)
        sourceErrorReason("Oops") shouldBe FailureReason(null, "Oops")
    }

    @Test
    fun `a title without chapters isn't the same as one without a page`() {
        failureReason(LibraryUpdateErrorKind.NOT_FOUND, "No chapters found") shouldBe
            FailureReason(MR.strings.reason_no_chapters)
        failureReason(LibraryUpdateErrorKind.NOT_FOUND, "HTTP error 404") shouldBe
            FailureReason(MR.strings.reason_page_gone)
    }
}
