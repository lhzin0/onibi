package eu.kanade.tachiyomi.data.library

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cash.sqldelight.db.SqlDriver
import eu.kanade.tachiyomi.core.preference.AndroidPreferenceStore
import eu.kanade.tachiyomi.core.preference.PreferenceStore
import eu.kanade.tachiyomi.data.database.models.create
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.preference.PreferencesHelper
import eu.kanade.tachiyomi.domain.manga.models.Manga
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.SourceManager
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.SMangaUpdate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.core.di.appModule
import yokai.core.di.createDatabaseDriver
import yokai.core.di.domainModule
import yokai.core.di.preferenceModule
import yokai.data.Database
import yokai.domain.category.interactor.SetMangaCategories
import yokai.domain.chapter.interactor.GetChapter
import yokai.domain.libraryUpdateError.LibraryUpdateErrorRepository
import yokai.domain.libraryUpdateError.model.LibraryUpdateErrorKind
import yokai.domain.libraryUpdateError.model.LibraryUpdateFailure
import yokai.domain.manga.interactor.GetLibraryManga
import yokai.domain.manga.interactor.GetManga
import yokai.domain.manga.interactor.InsertManga
import yokai.domain.manga.interactor.UpdateManga
import yokai.domain.manga.models.MangaUpdate
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

/** The real job, with sources that misbehave. The database is never the one of the app */
@RunWith(AndroidJUnit4::class)
class LibraryUpdateJobTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as Application

    private class FakeSource(
        override val id: Long,
        override val name: String,
        /** Given how many requests came before, answers by returning */
        private val answer: suspend (Int) -> Unit,
    ) : CatalogueSource {
        override val lang = "en"
        override val supportsLatest = false
        override fun getFilterList() = FilterList()

        val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
        private val requests = AtomicInteger()

        override suspend fun getMangaUpdate(
            manga: SManga,
            chapters: List<SChapter>,
            fetchDetails: Boolean,
            fetchChapters: Boolean,
        ): SMangaUpdate {
            asked += manga.url
            answer(requests.getAndIncrement())
            val chapter = SChapter.create().apply {
                url = "${manga.url}/1"
                name = "Chapter 1"
            }
            return SMangaUpdate(manga, listOf(chapter))
        }
    }

    @Before
    fun setUp() {
        LibraryUpdateJob.restBeforeLastRound = 5.seconds
        clear()
        useKoin(
            module {
                single<SqlDriver> { createDatabaseDriver(app, "$NAME.db") }
                single<PreferenceStore> {
                    AndroidPreferenceStore(app, context.getSharedPreferences(NAME, Context.MODE_PRIVATE))
                }
            },
        )
    }

    @After
    fun tearDown() {
        LibraryUpdateJob.stop(context)
        // The shortcuts of the app are updated after the job, from the database
        Thread.sleep(3_000L)
        Injekt.get<SqlDriver>().close()
        useKoin(null)
        clear()
    }

    private fun clear() {
        context.deleteDatabase("$NAME.db")
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun useKoin(replacements: org.koin.core.module.Module?) {
        // The app goes on asking for it in the background after it's created
        Injekt.get<SourceManager>()
        Thread.sleep(1_000L)
        stopKoin()
        startKoin {
            allowOverride(true)
            modules(preferenceModule(app), appModule(app), domainModule())
            replacements?.let { modules(it) }
        }
    }

    /** Takes the place of the sources that come from the extensions */
    @Suppress("UNCHECKED_CAST")
    private fun install(sources: List<Source>) {
        val sourceManager = Injekt.get<SourceManager>()
        sourceManager.getCatalogueSources()
        val flow = SourceManager::class.java.getDeclaredField("sourcesMapFlow").apply { isAccessible = true }
            .get(sourceManager) as MutableStateFlow<ConcurrentHashMap<Long, Source>>
        flow.value = ConcurrentHashMap(sources.associateBy { it.id })
    }

    private suspend fun addTitles(source: Source, amount: Int) = (1..amount).map {
        Injekt.get<InsertManga>().await(
            Manga.create("/${source.name}/$it", "${source.name} $it", source.id).apply {
                favorite = true
                initialized = true
            },
        )!!
    }

    @Test
    fun onlyTheTitlesOfASourceThatNeverAnswersFail() = runBlocking {
        // Three requests are on their way at once, so this is the moment that used to lose the rest of the source
        val hiccup = FakeSource(101L, "Hiccup") {
            delay(300)
            if (it in 6..8) throw SocketTimeoutException("timeout")
        }
        val overloaded = FakeSource(102L, "Overloaded") {
            delay(200)
            if (it in 3..5) throw HttpException(503)
        }
        val busy = FakeSource(103L, "Busy") { if (it == 0) throw HttpException(429) }
        val down = FakeSource(104L, "Down") { throw ConnectException("Failed to connect") }
        // Only answer again in the last round
        val late = FakeSource(105L, "Late") { if (it < 6) throw HttpException(502) }
        val lone = FakeSource(106L, "Lone") { if (it < 3) throw UnknownHostException("lone") }
        val blocked = FakeSource(107L, "Blocked") { throw HttpException(403) }
        install(listOf(hiccup, overloaded, busy, down, late, lone, blocked))
        val answering = addTitles(hiccup, 40) + addTitles(overloaded, 20) + addTitles(busy, 5) +
            addTitles(late, 12) + addTitles(lone, 1)
        val blockedTitles = addTitles(blocked, 20)
        val silent = addTitles(down, 15) + blockedTitles

        assertTrue(LibraryUpdateJob.startNow(context))
        val result = withTimeout(150_000) {
            LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done || it is LibraryCheck.Failed }
        }

        // Saved a moment after the result is told
        val errors = withTimeout(5_000) {
            Injekt.get<LibraryUpdateErrorRepository>().subscribeAll().first { it.isNotEmpty() }
        }
        assertEquals(silent.toSet(), errors.map { it.mangaId }.toSet())
        assertTrue("$result", result is LibraryCheck.Done)
        assertEquals(answering.size, (result as LibraryCheck.Done).newChapters)
        answering.forEach { assertEquals(1, Injekt.get<GetChapter>().awaitAllUnfiltered(it).size) }
        // Three at once and one after each of the three pauses, and then three more in the last round
        assertEquals(9, down.asked.size)
        assertEquals(9, blocked.asked.size)
        // Also the ones that weren't asked for tell why
        errors.filter { it.mangaId in blockedTitles }.forEach { assertTrue(it.message, "403" in it.message!!) }
    }

    @Test
    fun whatWasFoundIsAlreadyShownWhenItEndsAndLeavesRoomForOtherNotifications() = runBlocking {
        InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.cancelAll()
        val source = FakeSource(101L, "Fine") {}
        install(listOf(source))
        addTitles(source, 40)

        assertTrue(LibraryUpdateJob.startNow(context))
        withTimeout(60_000) {
            LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done }
            while (LibraryUpdateJob.isRunning(context)) delay(50)
        }

        val shown = notificationManager.activeNotifications.filter { it.notification.group == Notifications.GROUP_NEW_CHAPTERS }
        assertTrue(shown.any { it.id == Notifications.ID_NEW_CHAPTERS })
        assertEquals(LibraryUpdateNotifier.MAX_TITLES + 1, shown.size)
        notificationManager.cancelAll()
    }

    @Test
    fun retryingChecksOnlyWhatFailedAndTakesItOffTheListRightAway() = runBlocking {
        val source = FakeSource(101L, "Fine") { if (it > 0) delay(4_000) }
        install(listOf(source))
        val ids = addTitles(source, 3)
        val failed = ids.take(2)
        // The settings leave these out of the usual updates
        failed.forEach { Injekt.get<UpdateManga>().await(MangaUpdate(it, status = SManga.COMPLETED)) }
        val errors = Injekt.get<LibraryUpdateErrorRepository>()
        errors.insertErrors(
            failed.associate {
                Injekt.get<GetManga>().awaitById(it)!! to LibraryUpdateFailure(LibraryUpdateErrorKind.OTHER, "Failed before")
            },
        )
        val manga = Injekt.get<GetLibraryManga>().await().filter { it.manga.id in failed }

        LibraryUpdateJob.startNow(context, mangaToUse = manga, isRetry = true)
        withTimeout(30_000) { errors.subscribeAll().first { it.size == 1 } }
        assertTrue(LibraryUpdateJob.checkFlow.value is LibraryCheck.Running)
        withTimeout(30_000) { errors.subscribeAll().first { it.isEmpty() } }

        assertEquals(2, source.asked.size)
    }

    @Test
    fun stoppingKeepsWhatWasCheckedAndAsksForNothingElse() = runBlocking {
        val fine = FakeSource(101L, "Fine") {}
        val down = FakeSource(102L, "Down") { throw ConnectException("Failed to connect") }
        val refusing = FakeSource(103L, "Refusing") { throw HttpException(401) }
        install(listOf(fine, down, refusing))
        val refused = addTitles(refusing, 1)
        val checked = addTitles(fine, 3)
        addTitles(down, 5)
        val errors = Injekt.get<LibraryUpdateErrorRepository>()
        val before = Injekt.get<GetManga>().awaitById(checked[0])!!
        errors.insertErrors(mapOf(before to LibraryUpdateFailure(LibraryUpdateErrorKind.OTHER, "Failed before")))

        assertTrue(LibraryUpdateJob.startNow(context))
        withTimeout(30_000) { while (fine.asked.size < 3 || down.asked.size < 3) delay(50) }
        delay(500)
        LibraryUpdateJob.stop(context)
        // More than the pause of the source that doesn't answer
        delay(8_000)

        assertEquals(3, down.asked.size)
        assertEquals(refused, errors.subscribeAll().first().map { it.mangaId })
        assertEquals(null, LibraryUpdateJob.checkFlow.value)
    }

    @Test
    fun stoppingRightAfterItStartsLeavesTheNextOneFree() = runBlocking {
        val source = FakeSource(101L, "Fine") {}
        install(listOf(source))
        addTitles(source, 3)

        repeat(5) {
            LibraryUpdateJob.startNow(context)
            // At a different moment of the start each time
            delay(it * 40L)
            LibraryUpdateJob.stop(context)
        }
        delay(1_000)

        val started = System.currentTimeMillis()
        assertTrue(LibraryUpdateJob.startNow(context))
        withTimeout(30_000) { LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done && it.time >= started } }
        Unit
    }

    class InterruptedJob(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork() = Result.retry()
    }

    @Test
    fun oneThatWasInterruptedDoesntKeepTheNextOneFromStarting() = runBlocking {
        val source = FakeSource(101L, "Fine") {}
        install(listOf(source))
        addTitles(source, 1)
        val workManager = WorkManager.getInstance(context)
        val interrupted = OneTimeWorkRequestBuilder<InterruptedJob>()
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniqueWork("LibraryUpdate-manual", ExistingWorkPolicy.REPLACE, interrupted)
        withTimeout(10_000) { workManager.getWorkInfoByIdFlow(interrupted.id).first { it?.runAttemptCount == 1 && it.state == WorkInfo.State.ENQUEUED } }

        val started = System.currentTimeMillis()
        LibraryUpdateJob.startNow(context)
        withTimeout(20_000) { LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done && it.time >= started } }

        assertEquals(1, source.asked.size)
    }

    @Test
    fun aTitleAlsoInACategoryThatIsLeftOutIsntCheckedAndTheOthersAreCheckedOnce() = runBlocking {
        val source = FakeSource(101L, "Fine") {}
        install(listOf(source))
        val (both, twice) = addTitles(source, 2)
        val database = Injekt.get<Database>()
        val names = listOf("First", "Second", "Left out")
        names.forEachIndexed { order, name -> database.categoriesQueries.insert(name, order.toLong(), 0L, "") }
        val idByName = database.categoriesQueries.findAll().executeAsList().associate { it.name to it._id }
        val (first, second, leftOut) = names.map { idByName.getValue(it) }
        Injekt.get<SetMangaCategories>().await(both, listOf(first, leftOut))
        Injekt.get<SetMangaCategories>().await(twice, listOf(first, second))
        Injekt.get<PreferencesHelper>().libraryUpdateCategoriesExclude().set(setOf("$leftOut"))

        val started = System.currentTimeMillis()
        LibraryUpdateJob.startNow(context)
        withTimeout(30_000) { LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done && it.time >= started } }

        assertEquals(listOf("/Fine/2"), source.asked.toList())
    }

    @Test
    fun aCategoryAddedWhileTheDetailsAreUpdatedIsAlsoChecked() = checkWhileUpdatingDetails(detailsMillis = 1_500)

    @Test
    fun aCategoryThatIsDoneBeforeTheDetailsStillHasItsResults() = checkWhileUpdatingDetails(detailsMillis = 5_000)

    private fun checkWhileUpdatingDetails(detailsMillis: Long) = runBlocking {
        val slow = FakeSource(101L, "Slow") { delay(detailsMillis) }
        val other = FakeSource(102L, "Other") { delay(1_000) }
        install(listOf(slow, other))
        addTitles(slow, 1)
        val added = addTitles(other, 6)
        val (toAdd, toRefresh) = Injekt.get<GetLibraryManga>().await().partition { it.manga.id in added }

        val started = System.currentTimeMillis()
        LibraryUpdateJob.startNow(context, target = LibraryUpdateJob.Target.DETAILS, mangaToUse = toRefresh)
        withTimeout(30_000) { while (slow.asked.isEmpty()) delay(50) }
        LibraryUpdateJob.startNow(context, mangaToUse = toAdd)
        // The result of an earlier test may still be there
        val result = withTimeout(60_000) {
            LibraryUpdateJob.checkFlow.first { it is LibraryCheck.Done && it.time >= started }
        }

        assertEquals(added.size, (result as LibraryCheck.Done).newChapters)
        added.forEach { assertEquals(1, Injekt.get<GetChapter>().awaitAllUnfiltered(it).size) }
    }

    private companion object {
        const val NAME = "library-update-test"
    }
}
