package com.tisseria.iam.infra.secondary.notification

import com.tisseria.iam.domain.spi.CollaboratorInvitation
import com.tisseria.iam.domain.spi.CollaboratorInvitationPort
import org.springframework.stereotype.Component

@Component
class UnavailableCollaboratorInvitationAdapter : CollaboratorInvitationPort {
  override fun available(): Boolean = false
  override fun send(invitation: CollaboratorInvitation): Boolean = false
}