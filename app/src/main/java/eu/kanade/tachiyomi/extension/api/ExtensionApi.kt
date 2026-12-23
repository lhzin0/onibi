package eu.kanade.tachiyomi.extension.api

import android.content.Context
import co.touchlab.kermit.Logger
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.ContentWarning
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.LoadResult
import eu.kanade.tachiyomi.extension.util.ExtensionLoader
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import eu.kanade.tachiyomi.util.system.withIOContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.okio.decodeFromBufferedSource
import kotlinx.serialization.protobuf.ProtoBuf
import okhttp3.Cache
import okhttp3.CacheControl
import okio.BufferedSource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy
import yokai.domain.extension.repo.interactor.GetExtensionRepo
import yokai.domain.extension.repo.interactor.UpdateExtensionRepo
import yokai.domain.extension.repo.model.ExtensionRepo
import java.io.File
import kotlin.time.Duration.Companion.minutes

internal class ExtensionApi {

    private val getExtensionRepo: GetExtensionRepo by injectLazy()
    private val updateExtensionRepo: UpdateExtensionRepo by injectLazy()

    suspend fun findExtensions(): List<Extension.Available> {
        return withIOContext {
            getExtensionRepo.getAll()
                .map { async { getExtensions(it) } }
                .awaitAll()
                .flatten()
        }
    }

    /** The extensions as they were the last time, without using the network. Empty if there is nothing saved */
    suspend fun findSavedExtensions(): List<Extension.Available> = withIOContext {
        getExtensionRepo.getAll().flatMap { getSavedExtensions(it).orEmpty() }
    }

    private suspend fun getSavedExtensions(repo: ExtensionRepo): List<Extension.Available>? =
        fetchExtensionsOrNull(repo, CacheControl.FORCE_CACHE)
            ?.filter { it.libVersion in ExtensionLoader.SUPPORTED_LIB_VERSIONS }

    private suspend fun getExtensions(repo: ExtensionRepo): List<Extension.Available> {
        val current = if (repo.indexUrl == null) updateExtensionRepo.await(repo) ?: repo else repo
        val extensions = fetchExtensionsOrNull(current)
            // The saved index may have moved, as Keiyoushi's did when it dropped repo.json
            ?: updateExtensionRepo.await(current)
                ?.takeIf { it.indexUrl != current.indexUrl || it.isLegacy != current.isLegacy }
                ?.let { fetchExtensionsOrNull(it) }
            ?: return getSavedExtensions(current).orEmpty()
        return extensions.filter { it.libVersion in ExtensionLoader.SUPPORTED_LIB_VERSIONS }
    }

    private suspend fun fetchExtensionsOrNull(
        repo: ExtensionRepo,
        cacheControl: CacheControl = CacheControl.Builder().maxAge(10.minutes).build(),
    ): List<Extension.Available>? {
        val indexUrl = repo.indexUrl ?: return null
        val extensionListUrl = repo.extensionListUrl
        return try {
            when {
                extensionListUrl != null -> fetchExtensionList(extensionListUrl, cacheControl).toExtensions(repo.baseUrl)

                repo.isLegacy ->
                    fetchLegacyExtensions(indexUrl.removeSuffix("/$REPO_JSON_FILE"), repo.baseUrl, cacheControl)

                else -> fetchStoreExtensions(indexUrl, repo.baseUrl, cacheControl)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // A dead or misconfigured repo (404, HTML, timeout) is not a bug in the app
            Logger.w(e) { "Failed to get extensions from $indexUrl" }
            null
        }
    }

    private suspend fun fetchLegacyExtensions(
        indexBaseUrl: String,
        repoUrl: String,
        cacheControl: CacheControl,
    ): List<Extension.Available> {
        return indexClient
            .newCall(GET("$indexBaseUrl/$LEGACY_INDEX_FILE", cache = cacheControl))
            .awaitSuccess()
            .parseAs<List<ExtensionJsonObject>>()
            .toExtensions(repoUrl)
    }

    private suspend fun fetchStoreExtensions(
        indexUrl: String,
        repoUrl: String,
        cacheControl: CacheControl,
    ): List<Extension.Available> {
        val store = indexClient.newCall(GET(indexUrl, cache = cacheControl)).awaitSuccess().body.source()
            .decompressIfGzipped().use { it.decodeExtensionStore() }
            ?: error("$indexUrl is a legacy index, not a store")
        val extensionList = store.extensionList
            ?: store.extensionListUrl?.let { fetchExtensionList(it, cacheControl) }
            ?: error("$indexUrl has no extension list")
        return extensionList.toExtensions(repoUrl)
    }

    @OptIn(ExperimentalSerializationApi::class)
    private suspend fun fetchExtensionList(
        listUrl: String,
        cacheControl: CacheControl,
    ): NetworkExtensionStore.ExtensionList {
        return indexClient.newCall(GET(listUrl, cache = cacheControl)).awaitSuccess().body.source()
            .decompressIfGzipped().use { source: BufferedSource ->
                when (source.peek().readByte()) {
                    0x7B.toByte() -> Injekt.get<Json>().decodeFromBufferedSource<NetworkExtensionStoreList>(source)
                        .let { NetworkExtensionStore.ExtensionList(it.extensions) }

                    else -> NetworkExtensionStore.ExtensionList(
                        Injekt.get<ProtoBuf>().decodeFromByteArray<NetworkExtensionStoreList>(
                            source.readByteArray(),
                        ).extensions,
                    )
                }
            }
    }

    suspend fun checkForUpdates(context: Context, prefetchedExtensions: List<Extension.Available>? = null): List<Extension.Available> {
        return withIOContext {
            val extensions = prefetchedExtensions ?: findExtensions()

            // Update extension repo details
            updateExtensionRepo.awaitAll()

            val extensionManager: ExtensionManager = Injekt.get()
            val installedExtensions = extensionManager.installedExtensionsFlow.value.ifEmpty {
                ExtensionLoader.loadExtensionAsync(context)
                    .filterIsInstance<LoadResult.Success>()
                    .map { it.extension }
            }

            val extensionsWithUpdate = mutableListOf<Extension.Available>()
            for (installedExt in installedExtensions) {
                val pkgName = installedExt.pkgName
                val availableExt = extensions.find { it.pkgName == pkgName } ?: continue
                val hasUpdatedVer = availableExt.versionCode > installedExt.versionCode
                val hasUpdatedLib = availableExt.libVersion > installedExt.libVersion
                val hasUpdate = hasUpdatedVer || hasUpdatedLib
                if (hasUpdate) {
                    extensionsWithUpdate.add(availableExt)
                }
            }

            extensionsWithUpdate
        }
    }

    private fun List<ExtensionJsonObject>.toExtensions(repoUrl: String): List<Extension.Available> {
        return this
            .filter {
                val libVersion = it.extractLibVersion()
                libVersion in ExtensionLoader.SUPPORTED_LIB_VERSIONS
            }
            .map {
                Extension.Available(
                    name = it.name.substringAfter("Tachiyomi: "),
                    pkgName = it.pkg,
                    versionName = it.version,
                    versionCode = it.code,
                    libVersion = it.extractLibVersion(),
                    lang = it.lang,
                    contentWarning = if (it.nsfw == 1) ContentWarning.NSFW else ContentWarning.SAFE,
                    sources = it.sources ?: emptyList(),
                    apkName = it.apk,
                    iconUrl = "$repoUrl/icon/${it.pkg}.png",
                    repoUrl = repoUrl,
                )
            }
    }

    private companion object {
        /**
         * Has a cache of its own, because a check of the library goes through the shared one several times over.
         * There can only be one for each folder.
         */
        val indexClient by lazy {
            val networkService = Injekt.get<NetworkHelper>()
            networkService.client.newBuilder()
                .cache(Cache(File(networkService.context.cacheDir, "extension_index"), 20L * 1024 * 1024))
                .build()
        }
    }

    fun getApkUrl(extension: ExtensionManager.ExtensionInfo): String {
        // apkUrl is only set by the index_v2 store format; prefer it when present since it's an
        // explicit signal rather than a guess. Otherwise, fall back to sniffing apkName -- the
        // legacy index.min.json only gives a file name, relative to the repo's /apk/ directory,
        // but this also keeps existing behavior for anything that already smuggled a full URL
        // through apkName instead of apkUrl.
        if (extension.apkUrl != null) {
            return extension.apkUrl
        }
        if (extension.apkName.startsWith("http://") || extension.apkName.startsWith("https://")) {
            return extension.apkName
        }
        return "${extension.repoUrl}/apk/${extension.apkName}"
    }

    private fun ExtensionJsonObject.extractLibVersion(): Double {
        return version.substringBeforeLast('.').toDouble()
    }
}

@Serializable
private data class ExtensionJsonObject(
    val name: String,
    val pkg: String,
    val apk: String,
    val lang: String,
    val code: Long,
    val version: String,
    val nsfw: Int,
    val hasReadme: Int = 0,
    val hasChangelog: Int = 0,
    val sources: List<Extension.AvailableSource>?,
)
