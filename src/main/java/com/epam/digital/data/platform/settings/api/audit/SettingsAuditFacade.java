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

import com.epam.digital.data.platform.settings.api.audit.dto.ActivateChannelAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.AuditResultDto;
import com.epam.digital.data.platform.settings.api.audit.dto.DeactivateChannelAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.DeliveryAuditDto;
import com.epam.digital.data.platform.settings.api.audit.dto.OtpRequestAuditDto;
import com.epam.digital.data.platform.settings.model.dto.Channel;
import com.epam.digital.data.platform.settings.model.dto.SettingsDeactivateChannelInputDto;
import com.epam.digital.data.platform.starter.audit.model.AuditUserInfo;
import com.epam.digital.data.platform.starter.audit.model.EventType;
import com.epam.digital.data.platform.starter.audit.model.Operation;
import com.epam.digital.data.platform.starter.audit.model.Status;
import com.epam.digital.data.platform.starter.audit.model.Step;
import com.epam.digital.data.platform.starter.audit.service.AbstractAuditFacade;
import com.epam.digital.data.platform.starter.audit.service.AuditService;
import com.epam.digital.data.platform.starter.security.jwt.JwtSecurityContextUtils;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import org.slf4j.MDC;

public class SettingsAuditFacade extends AbstractAuditFacade {

  private final JwtSecurityContextUtils jwtSecurityContextUtils;

  private static final String MDC_TRACE_ID_HEADER = "traceId";
  private static final String DELIVERY_KEY = "delivery";
  private static final String OTP_REQUEST_KEY = "otpRequest";
  private static final String FAILURE_REASON_KEY = "failureReason";
  private static final String CHANNEL_TYPE_KEY = "channelType";
  private static final String RATE_LIMIT_EXCEEDED_REASON = "Rate limit exceeded";

  private final Clock clock;

  public SettingsAuditFacade(
      AuditService auditService, String appName,
      Clock clock, JwtSecurityContextUtils jwtSecurityContextUtils) {
    super(auditService, appName, clock);
    this.jwtSecurityContextUtils = jwtSecurityContextUtils;
    this.clock = clock;
  }

  public void sendActivationAuditOnSuccess(Channel channel) {
    this.sendChannelActivationAudit(
        Operation.USER_NOTIFICATION_CHANNEL_ACTIVATION.name(),
        AuditResultDto.builder().status(Status.SUCCESS.name()).build(),
        channel.getValue());
  }

  public void sendActivationAuditOnFailure(Channel channel,
      String failureReason) {
    this.sendChannelActivationAudit(
        Operation.USER_NOTIFICATION_CHANNEL_ACTIVATION.name(),
        AuditResultDto.builder().status(Status.FAILURE.name()).failureReason(failureReason).build(),
        channel.getValue());
  }

  public void sendDeactivationAuditOnSuccess(Channel channel,
      SettingsDeactivateChannelInputDto input) {
    this.sendChannelDeactivationAudit(
        Operation.USER_NOTIFICATION_CHANNEL_DEACTIVATION.name(),
        AuditResultDto.builder().status(Status.SUCCESS.name()).build(),
        channel.getValue(), input);
  }

  public void sendDeactivationAuditOnFailure(
      Channel channel, SettingsDeactivateChannelInputDto input, String failureReason) {
    this.sendChannelDeactivationAudit(
        Operation.USER_NOTIFICATION_CHANNEL_DEACTIVATION.name(),
        AuditResultDto.builder().status(Status.FAILURE.name()).failureReason(failureReason).build(),
        channel.getValue(),
        input);
  }

  public void sendOtpRateLimitExceededAudit(Channel channel) {
    var action = SettingsAuditEventName.OTP_RATE_LIMIT_EXCEEDED.name();
    var event = createBaseAuditEvent(EventType.SECURITY_EVENT, action, MDC.get(MDC_TRACE_ID_HEADER));

    String userKeycloakId = jwtSecurityContextUtils.getKeycloakUserId().orElse(null);
    String userName = jwtSecurityContextUtils.getUserName().orElse(null);
    if (userKeycloakId != null || userName != null) {
      var userInfo = AuditUserInfo.AuditUserInfoBuilder
          .anAuditUserInfo()
          .userKeycloakId(userKeycloakId)
          .userName(userName)
          .build();
      event.setUserInfo(userInfo);
    }

    var context = auditService.createContext(action, Step.AFTER.name(), null, null, null, "BLOCKED");
    context.put(CHANNEL_TYPE_KEY, channel.getValue());
    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  public void sendOtpRequestAuditOnSuccess(String userId, String otpId) {
    this.sendOtpRequestAudit(
        AuditResultDto.builder().status(Status.SUCCESS.name()).build(), userId, otpId);
  }

  public void sendOtpRequestAuditOnFailure(String userId, String otpId, String failureReason) {
    this.sendOtpRequestAudit(
        AuditResultDto.builder().status(Status.FAILURE.name()).failureReason(failureReason)
            .build(),
        userId, otpId);
  }

  private void sendChannelActivationAudit(String action, AuditResultDto result, String channel) {
    var event = createBaseAuditEvent(
        EventType.USER_ACTION, action, MDC.get(MDC_TRACE_ID_HEADER));

    String userKeycloakId = jwtSecurityContextUtils.getKeycloakUserId().orElse(null);
    String userName = jwtSecurityContextUtils.getUserName().orElse(null);
    if (userKeycloakId != null || userName != null) {
      var userInfo = AuditUserInfo.AuditUserInfoBuilder
          .anAuditUserInfo()
          .userKeycloakId(userKeycloakId)
          .userName(userName)
          .build();
      event.setUserInfo(userInfo);
    }

    var activation = ActivateChannelAuditDto.builder()
        .channel(channel)
        .build();
    var delivery = DeliveryAuditDto.builder()
        .failureReason(result.getFailureReason())
        .status(result.getStatus())
        .channel(channel)
        .build();

    var context = auditService.createContext(action, Step.AFTER.name(), null, null, null,
        result.getStatus());
    context.put("activation", activation);
    context.put(DELIVERY_KEY, delivery);
    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  private void sendChannelDeactivationAudit(
      String action,
      AuditResultDto result,
      String channel,
      SettingsDeactivateChannelInputDto deactivateChannelDto) {
    var event = createBaseAuditEvent(EventType.USER_ACTION, action, MDC.get(MDC_TRACE_ID_HEADER));

    String userKeycloakId = jwtSecurityContextUtils.getKeycloakUserId().orElse(null);
    String userName = jwtSecurityContextUtils.getUserName().orElse(null);
    if (userKeycloakId != null || userName != null) {
      var userInfo = AuditUserInfo.AuditUserInfoBuilder
          .anAuditUserInfo()
          .userKeycloakId(userKeycloakId)
          .userName(userName)
          .build();
      event.setUserInfo(userInfo);
    }

    var deactivation =
        DeactivateChannelAuditDto.builder()
            .channel(channel)
            .deactivationReason(deactivateChannelDto.getDeactivationReason())
            .build();
    var delivery =
        DeliveryAuditDto.builder()
            .failureReason(result.getFailureReason())
            .status(result.getStatus())
            .channel(channel)
            .build();

    var context =
        auditService.createContext(action, Step.AFTER.name(), null, null, null, result.getStatus());
    context.put(CHANNEL_TYPE_KEY, channel);
    context.put("deactivation", deactivation);
    context.put(DELIVERY_KEY, delivery);
    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  private void sendOtpRequestAudit(AuditResultDto result, String userId, String otpId) {
    var action = SettingsAuditEventName.OTP_REQUEST.name();
    var event = createBaseAuditEvent(EventType.USER_ACTION, action, MDC.get(MDC_TRACE_ID_HEADER));

    String userName = jwtSecurityContextUtils.getUserName().orElse(null);
    var userInfo = AuditUserInfo.AuditUserInfoBuilder
        .anAuditUserInfo()
        .userKeycloakId(userId)
        .userName(userName)
        .build();
    event.setUserInfo(userInfo);

    var otpRequest = OtpRequestAuditDto.builder()
        .timestamp(Instant.now(clock))
        .otpId(otpId)
        .build();

    var context = auditService.createContext(
        action, Step.AFTER.name(), null, null, null, result.getStatus());
    context.put(OTP_REQUEST_KEY, otpRequest);
    if (Objects.nonNull(result.getFailureReason())) {
      context.put(FAILURE_REASON_KEY, result.getFailureReason());
    }
    event.setContext(context);

    auditService.sendAudit(event.build());
  }

  public static String rateLimitExceededReason() {
    return RATE_LIMIT_EXCEEDED_REASON;
  }
}
