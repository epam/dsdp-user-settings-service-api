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

package com.epam.digital.data.platform.settings.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.epam.digital.data.platform.settings.api.entity.OtpEntity;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Verifies the {@code redis.key-prefix} wiring of the OTP keyspace: the service name is the default,
 * and a configured value is used as prefix for {@code channel-verification-codes}.
 */
class RedisKeyspaceConfigTest {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
      .withUserConfiguration(RedisKeyspaceConfig.class)
      .withPropertyValues(
          "verification.otp.time-to-live=300",
          "redis.key-prefix=user-settings-service-api");

  @Test
  void defaultsToServiceNameAndAddsPurpose() {
    contextRunner.run(context -> {
      var settings = context.getBean(RedisKeyspaceConfig.class)
          .getKeyspaceSettings(OtpEntity.class);

      assertThat(settings.getKeyspace())
          .isEqualTo("user-settings-service-api:channel-verification-codes");
      assertThat(settings.getTimeToLive()).isEqualTo(300L);
    });
  }

  @Test
  void usesConfiguredKeyPrefixWithDevPrefix() {
    contextRunner
        .withPropertyValues("redis.key-prefix=dev:user-settings-service-api")
        .run(context -> {
          var settings = context.getBean(RedisKeyspaceConfig.class)
              .getKeyspaceSettings(OtpEntity.class);

          assertThat(settings.getKeyspace())
              .isEqualTo("dev:user-settings-service-api:channel-verification-codes");
        });
  }
}
