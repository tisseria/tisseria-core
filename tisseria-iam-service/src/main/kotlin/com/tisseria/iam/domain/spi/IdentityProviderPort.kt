package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.model.HumanAuthAttributes
import com.tisseria.iam.domain.spi.model.PasswordResetDispatch
import com.tisseria.iam.domain.spi.model.ProviderOutcome
import com.tisseria.iam.domain.spi.model.SoftwareTokenAssociation

interface IdentityProviderPort {
  fun authenticate(client: HumanLoginClientConfig, username: String, password: String): ProviderOutcome

  fun respond(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
    response: ChallengeResponse,
  ): ProviderOutcome

  fun associateSoftwareToken(client: HumanLoginClientConfig, session: ChallengeSession): SoftwareTokenAssociation

  fun verifySoftwareToken(client: HumanLoginClientConfig, session: ChallengeSession, code: String): String

  fun completeSoftwareTokenSetup(client: HumanLoginClientConfig, session: ChallengeSession): ProviderOutcome

  fun beginTotpEnrollment(accessToken: String): SoftwareTokenAssociation

  fun confirmTotpEnrollment(accessToken: String, code: String)

  fun requestPasswordReset(client: HumanLoginClientConfig, username: String): PasswordResetDispatch

  fun confirmPasswordReset(client: HumanLoginClientConfig, username: String, code: String, newPassword: String)

  fun setPermanentPassword(client: HumanLoginClientConfig, username: String, password: String)

  fun revokeSessions(userPoolId: String, username: String)

  fun provisionPermanentUser(client: HumanLoginClientConfig, username: String, password: String, email: String)

  fun provisionTemporaryUser(client: HumanLoginClientConfig, username: String, password: String, email: String)

  /** Retire une identité créée dans le même appel quand la persistance a échoué. */
  fun deleteProvisionedUser(client: HumanLoginClientConfig, username: String) = Unit

  /** Crée l'identité humaine et retourne le subject fournisseur (`sub`), distinct du userId IAM. */
  fun openHumanIdentity(client: HumanLoginClientConfig, username: String, password: String, email: String): String

  /** Résout le subject Cognito d'un utilisateur existant, ou null si inconnu. */
  fun resolveHumanSubject(client: HumanLoginClientConfig, loginUsername: String): String?

  /** Attributs d'authentification Cognito (lecture admin), ou null si l'utilisateur est inconnu. */
  fun humanAuthAttributes(client: HumanLoginClientConfig, loginUsername: String): HumanAuthAttributes? = null

  /** E-mail et téléphone Cognito lus par `sub`. Null si la personne est inconnue. N'écrit rien. */
  fun humanContactBySubject(client: HumanLoginClientConfig, subject: String): HumanAuthAttributes? = null

  /** Envoie le code de vérification de l'attribut e-mail avec le jeton d'accès déjà obtenu. */
  fun sendEmailAttributeCode(accessToken: String) = Unit

  /** Confirme le code reçu et marque l'e-mail vérifié. */
  fun confirmEmailAttribute(accessToken: String, code: String) = Unit

  /** Échange un refresh token Cognito. Ne conserve pas le jeton. */
  fun refresh(client: HumanLoginClientConfig, username: String, refreshToken: String): HumanLoginTokens
}
