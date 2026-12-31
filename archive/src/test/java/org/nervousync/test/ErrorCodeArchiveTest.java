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
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.beans.network.NetworkInfo;
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.exceptions.network.NetworkInfoException;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeArchiveTest {

	@Test
	void emptyEntryAndNullInterfaceHaveDifferentMessages() {
		BuilderException entry = assertThrows(BuilderException.class, () -> ArchiveEntry.newBuilder().build());
		NetworkInfoException network = assertThrows(NetworkInfoException.class, () -> new NetworkInfo(null));
		assertEquals(0x0000001A0101L, entry.getErrorCode());
		assertEquals(0x0000001A0001L, network.getErrorCode());
		MessageAgent xml = new DefaultMessageProviderImpl().newAgent(ArchiveEntry.class);
		assertEquals("Archive entry path must not be empty.", xml.errorMessage(entry.getErrorCode()));
		assertEquals("The network interface instance object is null", xml.errorMessage(network.getErrorCode()));
		assertEquals("Archive entry path must not be empty.", entry.getMessage());
		assertEquals("The network interface instance object is null", network.getMessage());
	}
}
