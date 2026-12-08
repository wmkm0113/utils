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

package org.nervousync.archive.tar.io;

import jakarta.annotation.Nonnull;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.commons.TarGlobals;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.tar.models.header.HeaderBlock;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.StringUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class UstarHeaderWriterTest {
	private static final Instant MODIFIED = Instant.ofEpochSecond(1_600_000_001L, 123_000_000);
	private static final long MAX_OCTAL_11 = (1L << 33) - 1;

	private static byte[] encode(String name, long size, int mode) throws IOException {
		return encodeRegularFile(name, StandardCharsets.UTF_8, size, MODIFIED, mode);
	}

	@Nonnull
	public static byte[] encodeRegularFile(final String entryPath, final Charset charset, final long size,
	                                       final Instant lastModified, final int unixMode) throws IOException {
		return TarArchiveOutputStream.encodeHeader(entryPath, charset, size, lastModified, unixMode, TarArchiveOutputStream.MemberType.FILE, null);
	}

	@Nonnull
	public static byte[] encodeDirectory(final String entryPath, final Charset charset,
	                                     final Instant lastModified, final int unixMode) throws IOException {
		String path = StringUtils.replace(entryPath, Globals.DEFAULT_PAGE_SEPARATOR, "/");
		path = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
		return TarArchiveOutputStream.encodeHeader(path, charset, 0, lastModified, unixMode, TarArchiveOutputStream.MemberType.DIRECTORY, null);
	}

	@Nonnull
	public static byte[] encodePaxPathHeader(final String path, final String linkPath) throws IOException {
		if (path == null && linkPath == null) {
			throw new IOException("Missing PAX path and linkpath");
		}
		return TarArchiveOutputStream.encodePaxHeader(path, linkPath, null, null, null, null);
	}

	@Nonnull
	public static byte[] encodeHardLink(final String entryPath, final String targetEntryPath, final Charset charset,
	                                    final Instant lastModified, final int unixMode) throws IOException {
		return TarArchiveOutputStream.encodeHeader(entryPath, charset, 0, lastModified, unixMode, TarArchiveOutputStream.MemberType.HARD_LINK,
				encodeLinkTarget(targetEntryPath, charset));
	}

	@Nonnull
	public static byte[] encodeSymbolicLink(final String entryPath, final String linkTarget, final Charset charset,
	                                        final Instant lastModified, final int unixMode) throws IOException {
		return TarArchiveOutputStream.encodeHeader(entryPath, charset, 0, lastModified, unixMode, TarArchiveOutputStream.MemberType.SYMBOLIC_LINK,
				encodeLinkTarget(linkTarget, charset));
	}

	private static byte[] encodeLinkTarget(final String linkTarget, final Charset charset) throws IOException {
		byte[] target = TarArchiveOutputStream.linkField(linkTarget, charset);
		if (target == null) {
			throw new IOException("Link target exceeds ustar linkname field");
		}
		return target;
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 512, 513})
	void independentReaderReadsMemberAndEndOfArchive(int size) throws Exception {
		String name = "nested/资料.bin";
		byte[] header = encode(name, size, 0100751);
		assertEquals(512, header.length);
		byte[] body = new byte[size];
		Arrays.fill(body, (byte) 0xa5);
		byte[] archive = Arrays.copyOf(header, 512 + ((size + 511) / 512) * 512 + 1024);
		System.arraycopy(body, 0, archive, 512, size);
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(archive), "UTF-8")) {
			var member = input.getNextEntry();
			assertNotNull(member);
			assertTrue(member.isCheckSumOK());
			assertEquals((byte) '0', member.getLinkFlag());
			assertEquals(name, member.getName());
			assertEquals(0751, member.getMode());
			assertEquals(size, member.getSize());
			assertEquals(MODIFIED.getEpochSecond(), member.getLastModifiedTime().toInstant().getEpochSecond());
			assertEquals(0L, member.getLongUserId());
			assertEquals(0L, member.getLongGroupId());
			assertArrayEquals(body, input.readAllBytes());
			assertNull(input.getNextEntry());
		}
		assertEquals(HeaderBlock.Kind.FILE, new HeaderBlock(header).getKind());
	}

	@ParameterizedTest
	@ValueSource(strings = {"nested/empty", "nested/empty/"})
	void directoryIsOneBlockAndFollowingFileIsReadable(String path) throws Exception {
		byte[] directory = encodeDirectory(path, StandardCharsets.UTF_8, MODIFIED, -1);
		assertEquals(512, directory.length);
		var decoded = new HeaderBlock(directory);
		assertEquals(HeaderBlock.Kind.DIRECTORY, decoded.getKind());
		assertEquals("nested/empty", decoded.path(StandardCharsets.UTF_8));
		assertEquals(0L, decoded.getSize());
		assertEquals(0755, decoded.getMode());
		assertEquals(MODIFIED.getEpochSecond(), decoded.getLastModified());

		byte[] archive = Arrays.copyOf(directory, 5 * 512);
		System.arraycopy(encode("next", 1, 0644), 0, archive, 512, 512);
		archive[1024] = 42;
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(archive), "UTF-8")) {
			var entry = input.getNextEntry();
			assertTrue(entry.isCheckSumOK());
			assertEquals((byte) '5', entry.getLinkFlag());
			assertTrue(entry.isDirectory());
			assertEquals(-1, input.read());
			assertEquals("next", input.getNextEntry().getName());
			assertArrayEquals(new byte[]{42}, input.readAllBytes());
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void encodesNativeDirectorySeparators() throws Exception {
		String nativePath = Path.of("nested", "empty").toString();
		for (String path : new String[]{nativePath, nativePath + java.io.File.separator}) {
			byte[] header = encodeDirectory(path, StandardCharsets.UTF_8, MODIFIED, -1);
			assertEquals("nested/empty", new HeaderBlock(header).path(StandardCharsets.UTF_8));
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {90, 91, 501, 502, 503})
	void paxRecordCountsItsOwnLengthAndPadsOnce(int nameBytes) throws Exception {
		String name = "x".repeat(nameBytes);
		byte[] blocks = encodePaxPathHeader(name, null);
		var header = new HeaderBlock(Arrays.copyOf(blocks, 512));
		int length = nameBytes + (nameBytes == 90 ? 9 : 10);
		assertEquals(HeaderBlock.Kind.PAX_LOCAL, header.getKind());
		assertEquals(length, header.getSize());
		byte[] expected = (length + " path=" + name + "\n").getBytes(StandardCharsets.UTF_8);
		assertArrayEquals(expected, Arrays.copyOfRange(blocks, 512, 512 + length));
		assertEquals(512 + ((length + 511) / 512) * 512, blocks.length);
		assertArrayEquals(new byte[blocks.length - 512 - length], Arrays.copyOfRange(blocks, 512 + length, blocks.length));
	}

	@Test
	void paxPathsApplyToOneMemberInBothReaders(@TempDir Path directory) throws Exception {
		String name = "资料".repeat(40);
		String target = "../missing/" + "目标".repeat(40);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		bytes.writeBytes(encodePaxPathHeader(name, target));
		bytes.writeBytes(encodeSymbolicLink("placeholder", "short", StandardCharsets.US_ASCII, MODIFIED, -1));
		bytes.writeBytes(encodePaxPathHeader(null, target));
		bytes.writeBytes(encodeSymbolicLink("other", "short", StandardCharsets.US_ASCII, MODIFIED, -1));
		bytes.writeBytes(encode("next", 1, -1));
		bytes.write(42);
		bytes.writeBytes(new byte[511 + 1024]);
		byte[] archive = bytes.toByteArray();
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(archive), "US-ASCII")) {
			var link = input.getNextEntry();
			assertTrue(link.isSymbolicLink());
			assertEquals(name, link.getName());
			assertEquals(target, link.getLinkName());
			var other = input.getNextEntry();
			assertEquals("other", other.getName());
			assertEquals(target, other.getLinkName());
			assertEquals("next", input.getNextEntry().getName());
			assertArrayEquals(new byte[]{42}, input.readAllBytes());
			assertNull(input.getNextEntry());
		}
		Path file = Files.write(directory.resolve("paths.tar"), archive);
		try (var data = new LocalDataFile(file.toString(), "r");
		     var tar = ArchiveFile.tarFile(data, ArchiveOptions.newBuilder().build(),
				     TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			assertEquals(target, tar.entry(name).orElseThrow().getLinkTarget());
			assertEquals(target, tar.entry("other").orElseThrow().getLinkTarget());
			assertTrue(tar.entry("placeholder").isEmpty());
			try (var reader = tar.openReader(tar.entry("next").orElseThrow()).orElseThrow();
			     var stream = reader.openStream()) {
				assertArrayEquals(new byte[]{42}, stream.readAllBytes());
			}
		}
	}

	@Test
	void enforcesCombinedPaxBodyLimitAndValidPathText() throws Exception {
		String value = "a".repeat(TarGlobals.MAX_PAX_BODY - 14);
		byte[] exact = encodePaxPathHeader(value, null);
		assertEquals(TarGlobals.MAX_PAX_BODY, new HeaderBlock(Arrays.copyOf(exact, 512)).getSize());
		assertThrows(IOException.class, () -> encodePaxPathHeader(value + "a", null));
		assertThrows(IOException.class, () -> encodePaxPathHeader(value, "a"));
		assertThrows(IOException.class, () -> encodePaxPathHeader(null, null));
		for (String invalid : new String[]{"", "a\0b", String.valueOf((char) 0xd800)}) {
			assertThrows(IOException.class, () -> encodePaxPathHeader(null, invalid));
		}
	}

	@Test
	void hardLinkReferencesEarlierFileWithoutPayload() throws Exception {
		String target = "docs/原文";
		String alias = "copies/alias";
		byte[] link = encodeHardLink(alias, target, StandardCharsets.UTF_8, MODIFIED, 0100640);
		assertEquals(512, link.length);
		HeaderBlock decoded = new HeaderBlock(link);
		assertEquals(HeaderBlock.Kind.HARD_LINK, decoded.getKind());
		assertEquals(target, decoded.linkName(StandardCharsets.UTF_8));
		assertEquals(0640, decoded.getMode());

		byte[] archive = Arrays.copyOf(encode(target, 1, 0640), 6 * 512);
		archive[512] = 42;
		System.arraycopy(link, 0, archive, 2 * 512, 512);
		System.arraycopy(encode("next", 0, 0644), 0, archive, 3 * 512, 512);
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(archive), "UTF-8")) {
			assertEquals(target, input.getNextEntry().getName());
			assertArrayEquals(new byte[]{42}, input.readAllBytes());
			var entry = input.getNextEntry();
			assertNotNull(entry);
			assertTrue(entry.isLink());
			assertTrue(entry.isCheckSumOK());
			assertEquals(alias, entry.getName());
			assertEquals(target, entry.getLinkName());
			assertEquals(0L, entry.getSize());
			assertEquals("next", input.getNextEntry().getName());
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void hardLinkTargetUsesOneHundredEncodedBytes() throws Exception {
		String target = "é".repeat(50);
		byte[] header = encodeHardLink("alias", target, StandardCharsets.UTF_8, MODIFIED, -1);
		assertArrayEquals(target.getBytes(StandardCharsets.UTF_8), Arrays.copyOfRange(header, 157, 257));
		assertEquals(0644, new HeaderBlock(header).getMode());
		assertThrows(IOException.class, () -> encodeHardLink("alias", target + "a", StandardCharsets.UTF_8, MODIFIED, -1));
	}

	@Test
	void rejectsInvalidHardLinkMetadata() {
		for (String target : new String[]{null, "", "a\0b"}) {
			assertThrows(IOException.class, () -> encodeHardLink("alias", target, StandardCharsets.UTF_8, MODIFIED, -1));
		}
		assertThrows(IOException.class, () -> encodeHardLink("alias", "原文", StandardCharsets.US_ASCII, MODIFIED, -1));
		assertThrows(IOException.class, () -> encodeHardLink("alias", "data", StandardCharsets.UTF_8, MODIFIED, 0120777));
	}

	@Test
	void symbolicLinkHasZeroSizeAndPreservesTarget() throws Exception {
		String name = "nested/link";
		String target = "../资料/target";
		byte[] header = encodeSymbolicLink(name, target, StandardCharsets.UTF_8, MODIFIED, -1);
		assertEquals(512, header.length);
		HeaderBlock decoded = new HeaderBlock(header);
		assertEquals(HeaderBlock.Kind.SYMBOLIC_LINK, decoded.getKind());
		assertEquals(target, decoded.linkName(StandardCharsets.UTF_8));
		assertEquals(0777, decoded.getMode());

		byte[] archive = Arrays.copyOf(header, 4 * 512);
		System.arraycopy(encode("next", 0, 0644), 0, archive, 512, 512);
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(archive), "UTF-8")) {
			var link = input.getNextEntry();
			assertNotNull(link);
			assertTrue(link.isCheckSumOK());
			assertTrue(link.isSymbolicLink());
			assertEquals(name, link.getName());
			assertEquals(target, link.getLinkName());
			assertEquals(0L, link.getSize());
			assertEquals("next", input.getNextEntry().getName());
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void symbolicLinkUsesEntireLinknameField() throws Exception {
		String target = "é".repeat(50);
		byte[] header = encodeSymbolicLink("link", target, StandardCharsets.UTF_8, MODIFIED, 0120751);
		assertArrayEquals(target.getBytes(StandardCharsets.UTF_8), Arrays.copyOfRange(header, 157, 257));
		assertEquals(0751, new HeaderBlock(header).getMode());
		assertThrows(IOException.class,
				() -> encodeSymbolicLink("link", target + "a", StandardCharsets.UTF_8, MODIFIED, 0777));
	}

	@Test
	void rejectsInvalidSymbolicLinkMetadata() {
		for (String target : new String[]{null, "", "x\0y"}) {
			assertThrows(IOException.class,
					() -> encodeSymbolicLink("link", target, StandardCharsets.UTF_8, MODIFIED, 0777));
		}
		assertThrows(IOException.class,
				() -> encodeSymbolicLink("link", "界", StandardCharsets.US_ASCII, MODIFIED, 0777));
		assertThrows(IOException.class,
				() -> encodeSymbolicLink("link", "target", StandardCharsets.UTF_8, MODIFIED, 0100644));
	}

	@Test
	void validatesDirectoryModeAndName() throws Exception {
		for (int mode : new int[]{0, 0700, 0041750}) {
			var header = encodeDirectory("dir", StandardCharsets.UTF_8, MODIFIED, mode);
			assertEquals(mode & 07777, new HeaderBlock(header).getMode());
		}
		assertThrows(IOException.class,
				() -> encodeDirectory("dir", StandardCharsets.UTF_8, MODIFIED, 0100644));
		assertThrows(IOException.class, () -> encode("file", 0, 0040755));
		for (String path : new String[]{"", "/", "/dir/", "dir//"}) {
			assertThrows(IOException.class, () -> encodeDirectory(path, StandardCharsets.UTF_8, MODIFIED, -1));
		}
	}

	@Test
	void usesFullByteWidthsAndFindsEarlierSeparatorWhenNeeded() throws Exception {
		String prefix = "界".repeat(51) + "ab";
		String leaf = "é".repeat(50);
		for (String path : new String[]{leaf, prefix + "/" + leaf, prefix + "/sub/file"}) {
			byte[] header = encode(path, MAX_OCTAL_11, -1);
			var decoded = new HeaderBlock(header);
			assertEquals(path, decoded.path(StandardCharsets.UTF_8));
			assertEquals(MAX_OCTAL_11, decoded.getSize());
			assertEquals(0644, decoded.getMode());
		}
		byte[] full = encode(prefix + "/" + leaf, 0, 0);
		assertArrayEquals(leaf.getBytes(StandardCharsets.UTF_8), Arrays.copyOfRange(full, 0, 100));
		assertArrayEquals(prefix.getBytes(StandardCharsets.UTF_8), Arrays.copyOfRange(full, 345, 500));
		assertEquals(0, new HeaderBlock(full).getMode());
	}

	@Test
	void rejectsUnrepresentableNames() {
		for (String path : new String[]{"", "dir/", "a\0b", "é".repeat(51), "x".repeat(156) + "/y"}) {
			assertThrows(IOException.class, () -> encode(path, 0, 0644), path);
		}
		assertThrows(IOException.class,
				() -> encodeRegularFile("界", StandardCharsets.US_ASCII, 0, MODIFIED, 0644));
	}

	@ParameterizedTest
	@ValueSource(longs = {MAX_OCTAL_11, MAX_OCTAL_11 + 1, (1L << 40) + 7})
	void writesLargeSizeOnlyWhenUstarOverflows(long size) throws Exception {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		boolean extended = size > MAX_OCTAL_11;
		int used = TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, "data", null, StandardCharsets.UTF_8, size, Instant.EPOCH,
				null, null, 0644, extended ? 1024 : 0);
		assertEquals(extended ? 1024 : 0, used);
		byte[] blocks = output.toByteArray();
		assertEquals(used + 512, blocks.length);
		var member = new HeaderBlock(Arrays.copyOfRange(blocks, used, used + 512));
		assertEquals(HeaderBlock.Kind.FILE, member.getKind());
		assertEquals(extended ? 0L : size, member.getSize());
		if (extended) {
			var extension = new HeaderBlock(Arrays.copyOf(blocks, 512));
			assertEquals(HeaderBlock.Kind.PAX_LOCAL, extension.getKind());
			int length = Math.toIntExact(extension.getSize());
			var records = TarAdaptor.parsePaxRecords(Arrays.copyOfRange(blocks, 512, 512 + length), length);
			assertEquals(java.util.Map.of("size", Long.toString(size)), records);
		}
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(blocks))) {
			assertEquals(size, input.getNextEntry().getSize());
		}
	}

	@Test
	void combinesLargeSizeAndLongPathWithinOneExtensionBudget(@TempDir Path directory) throws Exception {
		String name = "p".repeat(101);
		long size = MAX_OCTAL_11 + 1;
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		assertThrows(IOException.class,
				() -> TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, name, null, StandardCharsets.UTF_8,
						size, MODIFIED, null, null, -1, 1023));
		assertEquals(0, output.size());
		assertEquals(1024,
				TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, name, null, StandardCharsets.UTF_8,
						size, MODIFIED, null, null, -1, 1024));
		assertEquals(1536, output.size());
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(output.toByteArray()))) {
			var entry = input.getNextEntry();
			assertEquals(name, entry.getName());
			assertEquals(size, entry.getSize());
		}

		Path file = Files.write(directory.resolve("large-header.tar"), output.toByteArray());
		var options = ArchiveOptions.newBuilder().limitBuilder().maxEntryBytes(MAX_OCTAL_11).confirm().build();
		try (var data = new LocalDataFile(file.toString(), "r")) {
			IOException failure = assertThrows(IOException.class, () -> {
				try (var ignored = ArchiveFile.tarFile(data, options, TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
					fail("Expected the index to reject the declared size before reading the body");
				}
			});
			assertEquals("TAR entry limit exceeded at " + name, failure.getMessage());
		}
	}

	@Test
	void paxSizeFallbackRejectsNegativeSizesAndNonFilePayloads() {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		assertThrows(IOException.class,
				() -> TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, "data", null, StandardCharsets.UTF_8, -1L,
						MODIFIED, null, null, -1, 1024));
		for (EntryType type : new EntryType[]{EntryType.DIRECTORY, EntryType.SYMBOLIC_LINK, EntryType.HARD_LINK}) {
			assertThrows(IOException.class,
					() -> TarArchiveOutputStream.writeMemberHeader(output, type, "data", "target", StandardCharsets.UTF_8, MAX_OCTAL_11 + 1,
							MODIFIED, null, null, -1, 1024));
		}
		assertEquals(0, output.size());
	}

	@ParameterizedTest
	@org.junit.jupiter.params.provider.CsvSource({
			"0,750000000,0.75", "-1,750000000,-0.25", "-2,999999999,-1.000000001",
			"1600000001,123456789,1600000001.123456789", "8589934592,0,8589934592", "-10,0,-10"
	})
	void writesExactPaxMtime(long seconds, int nanos, String decimal) throws Exception {
		Instant time = Instant.ofEpochSecond(seconds, nanos);
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		String name = "p".repeat(101);
		assertThrows(IOException.class,
				() -> TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, name, null, StandardCharsets.UTF_8, MAX_OCTAL_11 + 1,
						time, null, null, -1, 1023));
		assertEquals(0, output.size());
		int used = TarArchiveOutputStream.writeMemberHeader(output, EntryType.FILE, name, null, StandardCharsets.UTF_8, MAX_OCTAL_11 + 1,
				time, null, null, -1, 1024);
		assertEquals(1024, used);
		byte[] blocks = output.toByteArray();
		int length = Math.toIntExact(new HeaderBlock(Arrays.copyOf(blocks, 512)).getSize());
		assertEquals(java.util.Map.of("path", name, "size", "8589934592", "mtime", decimal),
				TarAdaptor.parsePaxRecords(Arrays.copyOfRange(blocks, 512, 512 + length), length));
		var header = new HeaderBlock(Arrays.copyOfRange(blocks, used, used + 512));
		assertEquals(seconds >= 0 && seconds <= MAX_OCTAL_11 ? seconds : 0, header.getLastModified());
		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(blocks))) {
			assertEquals(time, input.getNextEntry().getLastModifiedTime().toInstant());
		}
	}

	@Test
	void finishesEmptyGzipTarWithoutClosingDestination() throws IOException {
		var destination = new ByteArrayOutputStream() {
			@Override
			public void close() {
				fail("TAR writer closed the caller's output stream");
			}
		};

		byte[] finishedArchive;
		try (var tar = new TarArchiveOutputStream(destination, ArchiveOptions.newBuilder().build(),
				TarOptions.newBuilder().build(), CompressionFraming.GZIP)) {
			tar.finish();
			finishedArchive = destination.toByteArray();

			try (var gzip = new GZIPInputStream(new ByteArrayInputStream(finishedArchive))) {
				assertArrayEquals(new byte[2 * TarGlobals.LENGTH], gzip.readAllBytes());
			}

			tar.finish();
			assertArrayEquals(finishedArchive, destination.toByteArray());
		}

		assertArrayEquals(finishedArchive, destination.toByteArray());
	}

	@Test
	void writesKnownSizeEntriesToDestination() throws Exception {
		byte[][] bodies = {new byte[513], {7, 8, 9}};
		Arrays.fill(bodies[0], (byte) 0xA5);
		var destination = new ByteArrayOutputStream();

		try (var tar = new TarArchiveOutputStream(destination, ArchiveOptions.newBuilder().build(),
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			for (int i = 0; i < bodies.length; i++) {
				var entry = ArchiveEntry.newBuilder()
						.entryPath("file-" + i)
						.entryType(EntryType.FILE)
						.uncompressedSize(bodies[i].length)
						.unixMode(0644)
						.build();
				tar.writeEntry(entry, new ByteArrayInputStream(bodies[i]));
			}
			tar.finish();
		}

		try (var input = new TarArchiveInputStream(new ByteArrayInputStream(destination.toByteArray()))) {
			for (int i = 0; i < bodies.length; i++) {
				var entry = input.getNextEntry();
				assertNotNull(entry);
				assertEquals("file-" + i, entry.getName());
				assertEquals(bodies[i].length, entry.getSize());
				assertArrayEquals(bodies[i], input.readAllBytes());
			}
			assertNull(input.getNextEntry());
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {2, 4})
	void rejectsEntryLengthMismatch(int actualSize) throws Exception {
		byte[] source = Arrays.copyOf(new byte[]{11, 22, 33, 44}, actualSize);
		var entry = ArchiveEntry.newBuilder().entryPath("data.bin")
				.entryType(EntryType.FILE).uncompressedSize(3)
				.lastModified(Instant.EPOCH).unixMode(0644).build();
		var destination = new ByteArrayOutputStream();
		byte[] partial;

		try (var tar = new TarArchiveOutputStream(destination, ArchiveOptions.newBuilder().build(),
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			var input = new ByteArrayInputStream(source);
			if (actualSize < 3) {
				assertThrows(EOFException.class, () -> tar.writeEntry(entry, input));
			} else {
				assertThrows(IOException.class, () -> tar.writeEntry(entry, input));
			}

			partial = destination.toByteArray();
			int bodyBytes = partial.length - TarGlobals.LENGTH;
			if (actualSize < 3) {
				assertTrue(bodyBytes >= 0 && bodyBytes <= actualSize);
			} else {
				assertEquals(3, bodyBytes);
			}
			assertArrayEquals(Arrays.copyOf(source, bodyBytes),
					Arrays.copyOfRange(partial, TarGlobals.LENGTH, partial.length));

			assertThrows(IOException.class, tar::finish);
			assertThrows(IOException.class,
					() -> tar.writeEntry(entry, new ByteArrayInputStream(new byte[3])));
		}

		assertArrayEquals(partial, destination.toByteArray());
	}

	@Test
	void writesEntryWithUnknownSize() throws Exception {
		byte[] payload = new byte[513];
		Arrays.fill(payload, (byte) 0xA5);
		var entry = ArchiveEntry.newBuilder()
				.entryPath("payload.bin")
				.entryType(EntryType.FILE)
				.unixMode(0644)
				.build();

		var source = new ByteArrayInputStream(payload) {
			@Override
			public int available() {
				return 0;
			}

			@Override
			public void close() {
				fail("TAR writer closed the caller's input stream");
			}
		};

		var destination = new ByteArrayOutputStream();
		try (var tar = new TarArchiveOutputStream(destination, ArchiveOptions.newBuilder().build(),
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			tar.writeEntry(entry, source);
			tar.finish();
		}

		try (var tar = new TarArchiveInputStream(new ByteArrayInputStream(destination.toByteArray()))) {
			var member = tar.getNextEntry();
			assertNotNull(member);
			assertEquals("payload.bin", member.getName());
			assertEquals(payload.length, member.getSize());
			assertArrayEquals(payload, tar.readAllBytes());
			assertNull(tar.getNextEntry());
		}
	}

	@ParameterizedTest
	@ValueSource(longs = {2048, -1})
	void writesGzipMemberToRawTar(long declaredSize) throws Exception {
		byte[] original = new byte[2048];
		Arrays.fill(original, (byte) 'A');
		var entry = ArchiveEntry.newBuilder()
				.entryPath("data.bin")
				.entryType(EntryType.FILE)
				.uncompressedSize(declaredSize)
				.build();

		var options = TarOptions.newBuilder().compression(CompressionFraming.GZIP, 6).build();
		var destination = new ByteArrayOutputStream();

		try (var tar = new TarArchiveOutputStream(destination, ArchiveOptions.newBuilder().build(),
				options, CompressionFraming.RAW)) {
			tar.writeEntry(entry, new ByteArrayInputStream(original));
			tar.finish();
		}

		try (var tar = new TarArchiveInputStream(new ByteArrayInputStream(destination.toByteArray()))) {
			var member = tar.getNextEntry();
			assertNotNull(member);
			assertEquals("data.bin", member.getName());
			assertTrue(member.getSize() > 0 && member.getSize() < original.length);

			byte[] stored = tar.readAllBytes();
			assertEquals(member.getSize(), stored.length);
			try (var gzip = new GZIPInputStream(new ByteArrayInputStream(stored))) {
				assertArrayEquals(original, gzip.readAllBytes());
			}
			assertNull(tar.getNextEntry());
		}
	}

	@Test
	void enforcesNumericFieldLimits() throws Exception {
		assertThrows(IOException.class, () -> encode("file", -1, 0644));
		assertThrows(IOException.class, () -> encode("file", MAX_OCTAL_11 + 1, 0644));
		for (long seconds : new long[]{-1, MAX_OCTAL_11 + 1}) {
			assertThrows(IOException.class,
					() -> encodeRegularFile("file", StandardCharsets.UTF_8, 0,
							Instant.ofEpochSecond(seconds), 0644));
		}
		byte[] header = encodeRegularFile("file", StandardCharsets.UTF_8, 0,
				Instant.ofEpochSecond(MAX_OCTAL_11), 07777);
		assertEquals(MAX_OCTAL_11, new HeaderBlock(header).getLastModified());
		assertEquals(07777, new HeaderBlock(header).getMode());
	}
}
