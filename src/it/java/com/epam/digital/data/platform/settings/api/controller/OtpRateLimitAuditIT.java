/*
 * Copyright 2026 EPAM Systems.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.epam.digital.data.platform.settings.api.controller;

import static com.epam.digital.data.platform.settings.api.utils.Header.X_ACCESS_TOKEN;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.epam.digital.data.platform.settings.api.UserSettingsServiceApiApplication;
import com.epam.digital.data.platform.settings.api.audit.SettingsAuditFacade;
import com.epam.digital.data.platform.settings.api.audit.dto.OtpRequestAuditDto;
import com.epam.digital.data.platform.settings.api.config.TestTokenUtils;
import com.epam.digital.data.platform.settings.api.service.ChannelVerificationService;
import com.nimbusds.jose.JOSEException;
import com.epam.digital.data.platform.settings.model.dto.ActivateChannelInputDto;
import com.epam.digital.data.platform.settings.model.dto.Channel;
import com.epam.digital.data.platform.starter.audit.model.AuditEvent;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder;
import io.zonky.test.db.AutoConfigureEmbeddedDatabase;
import java.io.IOException;
import java.util.function.Supplier;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@AutoConfigureEmbeddedDatabase(provider = AutoConfigureEmbeddedDatabase.DatabaseProvider.EMBEDDED)
@SpringBootTest(
    webEnvironment = WebEnvironment.RANDOM_PORT,
    classes = UserSettingsServiceApiApplication.class)
@EmbeddedKafka(
    partitions = 1,
    bootstrapServersProperty = "data-platform.kafka.bootstrap")
class OtpRateLimitAuditIT {

  private static final String ACTIVATE_URL = "/api/settings/me/channels/email/activate";
  private static final String OFFICER_USER_ID = "496fd2fd-3497-4391-9ead-41410522d06f";
  private static final String EXPECTED_OTP_ID = OFFICER_USER_ID + "/" + Channel.EMAIL.getValue();

  private static String TOKEN_OFFICER;

  @Autowired
  MockMvc mockMvc;
  @Autowired
  JsonMapper jsonMapper;

  @MockitoBean
  ChannelVerificationService channelVerificationService;

  @MockitoBean
  ProxyManager<String> proxyManager;

  @SuppressWarnings("unchecked")
  private final RemoteBucketBuilder<String> remoteBucketBuilder =
      (RemoteBucketBuilder<String>) Mockito.mock(RemoteBucketBuilder.class);
  private final BucketProxy bucket = Mockito.mock(BucketProxy.class);

  @MockitoSpyBean
  SettingsAuditFacade settingsAuditFacade;

  @MockitoBean
  AuditService auditService;

  @BeforeAll
  static void init() throws JOSEException {
    TOKEN_OFFICER = TestTokenUtils.generateOfficerToken(OFFICER_USER_ID);
  }

  @BeforeEach
  void setUp() {
    when(proxyManager.builder()).thenReturn(remoteBucketBuilder);
    when(remoteBucketBuilder.build(any(String.class), any(Supplier.class))).thenReturn(bucket);

    when(channelVerificationService.verify(any(Channel.class), anyString(), anyString(),
        anyString())).thenReturn(true);

    when(auditService.createContext(any(), any(), any(), any(), any(), any()))
        .thenAnswer(invocation -> new java.util.HashMap<>());
  }

  @Test
  void shouldReturn200AndEmitSuccessAuditWhenRateLimitNotExceeded() throws Exception {
    when(bucket.tryConsume(1)).thenReturn(true);

    mockMvc
        .perform(post(ACTIVATE_URL)
            .header(X_ACCESS_TOKEN.getHeaderName(), TOKEN_OFFICER)
            .contentType(MediaType.APPLICATION_JSON)
            .content(activateBody()))
        .andExpect(status().isOk());

    verify(settingsAuditFacade).sendOtpRequestAuditOnSuccess(OFFICER_USER_ID, EXPECTED_OTP_ID);
    verify(settingsAuditFacade, never()).sendOtpRequestAuditOnFailure(any(), any(), any());

    var eventCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, atLeast(1)).sendAudit(eventCaptor.capture());
    var otpEvent = eventCaptor.getAllValues().stream()
        .filter(e -> e.getContext().containsKey("otpRequest"))
        .findFirst().orElseThrow();
    var payload = (OtpRequestAuditDto) otpEvent.getContext().get("otpRequest");
    Assertions.assertThat(payload).isNotNull();
    Assertions.assertThat(otpEvent.getUserInfo().getUserKeycloakId()).isEqualTo(OFFICER_USER_ID);
    Assertions.assertThat(payload.getOtpId()).isEqualTo(EXPECTED_OTP_ID);
    Assertions.assertThat(payload.getTimestamp()).isNotNull();
    Assertions.assertThat(otpEvent.getContext())
        .doesNotContainKey("failureReason");
  }

  @Test
  void shouldReturn429AndEmitFailureAuditWhenRateLimitExceeded() throws Exception {
    when(bucket.tryConsume(1)).thenReturn(false);

    mockMvc
        .perform(post(ACTIVATE_URL)
            .header(X_ACCESS_TOKEN.getHeaderName(), TOKEN_OFFICER)
            .contentType(MediaType.APPLICATION_JSON)
            .content(activateBody()))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code", is("RATE_LIMIT_EXCEEDED")));

    verify(settingsAuditFacade).sendOtpRequestAuditOnFailure(
        eq(OFFICER_USER_ID), eq(EXPECTED_OTP_ID),
        eq(SettingsAuditFacade.rateLimitExceededReason()));
    verify(settingsAuditFacade, never()).sendOtpRequestAuditOnSuccess(any(), any());

    var eventCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService).sendAudit(eventCaptor.capture());
    var context = eventCaptor.getValue().getContext();
    var payload = (OtpRequestAuditDto) context.get("otpRequest");
    Assertions.assertThat(eventCaptor.getValue().getUserInfo().getUserKeycloakId()).isEqualTo(OFFICER_USER_ID);
    Assertions.assertThat(payload.getOtpId()).isEqualTo(EXPECTED_OTP_ID);
    Assertions.assertThat(payload.getTimestamp()).isNotNull();
    Assertions.assertThat(context).containsEntry("failureReason",
        SettingsAuditFacade.rateLimitExceededReason());

    verify(channelVerificationService, never()).verify(any(), any(), any(), any());
  }

  @Test
  void shouldEmitOneAuditPerRequestDuringBurst() throws Exception {
    when(bucket.tryConsume(1)).thenReturn(true, true, false);

    for (int i = 0; i < 2; i++) {
      mockMvc
          .perform(post(ACTIVATE_URL)
              .header(X_ACCESS_TOKEN.getHeaderName(), TOKEN_OFFICER)
              .contentType(MediaType.APPLICATION_JSON)
              .content(activateBody()))
          .andExpect(status().isOk());
    }
    mockMvc
        .perform(post(ACTIVATE_URL)
            .header(X_ACCESS_TOKEN.getHeaderName(), TOKEN_OFFICER)
            .contentType(MediaType.APPLICATION_JSON)
            .content(activateBody()))
        .andExpect(status().isTooManyRequests());

    verify(settingsAuditFacade, times(2))
        .sendOtpRequestAuditOnSuccess(OFFICER_USER_ID, EXPECTED_OTP_ID);
    verify(settingsAuditFacade, times(1)).sendOtpRequestAuditOnFailure(
        eq(OFFICER_USER_ID), eq(EXPECTED_OTP_ID),
        eq(SettingsAuditFacade.rateLimitExceededReason()));

    var eventCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService, atLeast(3)).sendAudit(eventCaptor.capture());
    var otpEvents = eventCaptor.getAllValues().stream()
        .filter(e -> e.getContext().containsKey("otpRequest"))
        .toList();
    Assertions.assertThat(otpEvents).hasSize(3);
    otpEvents.forEach(event -> {
      var payload = (OtpRequestAuditDto) event.getContext().get("otpRequest");
      Assertions.assertThat(event.getUserInfo().getUserKeycloakId()).isEqualTo(OFFICER_USER_ID);
      Assertions.assertThat(payload.getOtpId()).isEqualTo(EXPECTED_OTP_ID);
    });
  }

  @Test
  void shouldSkipAuditForUnauthenticatedActivateRequest() throws Exception {
    mockMvc
        .perform(post(ACTIVATE_URL)
            .contentType(MediaType.APPLICATION_JSON)
            .content(activateBody()))
        .andExpect(status().isUnauthorized());

    verify(settingsAuditFacade, never()).sendOtpRequestAuditOnSuccess(any(), any());
    verify(settingsAuditFacade, never()).sendOtpRequestAuditOnFailure(any(), any(), any());
  }

  private String activateBody() throws Exception {
    var input = new ActivateChannelInputDto();
    input.setAddress("new@email.com");
    input.setVerificationCode("123456");
    return jsonMapper.writeValueAsString(input);
  }
}
