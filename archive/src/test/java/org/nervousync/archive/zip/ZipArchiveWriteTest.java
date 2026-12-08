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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionAlgorithm;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.enumerations.Zip64Mode;
import org.nervousync.archive.enumerations.zip.PasswordPurpose;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;
import org.nervousync.archive.security.password.PasswordRequest;
import org.nervousync.archive.zip.io.ZipArchiveOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.nervousync.archive.zip.ZipWriteTestSupport.*;

final class ZipArchiveWriteTest {

	@TempDir
	Path directory;

	private static Stream<Arguments> entryConfigurations() {
		return Stream.of(CompressionAlgorithm.STORE, CompressionAlgorithm.DEFLATE).flatMap(algorithm ->
				Stream.of(Zip64Mode.AUTO, Zip64Mode.ALWAYS).flatMap(mode ->
						Stream.of(Layout.values()).flatMap(layout -> Stream.of(Encryption.values())
								.map(encryption -> Arguments.of(algorithm, mode, layout, encryption)))));
	}

	@ParameterizedTest(name = "{0}, {1}, {2}, {3}")
	@MethodSource("entryConfigurations")
	void createsArchiveAndReadsPayloadAndEmptyEntry(final CompressionAlgorithm algorithm, final Zip64Mode mode,
	                                                final Layout layout, final Encryption encryption) throws Exception {
		Path target = this.directory.resolve("created.zip");
		byte[] bytes = payload(120017);
		ZipOptions options = options(algorithm, mode, layout, encryption);
		assertFalse(Files.exists(target));
		try (ArchiveFile archive = ArchiveFile.zipFile(new LocalDataFile(target.toString(), "rw"),
				archiveOptions(), options)) {
			writeEntry(archive, "folder/payload.bin", bytes);
			writeEntry(archive, "empty.bin", new byte[0]);
		}
		assertContent(readablePath(target, layout), options,
				Map.of("folder/payload.bin", bytes, "empty.bin", new byte[0]));
	}

	private static Stream<Arguments> emptyConfigurations() {
		return Stream.of(Zip64Mode.AUTO, Zip64Mode.ALWAYS).flatMap(mode ->
				Stream.of(Layout.values()).map(layout -> Arguments.of(mode, layout)));
	}

	@ParameterizedTest(name = "empty {0}, {1}")
	@MethodSource("emptyConfigurations")
	void createsEmptyArchive(final Zip64Mode mode, final Layout layout) throws Exception {
		Path target = this.directory.resolve("empty.zip");
		ZipOptions options = options(CompressionAlgorithm.STORE, mode, layout, Encryption.NONE);
		try (ArchiveFile ignored = ArchiveFile.zipFile(new LocalDataFile(target.toString(), "rw"), options)) {
			// Closing CREATE writes the archive footer even without entries.
		}
		try (ArchiveFile archive = ArchiveFile.zipFile(
				new LocalDataFile(readablePath(target, layout).toString(), "r"), options)) {
			assertTrue(archive.entry("missing").isEmpty());
		}
		if (layout == Layout.SINGLE) {
			assertEquals(mode == Zip64Mode.ALWAYS ? 98L : 22L, Files.size(target));
			try (ZipFile archive = new ZipFile(target.toFile())) {
				assertEquals(0, archive.size());
			}
		}
	}

	@ParameterizedTest(name = ".001 slice size {0}")
	@ValueSource(ints = {1, 7, 31})
	void readsZip64AesArchiveWhoseHeadersCrossNumberedSlices(final int sliceSize) throws Exception {
		Path target = this.directory.resolve("tiny.zip");
		byte[] bytes = {1, 2, 3, 4, 5};
		ZipOptions options = ZipOptions.newBuilder().splitArchive(true, sliceSize)
				.splitType(ZipOptions.SplitType.NUMBERED).zip64Mode(Zip64Mode.ALWAYS).aesCrypto(128).build();
		try (ArchiveFile archive = ArchiveFile.zipFile(new LocalDataFile(target.toString(), "rw"),
				archiveOptions(), options)) {
			writeEntry(archive, "tiny.txt", bytes);
		}
		assertContent(readablePath(target, Layout.NUMBERED), options, Map.of("tiny.txt", bytes));
	}

	@Test
	void writtenUtf8ArchiveIsReadableByJdk() throws Exception {
		Path target = this.directory.resolve("jdk-readable.zip");
		String name = "目录/条目.txt";
		byte[] bytes = "UTF-8 ZIP compatibility".getBytes(StandardCharsets.UTF_8);
		try (ArchiveFile archive = ArchiveFile.zipFile(new LocalDataFile(target.toString(), "rw"),
				ZipOptions.newBuilder().build())) {
			writeEntry(archive, name, bytes);
		}
		try (ZipFile archive = new ZipFile(target.toFile());
		     InputStream input = archive.getInputStream(archive.getEntry(name))) {
			assertArrayEquals(bytes, input.readAllBytes());
		}
	}

	@Test
	void finishesEmptyZipOnCallerStream() throws Exception {
		var destination = new ByteArrayOutputStream() {
			@Override
			public void close() {
				fail("ZIP writer closed the caller's stream");
			}
		};

		byte[] finished;
		try (var writer = new ZipArchiveOutputStream(destination, archiveOptions(), ZipOptions.newBuilder().build())) {
			writer.finish();
			finished = destination.toByteArray();

			Path snapshot = Files.write(directory.resolve("empty-stream.zip"), finished);
			try (var zip = new ZipFile(snapshot.toFile())) {
				assertEquals(0, zip.size());
			}

			writer.finish();
		}
		assertArrayEquals(finished, destination.toByteArray());
	}

	@Test
	void writesFileToCallerStream() throws Exception {
		String name = "docs/report.txt";
		byte[] content = "第一行\nsecond line\n".getBytes(StandardCharsets.UTF_8);
		var entry = ArchiveEntry.newBuilder().entryPath(name).entryType(EntryType.FILE)
				.uncompressedSize(content.length).build();
		var destination = new ByteArrayOutputStream();

		try (var writer = new ZipArchiveOutputStream(destination, archiveOptions(), ZipOptions.newBuilder().build())) {
			writer.writeEntry(entry, new ByteArrayInputStream(content));
			writer.finish();

			byte[] archive = destination.toByteArray();
			try (var sequential = new ZipInputStream(new ByteArrayInputStream(archive))) {
				var local = sequential.getNextEntry();
				assertNotNull(local);
				assertEquals(name, local.getName());
				assertArrayEquals(content, sequential.readAllBytes());
				assertNull(sequential.getNextEntry());
			}

			Path snapshot = Files.write(directory.resolve("one-entry.zip"), archive);
			try (var indexed = new ZipFile(snapshot.toFile())) {
				assertEquals(1, indexed.size());
				var member = indexed.getEntry(name);
				assertNotNull(member);
				assertEquals(content.length, member.getSize());
				try (var body = indexed.getInputStream(member)) {
					assertArrayEquals(content, body.readAllBytes());
				}
			}
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {2, 4})
	void rejectsMismatchedStreamEntrySize(final int declaredSize) throws Exception {
		var entry = ArchiveEntry.newBuilder().entryPath("file.bin").entryType(EntryType.FILE)
				.uncompressedSize(declaredSize).build();
		var destination = new ByteArrayOutputStream();
		try (var writer = new ZipArchiveOutputStream(destination, archiveOptions(), ZipOptions.newBuilder().build())) {
			var input = new ByteArrayInputStream(new byte[]{1, 2, 3});
			assertThrows(IOException.class, () -> writer.writeEntry(entry, input));
			assertThrows(IOException.class, writer::finish);
		}
		assertEquals(0, destination.size());
	}

	@ParameterizedTest
	@ValueSource(strings = {"STORE", "DEFLATE"})
	void indexesSuccessiveStreamEntries(final String method) throws Exception {
		var options = ZipOptions.newBuilder().compressionAlgorithm(CompressionAlgorithm.valueOf(method)).build();
		byte[] content = payload(120017);
		var destination = new ByteArrayOutputStream();
		try (var writer = new ZipArchiveOutputStream(destination, archiveOptions(), options)) {
			var first = ArchiveEntry.newBuilder().entryPath("unknown.bin").entryType(EntryType.FILE).build();
			var input = new ByteArrayInputStream(content) {
				@Override
				public void close() {
					fail("ZIP writer closed the caller's input");
				}
			};
			writer.writeEntry(first, input);
			var second = ArchiveEntry.newBuilder().entryPath("empty.bin").entryType(EntryType.FILE)
					.uncompressedSize(0).build();
			writer.writeEntry(second, new ByteArrayInputStream(new byte[0]));
		}
		Path snapshot = Files.write(directory.resolve("two-entries.zip"), destination.toByteArray());
		try (var zip = new ZipFile(snapshot.toFile())) {
			assertEquals(2, zip.size());
			var first = zip.getEntry("unknown.bin");
			assertNotNull(first);
			assertEquals(method.equals("STORE") ? ZipEntry.STORED : ZipEntry.DEFLATED,
					first.getMethod());
			try (var input = zip.getInputStream(first)) {
				assertArrayEquals(content, input.readAllBytes());
			}
			var second = zip.getEntry("empty.bin");
			assertNotNull(second);
			try (var input = zip.getInputStream(second)) {
				assertEquals(-1, input.read());
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = Encryption.class, names = {"STANDARD", "AES", "STRONG"})
	void writesPasswordEncryptedEntryToCallerStream(final Encryption encryption) throws Exception {
		String name = "docs/report.bin";
		byte[] bytes = payload(8193);
		ZipOptions zipOptions = options(CompressionAlgorithm.DEFLATE, Zip64Mode.AUTO, Layout.SINGLE, encryption);
		PasswordProvider passwords = PasswordProvider.fixed(PASSWORD.toCharArray());
		List<PasswordRequest> requests = new ArrayList<>();
		ArchiveOptions options = ArchiveOptions.newBuilder().passwordProvider(request -> {
			requests.add(request);
			return passwords.credentials(request);
		}).build();
		var entry = ArchiveEntry.newBuilder().entryPath(name).entryType(EntryType.FILE)
				.uncompressedSize(bytes.length).build();
		var destination = new ByteArrayOutputStream();
		try (var writer = new ZipArchiveOutputStream(destination, options, zipOptions)) {
			writer.writeEntry(entry, new ByteArrayInputStream(bytes));
			writer.finish();
		}

		assertEquals(1, requests.size());
		PasswordRequest request = requests.get(0);
		assertEquals(PasswordPurpose.WRITE_ENTRY, request.getPurpose());
		assertEquals("", request.getArchivePath());
		assertEquals(name, request.getEntryPath());
		byte[] encoded = destination.toByteArray();
		assertEquals(1, encoded[6] & 1, "local header must mark the entry as encrypted");
		Path archive = Files.write(directory.resolve("encrypted-stream.zip"), encoded);
		assertContent(archive, zipOptions, Map.of(name, bytes));
	}
}
