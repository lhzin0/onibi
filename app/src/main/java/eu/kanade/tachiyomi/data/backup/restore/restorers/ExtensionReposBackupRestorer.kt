package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupExtensionRepo
import kotlinx.coroutines.CancellationException
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.domain.extension.repo.ExtensionRepoRepository
import yokai.domain.extension.repo.model.ExtensionRepo

class ExtensionReposBackupRestorer(
    private val extensionRepoRepository: ExtensionRepoRepository = Injekt.get(),
) {
    /** @param onError told of each one that couldn't be restored, as the others still can */
    suspend fun restoreExtensionRepos(
        backupExtensionRepos: List<BackupExtensionRepo>,
        onError: (BackupExtensionRepo, Exception) -> Unit,
    ) {
        backupExtensionRepos.forEach {
            try {
                restoreExtensionRepo(it.getExtensionRepo())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(it, e)
            }
        }
    }

    private suspend fun restoreExtensionRepo(repo: ExtensionRepo) {
        val current = extensionRepoRepository.getRepository(repo.baseUrl)
        if (!repo.hasFingerprint) {
            // The number after it may be the one of another repo here, which it would replace
            if (current == null) {
                extensionRepoRepository.insertRepository(
                    repo.copy(signingKeyFingerprint = "$NO_FINGERPRINT-${repo.baseUrl}"),
                )
            }
            return
        }
        // It only held the place until the real key was known, and there can only be one for each url
        if (current != null && !current.hasFingerprint) extensionRepoRepository.deleteRepository(current.baseUrl)
        // upsertRepository() only resolves conflicts on base_url (its primary key), but
        // signing_key_fingerprint is unique too, so restoring a repo whose fingerprint
        // already exists under a different base_url throws SQLiteConstraintException.
        // replaceRepository() resolves conflicts on the fingerprint instead, which is what
        // we want here: the fingerprint is the repo's trust anchor, and a backup should win
        // over whatever base_url a same-fingerprint repo is currently registered under.
        extensionRepoRepository.replaceRepository(repo)
    }

    private val ExtensionRepo.hasFingerprint get() = !signingKeyFingerprint.startsWith(NO_FINGERPRINT)

    private companion object {
        const val NO_FINGERPRINT = "NOFINGERPRINT"
    }
}
