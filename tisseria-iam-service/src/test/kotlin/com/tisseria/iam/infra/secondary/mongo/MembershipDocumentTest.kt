package com.tisseria.iam.infra.secondary.mongo

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import org.bson.Document
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class MembershipDocumentTest {
  @Test
  fun `a person document exposes each seat with the shared name`() {
    val document = andre()
    val seats = MembershipDocument.readAll(document)
    assertEquals(listOf("tisseria", "escalia"), seats.map { it.productId })
    val tisseria = MembershipDocument.seat(document, "tisseria", "local")
    assertEquals("6d032989-133e-4f03-852f-28cdc45e4145", tisseria?.membershipId)
    assertEquals("andre", tisseria?.username)
    assertEquals("André", tisseria?.firstName)
    assertEquals(setOf("OWNER", "TEST", "DEMO"), tisseria?.roles)
    assertNull(tisseria?.email)
    assertNull(tisseria?.phoneNumber)
    assertEquals("TNPM-T7A7-19Y", MembershipDocument.seat(document, "escalia", "TNPM-T7A7-19Y")?.tenantId)
  }

  @Test
  fun `saving one seat keeps the other and leaves email and phone out`() {
    val updated =
      Membership(
        membershipId = "6d032989-133e-4f03-852f-28cdc45e4145",
        productId = "tisseria",
        tenantId = "local",
        roles = setOf("OWNER"),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.GRANTED,
        externalId = "2cad35d8-8081-70af-b28d-d4c49df55c3e",
        username = "andre",
        firstName = "André",
        lastName = "Martin",
        email = "andre@gmail.com",
        phoneNumber = "+14381111111",
        createdAt = Instant.parse("2026-12-11T09:36:16.483Z"),
      )
    val stored = MembershipDocument.write(andre(), updated)
    assertNull(stored.getString("email"))
    assertNull(stored.getString("phoneNumber"))
    assertEquals("Martin", stored.getString("lastName"))
    val seats = MembershipDocument.readAll(stored)
    assertEquals(2, seats.size)
    assertEquals(setOf("OWNER"), seats.first { it.productId == "tisseria" }.roles)
    assertEquals("escalia", seats.first { it.membershipId == "M023-PRZ8-1MW" }.productId)
  }

  private fun andre(): Document =
    Document.parse(
      """
      {
        "externalId": "2cad35d8-8081-70af-b28d-d4c49df55c3e",
        "username": "andre",
        "firstName": "André",
        "lastName": "Dupont",
        "seats": [
          {
            "membershipId": "6d032989-133e-4f03-852f-28cdc45e4145",
            "productId": "tisseria",
            "tenantId": "local",
            "roles": ["OWNER", "TEST", "DEMO"],
            "state": "ACTIVE",
            "origin": "GRANTED"
          },
          {
            "membershipId": "M023-PRZ8-1MW",
            "productId": "escalia",
            "tenantId": "TNPM-T7A7-19Y",
            "roles": ["OWNER"],
            "state": "ACTIVE",
            "origin": "GRANTED"
          }
        ]
      }
      """.trimIndent(),
    )
}
