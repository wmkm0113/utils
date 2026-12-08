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

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.compressors.CompressorStreamFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.core.ResourceWriter;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.resource.TarEntryResourceWriter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Random;
import java.util.Arrays;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TarArchiveTest {
	@TempDir
	Path directory;
	private final ArchiveOptions options = ArchiveOptions.newBuilder().build();

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void roundTrip(CompressionFraming framing) throws Exception {
		Path file = directory.resolve("archive"), source = directory.resolve("source");
		byte[] content = new byte[513];
		new Random(42).nextBytes(content);
		Files.write(source, content);
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, TarOptions.newBuilder().build(), framing)) {
			archive.addFile("nested/file", source.toString(), "");
			archive.addFile("empty", Files.createFile(directory.resolve("empty")).toString(), "");
		}
		try (InputStream raw = Files.newInputStream(file);
		     TarArchiveInputStream input = new TarArchiveInputStream(decode(raw, framing))) {
			TarArchiveEntry first = input.getNextEntry();
			assertEquals("nested/file", first.getName());
			assertTrue(first.isCheckSumOK());
			assertArrayEquals(content, input.readAllBytes());
			assertEquals("empty", input.getNextEntry().getName());
			assertNull(input.getNextEntry());
		}
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, TarOptions.newBuilder().build(), framing);
		     ResourceReader reader = archive.openReader(archive.entry("nested/file").orElseThrow()).orElseThrow();
		     InputStream input = reader.openStream()) {
			assertArrayEquals(content, input.readAllBytes());
			Path output = directory.resolve("out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertArrayEquals(content, Files.readAllBytes(output.resolve("nested/file")));
			assertEquals(0, Files.size(output.resolve("empty")));
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void commitsExplicitDirectory(CompressionFraming framing) throws Exception {
		Path file = directory.resolve("archive");
		Path empty = Files.createDirectory(directory.resolve("source-dir"));
		Path source = Files.write(directory.resolve("source-file"), new byte[]{42});
		var tarOptions = TarOptions.newBuilder().volumeTemplate("archive").build();
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"),
				options, tarOptions, framing)) {
			archive.addFile("nested/empty", empty.toString(), "");
			archive.addFile("next", source.toString(), "");
		}
		try (InputStream raw = Files.newInputStream(file);
		     TarArchiveInputStream input = new TarArchiveInputStream(decode(raw, framing))) {
			var entry = input.getNextEntry();
			assertTrue(entry.isCheckSumOK());
			assertEquals((byte) '5', entry.getLinkFlag());
			assertEquals(0L, entry.getSize());
			assertEquals("next", input.getNextEntry().getName());
			assertArrayEquals(new byte[]{42}, input.readAllBytes());
			assertNull(input.getNextEntry());
		}
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"),
				options, tarOptions, framing)) {
			assertEquals(EntryType.DIRECTORY, archive.entry("nested/empty").orElseThrow().getEntryType());
			Path output = directory.resolve("out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertTrue(Files.isDirectory(output.resolve("nested/empty")));
			assertArrayEquals(new byte[]{42}, Files.readAllBytes(output.resolve("next")));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "backup/tree/"})
	void recursiveAddPreservesDirectories(String root) throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		Files.createDirectories(source.resolve("nested/empty"));
		Files.write(source.resolve("data"), new byte[]{31});
		Path file = directory.resolve("tree.tar");
		var tar = TarOptions.newBuilder().build();
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, tar, CompressionFraming.RAW)) {
			archive.addDirectory(root, source.toString());
		}
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, tar, CompressionFraming.RAW)) {
			if (!root.isEmpty()) {
				assertEquals(EntryType.DIRECTORY, archive.entry("backup/tree").orElseThrow().getEntryType());
			}
			assertEquals(EntryType.DIRECTORY, archive.entry(root + "nested").orElseThrow().getEntryType());
			assertEquals(EntryType.DIRECTORY, archive.entry(root + "nested/empty").orElseThrow().getEntryType());
			Path out = directory.resolve("out");
			archive.extract(out, ExtractOptions.newBuilder().build());
			assertTrue(Files.isDirectory(out.resolve(root + "nested/empty")));
			assertArrayEquals(new byte[]{31}, Files.readAllBytes(out.resolve(root + "data")));
		}
	}

	@Test
	void recursiveAddOfEmptyRootWritesNamedDirectory() throws Exception {
		Path source = Files.createDirectory(directory.resolve("empty"));
		Path file = directory.resolve("empty.tar");
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options,
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			archive.addDirectory("empty", source.toString());
		}
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			var member = input.getNextEntry();
			assertNotNull(member);
			assertEquals((byte) '5', member.getLinkFlag());
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void recursiveAddSkipsItsOwnArchiveAndWorkspace() throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		Path child = Files.write(source.resolve("data"), new byte[]{23});
		Path file = source.resolve("tree.tar");
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options,
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			archive.addFile("first", child.toString(), "");
			archive.addDirectory("", source.toString());
		}
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			assertEquals("first", input.getNextEntry().getName());
			assertEquals("data", input.getNextEntry().getName());
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void failedRecursiveAddPreservesEarlierEntries() throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		Path data = Files.write(source.resolve("data"), new byte[]{42});
		Path file = directory.resolve("tree.tar");
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options,
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			archive.addFile("tree/data", data.toString(), "");
			assertThrows(IOException.class, () -> archive.addDirectory("tree", source.toString()));
			archive.addFile("after", data.toString(), "");
		}
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			assertEquals("tree/data", input.getNextEntry().getName());
			assertArrayEquals(new byte[]{42}, input.readAllBytes());
			assertEquals("after", input.getNextEntry().getName());
			assertNull(input.getNextEntry());
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void commitsDanglingSymbolicLink(CompressionFraming framing) throws Exception {
		Path link = directory.resolve("alias");
		createTestLink(link, Path.of("missing", "target"));
		checkLinkRoundTrip(framing, link, "missing/target");
	}

	@Test
	void commitsLongDanglingSymbolicLink() throws Exception {
		String component = "m".repeat(101);
		Path link = directory.resolve("alias");
		createTestLink(link, Path.of(component, "target"));
		checkLinkRoundTrip(CompressionFraming.RAW, link, component + "/target");
	}

	void checkLinkRoundTrip(CompressionFraming framing, Path link, String target) throws Exception {
		Path file = directory.resolve("out.tar");
		var tar = TarOptions.newBuilder().build();
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, tar, framing)) {
			try (var writer = archive.openWriter("nested/alias", "").orElseThrow()) {
				writer.write(link);
				writer.finish();
			}
			Path next = Files.write(directory.resolve("next"), new byte[]{31});
			archive.addFile("next", next.toString(), "");
		}
		try (InputStream raw = Files.newInputStream(file);
		     var input = new TarArchiveInputStream(decode(raw, framing))) {
			var first = input.getNextEntry();
			assertNotNull(first);
			assertTrue(first.isSymbolicLink());
			assertTrue(first.isCheckSumOK());
			assertEquals("nested/alias", first.getName());
			assertEquals(target, first.getLinkName());
			assertEquals(0L, first.getSize());
			assertEquals("next", input.getNextEntry().getName());
			assertArrayEquals(new byte[]{31}, input.readAllBytes());
			assertNull(input.getNextEntry());
		}
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, tar, framing)) {
			var indexed = archive.entry("nested/alias").orElseThrow();
			assertEquals(EntryType.SYMBOLIC_LINK, indexed.getEntryType());
			assertEquals(target, indexed.getLinkTarget());
		}
	}

	@Test
	void recursiveAddStoresDirectoryLinkAsOneMember() throws Exception {
		Path source = Files.createDirectory(directory.resolve("tree"));
		Path other = Files.createDirectory(directory.resolve("other"));
		Files.writeString(other.resolve("child"), "data");
		createTestLink(source.resolve("alias"), source.relativize(other));
		Path file = directory.resolve("tree.tar");
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options,
				TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			archive.addDirectory("", source.toString());
		}
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			var member = input.getNextEntry();
			assertNotNull(member);
			assertTrue(member.isSymbolicLink());
			assertEquals("alias", member.getName());
			assertEquals("../other", member.getLinkName());
			assertNull(input.getNextEntry());
		}
	}

	private static void createTestLink(Path link, Path target) throws IOException {
		try {
			Files.createSymbolicLink(link, target);
		} catch (UnsupportedOperationException unsupported) {
			org.junit.jupiter.api.Assumptions.abort("Symbolic links unavailable: " + unsupported);
		} catch (java.nio.file.FileSystemException failure) {
			if (!System.getProperty("os.name").startsWith("Windows")) {
				throw failure;
			}
			org.junit.jupiter.api.Assumptions.abort("Windows could not create the test link: " + failure);
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void recursiveAddPreservesHardLinkIdentity(CompressionFraming framing) throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		byte[] content = {42, 7};
		Path original = Files.write(source.resolve("first"), content);
		Files.createLink(source.resolve("second"), original);
		// Updating one name can leave different timestamps in NTFS directory listings.
		Files.setLastModifiedTime(original, FileTime.fromMillis(1_600_000_001_000L));
		Path independent = Files.write(source.resolve("copy"), content);
		Files.setLastModifiedTime(independent, Files.getLastModifiedTime(original));
		Path file = directory.resolve("tree.tar");
		var tar = TarOptions.newBuilder().build();
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, tar, framing)) {
			archive.addDirectory("tree", source.toString());
		}
		String firstName = null;
		FileTime firstModified = null;
		FileTime firstAccess = null;
		FileTime firstCreation = null;
		int files = 0;
		int links = 0;
		try (var raw = Files.newInputStream(file); var input = new TarArchiveInputStream(decode(raw, framing))) {
			TarArchiveEntry entry;
			while ((entry = input.getNextEntry()) != null) {
				if (entry.isDirectory()) {
					continue;
				}
				if (entry.isLink()) {
					assertNotNull(firstName);
					assertEquals(firstName, entry.getLinkName());
					assertEquals(firstModified, entry.getLastModifiedTime());
					assertNotNull(firstAccess);
					assertEquals(firstAccess, entry.getLastAccessTime());
					assertNotNull(firstCreation);
					assertEquals(firstCreation, entry.getCreationTime());
					assertEquals(0L, entry.getSize());
					links++;
				} else {
					assertTrue(entry.isFile());
					assertArrayEquals(content, input.readAllBytes());
					if (!entry.getName().equals("tree/copy")) {
						firstName = entry.getName();
						firstModified = entry.getLastModifiedTime();
						firstAccess = entry.getLastAccessTime();
						firstCreation = entry.getCreationTime();
					}
					files++;
				}
			}
		}
		assertEquals(2, files);
		assertEquals(1, links);
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, tar, framing)) {
			Path out = directory.resolve("out");
			archive.extract(out, ExtractOptions.newBuilder().allowHardLinks(true).build());
			assertTrue(Files.isSameFile(out.resolve("tree/first"), out.resolve("tree/second")));
			assertFalse(Files.isSameFile(out.resolve("tree/first"), out.resolve("tree/copy")));
		}
	}

	@Test
	void longHardLinkTargetUsesPaxLinkpath() throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		Path original = Files.write(source.resolve("first"), new byte[]{19});
		Files.createLink(source.resolve("second"), original);
		String prefix = "p".repeat(96);
		Path file = directory.resolve("long.tar");
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options,
				TarOptions.newBuilder().volumeTemplate("long.tar").build(), CompressionFraming.RAW)) {
			archive.addDirectory(prefix, source.toString());
		}
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			assertTrue(input.getNextEntry().isDirectory());
			TarArchiveEntry first = input.getNextEntry();
			assertEquals((byte) '0', first.getLinkFlag());
			assertArrayEquals(new byte[]{19}, input.readAllBytes());
			TarArchiveEntry alias = input.getNextEntry();
			assertTrue(alias.isLink());
			assertEquals(first.getName(), alias.getLinkName());
			assertEquals(0L, alias.getSize());
			assertNull(input.getNextEntry());
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void commitChoosesPaxForIndividualMembers(CompressionFraming framing) throws Exception {
		String splitName = "p".repeat(120) + "/file";
		String longName = "a".repeat(101);
		String unicodeDir = "资料";
		Path file = directory.resolve("paths.tar");
		Path source = Files.write(directory.resolve("source"), new byte[]{31});
		Path folder = Files.createDirectory(directory.resolve("empty"));
		var ascii = ArchiveOptions.newBuilder().charset(StandardCharsets.US_ASCII).build();
		var tar = TarOptions.newBuilder().build();
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), ascii, tar, framing)) {
			writeTimedFile(archive, splitName, new byte[]{31}, null, null);
			archive.addFile(longName, source.toString(), "");
			archive.addFile(unicodeDir, folder.toString(), "");
			archive.addFile("next", source.toString(), "");
		}
		try (var raw = Files.newInputStream(file); var decoded = decode(raw, framing)) {
			byte[] bytes = decoded.readAllBytes();
			assertEquals((byte) '0', bytes[156]);
			assertEquals((byte) 'x', bytes[1024 + 156]);
			try (var input = new TarArchiveInputStream(new java.io.ByteArrayInputStream(bytes), "US-ASCII")) {
				assertEquals(splitName, input.getNextEntry().getName());
				assertEquals(longName, input.getNextEntry().getName());
				assertArrayEquals(new byte[]{31}, input.readAllBytes());
				var entry = input.getNextEntry();
				assertTrue(entry.isDirectory());
				assertTrue(entry.getName().equals(unicodeDir) || entry.getName().equals(unicodeDir + "/"));
				assertEquals("next", input.getNextEntry().getName());
				assertNull(input.getNextEntry());
			}
		}
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), ascii, tar, framing);
		     var reader = archive.openReader(archive.entry(longName).orElseThrow()).orElseThrow();
		     var input = reader.openStream()) {
			assertArrayEquals(new byte[]{31}, input.readAllBytes());
			assertEquals(EntryType.DIRECTORY, archive.entry(unicodeDir).orElseThrow().getEntryType());
			assertTrue(archive.entry("next").isPresent());
		}
	}

	@Test
	void commitCountsPaddedPaxHeadersAcrossMembers() throws Exception {
		Path source = Files.write(directory.resolve("data"), new byte[]{31});
		for (int budget : new int[]{2047, 2048}) {
			String fileName = "budget-" + budget + ".tar";
			Path file = directory.resolve(fileName);
			var limited = ArchiveOptions.newBuilder().limitBuilder().maxHeaderBytes(budget).confirm().build();
			try (var data = new LocalDataFile(file.toString(), "rw")) {
				var archive = ArchiveFile.tarFile(data, limited, TarOptions.newBuilder().volumeTemplate(fileName).build(), CompressionFraming.RAW);
				archive.addFile("a".repeat(101), source.toString(), "");
				archive.addFile("b".repeat(101), source.toString(), "");
				if (budget == 2047) {
					assertThrows(IOException.class, archive::close);
					assertEquals(0L, Files.size(file));
				} else {
					archive.close();
					try (var reopened = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), limited, TarOptions.newBuilder().volumeTemplate(fileName).build(), CompressionFraming.RAW)) {
						assertTrue(reopened.entry("b".repeat(101)).isPresent());
					}
				}
			}
		}
	}

	@Test
	void readOnlyAdaptorRejectsWriter() throws Exception {
		Path file = externalTar();
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(file.toString(), "r"),
				options, TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			assertThrows(IOException.class, () -> adaptor.openWriter("entry", ""));
		}
	}

	@Test
	void closedCreateAdaptorRejectsWriter() throws Exception {
		Path file = directory.resolve("new.tar");
		TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(file.toString(), "rw"),
				options, TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW));
		adaptor.close();
		assertThrows(IOException.class, () -> adaptor.openWriter("entry", ""));
	}

	@Test
	void abortedTarWriterCanBeReopened() throws Exception {
		Path target = directory.resolve("new.tar");
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(target.toString(), "rw"), options,
				TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var first = adaptor.openWriter("nested/data", "").orElseThrow();
			org.junit.jupiter.api.Assertions.assertSame(first, adaptor.openWriter("./nested/data", "").orElseThrow());
			first.abort();
			try (var second = adaptor.openWriter("nested/data", "").orElseThrow()) {
				org.junit.jupiter.api.Assertions.assertNotSame(first, second);
				assertEquals("nested/data", second.path());
				second.write(Files.write(directory.resolve("source"), new byte[]{17}));
				second.finish();
			}
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void releasesTarWriterWorkspace(boolean rollback) throws Exception {
		Path target = externalTar();
		byte[] original = Files.readAllBytes(target);
		Path source = Files.writeString(directory.resolve("source"), "replacement");
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(target.toString(), "rw"), options,
				TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var finished = (TarEntryResourceWriter) adaptor.openWriter("complete", "").orElseThrow();
			finished.write(source);
			finished.finish();
			Path staged = finished.finishedPayload();
			assertEquals("replacement", Files.readString(staged));
			var pending = adaptor.openWriter("pending", "").orElseThrow();
			try (var output = pending.openStream(0x50210000L)) {
				output.write(9);
				if (rollback) {
					adaptor.rollback();
				} else {
					adaptor.close();
				}
				assertThrows(IOException.class, () -> output.write(1));
				assertThrows(IOException.class, () -> adaptor.openWriter("late", ""));
			}
			assertTrue(Files.notExists(staged));
			assertTrue(Files.notExists(staged.getParent()));
		}
		assertArrayEquals(original, Files.readAllBytes(target));
	}

	@Test
	void rawCommitWritesAlignedMembersAndEndRecords() throws Exception {
		Path file = directory.resolve("layout.tar");
		byte[] boundary = new byte[512];
		byte[] unaligned = new byte[513];
		new Random(61).nextBytes(boundary);
		new Random(62).nextBytes(unaligned);
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"),
				options, TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			writeTimedFile(archive, "boundary", boundary, null, null);
			writeTimedFile(archive, "nested/unaligned", unaligned, null, null);
			try (var skipped = archive.openWriter("cancelled", "").orElseThrow()) {
				skipped.abort();
			}
			writeTimedFile(archive, "empty", new byte[0], null, null);
		}
		byte[] bytes = Files.readAllBytes(file);
		int emptyHeader = 5 * 512;
		assertTrue(bytes.length >= emptyHeader + 3 * 512);
		assertArrayEquals(new byte[511], Arrays.copyOfRange(bytes, emptyHeader - 511, emptyHeader));
		assertArrayEquals(new byte[bytes.length - emptyHeader - 512],
				Arrays.copyOfRange(bytes, emptyHeader + 512, bytes.length));
		try (var input = new TarArchiveInputStream(Files.newInputStream(file))) {
			assertEquals("boundary", input.getNextEntry().getName());
			assertArrayEquals(boundary, input.readAllBytes());
			assertEquals("nested/unaligned", input.getNextEntry().getName());
			assertArrayEquals(unaligned, input.readAllBytes());
			assertEquals("empty", input.getNextEntry().getName());
			assertEquals(0, input.readAllBytes().length);
			assertNull(input.getNextEntry());
		}
	}

	@Test
	void emptyRawCommitCanBeRepeated() throws Exception {
		Path target = directory.resolve("empty.tar");
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(target.toString(), "rw"), options,
				TarOptions.newBuilder().volumeTemplate("empty.tar").build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.commit(null);
			byte[] committed = Files.readAllBytes(target);
			assertTrue(committed.length >= 1024);
			assertEquals(0, committed.length % 512);
			assertArrayEquals(new byte[committed.length], committed);
			adaptor.commit(null);
			assertArrayEquals(committed, Files.readAllBytes(target));
		}
	}

	@Test
	void committedRawArchiveRejectsNewWriter() throws Exception {
		Path target = directory.resolve("committed.tar");
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(target.toString(), "rw"),
				options, TarOptions.newBuilder().volumeTemplate("committed.tar").build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.commit(null);
			assertThrows(IOException.class, () -> adaptor.openWriter("late", ""));
		}
	}

	@Test
	void committedRawArchiveRejectsRollback() throws Exception {
		Path target = directory.resolve("committed.tar");
		try (TarAdaptor adaptor = new TarAdaptor(new LocalDataFile(target.toString(), "rw"),
				options, TarOptions.newBuilder().volumeTemplate("committed.tar").build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			adaptor.commit(null);
			byte[] committed = Files.readAllBytes(target);
			assertThrows(IOException.class, adaptor::rollback);
			assertArrayEquals(committed, Files.readAllBytes(target));
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"GZIP", "BZIP2_STREAM", "XZ"})
	void emptyCompressedArchiveContainsTarEndRecords(CompressionFraming framing) throws Exception {
		Path target = directory.resolve("empty-compressed");
		try (ArchiveFile ignore = ArchiveFile.tarFile(new LocalDataFile(target.toString(), "rw"),
				options, TarOptions.newBuilder().volumeTemplate("empty-compressed").build(), framing)) {
			// Closing an empty CREATE session also finishes the compression stream.
		}
		try (InputStream raw = Files.newInputStream(target); InputStream decoded = decode(raw, framing)) {
			byte[] tarBytes = decoded.readAllBytes();
			assertTrue(tarBytes.length >= 1024);
			assertEquals(0, tarBytes.length % 512);
			assertArrayEquals(new byte[tarBytes.length], tarBytes);
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void unfinishedMemberDoesNotPublishPartialArchive(CompressionFraming framing) throws Exception {
		Path target = directory.resolve("unfinished.tar");
		Path source = Files.writeString(directory.resolve("source"), "ready");
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(target.toString(), "rw"),
				options, TarOptions.newBuilder().volumeTemplate("unfinished.tar").build(), framing)) {
			archive.addFile("ready", source.toString(), "");
			try (ResourceWriter pending = archive.openWriter("pending", "").orElseThrow()) {
				try (OutputStream stream = pending.openStream(0x50210000L)) {
					stream.write(7);
				}
				// The stream is closed, but the writer still has an unfinished entry.
				assertThrows(IOException.class, archive::close);
			}
		}
		assertTrue(Files.notExists(target) || Files.size(target) == 0);
		try (var children = Files.list(directory)) {
			assertFalse(children.anyMatch(path -> !path.equals(source) && !path.equals(target)));
		}
	}

	@Test
	void rollbackPreservesDestination() throws Exception {
		Path file = Files.writeString(directory.resolve("target"), "original");
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			archive.addFile("original", file.toString(), "");
			archive.rollback();
		}
		assertEquals("original", Files.readString(file));
	}

	@Test
	void refusesEscapingEntry() throws Exception {
		Path file = directory.resolve("external.tar");
		try (TarArchiveOutputStream output = new TarArchiveOutputStream(Files.newOutputStream(file))) {
			output.putArchiveEntry(new TarArchiveEntry("../outside"));
			output.closeArchiveEntry();
		}
		assertThrows(IOException.class, () -> {
			try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
				archive.extract(directory.resolve("out"), ExtractOptions.newBuilder().build());
			}
		});
		assertFalse(Files.exists(directory.resolve("outside")));
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void readsIndependentlyWrittenTar(CompressionFraming framing) throws Exception {
		Path file = externalTar(framing);
		try (ArchiveFile archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options,
				TarOptions.newBuilder().build(), framing)) {
			var entry = archive.entry("data").orElseThrow();
			assertEquals(EntryType.FILE, entry.getEntryType());
			assertEquals(3, entry.getUncompressedSize());
			assertTrue(archive.entry("missing").isEmpty());
			try (ResourceReader reader = archive.openReader(entry).orElseThrow();
			     InputStream input = reader.openStream()) {
				assertArrayEquals("abc".getBytes(StandardCharsets.US_ASCII), input.readAllBytes());
			}
			Path output = directory.resolve("out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertEquals("abc", Files.readString(output.resolve("data")));
			assertTrue(Files.isDirectory(output.resolve("empty-dir")));
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"checksum", "truncatedPayload"})
	void rejectsDamagedTar(String damage) throws Exception {
		Path file = externalTar();
		byte[] bytes = Files.readAllBytes(file);
		if (damage.equals("checksum")) {
			bytes[0] ^= 1;
		} else {
			bytes = Arrays.copyOf(bytes, 512 + 2);
		}
		Files.write(file, bytes);
		assertRejected(file, options);
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void commitsExactModificationTimes(CompressionFraming framing) throws Exception {
		Path file = directory.resolve("mtime.tar");
		var tar = TarOptions.newBuilder().build();
		var times = new java.time.Instant[]{
				java.time.Instant.ofEpochSecond(-1, 750_000_000),
				java.time.Instant.ofEpochSecond(1_600_000_001, 123_456_789),
				java.time.Instant.EPOCH,
				Instant.MIN,
				Instant.MIN.plusNanos(1),
				Instant.MAX};
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, tar, framing)) {
			for (int i = 0; i < times.length; i++) {
				String name = "file" + i;
				var metadata = org.nervousync.archive.ArchiveEntry.newBuilder().entryPath(name)
						.entryType(EntryType.FILE).lastModified(times[i]).build();
				try (var writer = archive.openWriter(name, "").orElseThrow()) {
					try (var stream = writer.openStream(metadata)) {
						stream.write(i);
					}
					writer.finish();
				}
			}
		}
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, tar, framing)) {
			for (int i = 0; i < times.length; i++) {
				var entry = archive.entry("file" + i).orElseThrow();
				assertEquals(times[i], entry.getLastModified());
				try (var reader = archive.openReader(entry).orElseThrow(); var input = reader.openStream()) {
					assertArrayEquals(new byte[]{(byte) i}, input.readAllBytes());
				}
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
	void commitsOptionalPaxTimes(CompressionFraming framing) throws Exception {
		Instant[] access = {Instant.ofEpochSecond(-1, 750_000_000), Instant.EPOCH, null, null};
		Instant[] creation = {Instant.ofEpochSecond(1, 123_456_789), null, Instant.EPOCH, null};
		Path file = directory.resolve("times");
		var tar = TarOptions.newBuilder().volumeTemplate("times").build();
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "rw"), options, tar, framing)) {
			for (int i = 0; i < access.length; i++) {
				writeTimedFile(archive, "file" + i, new byte[]{(byte) i}, access[i], creation[i]);
			}
		}
		try (var raw = Files.newInputStream(file); var input = new TarArchiveInputStream(decode(raw, framing));
		     var archive = ArchiveFile.tarFile(new LocalDataFile(file.toString(), "r"), options, tar, framing)) {
			for (int i = 0; i < access.length; i++) {
				var indexed = archive.entry("file" + i).orElseThrow();
				assertEquals(access[i], indexed.getLastAccessTime());
				assertEquals(creation[i], indexed.getCreationTime());
				var entry = input.getNextEntry();
				assertEquals(indexed.getEntryPath(), entry.getName());
				assertEquals(access[i] == null ? null : FileTime.from(access[i]), entry.getLastAccessTime());
				assertEquals(creation[i] == null ? null : FileTime.from(creation[i]), entry.getCreationTime());
				assertArrayEquals(new byte[]{(byte) i}, input.readAllBytes());
			}
			assertNull(input.getNextEntry());
		}
	}

	private static void writeTimedFile(ArchiveFile archive, String name, byte[] body, Instant access, Instant creation)
			throws Exception {
		var metadata = ArchiveEntry.newBuilder().entryPath(name).entryType(EntryType.FILE)
				.lastModified(Instant.EPOCH).lastAccess(access).createTimestamp(creation).build();
		try (var writer = archive.openWriter(name, "").orElseThrow()) {
			try (var stream = writer.openStream(metadata)) {
				stream.write(body);
			}
			writer.finish();
		}
	}

	@Test
	void enforcesEntrySizeLimit() throws Exception {
		assertRejected(externalTar(), ArchiveOptions.newBuilder().limitBuilder().maxEntryBytes(2).confirm().build());
	}

	private void assertRejected(Path file, ArchiveOptions readOptions) throws IOException {
		Path output = directory.resolve("out");
		try (DataFile dataFile = new LocalDataFile(file.toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (ArchiveFile archive = ArchiveFile.tarFile(dataFile, readOptions, TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
					archive.extract(output, ExtractOptions.newBuilder().build());
				}
			});
		}
		assertFalse(Files.exists(output.resolve("data")));
	}

	private Path externalTar() throws IOException {
		return externalTar(CompressionFraming.RAW);
	}

	private Path externalTar(CompressionFraming framing) throws IOException {
		Path file = directory.resolve("external.tar");
		try (OutputStream raw = Files.newOutputStream(file);
		     TarArchiveOutputStream output = new TarArchiveOutputStream(encode(raw, framing))) {
			TarArchiveEntry entry = new TarArchiveEntry("data");
			entry.setSize(3);
			output.putArchiveEntry(entry);
			output.write("abc".getBytes(StandardCharsets.US_ASCII));
			output.closeArchiveEntry();
			output.putArchiveEntry(new TarArchiveEntry("empty-dir/"));
			output.closeArchiveEntry();
		}
		return file;
	}

	private static OutputStream encode(OutputStream raw, CompressionFraming framing) throws IOException {
		CompressorStreamFactory factory = new CompressorStreamFactory();
		return switch (framing) {
			case RAW -> raw;
			case GZIP -> factory.createCompressorOutputStream(CompressorStreamFactory.GZIP, raw);
			case BZIP2_STREAM -> factory.createCompressorOutputStream(CompressorStreamFactory.BZIP2, raw);
			case XZ -> factory.createCompressorOutputStream(CompressorStreamFactory.XZ, raw);
			default -> throw new AssertionError(framing);
		};
	}

	private static InputStream decode(InputStream raw, CompressionFraming framing) throws IOException {
		CompressorStreamFactory factory = new CompressorStreamFactory();
		return switch (framing) {
			case RAW -> raw;
			case GZIP -> factory.createCompressorInputStream(CompressorStreamFactory.GZIP, raw);
			case BZIP2_STREAM -> factory.createCompressorInputStream(CompressorStreamFactory.BZIP2, raw);
			case XZ -> factory.createCompressorInputStream(CompressorStreamFactory.XZ, raw);
			default -> throw new AssertionError(framing);
		};
	}
}
