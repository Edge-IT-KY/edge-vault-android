package com.x8bit.bitwarden.data.platform.datasource.disk.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.x8bit.bitwarden.data.platform.datasource.disk.entity.OrganizationEventEntity

/**
 * Provides methods for inserting, retrieving, and deleting events from the database using the
 * [OrganizationEventEntity].
 */
@Dao
interface OrganizationEventDao {
    /**
     * Deletes the [count] oldest stored events associated with the given [userId]. This will
     * return the number of rows deleted by this query.
     */
    @Query(
        "DELETE FROM organization_events WHERE id IN (" +
            "SELECT id FROM organization_events WHERE user_id = :userId ORDER BY id LIMIT :count)",
    )
    suspend fun deleteOrganizationEvents(userId: String, count: Int): Int

    /**
     * Retrieves all events from the database for a given [userId], oldest first.
     */
    @Query("SELECT * FROM organization_events WHERE user_id = :userId ORDER BY id")
    suspend fun getOrganizationEvents(userId: String): List<OrganizationEventEntity>

    /**
     * Inserts an event into the database.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrganizationEvent(event: OrganizationEventEntity)
}
