package com.tisseria.iam.infra.config

import jakarta.validation.constraints.NotBlank
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

/**
 * Issuer = User Pool. `human-clients` = N app clients humains → `productCode` (product-registration).
 */
@Validated
@ConfigurationProperties("tisseria.iam.cognito")
data class CognitoProperties(
  @field:NotBlank val issuerUri: String,
  /** User pool ID (ex. ca-central-1_xxxxx) pour AdminInitiateAuth. */
  val userPoolId: String = "",
  /** Région AWS du pool (credentials SDK). */
  val region: String = "ca-central-1",
  /** Clé : Cognito app client ID humain ; valeur : productCode (ex. tisseria). */
  val humanClients: Map<String, String> = emptyMap(),
  /** Clé : client ID humain ; valeur : client secret (hors dépôt en prod). */
  val humanClientSecrets: Map<String, String> = emptyMap(),
  /** Client machine → productCode. */
  val machineClients: Map<String, String> = emptyMap(),
  /** Client ID machine → secret (hors dépôt). */
  val machineClientSecrets: Map<String, String> = emptyMap(),
  /** Scope OAuth client_credentials par client machine (clé = client id). */
  val machineClientScopes: Map<String, String> = emptyMap(),
  /** Scope par défaut si non précisé (Resource Server Cognito). */
  val defaultMachineScope: String = "tisseria-iam/authentication",
  /** Endpoint token Cognito (domaine user pool). */
  val oauthTokenUri: String = "",
)