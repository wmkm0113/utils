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
package org.nervousync.archive.zip;

import org.junit.jupiter.api.Test;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class EncryptedDescriptorTest {
	// Two encrypted DEFLATE entries with signed descriptors, written by Zip4j 2.11.6.
	private static final String ZIP_STANDARD_ONE = "UEsDBBQACQgIACmyh10AAAAAAAAAAAAAAAAFAAAAZmlyc3T8fzaV1EVPEbSe+FVPjwf7RDZ5UEsHCFfucZITAAAABQAAAFBLAwQUAAkICAApsoddAAAAAAAAAAAAAAAABgAAAHNlY29uZM/C9y1HuZMd7yRo/ue7gG/oJYTSUEsHCGkRH7YUAAAABgAAAFBLAQIzABQACQgIACmyh11X7nGSEwAAAAUAAAAFAAAAAAAAAAAAAAAAAAAAAABmaXJzdFBLAQIzABQACQgIACmyh11pER+2FAAAAAYAAAAGAAAAAAAAAAAAAAAAAEYAAABzZWNvbmRQSwUGAAAAAAIAAgBnAAAAjgAAAAAA";
	private static final String AES_ONE = "UEsDBDMACQhjACmyh10AAAAAAAAAAAAAAAAFAAsAZmlyc3QBmQcAAQBBRQMIACc73i0QbcrFs4/ikMV/MviX1PfT442usI8OYU7EgGp9/jkKUEsHCFfucZIjAAAABQAAAFBLAwQzAAkIYwApsoddAAAAAAAAAAAAAAAABgALAHNlY29uZAGZBwABAEFFAwgA7pyWyu2umTtNH3nOp7HpA2jsXPMRyk9l81BOJgwlciUUNidcUEsHCGkRH7YkAAAABgAAAFBLAQIzADMACQhjACmyh11X7nGSIwAAAAUAAAAFAAsAAAAAAAAAAAAAAAAAAABmaXJzdAGZBwABAEFFAwgAUEsBAjMAMwAJCGMAKbKHXWkRH7YkAAAABgAAAAYACwAAAAAAAAAAAAAAYQAAAHNlY29uZAGZBwABAEFFAwgAUEsFBgAAAAACAAIAfQAAAMQAAAAAAA==";
	private static final String AES_TWO = "UEsDBDMACQhjACmyh10AAAAAAAAAAAAAAAAFAAsAZmlyc3QBmQcAAgBBRQMIAEZccmtrZq1jo0ETKn2bAo8x0tIhd3Gy+zzh3RaXc5kAbDyYUEsHCAAAAAAjAAAABQAAAFBLAwQzAAkIYwApsoddAAAAAAAAAAAAAAAABgALAHNlY29uZAGZBwACAEFFAwgA95/3GHnPiNMwOCgjRvdvtrmRRsAL6nOBCsvibvhOimXXyRvkUEsHCAAAAAAkAAAABgAAAFBLAQIzADMACQhjACmyh10AAAAAIwAAAAUAAAAFAAsAAAAAAAAAAAAAAAAAAABmaXJzdAGZBwACAEFFAwgAUEsBAjMAMwAJCGMAKbKHXQAAAAAkAAAABgAAAAYACwAAAAAAAAAAAAAAYQAAAHNlY29uZAGZBwACAEFFAwgAUEsFBgAAAAACAAIAfQAAAMQAAAAAAA==";

	private static ArchiveOptions options(String password) {
		return ArchiveOptions.newBuilder().passwordProvider(PasswordProvider.fixed(password.toCharArray())).build();
	}

	@Test
	void readsConsecutiveEncryptedEntriesAcrossDifferentInputBoundaries() throws IOException {
		for (String fixture : new String[]{ZIP_STANDARD_ONE, AES_ONE, AES_TWO}) {
			for (int chunk : new int[]{1, 7, 8192}) {
				var source = new ByteArrayInputStream(Base64.getDecoder().decode(fixture)) {
					@Override
					public synchronized int read(byte[] b, int off, int len) {
						return super.read(b, off, Math.min(chunk, len));
					}

					@Override
					public boolean markSupported() {
						return false;
					}

					@Override
					public synchronized void reset() {
						throw new AssertionError("unexpected reset");
					}
				};
				try (var zip = ArchiveFile.zipStream(source, options("secret"))) {
					var first = zip.getNextEntry();
					assertTrue(first.hasDataDescriptor());
					assertEquals('f', zip.read());
					var second = zip.getNextEntry();
					assertEquals(5, first.getUncompressedSize());
					assertEquals("second", second.getEntryPath());
					assertArrayEquals(new byte[]{'s', 'e', 'c', 'o', 'n', 'd'}, zip.readAllBytes());
					assertNull(zip.getNextEntry());
				}
			}
		}
	}

	@Test
	void rejectsWrongPassword() throws IOException {
		for (String fixture : new String[]{ZIP_STANDARD_ONE, AES_ONE, AES_TWO}) {
			try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(Base64.getDecoder().decode(fixture)), options("wrong"))) {
				assertThrows(IOException.class, () -> {
					zip.getNextEntry();
					zip.readAllBytes();
				});
			}
		}
	}

	@Test
	void rejectsTamperedAuthenticationCodeWhenAdvancing() throws IOException {
		byte[] bytes = Base64.getDecoder().decode(AES_TWO);
		int signature = -1;
		for (int i = 4; i + 3 < bytes.length; i++) {
			if (bytes[i] == 0x50 && bytes[i + 1] == 0x4b && bytes[i + 2] == 7 && bytes[i + 3] == 8) {
				signature = i;
				break;
			}
		}
		assertTrue(signature > 0);
		bytes[signature - 1] ^= 1;
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(bytes), options("secret"))) {
			assertEquals("first", zip.getNextEntry().getEntryPath());
			assertThrows(IOException.class, zip::getNextEntry);
			assertThrows(IOException.class, zip::read);
		}
	}
}