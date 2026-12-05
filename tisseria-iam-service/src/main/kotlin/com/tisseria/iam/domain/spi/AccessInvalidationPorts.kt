package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.AccessContextInvalidated

interface MembershipUnitOfWorkSpi {
  fun <T> write(action: () -> T): T
}

interface AccessInvalidationOutboxSpi {
  fun append(event: AccessContextInvalidated)
}

fun interface InvalidationIdGeneratorSpi {
  fun next(): String
}
