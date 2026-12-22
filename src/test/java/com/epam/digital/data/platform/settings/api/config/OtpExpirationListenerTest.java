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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.data.redis.connection.DefaultMessage;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

class OtpExpirationListenerTest {

  private static final String KEYSPACE = "dev:user-settings-service-api:channel-verification-codes";

  private RedisConnectionFactory connectionFactory;
  private RedisConnection connection;
  private OtpExpirationListener listener;

  @BeforeEach
  void setUp() {
    connectionFactory = mock(RedisConnectionFactory.class);
    connection = mock(RedisConnection.class);
    when(connectionFactory.getConnection()).thenReturn(connection);

    listener = new OtpExpirationListener(mock(RedisMessageListenerContainer.class),
        connectionFactory, KEYSPACE);
  }

  @Test
  void recordAbsent_removesIdInsideWatchedTransaction() {
    var expiredKey = KEYSPACE + ":user123/email";
    when(connection.exists(expiredKey.getBytes(UTF_8))).thenReturn(false);

    listener.doHandleMessage(message(expiredKey));

    // WATCH the record key, check it is gone, then remove the id inside MULTI/EXEC
    InOrder inOrder = inOrder(connection);
    inOrder.verify(connection).watch(expiredKey.getBytes(UTF_8));
    inOrder.verify(connection).exists(expiredKey.getBytes(UTF_8));
    inOrder.verify(connection).multi();
    inOrder.verify(connection).sRem(KEYSPACE.getBytes(UTF_8), "user123/email".getBytes(UTF_8));
    inOrder.verify(connection).exec();
  }

  @Test
  void recordRecreated_skipsRemovalAndUnwatches() {
    var expiredKey = KEYSPACE + ":user123/email";
    when(connection.exists(expiredKey.getBytes(UTF_8))).thenReturn(true);

    listener.doHandleMessage(message(expiredKey));

    verify(connection).unwatch();
    verify(connection, never()).multi();
    verify(connection, never()).sRem(any(), any());
    verify(connection, never()).exec();
  }

  @Test
  void idContainingColons_isPassedWithoutSplittingOnColon() {
    var expiredKey = KEYSPACE + ":user:123:sms";
    when(connection.exists(expiredKey.getBytes(UTF_8))).thenReturn(false);

    listener.doHandleMessage(message(expiredKey));

    verify(connection).sRem(KEYSPACE.getBytes(UTF_8), "user:123:sms".getBytes(UTF_8));
  }

  @Test
  void keyFromAnotherKeyspace_isIgnored() {
    listener.doHandleMessage(message("dev:user-settings-service-api:otp-rate-limit:user1"));

    verify(connection, never()).watch(any());
    verify(connection, never()).sRem(any(), any());
  }

  private static DefaultMessage message(String key) {
    return new DefaultMessage("__keyevent@0__:expired".getBytes(UTF_8), key.getBytes(UTF_8));
  }
}
