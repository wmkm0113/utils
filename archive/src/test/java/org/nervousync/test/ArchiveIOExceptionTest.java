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
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.io.bzip2.BZip2InputStream;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;

import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InterruptedIOException;

import static org.junit.jupiter.api.Assertions.*;

class ArchiveIOExceptionTest {

	@Test
	void invalidHeaderHasAStableCodeInBothLanguages() {
		ArchiveException failure = assertThrows(ArchiveException.class,
				() -> new BZip2InputStream(new ByteArrayInputStream(new byte[]{'X'})));
		assertEquals(0x0000001A025DL, failure.getErrorCode());
		MessageAgent xml = new DefaultMessageProviderImpl().newAgent(ArchiveException.class);
		assertEquals("Invalid BZip2 stream header", xml.errorMessage(failure.getErrorCode(), "en-US"));
		assertEquals("BZip2 流头无效", xml.errorMessage(failure.getErrorCode(), "zh-CN"));
		assertEquals("Invalid TAR entry: docs/info.txt", xml.errorMessage(0x0000001A027AL, "en-US", "docs/info.txt"));
		assertEquals("TAR 条目无效：docs/info.txt", xml.errorMessage(0x0000001A027AL, "zh-CN", "docs/info.txt"));
	}

	@Test
	void translationPreservesCauseAndSuppressedFailures() {
		IOException source = new IOException("source");
		IOException close = new IOException("close");
		source.addSuppressed(close);
		ArchiveException failure = ArchiveException.wrap(0x0000001A03A6L, source);
		assertEquals(0x0000001A03A6L, failure.getErrorCode());
		assertSame(source, failure.getCause());
		assertArrayEquals(new Throwable[]{close}, failure.getSuppressed());
		assertSame(failure, ArchiveException.propagate(0x0000001A03AAL, failure));
		assertSame(failure, ArchiveException.wrap(0x0000001A03AAL, failure));
		for (IOException signal : new IOException[]{new EOFException(), new InterruptedIOException()}) {
			assertSame(signal, ArchiveException.propagate(0x0000001A03A6L, signal));
		}
		IllegalStateException unchecked = new IllegalStateException();
		assertSame(unchecked, assertThrows(IllegalStateException.class,
				() -> ArchiveException.propagate(0x0000001A03A6L, unchecked)));
	}
}
