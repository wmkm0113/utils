/*
 * Licensed to the Nervousync Studio (NSYC) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.nervousync.test;

import org.junit.jupiter.api.Test;
import org.nervousync.exceptions.crypto.CryptoException;
import org.nervousync.exceptions.utils.DataInvalidException;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;
import org.nervousync.utils.commons.RawUtils;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeMessageTest {

	@Test
	void xmlLanguageSwitchAndUnknownKeysAreIsolated() {
		DefaultMessageProviderImpl provider = new DefaultMessageProviderImpl();
		MessageAgent agent = provider.newAgent(CryptoException.class);
		assertEquals("The network interface instance object is null", agent.errorMessage(0x0000001A0001L, "en-US"));
		assertEquals("网络接口实例对象为空", agent.errorMessage(0x0000001A0001L, "zh-CN"));
		assertEquals("The network interface instance object is null", agent.errorMessage(0x0000001A0001L, "en-US"));
		String missing = "missing {}";
		assertEquals(missing, agent.findMessage(missing));
		MessageAgent other = provider.newAgent("test", "unregistered");
		String key = "Null_Network_Interface_Error";
		assertEquals(key, other.findMessage(key, "en-US"));
		assertTrue(other.errorMessage(0x0000001A0001L).contains("0x0000001A0001"));
	}

	@Test
	void xmlMessagesAndUnknownCodesPreserveTheCause() {
		MessageAgent agent = new DefaultMessageProviderImpl().newAgent(CryptoException.class);
		assertEquals("This adapter does not support update().", agent.errorMessage(0x00000015000EL));
		assertEquals("The adapter mode is incompatible with this operation.", agent.errorMessage(0x00000015000FL));
		Throwable cause = new IllegalStateException();
		CryptoException failure = new CryptoException(0x0000ABCDEF01L, cause);
		assertSame(cause, failure.getCause());
		assertEquals(0x0000ABCDEF01L, failure.getErrorCode());
		assertTrue(failure.getMessage().contains("0x0000ABCDEF01"));
		assertTrue(agent.errorMessage(failure.getErrorCode()).contains("0x0000ABCDEF01"));
	}

	@Test
	void readErrorsReportTheRequestedWidth() {
		byte[] data = new byte[1];
		assertWidth(2, assertThrows(DataInvalidException.class, () -> RawUtils.readShort(data)));
		assertWidth(4, assertThrows(DataInvalidException.class, () -> RawUtils.readInt(data)));
		assertWidth(8, assertThrows(DataInvalidException.class, () -> RawUtils.readLong(data)));
	}

	private static void assertWidth(int width, DataInvalidException failure) {
		assertEquals(0x000000130001L, failure.getErrorCode());
		assertTrue(failure.getMessage().endsWith(" " + width), failure::getMessage);
	}
}
