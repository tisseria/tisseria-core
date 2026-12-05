package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.HumanLoginOutcome
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import com.tisseria.iam.generated.model.AuthChallenge
import com.tisseria.iam.generated.model.AuthChallengeParameters
import com.tisseria.iam.generated.model.ChallengeRespondRequest
import com.tisseria.iam.generated.model.HumanLoginResponse
import com.tisseria.iam.generated.model.M2mTokenResponse
import com.tisseria.iam.generated.model.PasswordResetAcceptedResponse
import com.tisseria.iam.generated.model.RefreshTokenResponse
import org.springframework.stereotype.Component

@Component
class HumanLoginOpenApiConverter {

  fun convert(outcome: HumanLoginOutcome): HumanLoginResponse =
    when (outcome) {
      is HumanLoginOutcome.Authenticated ->
        HumanLoginResponse(
          status = HumanLoginResponse.Status.AUTHENTICATED,
          accessToken = outcome.tokens.accessToken,
          tokenType = outcome.tokens.tokenType,
          expiresIn = outcome.tokens.expiresInSeconds,
          refreshToken = outcome.tokens.refreshToken,
          challenge = null,
        )
      is HumanLoginOutcome.ChallengeRequired ->
        HumanLoginResponse(
          status = HumanLoginResponse.Status.CHALLENGE_REQUIRED,
          accessToken = null,
          tokenType = null,
          expiresIn = null,
          refreshToken = null,
          challenge =
            AuthChallenge(
              id = outcome.challenge.id,
              type = outcome.challenge.type.name,
              reason = outcome.challenge.reason,
              parameters =
                AuthChallengeParameters(
                  destination = outcome.challenge.parameters.destination,
                  secretCode = outcome.challenge.parameters.secretCode,
                ),
            ),
        )
    }

  fun convertAuthenticated(tokens: HumanLoginTokens): HumanLoginResponse =
    HumanLoginResponse(
      status = HumanLoginResponse.Status.AUTHENTICATED,
      accessToken = tokens.accessToken,
      tokenType = tokens.tokenType,
      expiresIn = tokens.expiresInSeconds,
      refreshToken = tokens.refreshToken,
      challenge = null,
    )

  fun convertRefresh(tokens: HumanLoginTokens): RefreshTokenResponse =
    RefreshTokenResponse(
      accessToken = tokens.accessToken,
      tokenType = tokens.tokenType,
      expiresIn = tokens.expiresInSeconds,
      refreshToken = tokens.refreshToken,
    )

  fun convertM2mToken(tokens: HumanLoginTokens): M2mTokenResponse =
    M2mTokenResponse(
      accessToken = tokens.accessToken,
      tokenType = tokens.tokenType,
      expiresIn = tokens.expiresInSeconds,
    )

  fun accepted(): PasswordResetAcceptedResponse =
    PasswordResetAcceptedResponse(status = PasswordResetAcceptedResponse.Status.ACCEPTED)

  fun toChallengeResponse(request: ChallengeRespondRequest): ChallengeResponse =
    AuthenticationRequestValidator.parseChallengeResponse(
      newPassword = request.newPassword,
      code = request.code,
      method = request.method,
    )
}