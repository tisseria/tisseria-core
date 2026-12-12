package com.tisseria.gateway.infra.access

import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

@Component
class AccessContextCache(
  private val clock: Clock = Clock.systemUTC(),
) {
  private val bySubject = ConcurrentHashMap<String, Entry>()
  private val subjectKeyByMembership = ConcurrentHashMap<String, String>()

  fun find(productId: String, tenantId: String, subject: String): String? {
    val key = subjectKey(productId, tenantId, subject)
    val entry = bySubject[key] ?: return null
    if (!clock.instant().isBefore(entry.validUntil)) {
      remove(entry)
      return null
    }
    return entry.json
  }

  fun put(
    productId: String,
    tenantId: String,
    subject: String,
    membershipId: String,
    validUntil: Instant,
    json: String,
  ) {
    val entry =
      Entry(
        productId = productId.trim().lowercase(),
        tenantId = tenantId.trim(),
        subject = subject.trim(),
        membershipId = membershipId.trim(),
        validUntil = validUntil,
        json = json,
      )
    if (entry.productId.isEmpty() || entry.tenantId.isEmpty() || entry.subject.isEmpty() || entry.membershipId.isEmpty()) {
      return
    }
    val key = subjectKey(entry.productId, entry.tenantId, entry.subject)
    bySubject[key] = entry
    subjectKeyByMembership[membershipKey(entry.productId, entry.tenantId, entry.membershipId)] = key
  }

  fun clear() {
    bySubject.clear()
    subjectKeyByMembership.clear()
  }

  fun invalidate(productId: String, tenantId: String, membershipId: String) {
    val key = subjectKeyByMembership.remove(membershipKey(productId, tenantId, membershipId)) ?: return
    bySubject.remove(key)
  }

  private fun remove(entry: Entry) {
    val key = subjectKey(entry.productId, entry.tenantId, entry.subject)
    bySubject.remove(key)
    subjectKeyByMembership.remove(membershipKey(entry.productId, entry.tenantId, entry.membershipId))
  }

  private fun subjectKey(productId: String, tenantId: String, subject: String): String =
    "${productId.trim().lowercase()}|${tenantId.trim()}|${subject.trim()}"

  private fun membershipKey(productId: String, tenantId: String, membershipId: String): String =
    "${productId.trim().lowercase()}|${tenantId.trim()}|${membershipId.trim()}"

  private data class Entry(
    val productId: String,
    val tenantId: String,
    val subject: String,
    val membershipId: String,
    val validUntil: Instant,
    val json: String,
  )
}
