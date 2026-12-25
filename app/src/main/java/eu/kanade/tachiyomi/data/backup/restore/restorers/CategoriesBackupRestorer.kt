package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import yokai.data.DatabaseHandler
import yokai.domain.category.interactor.GetCategories

class CategoriesBackupRestorer(
    private val getCategories: GetCategories = Injekt.get(),
    private val handler: DatabaseHandler = Injekt.get(),
) {
    /** The id that each category has here, by the one that it had where the backup was made, or null if it doesn't tell */
    suspend fun idsByBackupId(backupCategories: List<BackupCategory>): Map<Long, Long>? {
        if (backupCategories.isEmpty() || backupCategories.any { it.id == 0L }) return null
        val idsByName = getCategories.await().associate { it.name to it.id }
        return buildMap {
            backupCategories.forEach { category -> idsByName[category.name]?.let { put(category.id, it.toLong()) } }
        }
    }

    /** @param ids the id that each title has here, by the one that it had where the backup was made */
    suspend fun restoreMangaOrder(backupCategories: List<BackupCategory>, ids: Map<Long, Long>) {
        val orders = backupCategories.associate { it.name to it.mangaOrder.mapNotNull(ids::get) }
            .filterValues { it.isNotEmpty() }
        if (orders.isEmpty()) return
        handler.await(true) {
            // The ones that this or an earlier restore created are blank, any other keeps the order from here
            categoriesQueries.findAll().executeAsList().filter { it.manga_order.isBlank() }.forEach { category ->
                val order = orders[category.name] ?: return@forEach
                categoriesQueries.update(
                    id = category._id,
                    name = null,
                    mangaOrder = order.joinToString("/"),
                    sort = null,
                    flags = null,
                )
            }
        }
    }

    suspend fun restoreCategories(backupCategories: List<BackupCategory>, onComplete: () -> Unit) {
        // Get categories from file and from db
        handler.await(true) {
            // Iterate over them
            backupCategories.map { it.getCategoryImpl() }.forEach { category ->
                // Used to know if the category is already in the db
                var found = false
                for (dbCategory in getCategories.await()) {
                    // If the category is already in the db, assign the id to the file's category
                    // and do nothing
                    if (category.name == dbCategory.name) {
                        category.id = dbCategory.id
                        found = true
                        break
                    }
                }
                // If the category isn't in the db, remove the id and insert a new category
                // Store the inserted id in the category
                if (!found) {
                    // Let the db assign the id
                    category.id = null
                    categoriesQueries.insert(
                        name = category.name,
                        mangaOrder = category.mangaOrderToString(),
                        sort = category.order.toLong(),
                        flags = category.flags.toLong(),
                    )
                    category.id = categoriesQueries.selectLastInsertedRowId().executeAsOneOrNull()?.toInt()
                }
            }
        }

        onComplete()
    }
}
