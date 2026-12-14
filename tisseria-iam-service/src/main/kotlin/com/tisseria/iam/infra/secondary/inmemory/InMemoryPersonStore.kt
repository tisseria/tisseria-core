package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.Person
import com.tisseria.iam.domain.spi.PersonRepositorySpi
import java.util.concurrent.ConcurrentHashMap

class InMemoryPersonStore : PersonRepositorySpi {
  private val byExternalId = ConcurrentHashMap<String, Person>()

  override fun findByExternalId(externalId: String): Person? = byExternalId[externalId.trim()]

  override fun save(person: Person) {
    val normalized = person.normalized()
    if (normalized.externalId.isEmpty()) return
    byExternalId[normalized.externalId] = normalized
  }

  fun clear() {
    byExternalId.clear()
  }
}
