package yokai.domain.extension.interactor

import android.content.pm.PackageInfo
import androidx.core.content.pm.PackageInfoCompat
import eu.kanade.tachiyomi.core.preference.getAndSet
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import yokai.domain.extension.repo.ExtensionRepoRepository
import yokai.domain.source.SourcePreferences

class TrustExtension(
    private val extensionRepoRepository: ExtensionRepoRepository,
    private val sourcePreferences: SourcePreferences,
) {
    suspend fun isTrustedByRepo(fingerprints: List<String>): Boolean {
        val trustedFingerprints = extensionRepoRepository.getAll().map { it.signingKeyFingerprint }.toHashSet()
        return trustedFingerprints.any { fingerprints.contains(it) }
    }

    suspend fun isTrusted(pkgInfo: PackageInfo, fingerprints: List<String>): Boolean {
        val key = "${pkgInfo.packageName}:${PackageInfoCompat.getLongVersionCode(pkgInfo)}:${fingerprints.last()}"
        return isTrustedByRepo(fingerprints) || key in sourcePreferences.trustedExtensions().get()
    }

    fun trust(extensions: List<Extension.Untrusted>) {
        val packages = extensions.mapTo(HashSet()) { it.pkgName }
        sourcePreferences.trustedExtensions().getAndSet { trusted ->
            trusted.filterTo(HashSet()) { it.substringBefore(':') !in packages } +
                extensions.map { "${it.pkgName}:${it.versionCode}:${it.signatureHash}" }
        }
    }

    fun revokeAll() {
        sourcePreferences.trustedExtensions().delete()
    }

    /**
     * Emits whenever what counts as trusted changes: a repo was added or removed, or an extension
     * was trusted or had its trust revoked. The current value of both sources is dropped.
     */
    fun changes(): Flow<Unit> = merge(
        // Repos are rewritten whenever their index is refreshed, so only their keys matter here
        extensionRepoRepository.subscribeAll()
            .map { repos -> repos.mapTo(HashSet()) { it.signingKeyFingerprint } }
            .distinctUntilChanged()
            .drop(1),
        sourcePreferences.trustedExtensions().changes()
            .distinctUntilChanged()
            .drop(1),
    ).map {}
}
