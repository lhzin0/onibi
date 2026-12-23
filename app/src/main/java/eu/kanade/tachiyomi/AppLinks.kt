package eu.kanade.tachiyomi

import java.util.Locale

const val APP_REPO = "lhzin0/onibi"
const val APP_REPO_URL = "https://github.com/$APP_REPO"

/** Address of a [topic] in the help page, which has an anchor for each one */
fun helpUrl(topic: String): String {
    val page = if (Locale.getDefault().language == "pt") "HELP.pt-BR.md" else "HELP.md"
    return "$APP_REPO_URL/blob/main/docs/$page#$topic"
}
