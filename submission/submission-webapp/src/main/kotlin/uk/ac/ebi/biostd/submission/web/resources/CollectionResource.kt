package uk.ac.ebi.biostd.submission.web.resources

import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import uk.ac.ebi.biostd.model.Collection
import uk.ac.ebi.biostd.persistence.common.model.AccessType.ATTACH
import uk.ac.ebi.biostd.security.integration.model.api.SecurityUser
import uk.ac.ebi.biostd.submission.converters.BioUser
import uk.ac.ebi.biostd.submission.domain.helpers.CollectionService

@RestController
@RequestMapping(value = ["/projects", "/collections"])
@PreAuthorize("isAuthenticated()")
class CollectionResource(private val collectionService: CollectionService) {
    @GetMapping
    @ResponseBody
    suspend fun getUserCollections(
        @BioUser user: SecurityUser,
    ): List<Collection> = collectionService.getAllowedCollections(user, ATTACH)
}
