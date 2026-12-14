package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.Person

interface PersonRepositorySpi {
  fun findByExternalId(externalId: String): Person?

  fun save(person: Person)
}
