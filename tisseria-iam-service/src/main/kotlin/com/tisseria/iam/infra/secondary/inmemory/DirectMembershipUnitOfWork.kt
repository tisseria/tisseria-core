package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi

class DirectMembershipUnitOfWork : MembershipUnitOfWorkSpi {
  override fun <T> write(action: () -> T): T = action()
}
