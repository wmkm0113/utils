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

import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.io.inputstream.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;
import org.nervousync.archive.zip.io.ZipArchiveOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.CRC32;

import static net.lingala.zip4j.model.enums.CompressionMethod.STORE;
import static org.junit.jupiter.api.Assertions.*;
import static org.nervousync.archive.zip.Zip4jInteropTest.NAME;
import static org.nervousync.archive.zip.Zip4jInteropTest.PASSWORD;
import static org.nervousync.archive.zip.Zip4jInteropTest.Protection.ZIP_CRYPTO;
import static org.nervousync.archive.zip.Zip4jInteropTest.utilsStream;

/**
 * Strict compatibility target. Run explicitly with -Dtest=Zip4jStoreStreamTest.
 * Both the central-directory reader and the sequential reader must return the same bytes.
 */
class Zip4jStoreStreamTest {
	@Test
	void zip4jReadsZipCryptoStoreWithoutCentralDirectory(@TempDir Path directory) throws Exception {
		byte[] expected = new byte[200_000];
		new Random(20261215L).nextBytes(expected);
		Path source = Files.write(directory.resolve("source.bin"), expected);
		byte[] bytes = utilsStream(source, expected, ZIP_CRYPTO, STORE);
		Path archive = Files.write(directory.resolve("stream.zip"), bytes);
		try (var file = new ZipFile(archive.toFile(), PASSWORD.toCharArray())) {
			var header = file.getFileHeader(NAME);
			ZIP_CRYPTO.checkHeader(header, STORE);
			assertFalse(header.isDataDescriptorExists());
			try (var entry = file.getInputStream(header)) {
				assertArrayEquals(expected, entry.readAllBytes());
			}
		}
		ByteBuffer local = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
		CRC32 crc = new CRC32();
		crc.update(expected);
		assertEquals(1, local.getShort(6) & 9, "encrypted, no descriptor");
		assertEquals(crc.getValue(), Integer.toUnsignedLong(local.getInt(14)));
		assertEquals(expected.length + 12L, Integer.toUnsignedLong(local.getInt(18)));
		assertEquals(expected.length, Integer.toUnsignedLong(local.getInt(22)));
		try (var in = new ZipInputStream(new ByteArrayInputStream(bytes), PASSWORD.toCharArray())) {
			var header = in.getNextEntry();
			ZIP_CRYPTO.checkHeader(header, STORE);
			assertFalse(header.isDataDescriptorExists());
			assertEquals(NAME, header.getFileName());
			assertArrayEquals(expected, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@Test
	void readsConsecutiveUnknownLengthEntriesIncludingEmptyStore() throws Exception {
		var requests = new AtomicInteger();
		var provider = PasswordProvider.fixed(PASSWORD.toCharArray());
		var options = ArchiveOptions.newBuilder().passwordProvider(request -> {
			requests.incrementAndGet();
			return provider.credentials(request);
		}).build();
		var bytes = new ByteArrayOutputStream();
		byte[][] bodies = {new byte[0], new byte[]{1}, new byte[65_537]};
		new Random(7L).nextBytes(bodies[2]);
		try (var out = new ZipArchiveOutputStream(bytes, options, ZIP_CRYPTO.writer(STORE).build())) {
			for (int i = 0; i < bodies.length; i++) {
				var entry = ArchiveEntry.newBuilder().entryType(EntryType.FILE).entryPath(i + ".bin")
						.lastModified(Instant.parse("2025-01-02T03:04:06Z")).build();
				assertEquals(-1L, entry.getUncompressedSize());
				out.writeEntry(entry, new ByteArrayInputStream(bodies[i]));
			}
			out.finish();
		}
		assertEquals(bodies.length, requests.get(), "One password request per entry");
		try (var in = new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()), PASSWORD.toCharArray());
		     var own = ArchiveFile.zipStream(new ByteArrayInputStream(bytes.toByteArray()), options)) {
			for (int i = 0; i < bodies.length; i++) {
				var header = in.getNextEntry();
				ZIP_CRYPTO.checkHeader(header, STORE);
				assertFalse(header.isDataDescriptorExists());
				assertEquals(i + ".bin", header.getFileName());
				assertArrayEquals(bodies[i], in.readAllBytes());
				var entry = own.getNextEntry();
				assertNotNull(entry);
				assertEquals(i + ".bin", entry.getEntryPath());
				assertArrayEquals(bodies[i], own.readAllBytes());
			}
			assertNull(in.getNextEntry());
			assertNull(own.getNextEntry());
		}
	}
}
