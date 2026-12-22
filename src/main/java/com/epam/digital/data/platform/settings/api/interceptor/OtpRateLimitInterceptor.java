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

import com.epam.digital.data.platform.settings.api.audit.SettingsAuditFacade;
import com.epam.digital.data.platform.settings.api.config.OtpRateLimitProperties;
import com.epam.digital.data.platform.settings.api.model.DetailedErrorResponse;
import com.epam.digital.data.platform.settings.api.service.JwtInfoProvider;
import com.epam.digital.data.platform.settings.api.service.TraceService;
import com.epam.digital.data.platform.settings.api.utils.Header;
import com.epam.digital.data.platform.starter.errorhandling.exception.ResponseCode;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.Refill;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OtpRateLimitInterceptor implements HandlerInterceptor {

  private static final String OTP_ID_PATTERN = "%s/%s";
  private static final Pattern CHANNEL_URI_PATTERN =
      Pattern.compile("/channels/([^/]+)/");

  private static final String RATE_LIMIT_PURPOSE = "otp-rate-limit";
  private static final String KEY_DELIMITER = ":";

  private final Logger log = LoggerFactory.getLogger(OtpRateLimitInterceptor.class);
  private final ProxyManager<String> proxyManager;
  private final JwtInfoProvider jwtInfoProvider;
  private final TraceService traceService;
  private final JsonMapper jsonMapper;
  private final SettingsAuditFacade auditFacade;
  private final String keyPrefix;
  private final Supplier<BucketConfiguration> bucketConfigSupplier;

  public OtpRateLimitInterceptor(
      ProxyManager<String> proxyManager,
      JwtInfoProvider jwtInfoProvider,
      TraceService traceService,
      JsonMapper jsonMapper,
      SettingsAuditFacade auditFacade,
      OtpRateLimitProperties properties,
      @Value("${redis.key-prefix}") String keyPrefix) {
    this.proxyManager = proxyManager;
    this.jwtInfoProvider = jwtInfoProvider;
    this.traceService = traceService;
    this.jsonMapper = jsonMapper;
    this.auditFacade = auditFacade;
    this.keyPrefix = keyPrefix;
    this.bucketConfigSupplier = () -> BucketConfiguration.builder()
        .addLimit(Bandwidth.classic(properties.getCapacity(),
            Refill.greedy(
                properties.getRefillTokens(),
                Duration.ofMinutes(properties.getRefillDurationMinutes()))))
        .build();
  }

  @Override
  public boolean preHandle(HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull Object handler) throws Exception {
    var accessToken = request.getHeader(Header.X_ACCESS_TOKEN.getHeaderName());
    if (accessToken == null) {
      return true;
    }

    var userId = jwtInfoProvider.getUserId(accessToken);
    var resolvedKey = buildRateLimitKey(userId);
    var otpId = String.format(OTP_ID_PATTERN, userId, extractChannel(request));

    var bucket = proxyManager.builder().build(resolvedKey, bucketConfigSupplier);

    if (!bucket.tryConsume(1)) {
      log.warn("Rate limit exceeded");
      auditFacade.sendOtpRequestAuditOnFailure(
          userId, otpId, SettingsAuditFacade.rateLimitExceededReason());
      var errorResponse = new DetailedErrorResponse<Void>();
      errorResponse.setTraceId(traceService.getRequestId());
      errorResponse.setCode(ResponseCode.RATE_LIMIT_EXCEEDED);

      response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.getWriter().write(jsonMapper.writeValueAsString(errorResponse));
      return false;
    }

    auditFacade.sendOtpRequestAuditOnSuccess(userId, otpId);
    return true;
  }

  /**
   * Builds the bucket key as {@code <keyPrefix>:otp-rate-limit:<userId>}.
   */
  String buildRateLimitKey(String userId) {
    return keyPrefix + KEY_DELIMITER + RATE_LIMIT_PURPOSE + KEY_DELIMITER + userId;
  }

  private String extractChannel(HttpServletRequest request) {
    var uri = request.getRequestURI();
    if (uri == null) {
      return "unknown";
    }
    var matcher = CHANNEL_URI_PATTERN.matcher(uri);
    return matcher.find() ? matcher.group(1) : "unknown";
  }
}