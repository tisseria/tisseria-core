package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi

class MongoMembershipUnitOfWork(
  private val client: MongoClient,
) : MembershipUnitOfWorkSpi {
  override fun <T> write(action: () -> T): T {
    client.startSession().use { session ->
      session.startTransaction()
      MongoMembershipSession.set(session)
      try {
        val value = action()
        session.commitTransaction()
        return value
      } catch (ex: Exception) {
        session.abortTransaction()
        throw ex
      } finally {
        MongoMembershipSession.clear()
      }
    }
  }
}
