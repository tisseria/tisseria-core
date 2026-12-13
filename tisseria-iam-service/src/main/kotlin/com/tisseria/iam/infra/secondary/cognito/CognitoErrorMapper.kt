package com.tisseria.iam.infra.secondary.cognito

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import software.amazon.awssdk.services.cognitoidentityprovider.model.AliasExistsException
import software.amazon.awssdk.services.cognitoidentityprovider.model.CodeMismatchException
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException
import software.amazon.awssdk.services.cognitoidentityprovider.model.ExpiredCodeException
import software.amazon.awssdk.services.cognitoidentityprovider.model.InternalErrorException
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidPasswordException
import software.amazon.awssdk.services.cognitoidentityprovider.model.LimitExceededException
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException
import software.amazon.awssdk.services.cognitoidentityprovider.model.PasswordResetRequiredException
import software.amazon.awssdk.services.cognitoidentityprovider.model.TooManyRequestsException
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotConfirmedException
import software.amazon.awssdk.services.cognitoidentityprovider.model.UsernameExistsException
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException

enum class CognitoOperation {
  LOGIN,
  CHALLENGE,
  FORGOT,
  CONFIRM,
  MFA,
  EMAIL,
  REVOKE,
  PROVISION,
  REFRESH,
}

object CognitoErrorMapper {
  fun toIamException(ex: CognitoIdentityProviderException, operation: CognitoOperation): IamException {
    if (ex is InvalidParameterException && ex.message?.contains("Auth flow not enabled", ignoreCase = true) == true) {
      return AuthenticationFailures.exception(IamErrorCode.AUTH_FLOW_NOT_ENABLED)
    }
    if (operation == CognitoOperation.PROVISION && (ex is UsernameExistsException || ex is AliasExistsException)) {
      return IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Username or email is already registered")
    }
    val code =
      when (ex) {
        is NotAuthorizedException ->
          if (operation == CognitoOperation.LOGIN || operation == CognitoOperation.REFRESH) {
            IamErrorCode.INVALID_CREDENTIALS
          } else {
            IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED
          }
        is UserNotFoundException ->
          if (operation == CognitoOperation.LOGIN || operation == CognitoOperation.REFRESH) {
            IamErrorCode.INVALID_CREDENTIALS
          } else {
            IamErrorCode.INVALID_CODE
          }
        is CodeMismatchException, is InvalidPasswordException -> IamErrorCode.INVALID_CODE
        is ExpiredCodeException -> IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED
        is PasswordResetRequiredException -> IamErrorCode.PASSWORD_RESET_REQUIRED
        is UserNotConfirmedException -> IamErrorCode.INVALID_CREDENTIALS
        is TooManyRequestsException, is LimitExceededException -> IamErrorCode.TOO_MANY_REQUESTS
        is InternalErrorException -> IamErrorCode.IDENTITY_PROVIDER_ERROR
        else -> IamErrorCode.IDENTITY_PROVIDER_ERROR
      }
    return AuthenticationFailures.exception(code)
  }
}
