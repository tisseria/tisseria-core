package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.ClientSession

internal object MongoMembershipSession {
  private val current = ThreadLocal<ClientSession>()

  fun set(session: ClientSession) {
    current.set(session)
  }

  fun get(): ClientSession? = current.get()

  fun clear() {
    current.remove()
  }
}
