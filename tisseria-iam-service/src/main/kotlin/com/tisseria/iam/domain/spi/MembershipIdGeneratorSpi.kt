package com.tisseria.iam.domain.spi

fun interface MembershipIdGeneratorSpi {
  fun next(): String
}
