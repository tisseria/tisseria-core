package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.AccountSecurityApi
import com.tisseria.iam.domain.api.AuthenticationContextApi
import com.tisseria.iam.domain.api.HumanPasswordLoginApi
import com.tisseria.iam.domain.api.MfaEnrollmentApi
import com.tisseria.iam.domain.api.PasswordRecoveryApi
import com.tisseria.iam.domain.api.SessionLifecycleApi
import com.tisseria.iam.generated.api.AuthenticationApiDelegate
import com.tisseria.iam.generated.model.AuthenticatedUserResponse
import com.tisseria.iam.generated.model.ChallengeRespondRequest
import com.tisseria.iam.generated.model.HumanLoginRequest
import com.tisseria.iam.generated.model.HumanLoginResponse
import com.tisseria.iam.generated.model.PasswordConfirmRequest
import com.tisseria.iam.generated.model.PasswordForgotRequest
import com.tisseria.iam.generated.model.PasswordResetAcceptedResponse
import com.tisseria.iam.generated.model.RefreshTokenRequest
import com.tisseria.iam.generated.model.RefreshTokenResponse
import com.tisseria.iam.generated.model.TotpEnrollmentResponse
import com.tisseria.iam.generated.model.TotpVerifyRequest
import com.tisseria.iam.infra.converter.AuthenticatedUserOpenApiConverter
import com.tisseria.iam.infra.converter.HumanLoginOpenApiConverter
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class AuthApiDelegateAdapter(
  private val authenticationContextApi: AuthenticationContextApi,
  private val humanPasswordLoginApi: HumanPasswordLoginApi,
  private val passwordRecoveryApi: PasswordRecoveryApi,
  private val mfaEnrollmentApi: MfaEnrollmentApi,
  private val accountSecurityApi: AccountSecurityApi,
  private val sessionLifecycleApi: SessionLifecycleApi,
  private val openApiConverter: AuthenticatedUserOpenApiConverter,
  private val humanLoginOpenApiConverter: HumanLoginOpenApiConverter,
) : AuthenticationApiDelegate {

  override fun postAuthLogin(humanLoginRequest: HumanLoginRequest): ResponseEntity<HumanLoginResponse> {
    val outcome =
      humanPasswordLoginApi.login(
        username = humanLoginRequest.username,
        password = humanLoginRequest.password,
        productCode = humanLoginRequest.productCode,
      )
    return ResponseEntity.ok(humanLoginOpenApiConverter.convert(outcome))
  }

  override fun postAuthLoginChallengeRespond(
    challengeId: String,
    challengeRespondRequest: ChallengeRespondRequest,
  ): ResponseEntity<HumanLoginResponse> {
    val outcome =
      humanPasswordLoginApi.respondToChallenge(
        challengeId = challengeId,
        productCode = challengeRespondRequest.productCode,
        response = humanLoginOpenApiConverter.toChallengeResponse(challengeRespondRequest),
      )
    return ResponseEntity.ok(humanLoginOpenApiConverter.convert(outcome))
  }

  override fun postAuthRefresh(refreshTokenRequest: RefreshTokenRequest): ResponseEntity<RefreshTokenResponse> {
    val tokens =
      sessionLifecycleApi.refresh(
        productCode = refreshTokenRequest.productCode,
        username = refreshTokenRequest.username,
        refreshToken = refreshTokenRequest.refreshToken,
      )
    return ResponseEntity.ok(humanLoginOpenApiConverter.convertRefresh(tokens))
  }

  override fun postAuthLogout(): ResponseEntity<Unit> {
    sessionLifecycleApi.logout(currentJwt().token.toUserTokenClaims())
    return ResponseEntity.noContent().build()
  }

  override fun postAuthPasswordForgot(
    passwordForgotRequest: PasswordForgotRequest,
  ): ResponseEntity<PasswordResetAcceptedResponse> {
    passwordRecoveryApi.requestReset(passwordForgotRequest.username, passwordForgotRequest.productCode)
    return ResponseEntity.ok(humanLoginOpenApiConverter.accepted())
  }

  override fun postAuthPasswordConfirm(
    passwordConfirmRequest: PasswordConfirmRequest,
  ): ResponseEntity<PasswordResetAcceptedResponse> {
    passwordRecoveryApi.confirmReset(
      username = passwordConfirmRequest.username,
      productCode = passwordConfirmRequest.productCode,
      code = passwordConfirmRequest.code,
      newPassword = passwordConfirmRequest.newPassword,
    )
    return ResponseEntity.ok(humanLoginOpenApiConverter.accepted())
  }

  override fun postAuthMfaTotpEnroll(): ResponseEntity<TotpEnrollmentResponse> {
    val enrollment = mfaEnrollmentApi.beginTotp(currentAccessToken())
    return ResponseEntity.ok(TotpEnrollmentResponse(secretCode = enrollment.secretCode))
  }

  override fun postAuthMfaTotpVerify(totpVerifyRequest: TotpVerifyRequest): ResponseEntity<Unit> {
    mfaEnrollmentApi.confirmTotp(currentAccessToken(), totpVerifyRequest.code)
    return ResponseEntity.noContent().build()
  }

  override fun postAuthSecurityCompromise(): ResponseEntity<Unit> {
    val authentication = currentJwt()
    val claims = authentication.token.toUserTokenClaims()
    val keys =
      listOfNotNull(claims.username, claims.email, claims.preferredUsername, claims.subject)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toSet()
    accountSecurityApi.markCompromised(keys)
    return ResponseEntity.noContent().build()
  }

  override fun getAuthMe(xTisseriaTenantId: String?): ResponseEntity<AuthenticatedUserResponse> {
    val user = authenticationContextApi.resolveFromTokenClaims(
      currentJwt().token.toUserTokenClaims(),
      xTisseriaTenantId,
    )
    return ResponseEntity.ok(openApiConverter.convert(user))
  }

  private fun currentAccessToken(): String = currentJwt().token.tokenValue

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    return authentication
  }
}
