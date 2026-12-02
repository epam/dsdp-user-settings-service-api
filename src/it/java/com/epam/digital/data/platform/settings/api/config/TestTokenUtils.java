/*
 *  Copyright 2026 EPAM Systems.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package com.epam.digital.data.platform.settings.api.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.SecureRandom;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class TestTokenUtils {

  private static final String TRUSTED_CLIENT = "realm-admin";
  private static final String UNTRUSTED_CLIENT = "untrusted-client";
  private static final String PORTAL_CLIENT = "mygov-biz-portal";

  /**
   * Service-account token with the trusted issuer and client (realm-admin).
   * Passes the {@code @PreAuthorizeTrustedSystem} check.
   */
  public static String generateValidServiceAccountToken() throws JOSEException {
    JWTClaimsSet claims = baseBuilder(TRUSTED_CLIENT)
      .subject(UUID.randomUUID().toString())
      .build();
    return sign(claims);
  }

  /**
   * End-user token (no trusted client). Rejected by the trusted-system endpoint.
   */
  public static String generateUserToken() throws JOSEException {
    JWTClaimsSet claims = baseBuilder("user-subject")
      .subject(UUID.randomUUID().toString())
      .claim("realm_access", Map.of("roles", List.of("citizen")))
      .claim("roles", List.of("citizen"))
      .build();
    return sign(claims);
  }

  /**
   * Token with a wrong issuer. Rejected by the trusted-system endpoint.
   */
  public static String generateInvalidToken() throws JOSEException {
    JWTClaimsSet claims = baseBuilder(UNTRUSTED_CLIENT)
      .subject(UUID.randomUUID().toString())
      .build();
    return sign(claims);
  }

  /**
   * End-user token for an OFFICER. {@code subject} must equal the keycloak_id
   * of the target settings row so that {@code /me} resolves it.
   */
  public static String generateOfficerToken(String subject) throws JOSEException {
    return endUserToken(subject, List.of("officer"));
  }

  /**
   * End-user token for a CITIZEN
   * {@code subject} must equal the keycloak_id of the target settings row.
   */
  public static String generateCitizenToken(String subject) throws JOSEException {
    return endUserToken(subject, List.of("citizen"));
  }

  private static String endUserToken(String subject, List<String> roles) throws JOSEException {
    JWTClaimsSet claims = baseBuilder(PORTAL_CLIENT)
      .subject(subject)
      .claim("realm_access", Map.of("roles", roles))
      .claim("roles", roles)
      .claim("user", Map.of("pin", subject))
      .claim("loginType", "asanSign")
      .claim("certificate", Map.of(
        "structureData",
        Map.of(
          "voen", "1234567890",
          "hasStamp", true
        )
      ))
      .build();
    return sign(claims);
  }

  private static JWTClaimsSet.Builder baseBuilder(String client) {
    return new JWTClaimsSet.Builder()
      .issuer("https://gov")
      .audience("www.example.com")
      .expirationTime(new Date(System.currentTimeMillis() + 3600 * 1000))
      .notBeforeTime(new Date())
      .issueTime(new Date())
      .jwtID(UUID.randomUUID().toString())
      .claim("azp", client)
      .claim("client_id", client)
      .claim("preferred_username", "service-account-" + client);
  }

  private static String sign(JWTClaimsSet claims) throws JOSEException {
    byte[] secret = new byte[32];
    new SecureRandom().nextBytes(secret);
    JWSSigner signer = new MACSigner(secret);
    SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
    signedJWT.sign(signer);
    return signedJWT.serialize();
  }
}