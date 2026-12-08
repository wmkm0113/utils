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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TarCommonsCompressInteropTest {
	private static final String LONG_NAME = "docs/" + "归档".repeat(20) + ".bin";
	private static final String DIRECTORY = "empty-dir";
	private static final Instant MTIME = Instant.parse("2024-01-02T03:04:05Z");
	private static final ArchiveOptions OPTIONS = ArchiveOptions.newBuilder().charset(StandardCharsets.UTF_8).build();
	private static final TarOptions SINGLE = TarOptions.newBuilder().build();

	@TempDir
	Path directory;

	enum Format {
		TAR(CompressionFraming.RAW, null),
		TAR_GZ(CompressionFraming.GZIP, CompressorStreamFactory.GZIP),
		TAR_BZ2(CompressionFraming.BZIP2_STREAM, CompressorStreamFactory.BZIP2),
		TAR_XZ(CompressionFraming.XZ, CompressorStreamFactory.XZ);

		final CompressionFraming framing;
		final String commonsCodec;

		Format(CompressionFraming framing, String commonsCodec) {
			this.framing = framing;
			this.commonsCodec = commonsCodec;
		}

		InputStream decode(InputStream input) throws IOException {
			return commonsCodec == null ? input : new CompressorStreamFactory().createCompressorInputStream(commonsCodec, input);
		}

		OutputStream encode(OutputStream output) throws IOException {
			return commonsCodec == null ? output : new CompressorStreamFactory().createCompressorOutputStream(commonsCodec, output);
		}
	}

	// The last component of LONG_NAME exceeds the 100-byte ustar name field in UTF-8.
	private static Map<String, byte[]> files() {
		Map<String, byte[]> files = new LinkedHashMap<>();
		Random random = new Random(5321);
		for (int size : new int[]{0, 511, 512, 513}) {
			byte[] data = new byte[size];
			random.nextBytes(data);
			files.put(size == 513 ? LONG_NAME : "docs/size-" + size, data);
		}
		return files;
	}

	private static ArchiveFile open(Path path, String mode, TarOptions tar, Format format) throws IOException {
		return ArchiveFile.tarFile(new LocalDataFile(path.toString(), mode), OPTIONS, tar, format.framing);
	}

	private void writeWithUtils(Path target, TarOptions tar, Format format, Map<String, byte[]> files) throws Exception {
		Path source = Files.createDirectory(directory.resolve("sources"));
		try (ArchiveFile archive = open(target, "rw", tar, format)) {
			for (Map.Entry<String, byte[]> member : files.entrySet()) {
				Path file = Files.write(source.resolve("file-" + member.getValue().length), member.getValue());
				Files.setLastModifiedTime(file, FileTime.from(MTIME));
				archive.addFile(member.getKey(), file.toString(), "");
			}
			Path folder = Files.createDirectory(source.resolve(DIRECTORY));
			archive.addFile(DIRECTORY, folder.toString(), "");
		}
	}

	private static void assertCommonsContents(InputStream decoded, Map<String, byte[]> expected) throws IOException {
		Set<String> seen = new HashSet<>();
		boolean sawDirectory = false;
		try (var tar = new TarArchiveInputStream(decoded, StandardCharsets.UTF_8.name())) {
			for (TarArchiveEntry entry; (entry = tar.getNextEntry()) != null; ) {
				assertTrue(entry.isCheckSumOK(), entry.getName());
				if (entry.isDirectory()) {
					assertFalse(sawDirectory);
					assertTrue(entry.getName().equals(DIRECTORY) || entry.getName().equals(DIRECTORY + "/"));
					assertEquals(0L, entry.getSize());
					sawDirectory = true;
				} else {
					String name = entry.getName();
					assertTrue(entry.isFile(), name);
					assertTrue(expected.containsKey(name) && seen.add(name), name);
					assertEquals(expected.get(name).length, entry.getSize(), name);
					assertEquals(MTIME, entry.getLastModifiedTime().toInstant(), name);
					assertArrayEquals(expected.get(name), tar.readAllBytes(), name);
				}
			}
		}
		assertEquals(expected.keySet(), seen);
		assertTrue(sawDirectory);
	}

	@ParameterizedTest
	@EnumSource(Format.class)
	void utilsCreatesArchiveThatCommonsCanRead(Format format) throws Exception {
		Path archive = directory.resolve("from-utils.tar");
		Map<String, byte[]> expected = files();
		writeWithUtils(archive, SINGLE, format, expected);
		try (InputStream raw = Files.newInputStream(archive)) {
			assertCommonsContents(format.decode(raw), expected);
		}
	}

	static Stream<Arguments> commonsFormats() {
		return Arrays.stream(Format.values()).flatMap(format -> Stream.of(
				Arguments.of(format, TarArchiveOutputStream.LONGFILE_POSIX),
				Arguments.of(format, TarArchiveOutputStream.LONGFILE_GNU)));
	}

	@ParameterizedTest
	@MethodSource("commonsFormats")
	void commonsCreatesArchiveThatUtilsCanIndexReadAndExtract(Format format, int longFileMode) throws Exception {
		Path archive = directory.resolve("from-commons.tar");
		Map<String, byte[]> expected = files();
		try (OutputStream raw = Files.newOutputStream(archive);
		     var tar = new TarArchiveOutputStream(format.encode(raw), StandardCharsets.UTF_8.name())) {
			tar.setLongFileMode(longFileMode);
			for (Map.Entry<String, byte[]> member : expected.entrySet()) {
				var entry = new TarArchiveEntry(member.getKey());
				entry.setSize(member.getValue().length);
				entry.setModTime(FileTime.from(MTIME));
				entry.setMode(0640);
				tar.putArchiveEntry(entry);
				tar.write(member.getValue());
				tar.closeArchiveEntry();
			}
			tar.putArchiveEntry(new TarArchiveEntry(DIRECTORY + "/"));
			tar.closeArchiveEntry();
		}

		try (ArchiveFile tar = open(archive, "r", SINGLE, format)) {
			assertEquals(EntryType.DIRECTORY, tar.entry(DIRECTORY + "/").orElseThrow().getEntryType());
			for (Map.Entry<String, byte[]> member : expected.entrySet()) {
				ArchiveEntry entry = tar.entry(member.getKey()).orElseThrow();
				assertEquals(EntryType.FILE, entry.getEntryType());
				assertEquals(member.getValue().length, entry.getUncompressedSize());
				assertEquals(MTIME, entry.getLastModified());
				assertEquals(0640, entry.getUnixMode() & 0777);
				try (var reader = tar.openReader(entry).orElseThrow(); var body = reader.openStream()) {
					assertArrayEquals(member.getValue(), body.readAllBytes(), member.getKey());
				}
			}
			Path out = directory.resolve("extracted");
			tar.extract(out, ExtractOptions.newBuilder().build());
			assertTrue(Files.isDirectory(out.resolve(DIRECTORY)));
			for (Map.Entry<String, byte[]> member : expected.entrySet()) {
				assertArrayEquals(member.getValue(), Files.readAllBytes(out.resolve(member.getKey())), member.getKey());
			}
		}
	}

	@ParameterizedTest
	@EnumSource(Format.class)
	void commonsReadsCompletedCallerStream(Format format) throws Exception {
		byte[] expected = files().get(LONG_NAME);
		var entry = ArchiveEntry.newBuilder().entryPath(LONG_NAME).entryType(EntryType.FILE)
				.lastModified(MTIME).build(); // Deliberately leave the size unknown.
		var bytes = new ByteArrayOutputStream();
		try (var writer = new org.nervousync.archive.tar.io.TarArchiveOutputStream(bytes, OPTIONS, SINGLE, format.framing)) {
			writer.writeEntry(entry, new ByteArrayInputStream(expected));
			writer.finish();
			try (var reader = new TarArchiveInputStream(format.decode(new ByteArrayInputStream(bytes.toByteArray())),
					StandardCharsets.UTF_8.name())) {
				var actual = reader.getNextEntry();
				assertNotNull(actual);
				assertEquals(LONG_NAME, actual.getName());
				assertEquals(expected.length, actual.getSize());
				assertArrayEquals(expected, reader.readAllBytes());
				assertNull(reader.getNextEntry());
			}
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void commonsReadsReassembledGzipStreamVolumes(boolean splitFirst) throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, splitFirst, 400, "part").build();
		Path volumes = directory.resolve("volume-set");
		Map<String, byte[]> expected = files();
		writeWithUtils(volumes, options, Format.TAR_GZ, expected);
		List<Path> parts;
		try (Stream<Path> paths = Files.list(volumes)) {
			parts = paths.sorted().toList();
		}
		assertTrue(parts.size() > 1);
		var joined = new ByteArrayOutputStream();
		for (int i = 0; i < parts.size(); i++) {
			Path part = parts.get(i);
			assertEquals(options.volumeName(i + 1), part.getFileName().toString());
			try (InputStream raw = Files.newInputStream(part);
			     InputStream contents = splitFirst ? Format.TAR_GZ.decode(raw) : raw) {
				contents.transferTo(joined);
			}
		}
		var stream = new ByteArrayInputStream(joined.toByteArray());
		assertCommonsContents(splitFirst ? stream : Format.TAR_GZ.decode(stream), expected);
	}
}
