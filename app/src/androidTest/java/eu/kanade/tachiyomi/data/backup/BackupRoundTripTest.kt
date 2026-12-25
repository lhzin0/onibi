package eu.kanade.tachiyomi.data.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.sqldelight.db.SqlDriver
import eu.kanade.tachiyomi.core.preference.AndroidPreferenceStore
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import eu.kanade.tachiyomi.data.backup.create.BackupCreator
import eu.kanade.tachiyomi.data.backup.create.BackupOptions
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.backup.restore.BackupRestorer
import eu.kanade.tachiyomi.data.backup.restore.RestoreOptions
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceBackupRestorer
import eu.kanade.tachiyomi.data.database.models.Category
import eu.kanade.tachiyomi.data.database.models.Chapter
import eu.kanade.tachiyomi.data.database.models.Track
import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.data.library.CustomMangaManager
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.source.SourceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.core.di.appModule
import yokai.core.di.createDatabaseDriver
import yokai.core.di.domainModule
import yokai.core.di.preferenceModule
import yokai.domain.backup.BackupPreferences
import yokai.domain.category.interactor.GetCategories
import yokai.domain.category.interactor.InsertCategories
import yokai.domain.category.interactor.SetMangaCategories
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.chapter.interactor.InsertChapter
import yokai.domain.extension.repo.ExtensionRepoRepository
import yokai.domain.extension.repo.model.ExtensionRepo
import yokai.domain.history.interactor.GetHistory
import yokai.domain.history.interactor.UpsertHistory
import yokai.domain.library.custom.model.CustomMangaInfo
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.GetMangaNotes
import yokai.domain.manga.interactor.InsertManga
import yokai.domain.manga.interactor.SetMangaNotes
import yokai.domain.source.browse.filter.SavedSearchRepository
import yokai.domain.track.interactor.GetTrack
import yokai.domain.track.interactor.InsertTrack
import java.io.File

/** Goes through a real file and real databases, that are never the ones of the app */
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as Application
    private val dir = File(context.cacheDir, "backup-test")

    private val preferences get() = Injekt.get<PreferenceStore>()

    @Before
    fun setUp() {
        dir.deleteRecursively()
        dir.mkdirs()
    }

    @After
    fun tearDown() {
        Injekt.get<SqlDriver>().close()
        useKoin(null)
        dir.deleteRecursively()
        DEVICES.forEach(::clear)
    }

    /** Everything that is asked for from here on comes from an app that was just installed */
    private fun newDevice(name: String) {
        clear(name)
        useKoin(name)
    }

    private fun clear(name: String) {
        context.deleteDatabase("$name.db")
        context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun useKoin(name: String?) {
        if (GlobalContext.getOrNull() != null) {
            // Both the app and these two go on asking for others in the background after they are created
            Injekt.get<SourceManager>()
            Injekt.get<CustomMangaManager>()
            Thread.sleep(SETTLE_MILLIS)
            stopKoin()
        }
        startKoin {
            allowOverride(true)
            modules(preferenceModule(app), appModule(app), domainModule())
            if (name != null) {
                modules(
                    module {
                        single<SqlDriver> { createDatabaseDriver(app, "$name.db") }
                        single<PreferenceStore> {
                            AndroidPreferenceStore(app, context.getSharedPreferences(name, Context.MODE_PRIVATE))
                        }
                    },
                )
            }
        }
    }

    private suspend fun addCategory(name: String, order: Int, mangaOrder: List<Long> = emptyList()): Category {
        val category = Category.create(name).also {
            it.order = order
            it.mangaOrder = mangaOrder
        }
        Injekt.get<InsertCategories>().awaitOne(category)
        return category(name)
    }

    private suspend fun category(name: String) = Injekt.get<GetCategories>().await().single { it.name == name }

    private suspend fun addTitle(url: String, title: String, inLibrary: Boolean = true): Long {
        val manga = Manga.create(url, title, SOURCE).apply {
            favorite = inLibrary
            date_added = if (inLibrary) 1_000L else 0L
            initialized = true
        }
        return Injekt.get<InsertManga>().await(manga)!!
    }

    private suspend fun title(url: String) = Injekt.get<GetManga>().awaitByUrlAndSource(url, SOURCE)!!

    private suspend fun addChapter(mangaId: Long, url: String, set: Chapter.() -> Unit = {}): Long {
        val chapter = Chapter.create().apply {
            manga_id = mangaId
            this.url = url
            name = url
            set()
        }
        return Injekt.get<InsertChapter>().await(chapter)!!
    }

    private suspend fun chapter(mangaId: Long, url: String) =
        Injekt.get<GetChapter>().awaitAllUnfiltered(mangaId).single { it.url == url }

    private suspend fun categoriesOf(mangaId: Long) =
        Injekt.get<GetCategories>().awaitByMangaId(mangaId).map { it.name }.toSet()

    /** The edits are kept in memory from the database, a moment after they are saved */
    private suspend fun customTitle(manga: Manga, expected: String) = withTimeout(5_000) {
        while (Injekt.get<CustomMangaManager>().getManga(manga)?.title != expected) delay(20)
    }

    private suspend fun backup(): Uri =
        Uri.parse(BackupCreator(context).createBackup(Uri.fromFile(dir), BackupOptions(), isAutoBackup = true))

    private suspend fun restore(uri: Uri, options: RestoreOptions = RestoreOptions()) {
        val restorer = BackupRestorer(context, BackupNotifier(context))
        restorer.restore(uri, options)
        val errors = restorer.writeErrorLog()
        assertEquals("", if (errors.exists()) errors.readText() else "")
    }

    /** @return the file with everything that an user may have */
    private suspend fun backupOfFullLibrary(): Uri {
        newDevice(OLD)
        val second = addTitle("/second", "Second")
        val first = addTitle("/first", "First")
        val onlyRead = addTitle("/read", "Only read", inLibrary = false)
        val action = addCategory("Action", 0, listOf(first, second))
        val later = addCategory("Later", 1)
        Injekt.get<SetMangaCategories>().await(first, listOf(action.id!!.toLong(), later.id!!.toLong()))
        Injekt.get<SetMangaCategories>().await(second, listOf(action.id!!.toLong()))

        val read = addChapter(first, "/first/1") { this.read = true }
        addChapter(first, "/first/2") {
            last_page_read = 7
            pages_left = 3
            bookmark = true
        }
        val other = addChapter(onlyRead, "/read/1") { this.read = true }
        Injekt.get<UpsertHistory>().await(read, 5_000L, 60L)
        Injekt.get<UpsertHistory>().await(other, 6_000L, 70L)

        Injekt.get<InsertTrack>().await(
            Track.create(2L).apply {
                manga_id = first
                media_id = 99L
                title = "First"
                last_chapter_read = 1f
                private = true
            },
        )
        Injekt.get<CustomMangaManager>().saveMangaInfo(CustomMangaInfo(mangaId = first, title = "My first"))
        customTitle(title("/first"), "My first")
        Injekt.get<SetMangaNotes>().await(first, "A note")
        Injekt.get<SavedSearchRepository>().insert(SOURCE, "Search", "query", "[]")
        Injekt.get<ExtensionRepoRepository>().insertRepository(repo("KEY"))
        preferences.getStringSet("library_update_categories").set(setOf(later.id.toString()))
        preferences.getInt("default_category").set(action.id!!)
        preferences.getString("default_manga_order").set("$second/$first")
        return backup()
    }

    private fun repo(fingerprint: String) =
        ExtensionRepo(REPO, "Repo", null, "https://example.org", fingerprint)

    @Test
    fun everythingComesBackInAnAppThatWasJustInstalled() = runBlocking {
        val uri = backupOfFullLibrary()

        newDevice(NEW)
        // So that no id is the same as in the backup
        repeat(5) { addTitle("/other/$it", "Other $it") }
        repeat(3) { addCategory("Other $it", it) }
        restore(uri)

        val first = title("/first")
        val second = title("/second")
        assertTrue(first.favorite)
        assertEquals("First", first.ogTitle)
        customTitle(first, "My first")
        assertEquals("A note", Injekt.get<GetMangaNotes>().await(first.id!!))
        assertFalse(title("/read").favorite)

        assertEquals(setOf("Action", "Later"), categoriesOf(first.id!!))
        assertEquals(setOf("Action"), categoriesOf(second.id!!))
        assertEquals(listOf(first.id!!, second.id!!), category("Action").mangaOrder)

        assertTrue(chapter(first.id!!, "/first/1").read)
        with(chapter(first.id!!, "/first/2")) {
            assertEquals(7, last_page_read)
            assertEquals(3, pages_left)
            assertTrue(bookmark)
        }
        with(Injekt.get<GetHistory>().awaitAllByMangaId(first.id!!).single()) {
            assertEquals(5_000L, last_read)
            assertEquals(60L, time_read)
        }
        with(Injekt.get<GetTrack>().awaitAllByMangaId(first.id!!).single()) {
            assertEquals(99L, media_id)
            assertTrue(private)
        }
        val search = Injekt.get<SavedSearchRepository>().findOneBySourceIdAndName(SOURCE, "Search")
        assertEquals("query", search?.query)
        assertEquals("KEY", Injekt.get<ExtensionRepoRepository>().getRepository(REPO)?.signingKeyFingerprint)

        assertEquals(
            setOf(category("Later").id.toString()),
            preferences.getStringSet("library_update_categories").get(),
        )
        assertEquals(category("Action").id!!, preferences.getInt("default_category").get())
        assertEquals("${second.id}/${first.id}", preferences.getString("default_manga_order").get())
    }

    @Test
    fun nothingIsLostWhereThereIsAlreadyALibrary() = runBlocking {
        val uri = backupOfFullLibrary()

        newDevice(NEW)
        val mine = addCategory("Mine", 0)
        // Under another name, so the restore looks for downloads to rename while it writes to the database
        val onlyRead = addTitle("/read", "Another name")
        val first = addTitle("/first", "First")
        Injekt.get<SetMangaCategories>().await(onlyRead, listOf(mine.id!!.toLong()))
        Injekt.get<SetMangaCategories>().await(first, listOf(mine.id!!.toLong()))
        addChapter(first, "/first/1") { last_page_read = 4 }
        addChapter(first, "/first/2") {
            last_page_read = 9
            pages_left = 1
        }
        Injekt.get<CustomMangaManager>().saveMangaInfo(CustomMangaInfo(mangaId = first, title = "Mine too"))
        customTitle(title("/first"), "Mine too")
        Injekt.get<ExtensionRepoRepository>().insertRepository(repo("NOFINGERPRINT-1"))
        Injekt.get<InsertTrack>().await(
            Track.create(2L).apply {
                manga_id = first
                media_id = 55L
                title = "The right one"
            },
        )
        preferences.getString("default_manga_order").set("$onlyRead/$first")
        restore(uri)

        assertTrue(title("/read").favorite)
        assertEquals(55L, Injekt.get<GetTrack>().awaitAllByMangaId(first).single().media_id)
        assertEquals(
            "${title("/second").id}/$first/$onlyRead",
            preferences.getString("default_manga_order").get(),
        )
        assertEquals(1_000L, title("/read").date_added)
        assertEquals(setOf("Mine"), categoriesOf(onlyRead))
        assertEquals(setOf("Mine", "Action", "Later"), categoriesOf(first))
        assertEquals("Mine too", Injekt.get<CustomMangaManager>().getManga(title("/first"))?.title)
        assertTrue(chapter(first, "/first/1").read)
        with(chapter(first, "/first/2")) {
            assertEquals(9, last_page_read)
            assertEquals(1, pages_left)
            assertTrue(bookmark)
        }
        assertEquals("KEY", Injekt.get<ExtensionRepoRepository>().getRepository(REPO)?.signingKeyFingerprint)

        // Twice is the same as once
        val chapters = Injekt.get<GetChapter>().awaitAllUnfiltered(first).size
        restore(uri)
        assertEquals(chapters, Injekt.get<GetChapter>().awaitAllUnfiltered(first).size)
        assertEquals(1, Injekt.get<GetTrack>().awaitAllByMangaId(first).size)
        assertEquals(1, Injekt.get<SavedSearchRepository>().findAll().size)
    }

    @Test
    fun orderFromHereIsKeptWhenTheBackupHasNone() = runBlocking {
        newDevice(OLD)
        addTitle("/second", "Second")
        addTitle("/first", "First")
        val uri = backup()

        newDevice(NEW)
        val first = addTitle("/first", "First")
        val second = addTitle("/second", "Second")
        preferences.getString("default_manga_order").set("$first/$second")
        restore(uri)

        assertEquals("$first/$second", preferences.getString("default_manga_order").get())
    }

    @Test
    fun orderComesBackEvenWhenTheCategoriesWereRestoredBefore() = runBlocking {
        val uri = backupOfFullLibrary()

        newDevice(NEW)
        restore(uri, RestoreOptions(libraryEntries = false))
        restore(uri)

        assertEquals(listOf(title("/first").id!!, title("/second").id!!), category("Action").mangaOrder)
    }

    @Test
    fun titlesStayInTheirCategoryWhenTwoHaveTheSameOrder() = runBlocking {
        newDevice(OLD)
        val first = addTitle("/first", "First")
        addCategory("Action", 0)
        val later = addCategory("Later", 0)
        Injekt.get<SetMangaCategories>().await(first, listOf(later.id!!.toLong()))
        val uri = backup()

        newDevice(NEW)
        restore(uri)

        assertEquals(setOf("Later"), categoriesOf(title("/first").id!!))
    }

    /** Both with a backup that doesn't tell the ids and without the categories of one that does */
    @Test
    fun categoriesInTheSettingsNeverTurnIntoAllOfThem() = listOf(null, emptyMap<Long, Long>()).forEach { ids ->
        newDevice(NEW)
        preferences.getStringSet("library_update_categories").set(setOf("9"))
        preferences.getStringSet("download_new_categories_exclude").set(emptySet())
        preferences.getString("default_manga_order").set("4/5")
        val backup = listOf("library_update_categories", "download_new_categories", "download_new_categories_exclude")
            .map { BackupPreference(it, StringSetPreferenceValue(setOf("2"))) } +
            BackupPreference("default_manga_order", StringPreferenceValue("a"))

        PreferenceBackupRestorer(context).restoreAppPreferences(backup, ids) {}

        assertEquals(setOf("9"), preferences.getStringSet("library_update_categories").get())
        assertEquals(setOf("2"), preferences.getStringSet("download_new_categories").get())
        assertEquals(setOf("2"), preferences.getStringSet("download_new_categories_exclude").get())
        assertEquals("4/5", preferences.getString("default_manga_order").get())
    }

    @Test
    fun olderBackupsAreOnlyDeletedOnceThereIsANewOne() = runBlocking {
        newDevice(OLD)
        Injekt.get<BackupPreferences>().numberOfBackups().set(2)
        val older = listOf("2026-01-01_00-00-00", "2026-01-02_00-00-00", "2026-01-03_00-00-00")
            .map { File(dir, "app_$it.tachibk".replace("app", context.packageName)).apply { writeText("x") } }
        assertTrue(older.all { Backup.filenameRegex.matches(it.name) })

        // There's nothing to save yet, so it fails
        val failure = runCatching {
            BackupCreator(context).createBackup(
                Uri.fromFile(dir),
                BackupOptions(appPrefs = false, sourcePrefs = false),
                isAutoBackup = true,
            )
        }
        assertTrue(failure.isFailure)
        assertEquals(older.map { it.name }.toSet(), dir.list()!!.toSet())

        addTitle("/first", "First")
        val newest = File(backup().path!!).name
        assertNotEquals(older.last().name, newest)
        assertEquals(setOf(older.last().name, newest), dir.list()!!.toSet())
    }

    private companion object {
        const val SETTLE_MILLIS = 1_000L
        const val SOURCE = 987_654_321L
        const val REPO = "https://example.org/repo"
        const val OLD = "backup-test-old"
        const val NEW = "backup-test-new"
        val DEVICES = listOf(OLD, NEW)
    }
}
