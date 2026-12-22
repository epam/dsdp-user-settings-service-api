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

import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Removes expired OTP ids from the membership set of the OTP keyspace.
 *
 * <p>Spring Data Redis splits an expired key at its first colon to find the keyspace. The OTP
 * keyspace itself contains colons ({@code <prefix>:channel-verification-codes}), so the library
 * removes the id from the wrong set and the membership set grows. This listener already knows the
 * keyspace, so it strips the {@code <keyspace>:} prefix from the expired key and removes the id
 * from the correct set. It never calls the library parser.
 *
 * <p>Requires {@code notify-keyspace-events} to include expired events ({@code Ex}).
 */
@Slf4j
public class OtpExpirationListener extends KeyExpirationEventMessageListener {

  private final RedisConnectionFactory connectionFactory;
  private final String keyspace;
  private final String keyPrefix;

  public OtpExpirationListener(RedisMessageListenerContainer listenerContainer,
      RedisConnectionFactory connectionFactory, String keyspace) {
    super(listenerContainer);
    this.connectionFactory = connectionFactory;
    this.keyspace = keyspace;
    this.keyPrefix = keyspace + ":";
    setKeyspaceNotificationsConfigParameter("Ex");
  }

  /**
   * Overrides the library handler, so the library {@code RedisKeyExpiredEvent} parser is never
   * invoked.
   */
  @Override
  protected void doHandleMessage(Message message) {
    var expiredKey = new String(message.getBody(), StandardCharsets.UTF_8);
    if (!expiredKey.startsWith(keyPrefix)) {
      return;
    }

    var recordKey = message.getBody();
    var id = expiredKey.substring(keyPrefix.length()).getBytes(StandardCharsets.UTF_8);
    var membershipSet = keyspace.getBytes(StandardCharsets.UTF_8);

    try (RedisConnection connection = connectionFactory.getConnection()) {
      connection.watch(recordKey);
      if (Boolean.TRUE.equals(connection.exists(recordKey))) {
        connection.unwatch();
        return;
      }
      connection.multi();
      connection.sRem(membershipSet, id);
      connection.exec();
    }
    log.debug("Cleaned up expired OTP id from membership set if still absent [keyspace={}]",
        keyspace);
  }
}
