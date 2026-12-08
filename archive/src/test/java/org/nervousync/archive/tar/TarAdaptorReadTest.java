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

package org.nervousync.archive.tar;

import jakarta.annotation.Nonnull;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.tar.TarUtils;
import org.apache.commons.compress.compressors.CompressorStreamFactory;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.enumerations.OverrideMode;
import org.nervousync.archive.enumerations.UnsafePolicy;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Random;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class TarAdaptorReadTest {
	@TempDir
	Path directory;

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void readsIndependentBoundedStreams(@Nonnull CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("sample");
		byte[] content = new byte[513];
		new Random(17).nextBytes(content);
		try (OutputStream raw = Files.newOutputStream(archive);
		     TarArchiveOutputStream output = new TarArchiveOutputStream(encode(raw, framing))) {
			writeEntry(output, "first", content);
			writeEntry(output, "empty", new byte[0]);
			writeEntry(output, "nested/last", new byte[]{41, 42});
		}
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r");
		     TarAdaptor adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing));
		     ResourceReader lastReader = adaptor.openReader(adaptor.entry("nested/last").orElseThrow()).orElseThrow();
		     InputStream last = lastReader.openStream()) {
			assertEquals(41, last.read());
			try (ResourceReader firstReader = adaptor.openReader(adaptor.entry("first").orElseThrow()).orElseThrow();
			     InputStream first = firstReader.openStream()) {
				assertArrayEquals(content, first.readAllBytes());
			}
			assertEquals(42, last.read());
			assertEquals(-1, last.read());
			try (ResourceReader emptyReader = adaptor.openReader(adaptor.entry("empty").orElseThrow()).orElseThrow();
			     InputStream empty = emptyReader.openStream()) {
				assertEquals(-1, empty.read());
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP"})
	void indexesSlashTerminatedV7Directory(CompressionFraming framing) throws Exception {
		// GNU tar --format=v7 fixture with the directory type changed to NUL and its checksum updated.
		// Both tree/ and tree/item have a NUL type flag.
		byte[] compressed = Base64.getDecoder().decode(
				"H4sIAAAAAAAC/yspSk3VZ6AtMAACc1NTMA0E6DQWtqkJkFJgGAU0ByWg+M8sSc2lcfybmZjgiX8jtPg3MzI1G"
						+ "41/eoD87NEwGAWjYBSMgpEIAAgfJCsACgAA");
		Path file = writeFixture("v7", compressed, framing);
		try (var source = new LocalDataFile(file.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			var tree = adaptor.entry("tree/").orElseThrow();
			assertEquals(EntryType.DIRECTORY, tree.getEntryType());
			assertTrue(adaptor.openReader(tree).isEmpty());
			assertEquals(EntryType.FILE, adaptor.entry("tree/item").orElseThrow().getEntryType());
			assertContents(adaptor, "tree/item", new byte[]{'o', 'k'});
			Path output = directory.resolve("out");
			adaptor.extract(output, ExtractOptions.newBuilder().build());
			assertTrue(Files.isDirectory(output.resolve("tree")));
			assertEquals("ok", Files.readString(output.resolve("tree/item")));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void ignoresDirectoryCapacitySizeWhenIndexingFollowingEntry(boolean paxSize) throws Exception {
		Path archive = directory.resolve("directory-capacity-" + paxSize + ".tar");
		try (var output = Files.newOutputStream(archive)) {
			if (paxSize) {
				byte[] pax = "13 size=1024\n".getBytes(StandardCharsets.US_ASCII);
				rawMember(output, "PaxHeaders/folder", 'x', pax, pax.length);
			}
			rawMember(output, "folder/", '5', new byte[0], paxSize ? 0 : 1024);
			rawMember(output, "folder/item", '0', new byte[]{'o', 'k'}, 2);
			output.write(new byte[1024]);
		}

		Path extracted = directory.resolve("directory-capacity-out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var folder = adaptor.entry("folder/").orElseThrow();
			assertEquals(EntryType.DIRECTORY, folder.getEntryType());
			assertEquals(0, folder.getUncompressedSize());
			assertTrue(adaptor.openReader(folder).isEmpty());
			assertContents(adaptor, "folder/item", new byte[]{'o', 'k'});
			adaptor.extract(extracted, ExtractOptions.newBuilder().build());
		}
		assertTrue(Files.isDirectory(extracted.resolve("folder")));
		assertEquals("ok", Files.readString(extracted.resolve("folder/item")));
	}

	@ParameterizedTest
	@ValueSource(strings = {"11 size=-1\n", "12 size=bad\n", "28 size=9223372036854775808\n"})
	void rejectsMalformedPaxSizeForDirectory(String record) throws Exception {
		Path archive = directory.resolve("invalid-directory-size.tar");
		try (var output = Files.newOutputStream(archive)) {
			byte[] pax = record.getBytes(StandardCharsets.US_ASCII);
			rawMember(output, "PaxHeaders/folder", 'x', pax, pax.length);
			rawMember(output, "folder/", '5', new byte[0], 0);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(),
						TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
					adaptor.entry("folder/");
				}
			});
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP"})
	void usesGnuBinaryModificationTimesForNewerExtraction(CompressionFraming framing) throws Exception {
		// GNU tar --format=gnu --blocking-factor=1, with --mtime=@-123456789 and --mtime=@8589934592.
		byte[] compressed = Base64.getDecoder().decode(
				"H4sIAAAAAAAC/0tNLMqpZKAtMAACMxMTMA0E6DQQmDL8h4IfS4xeGxgaGwGlFQwY6ABKi0sSixQUGEYoSMssKi5hGA"
						+ "UjFeQklqQyDHj+N2NogChlgqg3NTc2Hs3/9ADFqcn5eSmj+WAUjIJRMApGGgAA33XtNQAMAAA=");
		Path file = writeFixture("binary-mtime", compressed, framing);
		Path output = Files.createDirectory(directory.resolve("out"));
		FileTime existingTime = FileTime.from(Instant.parse("2000-01-01T00:00:00Z"));
		for (String name : Arrays.asList("early", "late")) {
			Files.setLastModifiedTime(Files.writeString(output.resolve(name), "existing"), existingTime);
		}
		try (var source = new LocalDataFile(file.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			assertEquals(Instant.ofEpochSecond(-123_456_789L), adaptor.entry("early").orElseThrow().getLastModified());
			assertEquals(Instant.ofEpochSecond(1L << 33), adaptor.entry("late").orElseThrow().getLastModified());
			assertContents(adaptor, "early", "first".getBytes(StandardCharsets.US_ASCII));
			assertContents(adaptor, "late", "second".getBytes(StandardCharsets.US_ASCII));
			adaptor.extract(output, ExtractOptions.newBuilder().overrideMode(OverrideMode.NEWER)
					.preserveLastModified(false).build());
		}
		assertEquals("existing", Files.readString(output.resolve("early")));
		assertEquals("second", Files.readString(output.resolve("late")));
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP"})
	void restoresOldGnuAccessTimes(CompressionFraming framing) throws Exception {
		// Regular members from GNU tar --format=gnu, with and without --incremental.
		// The third member uses the same incremental header with an explicit octal zero atime.
		byte[] compressed = Base64.getDecoder().decode(
				"H4sIAAAAAAAC/+3VwQrDIAwG4DyKj5BoNM/jqrDTOqx7/7leCr0V2qE03yViIJLDjyVPc0k5wYWwCcxrbfa1aT2x1g"
						+ "mz/d0TBRYwCH/wWWosxpw+l7xDK8GLyHb2DJ1JsUZQtxUfS37Va984nH8Ucn7w/A9C839v+T1PT+gs/0QoPHj+t+VQ"
						+ "/3+llFK9+QLcyVhgABAAAA==");
		Path archive = writeFixture("gnu-times", compressed, framing);
		Instant recorded = Instant.ofEpochSecond(1_795_943_423L);
		Path output = directory.resolve("out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			var entry = adaptor.entry("recorded").orElseThrow();
			assertEquals(recorded, entry.getLastAccessTime());
			assertEquals(Instant.parse("2001-01-01T00:00:00Z"), entry.getLastModified());
			assertNull(entry.getCreationTime());
			assertNull(adaptor.entry("absent").orElseThrow().getLastAccessTime());
			assertEquals(Instant.EPOCH, adaptor.entry("epoch").orElseThrow().getLastAccessTime());
			adaptor.extract(output, ExtractOptions.newBuilder().preserveLastModified(true).build());
		}
		// Inspect attributes before reading the extracted file can update its atime.
		assertEquals(recorded, Files.readAttributes(output.resolve("recorded"), BasicFileAttributes.class)
				.lastAccessTime().toInstant());
		assertEquals("data", Files.readString(output.resolve("recorded")));
	}

	private Path writeFixture(String filename, byte[] compressed, CompressionFraming framing) throws IOException {
		Path file = directory.resolve(filename);
		if (framing == CompressionFraming.GZIP) {
			Files.write(file, compressed);
		} else {
			try (var input = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
				Files.copy(input, file);
			}
		}
		return file;
	}

	@ParameterizedTest(name = "{0}")
	@CsvSource({"unsigned,0,true", "signed,-256,true", "off-by-one,-255,false"})
	void checksNonAsciiHeaderChecksum(String variant, int adjustment, boolean accepted) throws Exception {
		String name = "caf\u00e9";
		byte[] body = {42};
		var bytes = new ByteArrayOutputStream();
		try (var tar = new TarArchiveOutputStream(bytes, StandardCharsets.ISO_8859_1.name())) {
			var entry = new TarArchiveEntry(name);
			entry.setUserName("");
			entry.setGroupName("");
			entry.setModTime(0L);
			entry.setSize(body.length);
			tar.putArchiveEntry(entry);
			tar.write(body);
			tar.closeArchiveEntry();
		}
		byte[] data = bytes.toByteArray();
		// The only high-bit header byte is Latin-1 e-acute: 233 unsigned and -23 signed.
		assertEquals(0xe9, Byte.toUnsignedInt(data[3]));
		long standard = TarUtils.parseOctal(data, 148, 8);
		TarUtils.formatCheckSumOctalBytes(standard + adjustment, data, 148, 8);
		Path path = Files.write(directory.resolve(variant + ".tar"), data);
		var options = ArchiveOptions.newBuilder().strict(true).charset(StandardCharsets.ISO_8859_1).build();
		try (var source = new LocalDataFile(path.toString(), "r")) {
			if (accepted) {
				try (var adaptor = new TarAdaptor(source, options, TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
					assertContents(adaptor, name, body);
				}
			} else {
				assertThrows(IOException.class, () -> {
					try (var adaptor = new TarAdaptor(source, options, TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
						adaptor.entry(name);
					}
				});
			}
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"checksum", "shortHeader", "shortPayload", "shortPadding"})
	void rejectsCorruptionDuringReadIndexing(String damage) throws Exception {
		Path archive = directory.resolve("damaged.tar");
		try (TarArchiveOutputStream output = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeEntry(output, "first", new byte[]{1, 2, 3});
		}
		byte[] bytes = Files.readAllBytes(archive);
		switch (damage) {
			case "checksum":
				bytes[100] ^= 1;
				break;
			case "shortHeader":
				bytes = Arrays.copyOf(bytes, 511);
				break;
			case "shortPayload":
				bytes = Arrays.copyOf(bytes, 514);
				break;
			case "shortPadding":
				bytes = Arrays.copyOf(bytes, 1023);
				break;
			default:
				throw new AssertionError(damage);
		}
		Files.write(archive, bytes);
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r")) {
			ArchiveOptions options = ArchiveOptions.newBuilder().strict(true).build();
			assertThrows(IOException.class, () -> new TarAdaptor(source, options, TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW)));
		}
	}

	@Test
	void usesOnlyIndexedFileBoundaries() throws Exception {
		Path archive = directory.resolve("reader.tar");
		try (TarArchiveOutputStream output = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeEntry(output, "payload", new byte[]{41, 42});
		}
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r");
		     TarAdaptor adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var absent = ArchiveEntry.newBuilder().entryPath("absent").uncompressedSize(0).build();
			assertTrue(adaptor.openReader(absent).isEmpty());
			var shorter = ArchiveEntry.newBuilder().entryPath("payload").uncompressedSize(1).build();
			try (ResourceReader reader = adaptor.openReader(shorter).orElseThrow(); InputStream input = reader.openStream()) {
				assertArrayEquals(new byte[]{41, 42}, input.readAllBytes());
			}
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"GNU", "PAX"})
	void indexesLongNamesAndLinkTargets(String format) throws Exception {
		Path archive = directory.resolve("long.tar.gz");
		String name = "dir/" + "子".repeat(190);
		String target = "target/" + "目".repeat(190);
		byte[] payload = new byte[513];
		new Random(29).nextBytes(payload);
		try (OutputStream sink = encode(Files.newOutputStream(archive), CompressionFraming.GZIP);
		     TarArchiveOutputStream output = new TarArchiveOutputStream(sink, "UTF-8")) {
			output.setLongFileMode(format.equals("GNU") ? TarArchiveOutputStream.LONGFILE_GNU : TarArchiveOutputStream.LONGFILE_POSIX);
			writeEntry(output, name, payload);
			var link = new TarArchiveEntry(name + "-link", (byte) '2');
			link.setLinkName(target);
			output.putArchiveEntry(link);
			output.closeArchiveEntry();
			writeEntry(output, "tail", new byte[]{91});
		}
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r");
		     TarAdaptor adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.GZIP))) {
			assertContents(adaptor, name, payload);
			var link = adaptor.entry(name + "-link").orElseThrow();
			assertEquals(target, link.getLinkTarget());
			assertTrue(adaptor.openReader(link).isEmpty());
			assertContents(adaptor, "tail", new byte[]{91});
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void indexesOptionalPaxTimesWithLocalAndGlobalScope(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("times");
		try (OutputStream raw = Files.newOutputStream(archive); OutputStream output = encode(raw, framing)) {
			writeTimeHeader(output, 'g', "11 atime=0\n30 LIBARCHIVE.creationtime=12\n");
			writeTimeHeader(output, 'x', "15 atime=-0.25\n39 LIBARCHIVE.creationtime=0.123456789\n");
			rawMember(output, "override", '0', new byte[]{1}, 1);
			rawMember(output, "inherited", '0', new byte[0], 0);
			writeTimeHeader(output, 'x', "9 atime=\n28 LIBARCHIVE.creationtime=\n");
			rawMember(output, "masked", '0', new byte[0], 0);
			rawMember(output, "restored", '0', new byte[0], 0);
			writeTimeHeader(output, 'g', "9 atime=\n28 LIBARCHIVE.creationtime=\n");
			writeTimeHeader(output, 'x', "12 ctime=42\n");
			rawMember(output, "tail", '0', new byte[]{2}, 1);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor =
				     new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(),
						     org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			var local = adaptor.entry("override").orElseThrow();
			assertEquals(Instant.ofEpochSecond(-1, 750_000_000), local.getLastAccessTime());
			assertEquals(Instant.ofEpochSecond(0, 123_456_789), local.getCreationTime());
			for (String name : new String[]{"inherited", "restored"}) {
				var entry = adaptor.entry(name).orElseThrow();
				assertEquals(Instant.EPOCH, entry.getLastAccessTime());
				assertEquals(Instant.ofEpochSecond(12), entry.getCreationTime());
			}
			for (String name : new String[]{"masked", "tail"}) {
				var entry = adaptor.entry(name).orElseThrow();
				assertNull(entry.getLastAccessTime());
				assertNull(entry.getCreationTime());
			}
			assertContents(adaptor, "override", new byte[]{1});
			assertContents(adaptor, "tail", new byte[]{2});
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"13 atime=bad\n", "31 LIBARCHIVE.creationtime=1e3\n"})
	void rejectsMalformedOptionalPaxTime(String record) throws Exception {
		Path archive = directory.resolve("invalid-time.tar");
		try (var output = Files.newOutputStream(archive)) {
			writeTimeHeader(output, 'x', record);
			rawMember(output, "item", '0', new byte[0], 0);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(),
						TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
					adaptor.entry("item");
				}
			});
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP"})
	void appliesLocalPaxAccessTimeToOldGnuMembers(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("mixed-times");
		try (var raw = Files.newOutputStream(archive);
		     var output = encode(raw, framing)) {
			writeOldGnuMemberWithAccessTime(output, "base", 12);
			writeTimeHeader(output, 'g', "12 atime=34\n");
			writeTimeHeader(output, 'x', "14 atime=56.5\n");
			writeOldGnuMemberWithAccessTime(output, "override", 12);
			writeTimeHeader(output, 'x', "9 atime=\n");
			writeOldGnuMemberWithAccessTime(output, "masked", 12);
			writeOldGnuMemberWithAccessTime(output, "inherited", 12);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			assertEquals(Instant.ofEpochSecond(12), adaptor.entry("base").orElseThrow().getLastAccessTime());
			assertEquals(Instant.ofEpochSecond(56, 500_000_000), adaptor.entry("override").orElseThrow().getLastAccessTime());
			assertEquals(Instant.ofEpochSecond(34), adaptor.entry("inherited").orElseThrow().getLastAccessTime());
			assertNull(adaptor.entry("masked").orElseThrow().getLastAccessTime());
		}
	}

	private static void writeOldGnuMemberWithAccessTime(OutputStream output, String name, long seconds) throws IOException {
		byte[] header = new byte[512];
		new TarArchiveEntry(name).writeEntryHeader(header);
		byte[] magic = "ustar  \0".getBytes(StandardCharsets.US_ASCII);
		System.arraycopy(magic, 0, header, 257, magic.length);
		TarUtils.formatLongOctalBytes(seconds, header, 345, 12);
		Arrays.fill(header, 148, 156, (byte) ' ');
		TarUtils.formatCheckSumOctalBytes(TarUtils.computeCheckSum(header), header, 148, 8);
		output.write(header);
	}

	@ParameterizedTest
	@CsvSource({
			"0.0000000009,0,0",
			"-0.00000000001,-1,999999999",
			"-1.9999999999,-2,0",
			"-0.123456789000,-1,876543211"
	})
	void floorsPaxModificationTimeToNanoseconds(String decimal, long seconds, int nanos) throws Exception {
		Path archive = directory.resolve("fractional-time.tar");
		String field = "mtime=" + decimal + "\n";
		// Each record here has a two-digit length prefix and one separating space.
		try (var output = Files.newOutputStream(archive)) {
			writeTimeHeader(output, 'x', (field.length() + 3) + " " + field);
			rawMember(output, "member", '0', new byte[0], 0);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			assertEquals(Instant.ofEpochSecond(seconds, nanos), adaptor.entry("member").orElseThrow().getLastModified());
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP"})
	void comparesFlooredPaxTimeDuringNewerExtraction(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("newer.tar");
		try (var raw = Files.newOutputStream(archive);
		     var output = encode(raw, framing)) {
			writeTimeHeader(output, 'g', "23 mtime=-1.9999999999\n");
			rawMember(output, "equal", '0', new byte[]{1}, 1);
			rawMember(output, "older", '0', new byte[]{2}, 1);
			output.write(new byte[1024]);
		}
		Path destination = Files.createDirectory(directory.resolve("out"));
		Path equal = Files.write(destination.resolve("equal"), new byte[]{8});
		Path older = Files.write(destination.resolve("older"), new byte[]{9});
		FileTime equalTime = FileTime.from(Instant.ofEpochSecond(-2));
		FileTime olderTime = FileTime.from(Instant.ofEpochSecond(-3));
		Files.setLastModifiedTime(equal, equalTime);
		Files.setLastModifiedTime(older, olderTime);
		Assumptions.assumeTrue(equalTime.equals(Files.getLastModifiedTime(equal))
				&& olderTime.equals(Files.getLastModifiedTime(older)), "Pre-epoch timestamps required");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var file = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), framing)) {
			file.extract(destination, ExtractOptions.newBuilder().overrideMode(OverrideMode.NEWER)
					.preserveLastModified(false).build());
		}
		assertArrayEquals(new byte[]{8}, Files.readAllBytes(equal));
		assertArrayEquals(new byte[]{2}, Files.readAllBytes(older));
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void rejectsPaxModificationTimeOutsideInstantRange(boolean beforeMinimum) throws Exception {
		String decimal = beforeMinimum
				? Instant.MIN.getEpochSecond() + ".0000000001"
				: Long.toString(Instant.MAX.getEpochSecond() + 1);
		String field = "mtime=" + decimal + "\n";
		Path archive = directory.resolve("out-of-range.tar");
		try (var output = Files.newOutputStream(archive)) {
			writeTimeHeader(output, 'x', (field.length() + 3) + " " + field);
			rawMember(output, "member", '0', new byte[0], 0);
			output.write(new byte[1024]);
		}
		try (var source = new LocalDataFile(archive.toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
						TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
					adaptor.entry("member");
				}
			});
		}
	}

	private static void writeTimeHeader(OutputStream output, char kind, String records) throws IOException {
		byte[] body = records.getBytes(StandardCharsets.US_ASCII);
		rawMember(output, "times", kind, body, body.length);
	}

	@Test
	void indexesPaxSizeBeforeLocatingNextHeader() throws Exception {
		Path archive = directory.resolve("size.tar");
		byte[] payload = new byte[513];
		new Random(17).nextBytes(payload);
		try (OutputStream output = Files.newOutputStream(archive)) {
			rawMember(output, "Global", 'g', "15 comment=abc\n".getBytes(StandardCharsets.US_ASCII), 15);
			byte[] local = "12 size=513\n".getBytes(StandardCharsets.US_ASCII);
			rawMember(output, "Local", 'x', local, local.length);
			rawMember(output, "first", '0', payload, 0);
			rawMember(output, "tail", '0', new byte[]{17}, 1);
			output.write(new byte[1024]);
		}
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r");
		     TarAdaptor adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			assertContents(adaptor, "first", payload);
			assertContents(adaptor, "tail", new byte[]{17});
			assertTrue(adaptor.entry("Global").isEmpty() && adaptor.entry("Local").isEmpty());
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void extractsOptionalTimesForFileAndDirectory(boolean preserve) throws Exception {
		Path archive = directory.resolve("timestamps.tar");
		String times = "20 mtime=1600000000\n20 atime=1500000000\n38 LIBARCHIVE.creationtime=1400000000\n";
		try (OutputStream output = Files.newOutputStream(archive)) {
			writeTimeHeader(output, 'x', times);
			rawMember(output, "folder/", '5', new byte[0], 0);
			writeTimeHeader(output, 'x', times);
			rawMember(output, "folder/item", '0', new byte[]{42}, 1);
			output.write(new byte[1024]);
		}
		Path root = Files.createDirectory(directory.resolve("out"));
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.extract(root, ExtractOptions.newBuilder().preserveLastModified(preserve).build());
		}

		FileTime modified = FileTime.from(Instant.ofEpochSecond(1_600_000_000L));
		FileTime accessed = FileTime.from(Instant.ofEpochSecond(1_500_000_000L));
		FileTime created = FileTime.from(Instant.ofEpochSecond(1_400_000_000L));
		Path folder = root.resolve("folder");
		Path file = folder.resolve("item");
		for (Path target : new Path[]{folder, file}) {
			BasicFileAttributes attrs = Files.readAttributes(target, BasicFileAttributes.class);
			if (preserve) {
				assertEquals(modified, attrs.lastModifiedTime(), target.toString());
				assertEquals(accessed, attrs.lastAccessTime(), target.toString());
				Path probe = target.equals(folder) ? Files.createDirectory(directory.resolve("probe-dir"))
						: Files.createFile(directory.resolve("probe-file"));
				Files.getFileAttributeView(probe, BasicFileAttributeView.class).setTimes(null, null, created);
				if (created.equals(Files.readAttributes(probe, BasicFileAttributes.class).creationTime())) {
					assertEquals(created, attrs.creationTime(), target.toString());
				}
			} else {
				assertNotEquals(modified, attrs.lastModifiedTime());
				assertNotEquals(accessed, attrs.lastAccessTime());
				assertNotEquals(created, attrs.creationTime());
			}
		}
		assertArrayEquals(new byte[]{42}, Files.readAllBytes(file));
	}

	@ParameterizedTest
	@ValueSource(strings = {"dangling", "shortPadding", "invalidLength", "invalidPathEncoding"})
	void rejectsInvalidIndexExtension(String damage) throws Exception {
		Path archive = directory.resolve("invalid.tar");
		byte[] body = "12 path=foo\n".getBytes(StandardCharsets.UTF_8);
		if (damage.equals("invalidLength")) body[0] = '9';
		if (damage.equals("invalidPathEncoding")) body[8] = (byte) 0xff;
		try (var output = Files.newOutputStream(archive)) {
			rawMember(output, "Local", 'x', body, body.length);
			if (!damage.equals("dangling")) rawMember(output, "first", '0', new byte[]{1}, 1);
			output.write(new byte[1024]);
		}
		if (damage.equals("shortPadding")) {
			try (var channel = java.nio.channels.FileChannel.open(archive, java.nio.file.StandardOpenOption.WRITE)) {
				channel.truncate(1023);
			}
		}
		try (LocalDataFile source = new LocalDataFile(archive.toString(), "r")) {
			assertThrows(IOException.class,
					() -> new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(),
							org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW)));
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void extractsRegularFileToExplicitDestination(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("sample");
		byte[] content = new byte[513];
		new Random(37).nextBytes(content);
		Instant modified = Instant.ofEpochSecond(1_600_000_000L);
		try (var raw = Files.newOutputStream(archive);
		     var tar = new TarArchiveOutputStream(encode(raw, framing))) {
			var file = new TarArchiveEntry("stored/name");
			file.setModTime(modified.toEpochMilli());
			file.setMode(0x1A0); // 0640
			file.setSize(content.length);
			tar.putArchiveEntry(file);
			tar.write(content);
			tar.closeArchiveEntry();
		}
		Path destination = directory.resolve("chosen/renamed.bin");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing));
		     var reader = adaptor.openReader(adaptor.entry("stored/name").orElseThrow()).orElseThrow()) {
			reader.extract(destination, ExtractOptions.newBuilder().preservePermissions(true).build());
			assertArrayEquals(content, Files.readAllBytes(destination));
			assertEquals(modified, Files.getLastModifiedTime(destination).toInstant());
			assertEquals(0x81A0, adaptor.entry("stored/name").orElseThrow().getUnixMode()); // 0100640
			if (Files.getFileStore(destination).supportsFileAttributeView("posix")) {
				assertEquals("rw-r-----", PosixFilePermissions.toString(Files.getPosixFilePermissions(destination)));
			}
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"NEVER", "ALWAYS", "NEWER-old", "NEWER-new", "NEWER-equal"})
	void respectsEntryOverrideWithPaxTime(String mode) throws Exception {
		Path archive = directory.resolve("time.tar");
		byte[] pax = "22 mtime=1600000000.5\n".getBytes(StandardCharsets.US_ASCII);
		Instant modified = Instant.ofEpochSecond(1_600_000_000L, 500_000_000L);
		try (var output = Files.newOutputStream(archive)) {
			rawMember(output, "local", 'x', pax, pax.length);
			rawMember(output, "member", '0', new byte[]{7}, 1);
			output.write(new byte[1024]);
		}
		Path target = Files.write(directory.resolve("target"), new byte[]{9});
		Files.setLastModifiedTime(target, FileTime.from(mode.endsWith("equal") ? modified :
				mode.endsWith("old") ? modified.minusSeconds(1) : modified.plusSeconds(1)));
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW));
		     var reader = adaptor.openReader(adaptor.entry("member").orElseThrow()).orElseThrow()) {
			assertEquals(modified, adaptor.entry("member").orElseThrow().getLastModified());
			reader.extract(target, ExtractOptions.newBuilder().overrideMode(OverrideMode.valueOf(mode.split("-")[0])).build());
			assertArrayEquals(new byte[]{(byte) (mode.equals("ALWAYS") || mode.endsWith("old") ? 7 : 9)}, Files.readAllBytes(target));
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1})
	void opensEmptyRawEntryOnlyWhenItsIndexedOffsetIsReachable(int missingBytes) throws Exception {
		Path archive = directory.resolve("sample.tar");
		try (OutputStream output = Files.newOutputStream(archive)) {
			rawMember(output, "head", '0', new byte[]{7}, 1);
			rawMember(output, "empty", '0', new byte[0], 0);
			output.write(new byte[1024]);
		}
		long emptyBodyOffset = 3L * 512;
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW));
		     var reader = adaptor.openReader(adaptor.entry("empty").orElseThrow()).orElseThrow()) {
			try (var channel = java.nio.channels.FileChannel.open(archive, java.nio.file.StandardOpenOption.WRITE)) {
				channel.truncate(emptyBodyOffset - missingBytes);
			}
			if (missingBytes == 0) {
				try (InputStream input = reader.openStream()) {
					assertEquals(-1, input.read());
				}
			} else {
				assertThrows(java.io.EOFException.class, reader::openStream);
			}
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {1024, 1025, 1535, 1536})
	void lenientRawIndexRequiresCompletePayloadAndPadding(int fileLength) throws Exception {
		Path archive = directory.resolve("raw.tar");
		byte[] payload = new byte[513];
		try (OutputStream output = Files.newOutputStream(archive)) {
			rawMember(output, "item", '0', payload, payload.length);
		}
		try (var channel = java.nio.channels.FileChannel.open(archive, java.nio.file.StandardOpenOption.WRITE)) {
			channel.truncate(fileLength);
		}
		var options = ArchiveOptions.newBuilder().strict(false).build();
		var tar = TarOptions.newBuilder().build();
		try (var source = new LocalDataFile(archive.toString(), "r")) {
			if (fileLength == 1536) {
				try (var adaptor = new TarAdaptor(source, options, tar, org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
					assertContents(adaptor, "item", payload);
				}
			} else {
				assertThrows(java.io.EOFException.class,
						() -> new TarAdaptor(source, options, tar, org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW)));
			}
		}
	}

	@Test
	void failedExtractionLeavesTargetUnchanged() throws Exception {
		Path archive = directory.resolve("sample");
		try (var output = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeEntry(output, "member", new byte[513]);
		}
		Path target = Files.write(directory.resolve("target"), new byte[]{3});
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW));
		     var reader = adaptor.openReader(adaptor.entry("member").orElseThrow()).orElseThrow()) {
			try (var channel = java.nio.channels.FileChannel.open(archive, java.nio.file.StandardOpenOption.WRITE)) {
				channel.truncate(513);
			}
			assertThrows(java.io.EOFException.class, () -> reader.extract(target, ExtractOptions.newBuilder().overrideMode(OverrideMode.ALWAYS).build()));
			assertArrayEquals(new byte[]{3}, Files.readAllBytes(target));
			try (var files = Files.list(directory)) {
				assertEquals(2, files.count());
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void wholeArchiveExtractsInOrderAndRestoresDirectories(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("samples");
		Instant modified = Instant.ofEpochSecond(1_600_000_000L);
		byte[] content = new byte[513];
		new Random(83).nextBytes(content);
		try (var raw = Files.newOutputStream(archive);
		     var tar = new TarArchiveOutputStream(encode(raw, framing))) {
			writeEntry(tar, "kept", new byte[1025]);
			writeEntry(tar, "./nested/file", content);
			var folder = new TarArchiveEntry("nested/");
			folder.setModTime(modified.toEpochMilli());
			tar.putArchiveEntry(folder);
			tar.closeArchiveEntry();
			writeEntry(tar, "empty", new byte[0]);
			writeEntry(tar, "empty-dir/", new byte[0]);
			writeEntry(tar, "tail", new byte[]{42});
		}
		Path root = Files.createDirectory(directory.resolve("out"));
		Files.write(root.resolve("kept"), new byte[]{7});
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source,
				ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			adaptor.extract(root, ExtractOptions.newBuilder().overrideMode(OverrideMode.NEVER).build());
		}
		assertArrayEquals(content, Files.readAllBytes(root.resolve("nested/file")));
		assertArrayEquals(new byte[]{7}, Files.readAllBytes(root.resolve("kept")));
		assertArrayEquals(new byte[]{42}, Files.readAllBytes(root.resolve("tail")));
		assertEquals(0, Files.size(root.resolve("empty")));
		assertTrue(Files.isDirectory(root.resolve("empty-dir")));
		assertEquals(modified, Files.getLastModifiedTime(root.resolve("nested")).toInstant());
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void wholeArchiveDoesNotCreateLinks(boolean skip) throws Exception {
		Path archive = directory.resolve("links.tar");
		try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			var link = new TarArchiveEntry("alias", (byte) '2');
			link.setLinkName("tail");
			tar.putArchiveEntry(link);
			tar.closeArchiveEntry();
			writeEntry(tar, "tail", new byte[]{8});
		}
		Path root = directory.resolve("out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source,
				ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var options = ExtractOptions.newBuilder().unsafePolicy(skip ? UnsafePolicy.SKIP : UnsafePolicy.REJECT)
					.continueOnError(true).build();
			if (skip) {
				adaptor.extract(root, options);
				assertArrayEquals(new byte[]{8}, Files.readAllBytes(root.resolve("tail")));
			} else {
				assertThrows(IOException.class, () -> adaptor.extract(root, options));
			}
			assertTrue(Files.notExists(root.resolve("alias"), LinkOption.NOFOLLOW_LINKS));
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void extractsForwardAndChainedHardLinks(CompressionFraming framing) throws Exception {
		Path archive = directory.resolve("links");
		try (var raw = Files.newOutputStream(archive);
		     var tar = new TarArchiveOutputStream(encode(raw, framing))) {
			writeHardLink(tar, "nested/first", "second");
			writeHardLink(tar, "second", "./payload");
			writeEntry(tar, "payload", new byte[]{31, 32});
			writeHardLink(tar, "last", "payload");
		}
		Path root = Files.createDirectory(directory.resolve("out"));
		Files.write(root.resolve("second"), new byte[]{99});
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			adaptor.extract(root, ExtractOptions.newBuilder().allowHardLinks(true).overrideMode(OverrideMode.ALWAYS).build());
		}
		assertArrayEquals(new byte[]{31, 32}, Files.readAllBytes(root.resolve("payload")));
		for (String alias : new String[]{"nested/first", "second", "last"}) {
			assertTrue(Files.isSameFile(root.resolve(alias), root.resolve("payload")), alias);
		}
	}

	@ParameterizedTest
	@EnumSource(UnsafePolicy.class)
	void enforcesHardLinkPolicy(UnsafePolicy policy) throws Exception {
		for (String scenario : new String[]{"disabled", "missing", "cycle", "skipped-file"}) {
			Path archive = directory.resolve(scenario + ".tar");
			try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
				writeHardLink(tar, "alias", "target");
				if (scenario.equals("cycle")) {
					writeHardLink(tar, "target", "alias");
				} else if (!scenario.equals("missing")) {
					writeEntry(tar, "target", new byte[]{4});
				}
			}
			Path root = Files.createDirectory(directory.resolve(scenario));
			if (scenario.equals("skipped-file") || scenario.equals("missing")) {
				Files.write(root.resolve("target"), new byte[]{7});
			}
			try (var source = new LocalDataFile(archive.toString(), "r");
			     var adaptor = new TarAdaptor(source,
					ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
				var options = ExtractOptions.newBuilder().allowHardLinks(!scenario.equals("disabled"))
						.unsafePolicy(policy).continueOnError(true).overrideMode(OverrideMode.NEVER).build();
				if (policy == UnsafePolicy.REJECT) {
					assertThrows(IOException.class, () -> adaptor.extract(root, options), scenario);
				} else {
					adaptor.extract(root, options);
				}
				assertTrue(Files.notExists(root.resolve("alias")), scenario);
				if (scenario.equals("skipped-file") || scenario.equals("missing")) {
					assertArrayEquals(new byte[]{7}, Files.readAllBytes(root.resolve("target")), scenario);
				}
			}
		}
	}

	@ParameterizedTest
	@EnumSource(OverrideMode.class)
	void honorsHardLinkDestinationOverwriteMode(OverrideMode mode) throws Exception {
		Path archive = directory.resolve("overwrite.tar");
		try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeEntry(tar, "payload", new byte[]{1});
			writeHardLink(tar, "older", "payload");
			writeHardLink(tar, "newer", "payload");
		}
		Path root = Files.createDirectory(directory.resolve("out"));
		for (String name : new String[]{"older", "newer"}) {
			Path alias = Files.write(root.resolve(name), new byte[]{2});
			long seconds = name.equals("older") ? 1_500_000_000L : 1_700_000_000L;
			Files.setLastModifiedTime(alias, FileTime.from(Instant.ofEpochSecond(seconds)));
		}
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source,
				ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.extract(root, ExtractOptions.newBuilder().allowHardLinks(true).overrideMode(mode).build());
		}
		for (String name : new String[]{"older", "newer"}) {
			boolean replaced = mode == OverrideMode.ALWAYS || (mode == OverrideMode.NEWER && name.equals("older"));
			assertEquals(replaced, Files.isSameFile(root.resolve("payload"), root.resolve(name)), name);
			assertArrayEquals(new byte[]{(byte) (replaced ? 1 : 2)}, Files.readAllBytes(root.resolve(name)));
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void extractsRelativeSymbolicLinksAfterTheirTargets(CompressionFraming framing) throws Exception {
		requireSymbolicLinks();
		Path archive = directory.resolve("symbols");
		try (var raw = Files.newOutputStream(archive);
		     var tar = new TarArchiveOutputStream(encode(raw, framing))) {
			writeSymbolicLink(tar, "nested/alias", "../payload/file");
			writeSymbolicLink(tar, "folder", "payload");
			writeEntry(tar, "payload/file", new byte[]{12, 19});
		}
		Path root = directory.resolve("out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(framing))) {
			adaptor.extract(root, ExtractOptions.newBuilder().allowSymbolicLinks(true).preserveLastModified(false).build());
		}
		assertEquals(Path.of("../payload/file"), Files.readSymbolicLink(root.resolve("nested/alias")));
		assertEquals(Path.of("payload"), Files.readSymbolicLink(root.resolve("folder")));
		assertTrue(Files.isSameFile(root.resolve("folder/file"), root.resolve("nested/alias")));
		assertArrayEquals(new byte[]{12, 19}, Files.readAllBytes(root.resolve("nested/alias")));
	}

	@ParameterizedTest
	@EnumSource(OverrideMode.class)
	void symbolicLinksRespectOverrideMode(OverrideMode mode) throws Exception {
		if (mode != OverrideMode.NEVER) {
			requireSymbolicLinks();
		}
		Path archive = directory.resolve("symbols.tar");
		try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeEntry(tar, "payload", new byte[]{1});
			writeSymbolicLink(tar, "older", "payload");
			writeSymbolicLink(tar, "newer", "payload");
		}
		Path root = Files.createDirectory(directory.resolve("out"));
		for (String name : new String[]{"older", "newer"}) {
			Path path = Files.write(root.resolve(name), new byte[]{2});
			Files.setLastModifiedTime(path, FileTime.from(Instant.ofEpochSecond(
					name.equals("older") ? 1_500_000_000L : 1_700_000_000L)));
		}
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.extract(root, ExtractOptions.newBuilder().allowSymbolicLinks(true).preserveLastModified(false).overrideMode(mode).build());
		}
		for (String name : new String[]{"older", "newer"}) {
			boolean replaced = mode == OverrideMode.ALWAYS || (mode == OverrideMode.NEWER && name.equals("older"));
			assertEquals(replaced, Files.isSymbolicLink(root.resolve(name)), name);
			assertArrayEquals(new byte[]{(byte) (replaced ? 1 : 2)}, Files.readAllBytes(root.resolve(name)));
		}
	}

	@ParameterizedTest
	@EnumSource(UnsafePolicy.class)
	void unresolvedSymbolicLinksUseUnsafePolicy(UnsafePolicy policy) throws Exception {
		Path archive = directory.resolve("missing.tar");
		try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			writeSymbolicLink(tar, "alias", "missing");
			writeEntry(tar, "payload", new byte[]{42});
		}
		Path root = directory.resolve("out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var options = ExtractOptions.newBuilder().allowSymbolicLinks(true).continueOnError(true)
					.unsafePolicy(policy).build();
			if (policy == UnsafePolicy.REJECT) {
				assertThrows(IOException.class, () -> adaptor.extract(root, options));
			} else {
				adaptor.extract(root, options);
				assertArrayEquals(new byte[]{42}, Files.readAllBytes(root.resolve("payload")));
			}
		}
		assertTrue(Files.notExists(root.resolve("alias"), LinkOption.NOFOLLOW_LINKS));
	}

	@ParameterizedTest
	@EnumSource(OverrideMode.class)
	void extractsSymbolicLinkTimestamps(OverrideMode mode) throws Exception {
		requireSymbolicLinks();
		checkSymbolicLinkTimestamps(directory.resolve("out"), mode);
	}

	void checkSymbolicLinkTimestamps(Path output, OverrideMode mode) throws Exception {
		FileTime modified = FileTime.from(Instant.ofEpochSecond(1_600_000_000L));
		FileTime accessed = FileTime.from(Instant.ofEpochSecond(1_500_000_000L));
		FileTime created = FileTime.from(Instant.ofEpochSecond(1_400_000_000L));
		Path archive = directory.resolve("link-times.tar");
		try (var tar = new TarArchiveOutputStream(Files.newOutputStream(archive))) {
			tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);
			var link = new TarArchiveEntry("alias", (byte) '2');
			link.setLinkName("target");
			link.setLastModifiedTime(modified);
			link.setLastAccessTime(accessed);
			link.setCreationTime(created);
			tar.putArchiveEntry(link);
			tar.closeArchiveEntry();
		}
		for (boolean preserve : new boolean[]{false, true}) {
			Path root = Files.createDirectories(output.resolve(Boolean.toString(preserve)));
			Path target = Files.createFile(root.resolve("target"));
			Path alias = root.resolve("alias");
			if (mode != OverrideMode.NEVER) {
				Files.createFile(alias);
				Files.setLastModifiedTime(alias, FileTime.from(Instant.ofEpochSecond(1_000_000_000L)));
			}
			var before = Files.readAttributes(target, BasicFileAttributes.class);
			try (var source = new LocalDataFile(archive.toString(), "r");
			     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
				var options = ExtractOptions.newBuilder().overrideMode(mode).allowSymbolicLinks(true)
						.preserveLastModified(preserve).preservePermissions(true).build();
				if (preserve) {
					Path probe = Files.createSymbolicLink(root.resolve("probe"), target.getFileName());
					var view = Files.getFileAttributeView(probe, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
					try {
						view.setTimes(modified, accessed, created);
					} catch (FileSystemException unsupported) {
						var failure = assertThrows(FileSystemException.class, () -> adaptor.extract(root, options));
						assertEquals(unsupported.getReason(), failure.getReason());
						if (mode == OverrideMode.NEVER) {
							assertTrue(Files.notExists(alias, LinkOption.NOFOLLOW_LINKS));
						} else {
							assertTrue(Files.isRegularFile(alias, LinkOption.NOFOLLOW_LINKS));
							assertEquals(FileTime.from(Instant.ofEpochSecond(1_000_000_000L)),
									Files.getLastModifiedTime(alias));
						}
						try (var leftovers = Files.newDirectoryStream(root, ".nervousync-tar-*")) {
							assertFalse(leftovers.iterator().hasNext());
						}
						assertTargetTimes(target, before, accessed);
						continue;
					}
				}
				adaptor.extract(root, options);
			}
			var attrs = Files.readAttributes(alias, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
			assertTrue(attrs.isSymbolicLink());
			if (preserve) {
				assertEquals(modified, attrs.lastModifiedTime());
				assertEquals(accessed, attrs.lastAccessTime());
				Path probe = root.resolve("probe");
				if (created.equals(Files.readAttributes(probe, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS).creationTime())) {
					assertEquals(created, attrs.creationTime());
				}
			} else {
				assertNotEquals(modified, attrs.lastModifiedTime());
				assertNotEquals(accessed, attrs.lastAccessTime());
				assertNotEquals(created, attrs.creationTime());
			}
			assertTargetTimes(target, before, accessed);
		}
	}

	private static void assertTargetTimes(final Path target, final BasicFileAttributes before, FileTime linkAccessTime)
			throws IOException {
		var after = Files.readAttributes(target, BasicFileAttributes.class);
		assertEquals(before.lastModifiedTime(), after.lastModifiedTime());
		assertEquals(before.creationTime(), after.creationTime());
		assertNotEquals(linkAccessTime, after.lastAccessTime());
	}

	private void requireSymbolicLinks() throws IOException {
		Path target = Files.createFile(directory.resolve("probe-target"));
		try {
			Files.createSymbolicLink(directory.resolve("probe-link"), target.getFileName());
		} catch (UnsupportedOperationException | IOException unavailable) {
			Assumptions.assumeTrue(false, "Symbolic links unavailable: " + unavailable);
		}
	}

	private static void writeSymbolicLink(TarArchiveOutputStream tar, String name, String target) throws IOException {
		var link = new TarArchiveEntry(name, (byte) '2');
		link.setLinkName(target);
		link.setModTime(1_600_000_000_000L);
		tar.putArchiveEntry(link);
		tar.closeArchiveEntry();
	}

	private static void writeHardLink(TarArchiveOutputStream tar, String name, String target) throws IOException {
		var link = new TarArchiveEntry(name, (byte) '1');
		link.setLinkName(target);
		link.setModTime(1_600_000_000_000L);
		tar.putArchiveEntry(link);
		tar.closeArchiveEntry();
	}

	private static void rawMember(OutputStream output, String name, char flag, byte[] body, long storedSize) throws IOException {
		var entry = new TarArchiveEntry(name, (byte) flag);
		entry.setSize(storedSize);
		byte[] header = new byte[512];
		entry.writeEntryHeader(header);
		output.write(header);
		output.write(body);
		output.write(new byte[(512 - body.length % 512) % 512]);
	}

	private static void assertContents(TarAdaptor adaptor, String name, byte[] expected) throws Exception {
		var entry = adaptor.entry(name).orElseThrow();
		assertEquals(expected.length, entry.getUncompressedSize());
		try (var reader = adaptor.openReader(entry).orElseThrow();
		     var input = reader.openStream()) {
			assertArrayEquals(expected, input.readAllBytes());
		}
	}

	private static void writeEntry(TarArchiveOutputStream output, String name, byte[] content) throws IOException {
		TarArchiveEntry entry = new TarArchiveEntry(name);
		entry.setSize(content.length);
		output.putArchiveEntry(entry);
		output.write(content);
		output.closeArchiveEntry();
	}

	private static OutputStream encode(OutputStream raw, @Nonnull CompressionFraming framing) throws IOException {
		CompressorStreamFactory factory = new CompressorStreamFactory();
		return switch (framing) {
			case RAW -> raw;
			case GZIP -> factory.createCompressorOutputStream(CompressorStreamFactory.GZIP, raw);
			case BZIP2_STREAM -> factory.createCompressorOutputStream(CompressorStreamFactory.BZIP2, raw);
			case XZ -> factory.createCompressorOutputStream(CompressorStreamFactory.XZ, raw);
			default -> throw new AssertionError(framing);
		};
	}
}
