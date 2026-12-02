/*
 * Copyright 2022 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.settings.api.audit;

import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

import com.epam.digital.data.platform.settings.api.audit.dto.ActivateChannelAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.DeactivateChannelAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.DeliveryAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.OtpRequestAuditDto;
import com.epam.digital.data.platform.settings.model.dto.ActivateChannelInputDto;
import com.epam.digital.data.platform.settings.model.dto.Channel;
import com.epam.digital.data.platform.settings.model.dto.SettingsDeactivateChannelInputDto;
import com.epam.digital.data.platform.starter.audit.model.AuditEvent;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SettingsAuditFacadeTest {

  private static final String EMAIL_ADDRESS = "email@email.com";
  private static final String USER_ID = "user-123";
  private static final String OTP_ID = "user-123/email";
  private static final Instant FIXED_NOW = Instant.parse("2026-04-23T10:00:00Z");

  private SettingsAuditFacade auditFacade;

  @Mock
  private AuditService auditService;
  @Mock
  private JwtSecurityContextUtils jwtSecurityContextUtils;
  private final Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
  @Captor
  private ArgumentCaptor<AuditEvent> eventCaptor;

  @BeforeEach
  void setUp() {
    auditFacade = new SettingsAuditFacade(auditService, "appName", clock,  jwtSecurityContextUtils);
    lenient().when(auditService.createContext(any(), any(), any(), any(), any(), any())).thenReturn(
        new HashMap<>());
  }

  @Test
  void shouldSendActivationAuditOnSuccess() {
    var input = new ActivateChannelInputDto();
    input.setAddress(EMAIL_ADDRESS);
    input.setVerificationCode("123456");

    auditFacade.sendActivationAuditOnSuccess(Channel.EMAIL);
    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var actual = (ActivateChannelAuditDto) event.getContext().get("activation");

    assertThat(actual.getChannel()).isEqualTo(Channel.EMAIL.getValue());
  }

  @Test
  void shouldSendActivationAuditOnFailure() {
    var input = new ActivateChannelInputDto();
    input.setAddress(EMAIL_ADDRESS);
    input.setVerificationCode("123456");

    auditFacade.sendActivationAuditOnFailure(Channel.EMAIL,  "message");
    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var context = event.getContext();
    var activation = (ActivateChannelAuditDto) context.get("activation");
    var delivery = (DeliveryAuditDto) context.get("delivery");

    assertThat(activation.getChannel()).isEqualTo(Channel.EMAIL.getValue());
    assertThat(delivery.getFailureReason()).isEqualTo("message");
    assertThat(delivery.getStatus()).isEqualTo(Status.FAILURE.name());
  }

  @Test
  void shouldSendDeactivationAuditOnSuccess() {
    var input = new SettingsDeactivateChannelInputDto();
    input.setDeactivationReason("deactivation reason");
    input.setAddress(EMAIL_ADDRESS);

    auditFacade.sendDeactivationAuditOnSuccess(Channel.EMAIL, input);
    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var context = event.getContext();
    var deactivation = (DeactivateChannelAuditDto) context.get("deactivation");
    var delivery = (DeliveryAuditDto) context.get("delivery");

    assertThat(deactivation.getChannel()).isEqualTo(Channel.EMAIL.getValue());
    assertThat(deactivation.getDeactivationReason()).isEqualTo("deactivation reason");
    assertThat(delivery.getStatus()).isEqualTo(Status.SUCCESS.name());
  }

  @Test
  void shouldSendDeactivationAuditOnFailure() {
    var input = new SettingsDeactivateChannelInputDto();
    input.setDeactivationReason("deactivation reason");

    auditFacade.sendDeactivationAuditOnFailure(Channel.EMAIL, input, "message");
    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var context = event.getContext();
    var deactivation = (DeactivateChannelAuditDto) context.get("deactivation");
    var delivery = (DeliveryAuditDto) context.get("delivery");

    assertThat(deactivation.getChannel()).isEqualTo(Channel.EMAIL.getValue());
    assertThat(deactivation.getDeactivationReason()).isEqualTo("deactivation reason");
    assertThat(delivery.getStatus()).isEqualTo(Status.FAILURE.name());
    assertThat(delivery.getFailureReason()).isEqualTo("message");
  }

  @Test
  void shouldSendOtpRequestAuditOnSuccess() {
    auditFacade.sendOtpRequestAuditOnSuccess(USER_ID, OTP_ID);

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var context = event.getContext();
    var otpRequest = (OtpRequestAuditDto) context.get("otpRequest");

    assertThat(otpRequest).isNotNull();
    assertThat(otpRequest.getOtpId()).isEqualTo(OTP_ID);
    assertThat(otpRequest.getTimestamp()).isEqualTo(FIXED_NOW);
    assertThat(context).doesNotContainKey("failureReason");
  }

  @Test
  void shouldSendOtpRequestAuditOnFailure() {
    auditFacade.sendOtpRequestAuditOnFailure(USER_ID, OTP_ID, "Rate limit exceeded");

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    var context = event.getContext();
    var otpRequest = (OtpRequestAuditDto) context.get("otpRequest");

    assertThat(otpRequest).isNotNull();
    assertThat(otpRequest.getOtpId()).isEqualTo(OTP_ID);
    assertThat(otpRequest.getTimestamp()).isEqualTo(FIXED_NOW);
    assertThat(context.get("failureReason")).isEqualTo("Rate limit exceeded");
  }

  @Test
  void rateLimitExceededReasonIsExposedAsConstant() {
    assertThat(SettingsAuditFacade.rateLimitExceededReason()).isEqualTo("Rate limit exceeded");
  }

  @Test
  void shouldIncludeChannelTypeInDeactivationAudit() {
    var input = new SettingsDeactivateChannelInputDto();
    input.setDeactivationReason("deactivation reason");
    input.setAddress(EMAIL_ADDRESS);

    auditFacade.sendDeactivationAuditOnSuccess(Channel.EMAIL, input);
    verify(auditService).sendAudit(eventCaptor.capture());
    var context = eventCaptor.getValue().getContext();

    assertThat(context.get("channelType")).isEqualTo(Channel.EMAIL.getValue());
  }

  @Test
  void shouldSendOtpRateLimitExceededAudit() {
    auditFacade.sendOtpRateLimitExceededAudit(Channel.EMAIL);

    verify(auditService).sendAudit(eventCaptor.capture());
    var context = eventCaptor.getValue().getContext();

    assertThat(context.get("channelType")).isEqualTo(Channel.EMAIL.getValue());
  }

  @Test
  void shouldIncludeUserNameInActivationAuditWhenJwtContextHasUserData() {
    lenient().when(jwtSecurityContextUtils.getKeycloakUserId())
        .thenReturn(java.util.Optional.of("keycloak-123"));
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.of("john.doe"));

    auditFacade.sendActivationAuditOnSuccess(Channel.EMAIL);

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    assertThat(event.getUserInfo()).isNotNull();
    assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo("keycloak-123");
    assertThat(event.getUserInfo().getUserName()).isEqualTo("john.doe");
  }

  @Test
  void shouldIncludeUserNameInDeactivationAuditWhenJwtContextHasUserData() {
    lenient().when(jwtSecurityContextUtils.getKeycloakUserId())
        .thenReturn(java.util.Optional.of("keycloak-456"));
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.of("jane.smith"));

    var input = new SettingsDeactivateChannelInputDto();
    input.setDeactivationReason("deactivation reason");
    input.setAddress(EMAIL_ADDRESS);

    auditFacade.sendDeactivationAuditOnSuccess(Channel.EMAIL, input);

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    assertThat(event.getUserInfo()).isNotNull();
    assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo("keycloak-456");
    assertThat(event.getUserInfo().getUserName()).isEqualTo("jane.smith");
  }

  @Test
  void shouldIncludeUserNameInRateLimitAuditWhenJwtContextHasUserData() {
    lenient().when(jwtSecurityContextUtils.getKeycloakUserId())
        .thenReturn(java.util.Optional.of("keycloak-789"));
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.of("bob.jones"));

    auditFacade.sendOtpRateLimitExceededAudit(Channel.EMAIL);

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    assertThat(event.getUserInfo()).isNotNull();
    assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo("keycloak-789");
    assertThat(event.getUserInfo().getUserName()).isEqualTo("bob.jones");
  }

  @Test
  void shouldNotIncludeUserInfoWhenJwtContextHasNoUserData() {
    lenient().when(jwtSecurityContextUtils.getKeycloakUserId())
        .thenReturn(java.util.Optional.empty());
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.empty());

    auditFacade.sendActivationAuditOnSuccess(Channel.EMAIL);

    verify(auditService).sendAudit(eventCaptor.capture());
    assertThat(eventCaptor.getValue().getUserInfo()).isNull();
  }

  @Test
  void shouldIncludeUserNameInOtpRequestAuditWhenJwtContextHasUserData() {
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.of("alice.brown"));

    auditFacade.sendOtpRequestAuditOnSuccess(USER_ID, OTP_ID);

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    assertThat(event.getUserInfo()).isNotNull();
    assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo(USER_ID);
    assertThat(event.getUserInfo().getUserName()).isEqualTo("alice.brown");
  }

  @Test
  void shouldIncludeUserNameInOtpRequestFailureAudit() {
    lenient().when(jwtSecurityContextUtils.getUserName())
        .thenReturn(java.util.Optional.of("charlie.davis"));

    auditFacade.sendOtpRequestAuditOnFailure(USER_ID, OTP_ID, "Rate limit exceeded");

    verify(auditService).sendAudit(eventCaptor.capture());
    var event = eventCaptor.getValue();
    assertThat(event.getUserInfo()).isNotNull();
    assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo(USER_ID);
    assertThat(event.getUserInfo().getUserName()).isEqualTo("charlie.davis");
  }
}
