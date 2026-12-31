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
import org.nervousync.enumerations.beans.StringType;
import org.nervousync.enumerations.mail.MailProtocol;
import org.nervousync.mail.config.MailConfig;
import org.nervousync.mail.config.MailConfigBuilder;
import org.nervousync.utils.beans.BeanUtils;

import javax.xml.transform.stream.StreamSource;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.*;

class MailConfigRoundTripTest {
	@Test
	void xmlPreservesServerRolesWhenUpdatingSmtp() throws Exception {
		MailConfig original = MailConfigBuilder.newBuilder()
				.authentication("username@domain.com", "password")
				.sendConfig().mailProtocol(MailProtocol.SMTP).configHost("smtp.example.org", 587).confirm()
				.receiveConfig().mailProtocol(MailProtocol.IMAP).configHost("imap.example.org", 143).confirm()
				.build();
		String xml = BeanUtils.objectToString(original, StringType.XML);
		String namespace = "https://nervousync.org/schemas/mail";
		var schema = BeanUtils.newSchema(namespace);
		assertNotNull(schema);
		schema.newValidator().validate(new StreamSource(new StringReader(xml)));
		MailConfig restored = BeanUtils.stringToObject(xml, StringType.XML, MailConfig.class, namespace);
		assertNotNull(restored);
		assertTrue(restored.getSendConfig().isSendConfig());
		assertFalse(restored.getReceiveConfig().isSendConfig());
		MailConfig updated = MailConfigBuilder.newBuilder(null, restored)
				.sendConfig().configHost("relay.example.org", 2525).confirm().build();
		assertEquals("relay.example.org", updated.getSendConfig().getHostName());
		assertEquals(MailProtocol.IMAP, updated.getReceiveConfig().getProtocolOption());
		assertEquals("imap.example.org", updated.getReceiveConfig().getHostName());
	}
}
