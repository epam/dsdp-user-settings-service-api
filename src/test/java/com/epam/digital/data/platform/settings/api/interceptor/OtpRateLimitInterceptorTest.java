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

package com.epam.digital.data.platform.settings.api.interceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.epam.digital.data.platform.settings.api.audit.SettingsAuditFacade;
import com.epam.digital.data.platform.settings.api.config.OtpRateLimitProperties;
import com.epam.digital.data.platform.settings.api.service.JwtInfoProvider;
import com.epam.digital.data.platform.settings.api.service.TraceService;
import com.epam.digital.data.platform.settings.api.utils.Header;
import io.github.bucket4j.distributed.BucketProxy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.distributed.proxy.RemoteBucketBuilder;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class OtpRateLimitInterceptorTest {

  private static final String ACCESS_TOKEN = "test_token";
  private static final String USER_ID = "user123";
  private static final String ACTIVATE_URI = "/api/settings/me/channels/email/activate";
  private static final String EXPECTED_OTP_ID = "user123/email";
  private static final String KEYSPACE = "dev:user-settings-service-api";

  @Mock
  private ProxyManager<String> proxyManager;
  @Mock
  private JwtInfoProvider jwtInfoProvider;
  @Mock
  private TraceService traceService;
  @Mock
  private SettingsAuditFacade auditFacade;
  @Mock
  private RemoteBucketBuilder<String> remoteBucketBuilder;
  @Mock
  private BucketProxy bucket;

  private OtpRateLimitInterceptor interceptor;

  @BeforeEach
  void setUp() {
    var properties = new OtpRateLimitProperties();
    properties.setCapacity(5);
    properties.setRefillTokens(5);
    properties.setRefillDurationMinutes(1);
    interceptor = new OtpRateLimitInterceptor(
        proxyManager, jwtInfoProvider, traceService, new JsonMapper(), auditFacade, properties,
        KEYSPACE);
  }

  @Test
  void shouldBuildRateLimitBucketKeyWithConfiguredKeyspace() throws Exception {
    var request = new MockHttpServletRequest("POST", ACTIVATE_URI);
    request.addHeader(Header.X_ACCESS_TOKEN.getHeaderName(), ACCESS_TOKEN);
    var response = new MockHttpServletResponse();

    when(jwtInfoProvider.getUserId(ACCESS_TOKEN)).thenReturn(USER_ID);
    when(proxyManager.builder()).thenReturn(remoteBucketBuilder);
    when(remoteBucketBuilder.build(any(String.class), any(Supplier.class))).thenReturn(bucket);
    when(bucket.tryConsume(1)).thenReturn(true);

    interceptor.preHandle(request, response, new Object());

    verify(remoteBucketBuilder).build(
        eq(KEYSPACE + ":otp-rate-limit:" + USER_ID), any(Supplier.class));
  }


  @Test
  void shouldAllowRequestAndAuditSuccessWhenUnderLimit() throws Exception {
    var request = new MockHttpServletRequest("POST", ACTIVATE_URI);
    request.addHeader(Header.X_ACCESS_TOKEN.getHeaderName(), ACCESS_TOKEN);
    var response = new MockHttpServletResponse();

    when(jwtInfoProvider.getUserId(ACCESS_TOKEN)).thenReturn(USER_ID);
    when(proxyManager.builder()).thenReturn(remoteBucketBuilder);
    when(remoteBucketBuilder.build(any(String.class), any(Supplier.class))).thenReturn(bucket);
    when(bucket.tryConsume(1)).thenReturn(true);

    var result = interceptor.preHandle(request, response, new Object());

    assertThat(result).isTrue();
    verify(auditFacade).sendOtpRequestAuditOnSuccess(USER_ID, EXPECTED_OTP_ID);
    verify(auditFacade, never()).sendOtpRequestAuditOnFailure(any(), any(), any());
  }

  @Test
  void shouldBlockRequestAndAuditFailureWhenLimitExceeded() throws Exception {
    var request = new MockHttpServletRequest("POST", ACTIVATE_URI);
    request.addHeader(Header.X_ACCESS_TOKEN.getHeaderName(), ACCESS_TOKEN);
    var response = new MockHttpServletResponse();

    when(jwtInfoProvider.getUserId(ACCESS_TOKEN)).thenReturn(USER_ID);
    when(traceService.getRequestId()).thenReturn("trace-id");
    when(proxyManager.builder()).thenReturn(remoteBucketBuilder);
    when(remoteBucketBuilder.build(any(String.class), any(Supplier.class))).thenReturn(bucket);
    when(bucket.tryConsume(1)).thenReturn(false);

    var result = interceptor.preHandle(request, response, new Object());

    assertThat(result).isFalse();
    assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    verify(auditFacade).sendOtpRequestAuditOnFailure(
        USER_ID, EXPECTED_OTP_ID, SettingsAuditFacade.rateLimitExceededReason());
    verify(auditFacade, never()).sendOtpRequestAuditOnSuccess(any(), any());
  }

  @Test
  void shouldAllowRequestAndSkipAuditWhenNoAccessToken() throws Exception {
    var request = new MockHttpServletRequest("POST", ACTIVATE_URI);
    var response = new MockHttpServletResponse();

    var result = interceptor.preHandle(request, response, new Object());

    assertThat(result).isTrue();
    verifyNoInteractions(auditFacade);
  }

  @Test
  void shouldEmitAuditWithUnknownChannelWhenUriDoesNotMatchExpectedPattern() throws Exception {
    var request = new MockHttpServletRequest("POST", "/something/else");
    request.addHeader(Header.X_ACCESS_TOKEN.getHeaderName(), ACCESS_TOKEN);
    var response = new MockHttpServletResponse();

    when(jwtInfoProvider.getUserId(ACCESS_TOKEN)).thenReturn(USER_ID);
    when(proxyManager.builder()).thenReturn(remoteBucketBuilder);
    when(remoteBucketBuilder.build(any(String.class), any(Supplier.class))).thenReturn(bucket);
    when(bucket.tryConsume(1)).thenReturn(true);

    var result = interceptor.preHandle(request, response, new Object());

    assertThat(result).isTrue();
    verify(auditFacade).sendOtpRequestAuditOnSuccess(USER_ID, "user123/unknown");
  }
}
