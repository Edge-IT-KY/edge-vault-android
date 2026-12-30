package com.x8bit.bitwarden.data.platform.datasource.disk

import com.bitwarden.network.model.OrganizationEventJson

/**
 * Primary access point for disk information related to event data.
 */
interface EventDiskSource {
    /**
     * Deletes the [count] oldest organization events associated with the given [userId].
     */
    suspend fun deleteOrganizationEvents(userId: String, count: Int)

    /**
     * Adds a new organization event associated with the given [userId].
     */
    suspend fun addOrganizationEvent(userId: String, event: OrganizationEventJson)

    /**
     * Retrieves all organization events associated with the given [userId], oldest first.
     */
    suspend fun getOrganizationEvents(userId: String): List<OrganizationEventJson>
}
