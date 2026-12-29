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
import org.nervousync.exceptions.zip.ZipException;
import org.nervousync.zip.crypto.impl.standard.StandardDecryptor;
import org.nervousync.zip.models.header.LocalFileHeader;
import org.nervousync.zip.options.ZipOptions;

import static org.junit.jupiter.api.Assertions.*;

class ErrorCodeZipTest {

	@Test
	void distinguishMissingHeaderFromMissingPassword() {
		assertEquals(0x0000001B000EL, assertThrows(ZipException.class,
				() -> StandardDecryptor.newInstance(null, null)).getErrorCode());
		assertEquals(0x0000001B0006L, assertThrows(ZipException.class,
				() -> StandardDecryptor.newInstance(new LocalFileHeader(), null)).getErrorCode());
	}

	@Test
	void compressionLevelReportsBuilderLimits() {
		ZipException failure = assertThrows(ZipException.class, () -> ZipOptions.newBuilder().compressionLevel(0));
		assertEquals(0x0000001B005EL, failure.getErrorCode());
		assertTrue(failure.getMessage().contains("1"));
		assertTrue(failure.getMessage().contains("9"));
	}
}
