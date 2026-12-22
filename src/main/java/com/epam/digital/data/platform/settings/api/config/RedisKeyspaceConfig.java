/*
 * Copyright 2022 EPAM Systems.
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

package com.epam.digital.data.platform.settings.api.config;

import com.epam.digital.data.platform.settings.api.entity.OtpEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.convert.KeyspaceConfiguration;

/**
 * Spring Data Redis keyspace for OTP verification codes.
 *
 * <p>Keys have the form {@code <redis.key-prefix>:channel-verification-codes:<userId>/<channel>}.
 * {@code redis.key-prefix} defaults to the service name when not configured.
 */
public class RedisKeyspaceConfig extends KeyspaceConfiguration {

  public static final String OTP_PURPOSE = "channel-verification-codes";
  private static final String KEY_DELIMITER = ":";

  @Value("${verification.otp.time-to-live}")
  private Long ttl;

  @Value("${redis.key-prefix}")
  private String keyPrefix;

  @Override
  public boolean hasSettingsFor(Class<?> type) {
    return true;
  }

  @Override
  public KeyspaceSettings getKeyspaceSettings(Class<?> type) {
    KeyspaceSettings keyspaceSettings =
        new KeyspaceSettings(OtpEntity.class, otpKeyspace(keyPrefix));
    keyspaceSettings.setTimeToLive(ttl);

    return keyspaceSettings;
  }

  /**
   * Returns the full OTP keyspace, which is also the name of the membership set in Redis.
   * Shared by the keyspace configuration and {@link OtpExpirationListener}.
   */
  public static String otpKeyspace(String keyPrefix) {
    return keyPrefix + KEY_DELIMITER + OTP_PURPOSE;
  }
}
