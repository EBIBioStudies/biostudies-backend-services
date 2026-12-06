package uk.ac.ebi.biostd.persistence.integration.config

import org.springframework.boot.autoconfigure.domain.EntityScan
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import uk.ac.ebi.biostd.persistence.model.DbUser
import uk.ac.ebi.biostd.persistence.repositories.UserDataRepository

@EnableJpaRepositories(
    basePackageClasses = [UserDataRepository::class],
)
@EntityScan(basePackageClasses = [DbUser::class])
internal class JpaRepositoryConfig
