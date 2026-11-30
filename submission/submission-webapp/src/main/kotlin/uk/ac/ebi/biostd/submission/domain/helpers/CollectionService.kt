package uk.ac.ebi.biostd.submission.domain.helpers

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import uk.ac.ebi.biostd.model.Collection
import uk.ac.ebi.biostd.persistence.common.model.AccessType
import uk.ac.ebi.biostd.persistence.common.service.CollectionDataService
import uk.ac.ebi.biostd.security.integration.components.IUserPrivilegesService
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser

class CollectionService(
    private val collectionSqlDataService: CollectionDataService,
    private val userPrivilegesService: IUserPrivilegesService,
) {
    suspend fun getAllowedCollections(
        user: SecurityUser,
        accessType: AccessType,
    ): List<Collection> {
        val accessTags = userPrivilegesService.allowedCollections(user.email, accessType)
        return collectionSqlDataService.findCollectionsByAccessTags(accessTags)
            .map { Collection(it.accNo, it.title) }
            .toList()
    }
}
