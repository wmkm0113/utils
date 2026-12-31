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
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.exceptions.mail.MailException;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;
import org.nervousync.mail.config.MailConfigBuilder;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeMailTest {

	@Test
	void storageErrorsAreIndependentOfTheMailProtocol() {
		BuilderException failure = assertThrows(BuilderException.class,
				() -> MailConfigBuilder.newBuilder().storagePath(""));
		assertEquals(0x0000000E0009L, failure.getErrorCode());
	}

	@Test
	void mailFailuresHaveDistinctMessages() {
		MessageAgent xml = new DefaultMessageProviderImpl().newAgent(MailException.class);
		String[] expected = {"attachment", "inline", "sign", "recipient"};
		for (int i = 0; i < expected.length; i++) {
			Throwable cause = new IllegalStateException();
			MailException failure = new MailException(0x0000000E0005L + i, cause);
			assertSame(cause, failure.getCause());
			assertTrue(xml.errorMessage(failure.getErrorCode()).contains(expected[i]));
		}
	}
}
