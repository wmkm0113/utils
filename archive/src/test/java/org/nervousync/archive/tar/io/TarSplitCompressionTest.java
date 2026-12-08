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

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.compressors.CompressorStreamFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.enumerations.OverrideMode;
import org.nervousync.archive.enumerations.UnsafePolicy;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.TarOptions;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;

class TarSplitCompressionTest {
	@TempDir Path directory;
	private static final int PAYLOAD_SIZE = 25001;

	@ParameterizedTest
	@CsvSource({
			"GNU,512", "GNU,1023", "GNU,1024", "GNU,1535",
			"PAX,512", "PAX,1023", "PAX,1024", "PAX,1535"
	})
	void checksNativeFinalVolumeBoundary(TarOptions.SplitType type, int finalBytes) throws Exception {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (var tar = new TarArchiveOutputStream(bytes)) {
			tar.putArchiveEntry(new TarArchiveEntry("before"));
			tar.closeArchiveEntry();
			var payload = new TarArchiveEntry("payload");
			payload.setSize(1);
			tar.putArchiveEntry(payload);
			tar.write(42);
			tar.closeArchiveEntry();
			tar.putArchiveEntry(new TarArchiveEntry("after"));
			tar.closeArchiveEntry();
		}
		// Volume two begins at the payload header. The next member starts at byte 1024 of this volume.
		byte[] logical = Arrays.copyOf(bytes.toByteArray(), 512 + finalBytes);
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(logical, 512));
		Path last = Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(logical, 512, logical.length));
		try (var input = new TarSplitInputStream.VolumeInputStream(Arrays.asList(first.toString(), last.toString()), CompressionFraming.RAW, type, StandardCharsets.UTF_8)) {
			assertArrayEquals(logical, input.readNBytes(logical.length));
			if (finalBytes == 1024) {
				assertEquals(-1, input.read());
			} else {
				EOFException failure = assertThrows(EOFException.class, input::read);
				Assertions.assertSame(failure, assertThrows(IOException.class, input::read).getCause());
			}
		}
		// On Windows an unclosed split stream prevents deletion.
		Files.delete(first);
		Files.delete(last);
	}

	@ParameterizedTest
	@CsvSource({"GNU,false", "GNU,true", "PAX,false", "PAX,true"})
	void indexesDirectoryCapacityBeforeNativeVolumeBoundary(TarOptions.SplitType type, boolean paxSize)
			throws Exception {
		ByteArrayOutputStream first = new ByteArrayOutputStream();
		if (paxSize) {
			byte[] pax = "12 size=512\n".getBytes(StandardCharsets.US_ASCII);
			first.write(memberHeader("PaxHeaders/folder", 'x', pax.length));
			first.write(pax);
			first.write(new byte[512 - pax.length]);
		}
		first.write(memberHeader("folder/", '5', paxSize ? 0 : 512));
		first.write(memberHeader("folder/item", '0', 2));
		first.write(new byte[]{'o', 'k'});
		first.write(new byte[510]);
		Files.write(directory.resolve("sample.001"), first.toByteArray());
		Files.write(directory.resolve("sample.002"), new byte[1024]);

		var tar = options(type);
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tar, CompressionFraming.RAW)) {
			var folder = archive.entry("folder/").orElseThrow();
			assertEquals(EntryType.DIRECTORY, folder.getEntryType());
			assertEquals(0, folder.getUncompressedSize());
			assertTrue(archive.openReader(folder).isEmpty());
			var item = archive.entry("folder/item").orElseThrow();
			try (var reader = archive.openReader(item).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(new byte[]{'o', 'k'}, input.readAllBytes());
			}
			Path output = directory.resolve("directory-capacity-out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertTrue(Files.isDirectory(output.resolve("folder")));
			assertEquals("ok", Files.readString(output.resolve("folder/item")));
		}
	}

	@ParameterizedTest
	@CsvSource({
			"GNU,false,false", "GNU,true,false", "GNU,false,true", "GNU,true,true",
			"PAX,false,false", "PAX,true,false", "PAX,false,true", "PAX,true,true"
	})
	void usesGnuLongNameForDirectoryClassificationBeforeVolumeBoundary(TarOptions.SplitType type,
	                                                                  boolean directoryEntry,
	                                                                  boolean paxMetadata) throws Exception {
		String effectiveName = (directoryEntry ? "directory-" : "renamed-") + "n".repeat(120)
				+ (directoryEntry ? "/" : "");
		byte[] longName = (effectiveName + '\0').getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream first = new ByteArrayOutputStream();
		first.write(memberHeader("././@LongLink", 'L', longName.length));
		first.write(longName);
		first.write(new byte[(512 - longName.length % 512) % 512]);
		if (paxMetadata) {
			byte[] pax = "11 mtime=1\n".getBytes(StandardCharsets.US_ASCII);
			first.write(memberHeader("PaxHeaders/member", 'x', pax.length));
			first.write(pax);
			first.write(new byte[512 - pax.length]);
		}
		first.write(memberHeader(directoryEntry ? "placeholder" : "placeholder/", '0',
				directoryEntry ? 512 : 2));
		if (!directoryEntry) {
			first.write(new byte[]{'o', 'k'});
			first.write(new byte[510]);
		}
		first.write(memberHeader("tail", '0', 1));
		first.write(7);
		first.write(new byte[511]);
		Files.write(directory.resolve("sample.001"), first.toByteArray());
		Files.write(directory.resolve("sample.002"), new byte[1024]);

		var tar = options(type);
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tar, CompressionFraming.RAW)) {
			Path output = directory.resolve("gnu-long-name-out");
			if (directoryEntry) {
				var folder = archive.entry(effectiveName).orElseThrow();
				assertEquals(EntryType.DIRECTORY, folder.getEntryType());
				assertTrue(archive.openReader(folder).isEmpty());
			} else {
				var renamed = archive.entry(effectiveName).orElseThrow();
				assertEquals(EntryType.FILE, renamed.getEntryType());
				try (var reader = archive.openReader(renamed).orElseThrow(); var input = reader.openStream()) {
					assertArrayEquals(new byte[]{'o', 'k'}, input.readAllBytes());
				}
			}
			archive.extract(output, ExtractOptions.newBuilder().build());
			if (directoryEntry) {
				assertTrue(Files.isDirectory(output.resolve(effectiveName)));
			} else {
				assertEquals("ok", Files.readString(output.resolve(effectiveName)));
			}
			assertArrayEquals(new byte[]{7}, Files.readAllBytes(output.resolve("tail")));
		}
	}

	@Test
	void doesNotDecodePhysicalNameOverriddenByGnuLongName() throws Exception {
		byte[] longName = "renamed\0".getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream first = new ByteArrayOutputStream();
		first.write(memberHeader("././@LongLink", 'L', longName.length));
		first.write(longName);
		first.write(new byte[512 - longName.length]);
		byte[] member = memberHeader("placeholder", '0', 2);
		Arrays.fill(member, 0, 100, (byte) 0);
		member[0] = (byte) 0xff;
		setSizeAndChecksum(member, 2);
		first.write(member);
		first.write(new byte[]{'o', 'k'});
		first.write(new byte[510]);
		first.write(memberHeader("tail", '0', 1));
		first.write(7);
		first.write(new byte[511]);
		Files.write(directory.resolve("sample.001"), first.toByteArray());
		Files.write(directory.resolve("sample.002"), new byte[1024]);

		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     options(TarOptions.SplitType.GNU), CompressionFraming.RAW)) {
			var renamed = archive.entry("renamed").orElseThrow();
			assertEquals(EntryType.FILE, renamed.getEntryType());
			try (var reader = archive.openReader(renamed).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(new byte[]{'o', 'k'}, input.readAllBytes());
			}
			Path output = directory.resolve("gnu-overridden-name-out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertEquals("ok", Files.readString(output.resolve("renamed")));
			assertArrayEquals(new byte[]{7}, Files.readAllBytes(output.resolve("tail")));
		}
	}

	@ParameterizedTest
	@CsvSource({
			"gz,single", "bzip2,single", "gz,stream", "bzip2,stream",
			"gz,first", "bzip2,first", "gz,next", "bzip2,next"
	})
	void releasesFilesWhenDecoderHeaderIsInvalid(String codec, String layout) throws Exception {
		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP : CompressionFraming.BZIP2_STREAM;
		Path first = directory.resolve("sample.001");
		Path second = directory.resolve("sample.002");
		byte[] invalid = {0, 0, 0, 0};
		boolean single = layout.equals("single");
		boolean stream = layout.equals("stream");
		if (stream) {
			Files.write(first, Arrays.copyOf(invalid, 1));
			Files.write(second, Arrays.copyOfRange(invalid, 1, invalid.length));
		} else if (layout.equals("next")) {
			Files.write(first, compress(new byte[0], codec));
			Files.write(second, invalid);
		} else {
			Files.write(first, invalid);
		}
		TarOptions tar = single ? TarOptions.newBuilder().build() : options(!stream);
		try (LocalDataFile source = new LocalDataFile(first.toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (var input = new TarSplitInputStream(source, framing, tar, StandardCharsets.UTF_8)) {
					input.read();
				}
			});
		}
		// On Windows an unclosed input handle prevents deletion.
		Files.delete(first);
		if (stream || layout.equals("next")) {
			Files.delete(second);
		}
	}

	@ParameterizedTest
	@CsvSource({
			"GNU,gz", "GNU,bzip2", "GNU,xz",
			"PAX,gz", "PAX,bzip2", "PAX,xz"
	})
	void retainsNextVolumeFailureAndReleasesFiles(TarOptions.SplitType splitType, String codec) throws Exception {
		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP
				: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		Path first = Files.write(directory.resolve("sample.001"), compress(new byte[0], codec));
		Path second = Files.write(directory.resolve("sample.002"), new byte[]{0, 0, 0, 0});
		IOException failure;
		try (var input = new TarSplitInputStream.VolumeInputStream(List.of(first.toString(), second.toString()),
				framing, splitType, StandardCharsets.UTF_8)) {
			failure = assertThrows(IOException.class, input::read);
			IOException retry = assertThrows(IOException.class, input::read);
			Assertions.assertSame(failure, retry.getCause());
		}
		// On Windows an unclosed decoder or raw file handle prevents deletion.
		Files.delete(first);
		Files.delete(second);
	}

	@ParameterizedTest
	@ValueSource(strings = {"gz", "bzip2", "xz"})
	void retainsSplitBlockVolumeFailureAndReleasesFiles(String codec) throws Exception {
		byte[] tar = tarBytes();
		int cut = 8192;
		int entryOffset = cut - 512;
		byte[] continuation = gnuControl("payload", 'M', PAYLOAD_SIZE - entryOffset, entryOffset);
		Path first = Files.write(directory.resolve("sample.001"), compress(Arrays.copyOf(tar, cut), codec));
		Path second = Files.write(directory.resolve("sample.002"),
				compress(Arrays.copyOf(continuation, 256), codec));
		Path third = Files.write(directory.resolve("sample.003"), new byte[]{0, 0, 0, 0});
		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP
				: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;

		IOException failure;
		try (var input = new TarSplitInputStream.VolumeInputStream(Arrays.asList(first.toString(), second.toString(), third.toString()),
				framing, TarOptions.SplitType.GNU, StandardCharsets.UTF_8)) {
			assertEquals(cut, input.readNBytes(cut).length);
			failure = assertThrows(IOException.class, input::read);
			IOException retry = assertThrows(IOException.class, input::read);
			Assertions.assertSame(failure, retry.getCause());
		}
		Files.delete(first);
		Files.delete(second);
		Files.delete(third);
	}

	@ParameterizedTest
	@CsvSource({"GNU,false", "GNU,true", "PAX,false", "PAX,true"})
	void retainsContinuationValidationFailureAndReleasesFiles(TarOptions.SplitType splitType, boolean gzip)
			throws Exception {
		List<Path> parts = new ArrayList<>();
		if (splitType == TarOptions.SplitType.GNU) {
			byte[] tar = tarBytes();
			int cut = 8192;
			int entryOffset = cut - 512;
			parts.add(Files.write(directory.resolve("sample.001"), Arrays.copyOf(tar, cut)));
			ByteArrayOutputStream second = new ByteArrayOutputStream();
			second.write(gnuControl("payload", 'M', PAYLOAD_SIZE - entryOffset, entryOffset + 1));
			second.write(tar, cut, tar.length - cut);
			parts.add(Files.write(directory.resolve("sample.002"), second.toByteArray()));
		} else {
			writeNativePaxVolumes(false);
			parts.add(directory.resolve("sample.001"));
			parts.add(directory.resolve("sample.002"));
			parts.add(directory.resolve("sample.003"));
			Path second = parts.get(1);
			byte[] volume = Files.readAllBytes(second);
			String body = new String(volume, 512, 512, StandardCharsets.US_ASCII);
			String prefix = "GNU.volume.offset=";
			int field = body.indexOf(prefix + "7680\n");
			assertTrue(field >= 0);
			putAscii(volume, 512 + field + prefix.length(), "7681");
			Files.write(second, volume);
		}
		CompressionFraming framing = gzip ? CompressionFraming.GZIP : CompressionFraming.RAW;
		if (gzip) {
			for (Path part : parts) {
				Files.write(part, compress(Files.readAllBytes(part), "gz"));
			}
		}

		IOException failure;
		try (var input = new TarSplitInputStream.VolumeInputStream(parts.stream().map(Path::toString).collect(java.util.stream.Collectors.toList()),
				framing, splitType, StandardCharsets.UTF_8)) {
			assertEquals(8192, input.readNBytes(8192).length);
			failure = assertThrows(IOException.class, input::read);
			IOException retry = assertThrows(IOException.class, input::read);
			Assertions.assertSame(failure, retry.getCause());
		}
		for (Path part : parts) {
			Files.delete(part);
		}
	}

	@ParameterizedTest
	@CsvSource({
			"GNU,gz", "GNU,bzip2", "GNU,xz",
			"PAX,gz", "PAX,bzip2", "PAX,xz"
	})
	void retainsTruncatedCompressedVolumeFailureAndReleasesFiles(TarOptions.SplitType splitType, String codec)
			throws Exception {
		List<Path> parts = writeNativeContinuationVolumes(splitType);
		for (Path part : parts) {
			Files.write(part, compress(Files.readAllBytes(part), codec));
		}
		Path truncated = parts.get(1);
		byte[] compressed = Files.readAllBytes(truncated);
		int retained = Math.max(16, compressed.length / 2);
		assertTrue(retained < compressed.length);
		Files.write(truncated, Arrays.copyOf(compressed, retained));

		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP
				: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		IOException failure;
		try (var input = new TarSplitInputStream.VolumeInputStream(parts.stream().map(Path::toString).collect(java.util.stream.Collectors.toList()),
				framing, splitType, StandardCharsets.UTF_8)) {
			failure = assertThrows(IOException.class, () -> input.transferTo(OutputStream.nullOutputStream()));
			IOException retry = assertThrows(IOException.class, input::read);
			Assertions.assertSame(failure, retry.getCause());
		}
		for (Path part : parts) {
			Files.delete(part);
		}
	}

	@ParameterizedTest
	@CsvSource({
			"GNU,gz", "GNU,bzip2", "GNU,xz",
			"PAX,gz", "PAX,bzip2", "PAX,xz"
	})
	void rejectsCorruptCompressedVolumeTrailer(TarOptions.SplitType splitType, String codec) throws Exception {
		List<Path> parts = writeNativeContinuationVolumes(splitType);
		for (Path part : parts) {
			Files.write(part, compress(Files.readAllBytes(part), codec));
		}
		Path corrupt = parts.get(1);
		byte[] compressed = Files.readAllBytes(corrupt);
		int position = codec.equals("gz") ? compressed.length - 8
				: codec.equals("xz") ? compressed.length - 12 : compressed.length - 3;
		assertTrue(position > 0);
		compressed[position] ^= 1;
		Files.write(corrupt, compressed);

		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP
				: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		IOException failure;
		try (var input = new TarSplitInputStream.VolumeInputStream(parts.stream().map(Path::toString).collect(java.util.stream.Collectors.toList()),
				framing, splitType, StandardCharsets.UTF_8)) {
			failure = assertThrows(IOException.class, () -> input.transferTo(OutputStream.nullOutputStream()));
			IOException retry = assertThrows(IOException.class, input::read);
			Assertions.assertSame(failure, retry.getCause());
		}
		for (Path part : parts) {
			Files.delete(part);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"gz", "bzip2", "xz"})
	void readsOneCompressedStreamAcrossParts(String codec) throws Exception {
		byte[] tar = tarBytes();
		byte[] compressed = compress(tar, codec);
		int lastCut = compressed.length - 3;
		Files.write(directory.resolve("sample.003"), Arrays.copyOfRange(compressed, lastCut, compressed.length));
		Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(compressed, 2, lastCut));
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(compressed, 2));
		assertReads(tar, codec, false);
	}

	@ParameterizedTest
	@ValueSource(strings = {"gz", "bzip2", "xz"})
	void readsIndependentlyCompressedGnuVolumes(String codec) throws Exception {
		byte[] tar = tarBytes();
		int[] cuts = {0, 8192, 16384, tar.length};
		for (int index = 2; index >= 0; index--) {
			ByteArrayOutputStream volume = new ByteArrayOutputStream();
			if (index > 0) {
				int entryOffset = cuts[index] - 512;
				byte[] header = Arrays.copyOf(tar, 512);
				header[156] = 'M';
				putAscii(header, 257, "ustar  \0");
				putAscii(header, 124, String.format(Locale.ROOT, "%011o\0", PAYLOAD_SIZE - entryOffset));
				putAscii(header, 369, String.format(Locale.ROOT, "%011o\0", entryOffset));
				Arrays.fill(header, 148, 156, (byte) ' ');
				int checksum = 0;
				for (byte value : header) checksum += value & 255;
				putAscii(header, 148, String.format(Locale.ROOT, "%06o\0 ", checksum));
				volume.write(header);
			}
			volume.write(tar, cuts[index], cuts[index + 1] - cuts[index]);
			Files.write(directory.resolve("sample.00" + (index + 1)), compress(volume.toByteArray(), codec));
		}
		assertReads(tar, codec, true);
	}

	@ParameterizedTest
	@ValueSource(strings = {"raw", "gz", "bzip2", "xz"})
	void readsGnuContinuationHeaderAcrossPhysicalVolumes(String codec) throws Exception {
		byte[] tar = tarBytes();
		int cut = 8192;
		int entryOffset = cut - 512;
		byte[] continuation = gnuControl("payload", 'M', PAYLOAD_SIZE - entryOffset, entryOffset);
		List<Path> parts = new ArrayList<>();
		parts.add(Files.write(directory.resolve("sample.001"), Arrays.copyOf(tar, cut)));
		parts.add(Files.write(directory.resolve("sample.002"), Arrays.copyOf(continuation, 256)));
		ByteArrayOutputStream third = new ByteArrayOutputStream();
		third.write(continuation, 256, continuation.length - 256);
		third.write(tar, cut, tar.length - cut);
		parts.add(Files.write(directory.resolve("sample.003"), third.toByteArray()));
		CompressionFraming framing = CompressionFraming.RAW;
		if (!codec.equals("raw")) {
			for (Path part : parts) {
				Files.write(part, compress(Files.readAllBytes(part), codec));
			}
			framing = codec.equals("gz") ? CompressionFraming.GZIP
					: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		}

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.GNU);
		assertIndexedVolumes(framing, tarOptions, expected, "empty", new byte[0]);
		Path target = directory.resolve("split-gnu-continuation-header-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, framing)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@ParameterizedTest
	@ValueSource(strings = {"name", "offset", "size", "missing", "orphan", "valid", "between"})
	void checksLabeledGnuVolumeBoundary(String scenario) throws Exception {
		byte[] tar = tarBytes();
		int nextHeader = 512 + ((PAYLOAD_SIZE + 511) / 512) * 512;
		boolean between = scenario.equals("orphan") || scenario.equals("between");
		int cut = between ? nextHeader : 8192;
		int offset = 8192 - 512;
		Path first = directory.resolve("first");
		Path second = directory.resolve("second");
		Files.write(first, Arrays.copyOf(tar, cut));
		ByteArrayOutputStream volume = new ByteArrayOutputStream();
		volume.write(gnuControl("backup Volume 2", 'V', 0, 0));
		if (!scenario.equals("missing") && !scenario.equals("between")) {
			volume.write(gnuControl(scenario.equals("name") ? "another" : "payload", 'M',
					PAYLOAD_SIZE - offset + (scenario.equals("size") ? 1 : 0),
					offset + (scenario.equals("offset") ? 1 : 0)));
		}
		int bodyStart = scenario.equals("missing") ? nextHeader : cut;
		volume.write(tar, bodyStart, tar.length - bodyStart);
		Files.write(second, volume.toByteArray());
		try (var input = new TarSplitInputStream.VolumeInputStream(Arrays.asList(first.toString(), second.toString()),
				CompressionFraming.RAW, TarOptions.SplitType.GNU, StandardCharsets.UTF_8)) {
			assertArrayEquals(Arrays.copyOf(tar, cut), input.readNBytes(cut));
			if (scenario.equals("valid") || scenario.equals("between")) {
				assertArrayEquals(Arrays.copyOfRange(tar, cut, tar.length), input.readAllBytes());
			} else {
				IOException failure = assertThrows(IOException.class, input::read);
				Assertions.assertSame(failure, assertThrows(IOException.class, input::read).getCause());
			}
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void checksLastByteOfGnuLongNamePrefix(boolean corrupt) throws Exception {
		String prefix = "p".repeat(99) + "x";
		ByteArrayOutputStream archive = new ByteArrayOutputStream();
		try (TarArchiveOutputStream output = new TarArchiveOutputStream(archive)) {
			output.setLongFileMode(TarArchiveOutputStream.LONGFILE_GNU);
			TarArchiveEntry entry = new TarArchiveEntry(prefix + "-suffix");
			entry.setSize(1024);
			output.putArchiveEntry(entry);
			output.write(new byte[1024]);
			output.closeArchiveEntry();
		}
		byte[] tar = archive.toByteArray();
		assertEquals('L', tar[156]);
		int cut = 4 * 512;
		Path first = directory.resolve("first");
		Path second = directory.resolve("second");
		Files.write(first, Arrays.copyOf(tar, cut));
		ByteArrayOutputStream volume = new ByteArrayOutputStream();
		volume.write(gnuControl(corrupt ? "p".repeat(99) + "y" : prefix, 'M', 512, 512));
		volume.write(tar, cut, tar.length - cut);
		Files.write(second, volume.toByteArray());
		try (var input = new TarSplitInputStream.VolumeInputStream(Arrays.asList(first.toString(), second.toString()),
				CompressionFraming.RAW, TarOptions.SplitType.GNU, StandardCharsets.UTF_8)) {
			assertArrayEquals(Arrays.copyOf(tar, cut), input.readNBytes(cut));
			if (corrupt) {
				assertThrows(IOException.class, input::read);
			} else {
				assertArrayEquals(Arrays.copyOfRange(tar, cut, tar.length), input.readAllBytes());
			}
		}
	}

	@Test
	void indexesGnuContinuationUsingEffectivePaxPath() throws Exception {
		String effectiveName = "renamed-" + "n".repeat(120);
		byte[] pax = paxRecord("path", effectiveName);
		byte[] tar = tarBytes();
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(tar);
		byte[] archive = logical.toByteArray();
		int entryOffset = 7680;
		int cut = 2 * 512 + 512 + entryOffset;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream second = new ByteArrayOutputStream();
		second.write(gnuControl(effectiveName.substring(0, 100), 'M',
				PAYLOAD_SIZE - entryOffset, entryOffset));
		second.write(archive, cut, archive.length - cut);
		Files.write(directory.resolve("sample.002"), second.toByteArray());

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.GNU);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected, "empty", new byte[0]);
		Path target = directory.resolve("gnu-pax-path-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void retainsLocalPaxSizeAcrossGnuLongNameAtVolumeBoundary(TarOptions.SplitType splitType) throws Exception {
		String effectiveName = "gnu-name";
		ByteArrayOutputStream paxBody = new ByteArrayOutputStream();
		paxBody.write(paxRecord("path", "pax-name"));
		paxBody.write(paxRecord("size", Integer.toString(PAYLOAD_SIZE)));
		byte[] pax = paxBody.toByteArray();
		byte[] longName = (effectiveName + '\0').getBytes(StandardCharsets.UTF_8);
		byte[] physical = tarBytes();
		byte[] physicalHeader = Arrays.copyOf(physical, 512);
		setSizeAndChecksum(physicalHeader, 1);
		System.arraycopy(physicalHeader, 0, physical, 0, physicalHeader.length);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(memberHeader("././@LongLink", 'L', longName.length));
		logical.write(longName);
		logical.write(new byte[(512 - longName.length % 512) % 512]);
		logical.write(physical);
		byte[] archive = logical.toByteArray();

		int entryOffset = 7680;
		int cut = 4 * 512 + 512 + entryOffset;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream next = new ByteArrayOutputStream();
		if (splitType == TarOptions.SplitType.GNU) {
			next.write(gnuControl(effectiveName, 'M', PAYLOAD_SIZE - entryOffset, entryOffset));
		} else {
			ByteArrayOutputStream continuation = new ByteArrayOutputStream();
			continuation.write(paxRecord("GNU.volume.filename", effectiveName));
			continuation.write(paxRecord("GNU.volume.offset", Integer.toString(entryOffset)));
			continuation.write(paxRecord("GNU.volume.size", Integer.toString(PAYLOAD_SIZE - entryOffset)));
			byte[] body = continuation.toByteArray();
			next.write(memberHeader("GlobalHead.1", 'g', body.length));
			next.write(body);
			next.write(new byte[(512 - body.length % 512) % 512]);
			next.write(memberHeader(effectiveName, '0', PAYLOAD_SIZE - entryOffset));
		}
		next.write(archive, cut, archive.length - cut);
		Path second = Files.write(directory.resolve("sample.002"), next.toByteArray());

		try (var input = new TarSplitInputStream.VolumeInputStream(
				Arrays.asList(first.toString(), second.toString()), CompressionFraming.RAW,
				splitType, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path target = directory.resolve("pax-before-gnu-long-name-" + splitType.name().toLowerCase(Locale.ROOT));
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		}
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void usesGnuLongNameAheadOfGlobalPaxPathAtVolumeBoundary(TarOptions.SplitType splitType) throws Exception {
		String effectiveName = "gnu-name";
		byte[] pax = paxRecord("path", "global-name");
		byte[] longName = (effectiveName + '\0').getBytes(StandardCharsets.UTF_8);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("GlobalHead.1", 'g', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(memberHeader("././@LongLink", 'L', longName.length));
		logical.write(longName);
		logical.write(new byte[(512 - longName.length % 512) % 512]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();

		int entryOffset = 7680;
		int cut = 4 * 512 + 512 + entryOffset;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream next = new ByteArrayOutputStream();
		if (splitType == TarOptions.SplitType.GNU) {
			next.write(gnuControl(effectiveName, 'M', PAYLOAD_SIZE - entryOffset, entryOffset));
		} else {
			ByteArrayOutputStream continuation = new ByteArrayOutputStream();
			continuation.write(paxRecord("GNU.volume.filename", effectiveName));
			continuation.write(paxRecord("GNU.volume.offset", Integer.toString(entryOffset)));
			continuation.write(paxRecord("GNU.volume.size", Integer.toString(PAYLOAD_SIZE - entryOffset)));
			byte[] body = continuation.toByteArray();
			next.write(memberHeader("GlobalHead.2", 'g', body.length));
			next.write(body);
			next.write(new byte[(512 - body.length % 512) % 512]);
			next.write(memberHeader(effectiveName, '0', PAYLOAD_SIZE - entryOffset));
		}
		next.write(archive, cut, archive.length - cut);
		Path second = Files.write(directory.resolve("sample.002"), next.toByteArray());

		try (var input = new TarSplitInputStream.VolumeInputStream(
				Arrays.asList(first.toString(), second.toString()), CompressionFraming.RAW,
				splitType, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path target = directory.resolve("global-pax-before-gnu-long-name-"
					+ splitType.name().toLowerCase(Locale.ROOT));
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		}
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void usesPhysicalNameWhenLocalPaxClearsGnuLongNameAtVolumeBoundary(TarOptions.SplitType splitType)
			throws Exception {
		String effectiveName = "payload";
		byte[] longName = "gnu-name\0".getBytes(StandardCharsets.UTF_8);
		byte[] pax = paxRecord("path", "");
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("././@LongLink", 'L', longName.length));
		logical.write(longName);
		logical.write(new byte[(512 - longName.length % 512) % 512]);
		logical.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();

		int entryOffset = 7680;
		int cut = 4 * 512 + 512 + entryOffset;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream next = new ByteArrayOutputStream();
		if (splitType == TarOptions.SplitType.GNU) {
			next.write(gnuControl(effectiveName, 'M', PAYLOAD_SIZE - entryOffset, entryOffset));
		} else {
			ByteArrayOutputStream continuation = new ByteArrayOutputStream();
			continuation.write(paxRecord("GNU.volume.filename", effectiveName));
			continuation.write(paxRecord("GNU.volume.offset", Integer.toString(entryOffset)));
			continuation.write(paxRecord("GNU.volume.size", Integer.toString(PAYLOAD_SIZE - entryOffset)));
			byte[] body = continuation.toByteArray();
			next.write(memberHeader("GlobalHead.2", 'g', body.length));
			next.write(body);
			next.write(new byte[(512 - body.length % 512) % 512]);
			next.write(memberHeader(effectiveName, '0', PAYLOAD_SIZE - entryOffset));
		}
		next.write(archive, cut, archive.length - cut);
		Path second = Files.write(directory.resolve("sample.002"), next.toByteArray());

		try (var input = new TarSplitInputStream.VolumeInputStream(
				Arrays.asList(first.toString(), second.toString()), CompressionFraming.RAW,
				splitType, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path target = directory.resolve("empty-pax-after-gnu-long-name-"
					+ splitType.name().toLowerCase(Locale.ROOT));
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		}
	}

	@Test
	void indexesGnuContinuationUsingFullUstarPath() throws Exception {
		String prefix = "directory-" + "p".repeat(105);
		String effectiveName = prefix + "/payload";
		byte[] archive = tarBytes();
		byte[] header = Arrays.copyOf(archive, 512);
		Arrays.fill(header, 0, 100, (byte) 0);
		putAscii(header, 0, "payload");
		putAscii(header, 257, "ustar\0");
		putAscii(header, 263, "00");
		Arrays.fill(header, 345, 500, (byte) 0);
		putAscii(header, 345, prefix);
		setSizeAndChecksum(header, PAYLOAD_SIZE);
		System.arraycopy(header, 0, archive, 0, header.length);

		int entryOffset = 7680;
		int cut = 512 + entryOffset;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream second = new ByteArrayOutputStream();
		second.write(gnuControl(effectiveName.substring(0, 100), 'M',
				PAYLOAD_SIZE - entryOffset, entryOffset));
		second.write(archive, cut, archive.length - cut);
		Files.write(directory.resolve("sample.002"), second.toByteArray());

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.GNU);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected, "empty", new byte[0]);
		Path target = directory.resolve("gnu-ustar-prefix-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	private static byte[] gnuControl(String name, char type, int size, int offset) {
		byte[] header = new byte[512];
		putAscii(header, 0, name);
		header[156] = (byte) type;
		if (type == 'M') {
			putAscii(header, 124, String.format(Locale.ROOT, "%011o\0", size));
			putAscii(header, 369, String.format(Locale.ROOT, "%011o\0", offset));
		}
		Arrays.fill(header, 148, 156, (byte) ' ');
		int checksum = 0;
		for (byte value : header) checksum += value & 255;
		putAscii(header, 148, String.format(Locale.ROOT, "%06o\0 ", checksum));
		return header;
	}

	private void assertReads(byte[] expected, String codec, boolean splitFirst) throws Exception {
		CompressionFraming framing = codec.equals("gz") ? CompressionFraming.GZIP
				: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		String first = directory.resolve("sample.001").toString();
		for (String path : new LinkedHashSet<>(Arrays.asList(first, first.replace('\\', '/')))) {
			try (LocalDataFile file = new LocalDataFile(path, "r");
			     TarSplitInputStream input = new TarSplitInputStream(file, framing, options(splitFirst), StandardCharsets.UTF_8)) {
				assertArrayEquals(expected, input.readNBytes(expected.length + 1), path);
				assertEquals(-1, input.read(), path);
			}
		}
		try (var input = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(new ByteArrayInputStream(expected))) {
			assertEquals("payload", input.getNextEntry().getName());
			byte[] payload = input.readAllBytes();
			assertIndexedVolumes(framing, options(splitFirst), payload, "empty", new byte[0]);
		}
	}

	@ParameterizedTest(name = "GNU tar 1.35 PAX volumes, gzip per volume = {0}")
	@ValueSource(booleans = {false, true})
	void readsNativePaxContinuationAndFollowingEntry(boolean gzip) throws Exception {
		writeNativePaxVolumes(gzip);
		assertNativePaxContents(gzip);
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void indexesNativePaxVolumesThroughArchiveFile(boolean gzip) throws Exception {
		writeNativePaxVolumes(gzip);
		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		assertIndexedVolumes(gzip ? CompressionFraming.GZIP : CompressionFraming.RAW,
				options(TarOptions.SplitType.PAX), expected, "tail", "after".getBytes(StandardCharsets.US_ASCII));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void indexesPaxContinuationUsingEffectiveGnuLongName(boolean gzip) throws Exception {
		writeNativePaxVolumes(false);
		String effectiveName = "renamed-" + "n".repeat(120);
		byte[] longName = (effectiveName + '\0').getBytes(StandardCharsets.UTF_8);
		Path first = directory.resolve("sample.001");
		byte[] volume = Files.readAllBytes(first);
		ByteArrayOutputStream prefixed = new ByteArrayOutputStream();
		prefixed.write(memberHeader("././@LongLink", 'L', longName.length));
		prefixed.write(longName);
		prefixed.write(new byte[512 - longName.length]);
		prefixed.write(volume);
		Files.write(first, prefixed.toByteArray());
		replacePaxContinuationName("payload", effectiveName);
		if (gzip) {
			for (String name : List.of("sample.001", "sample.002", "sample.003")) {
				Path part = directory.resolve(name);
				Files.write(part, compress(Files.readAllBytes(part), "gz"));
			}
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		assertIndexedVolumes(gzip ? CompressionFraming.GZIP : CompressionFraming.RAW,
				options(TarOptions.SplitType.PAX), effectiveName, expected,
				"tail", "after".getBytes(StandardCharsets.US_ASCII));
	}

	@Test
	void preservesLocalPaxMetadataAcrossVolumeGlobalHeader() throws Exception {
		String effectiveName = "renamed-" + "n".repeat(120);
		byte[] local = paxRecord("path", effectiveName);
		ByteArrayOutputStream first = new ByteArrayOutputStream();
		first.write(memberHeader("PaxHeaders/payload", 'x', local.length));
		first.write(local);
		first.write(new byte[(512 - local.length % 512) % 512]);
		Files.write(directory.resolve("sample.001"), first.toByteArray());

		byte[] global = paxRecord("GNU.volume.label", "Archive Volume 2");
		ByteArrayOutputStream second = new ByteArrayOutputStream();
		second.write(memberHeader("GlobalHead.1", 'g', global.length));
		second.write(global);
		second.write(new byte[(512 - global.length % 512) % 512]);
		second.write(tarBytes());
		Files.write(directory.resolve("sample.002"), second.toByteArray());

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected, "empty", new byte[0]);
		Path target = directory.resolve("pax-xsplit-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void preservesLocalPaxMetadataAcrossRepeatedGnuVolumeLabels(boolean separateVolume) throws Exception {
		String effectiveName = "renamed-payload";
		ByteArrayOutputStream metadata = new ByteArrayOutputStream();
		metadata.write(paxRecord("path", effectiveName));
		metadata.write(paxRecord("size", Integer.toString(PAYLOAD_SIZE)));
		byte[] pax = metadata.toByteArray();
		ByteArrayOutputStream firstVolume = new ByteArrayOutputStream();
		firstVolume.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		firstVolume.write(pax);
		firstVolume.write(new byte[(512 - pax.length % 512) % 512]);
		Path first = Files.write(directory.resolve("sample.001"), firstVolume.toByteArray());

		byte[] physical = tarBytes();
		byte[] header = Arrays.copyOf(physical, 512);
		setSizeAndChecksum(header, 1);
		System.arraycopy(header, 0, physical, 0, header.length);
		ByteArrayOutputStream secondVolume = new ByteArrayOutputStream();
		secondVolume.write(gnuControl("Archive Volume 2", 'V', 0, 0));
		if (separateVolume) {
			Files.write(directory.resolve("sample.002"), secondVolume.toByteArray());
			secondVolume.reset();
		}
		secondVolume.write(gnuControl("Repeated Volume 2", 'V', 0, 0));
		secondVolume.write(physical);
		Files.write(directory.resolve(separateVolume ? "sample.003" : "sample.002"), secondVolume.toByteArray());

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.GNU);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path target = directory.resolve("repeated-gnu-volume-labels");
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		}
	}

	@Test
	void preservesLocalPaxMetadataAcrossInlineGnuVolumeLabel() throws Exception {
		String effectiveName = "renamed-payload";
		ByteArrayOutputStream metadata = new ByteArrayOutputStream();
		metadata.write(paxRecord("path", effectiveName));
		metadata.write(paxRecord("size", Integer.toString(PAYLOAD_SIZE)));
		byte[] pax = metadata.toByteArray();
		byte[] physical = tarBytes();
		byte[] header = Arrays.copyOf(physical, 512);
		setSizeAndChecksum(header, 1);
		System.arraycopy(header, 0, physical, 0, header.length);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(gnuControl("Inline Volume Label", 'V', 0, 0));
		logical.write(physical);
		byte[] archive = logical.toByteArray();

		int entryOffset = 7680;
		int cut = 4 * 512 + entryOffset;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		ByteArrayOutputStream secondVolume = new ByteArrayOutputStream();
		secondVolume.write(gnuControl(effectiveName, 'M', PAYLOAD_SIZE - entryOffset, entryOffset));
		secondVolume.write(archive, cut, archive.length - cut);
		Files.write(directory.resolve("sample.002"), secondVolume.toByteArray());

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(TarOptions.SplitType.GNU);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path target = directory.resolve("inline-gnu-volume-label");
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void acceptsPaxVolumeLabelAlongsideContinuationMetadata(boolean gzip) throws Exception {
		writeNativePaxVolumes(false);
		appendPaxContinuationRecord("GNU.volume.label", "Archive Volume 2");
		if (gzip) {
			for (String name : List.of("sample.001", "sample.002", "sample.003")) {
				Path part = directory.resolve(name);
				Files.write(part, compress(Files.readAllBytes(part), "gz"));
			}
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		CompressionFraming framing = gzip ? CompressionFraming.GZIP : CompressionFraming.RAW;
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tarOptions, expected, "tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("pax-volume-label-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, framing)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void acceptsSeparatePaxVolumeLabelBeforeContinuation(boolean separateVolume) throws Exception {
		writeNativePaxVolumes(false);
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		byte[] label = paxRecord("GNU.volume.label", "Archive Volume 2");
		ByteArrayOutputStream prefixed = new ByteArrayOutputStream();
		prefixed.write(memberHeader("GlobalHead.label", 'g', label.length));
		prefixed.write(label);
		prefixed.write(new byte[(512 - label.length % 512) % 512]);
		if (separateVolume) {
			Files.move(directory.resolve("sample.003"), directory.resolve("sample.004"));
			Files.write(second, prefixed.toByteArray());
			Files.write(directory.resolve("sample.003"), volume);
		} else {
			prefixed.write(volume);
			Files.write(second, prefixed.toByteArray());
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, expected,
				"tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("separate-pax-volume-label-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void readsLocalPaxMetadataSplitAcrossVolumes(TarOptions.SplitType splitType) throws Exception {
		String effectiveName = "renamed-payload";
		ByteArrayOutputStream metadata = new ByteArrayOutputStream();
		metadata.write(paxRecord("comment", "x".repeat(600)));
		metadata.write(paxRecord("path", effectiveName));
		byte[] pax = metadata.toByteArray();
		assertTrue(pax.length > 512);

		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("PaxHeaders/payload", 'x', pax.length));
		logical.write(pax);
		logical.write(new byte[(512 - pax.length % 512) % 512]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 2 * 512;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(archive, cut, archive.length));

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected,
				"empty", new byte[0]);
		Path target = directory.resolve("split-pax-metadata-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@ParameterizedTest
	@CsvSource({
			"4,raw", "4,gz", "4,bzip2", "4,xz",
			"5,raw", "5,gz", "5,bzip2", "5,xz"
	})
	void readsPaxPartMetadataAcrossPhysicalVolumes(int cutBlocks, String codec) throws Exception {
		writeNativePaxVolumes(false);
		String value = "path=GNUFileParts/" + "p".repeat(530) + ".2\n";
		byte[] records = ((4 + value.length()) + " " + value).getBytes(StandardCharsets.UTF_8);
		assertTrue(records.length > 512);
		insertPartMetadata(records);

		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		int cut = cutBlocks * 512;
		assertTrue(cut < volume.length);
		Files.move(directory.resolve("sample.003"), directory.resolve("sample.004"));
		Files.write(second, Arrays.copyOf(volume, cut));
		Files.write(directory.resolve("sample.003"), Arrays.copyOfRange(volume, cut, volume.length));
		CompressionFraming framing = CompressionFraming.RAW;
		if (!codec.equals("raw")) {
			for (String name : Arrays.asList("sample.001", "sample.002", "sample.003", "sample.004")) {
				Path part = directory.resolve(name);
				Files.write(part, compress(Files.readAllBytes(part), codec));
			}
			framing = codec.equals("gz") ? CompressionFraming.GZIP
					: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tarOptions, expected,
				"tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("split-pax-part-metadata-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, framing)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@ParameterizedTest
	@ValueSource(strings = {"raw", "gz", "bzip2", "xz"})
	void readsPaxContinuationHeaderAcrossPhysicalVolumes(String codec) throws Exception {
		writeNativePaxVolumes(false);
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		Files.move(directory.resolve("sample.003"), directory.resolve("sample.004"));
		Files.write(second, Arrays.copyOf(volume, 256));
		Files.write(directory.resolve("sample.003"), Arrays.copyOfRange(volume, 256, volume.length));
		CompressionFraming framing = CompressionFraming.RAW;
		if (!codec.equals("raw")) {
			for (String name : Arrays.asList("sample.001", "sample.002", "sample.003", "sample.004")) {
				Path part = directory.resolve(name);
				Files.write(part, compress(Files.readAllBytes(part), codec));
			}
			framing = codec.equals("gz") ? CompressionFraming.GZIP
					: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tarOptions, expected,
				"tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("split-pax-continuation-header-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, framing)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@Test
	void readsGnuLongNameSplitAcrossPaxVolumes() throws Exception {
		String effectiveName = "segment/".repeat(70) + "payload";
		byte[] longName = (effectiveName + '\0').getBytes(StandardCharsets.UTF_8);
		assertTrue(longName.length > 512);

		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("././@LongLink", 'L', longName.length));
		logical.write(longName);
		logical.write(new byte[(512 - longName.length % 512) % 512]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 2 * 512;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Path second = Files.write(directory.resolve("sample.002"),
				Arrays.copyOfRange(archive, cut, archive.length));

		try (var input = new TarSplitInputStream.VolumeInputStream(
				List.of(first.toString(), second.toString()), CompressionFraming.RAW,
				TarOptions.SplitType.PAX, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     options(TarOptions.SplitType.PAX), CompressionFraming.RAW)) {
			var entry = archiveFile.entry(effectiveName).orElseThrow();
			try (var reader = archiveFile.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			assertTrue(archiveFile.entry("empty").isPresent());
		}
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void readsExtensionPaddingSplitAcrossVolumes(TarOptions.SplitType splitType) throws Exception {
		String effectiveName = "renamed-padding-payload";
		byte[] longName = new byte[500];
		byte[] encodedName = effectiveName.getBytes(StandardCharsets.UTF_8);
		System.arraycopy(encodedName, 0, longName, 0, encodedName.length);
		assertEquals(500, longName.length);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("././@LongLink", 'L', longName.length));
		logical.write(longName);
		logical.write(new byte[512 - longName.length]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 512 + longName.length;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(archive, cut, archive.length));

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected, "empty", new byte[0]);
		Path target = directory.resolve("split-extension-padding-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void readsFilePaddingSplitAcrossVolumes(TarOptions.SplitType splitType) throws Exception {
		byte[] payload = new byte[500];
		new Random(137).nextBytes(payload);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("payload", '0', payload.length));
		logical.write(payload);
		logical.write(new byte[512 - payload.length]);
		logical.write(memberHeader("tail", '0', 5));
		logical.write("after".getBytes(StandardCharsets.US_ASCII));
		logical.write(new byte[507]);
		logical.write(new byte[1024]);
		byte[] archive = logical.toByteArray();
		int cut = 512 + payload.length;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(archive, cut, archive.length));

		TarOptions tarOptions = options(splitType);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, payload,
				"tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("split-file-padding-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(payload, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"GNU", "PAX"})
	void readsPaxMetadataPaddingSplitAcrossVolumes(TarOptions.SplitType splitType) throws Exception {
		String effectiveName = "renamed-pax-padding-payload";
		byte[] metadata = paxRecord("path", effectiveName);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("PaxHeaders/payload", 'x', metadata.length));
		logical.write(metadata);
		logical.write(new byte[512 - metadata.length]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 512 + metadata.length;
		Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Files.write(directory.resolve("sample.002"), Arrays.copyOfRange(archive, cut, archive.length));

		byte[] expected = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(expected);
		TarOptions tarOptions = options(splitType);
		assertIndexedVolumes(CompressionFraming.RAW, tarOptions, effectiveName, expected, "empty", new byte[0]);
		Path target = directory.resolve("split-pax-padding-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, CompressionFraming.RAW)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve(effectiveName)));
		assertTrue(Files.isRegularFile(target.resolve("empty")));
	}

	@Test
	void readsGnuLongLinkSplitAcrossPaxVolumes() throws Exception {
		String targetName = "segment/".repeat(70) + "target";
		byte[] longLink = (targetName + '\0').getBytes(StandardCharsets.UTF_8);
		assertTrue(longLink.length > 512);

		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("././@LongLink", 'K', longLink.length));
		logical.write(longLink);
		logical.write(new byte[(512 - longLink.length % 512) % 512]);
		logical.write(memberHeader("alias", '2', 0));
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 2 * 512;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Path second = Files.write(directory.resolve("sample.002"),
				Arrays.copyOfRange(archive, cut, archive.length));

		try (var input = new TarSplitInputStream.VolumeInputStream(
				List.of(first.toString(), second.toString()), CompressionFraming.RAW,
				TarOptions.SplitType.PAX, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}

		try (var source = new LocalDataFile(first.toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     options(TarOptions.SplitType.PAX), CompressionFraming.RAW)) {
			var entry = archiveFile.entry("alias").orElseThrow();
			assertEquals(EntryType.SYMBOLIC_LINK, entry.getEntryType());
			assertEquals(targetName, entry.getLinkTarget());
			assertTrue(archiveFile.openReader(entry).isEmpty());
			assertTrue(archiveFile.entry("payload").isPresent());
		}
	}

	@Test
	void readsUnknownExtensionDataSplitAcrossPaxVolumes() throws Exception {
		byte[] extensionData = new byte[600];
		new Random(41).nextBytes(extensionData);
		ByteArrayOutputStream logical = new ByteArrayOutputStream();
		logical.write(memberHeader("vendor-extension", 'A', extensionData.length));
		logical.write(extensionData);
		logical.write(new byte[(512 - extensionData.length % 512) % 512]);
		logical.write(tarBytes());
		byte[] archive = logical.toByteArray();
		int cut = 2 * 512;
		Path first = Files.write(directory.resolve("sample.001"), Arrays.copyOf(archive, cut));
		Path second = Files.write(directory.resolve("sample.002"),
				Arrays.copyOfRange(archive, cut, archive.length));

		try (var input = new TarSplitInputStream.VolumeInputStream(
				List.of(first.toString(), second.toString()), CompressionFraming.RAW,
				TarOptions.SplitType.PAX, StandardCharsets.UTF_8)) {
			assertArrayEquals(archive, input.readAllBytes());
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"bzip2", "xz"})
	void indexesNativePaxVolumesWithIndependentCompression(String codec) throws Exception {
		writeNativePaxVolumes(false);
		for (String name : List.of("sample.001", "sample.002", "sample.003")) {
			Path part = directory.resolve(name);
			Files.write(part, compress(Files.readAllBytes(part), codec));
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		CompressionFraming framing = codec.equals("xz")
				? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		TarOptions tarOptions = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tarOptions, expected, "tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("pax-" + codec + "-out");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archiveFile = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tarOptions, framing)) {
			archiveFile.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void indexesAndExtractsContiguousFileAcrossPaxVolumes(boolean gzip) throws Exception {
		writeNativePaxVolumes(false);
		Path first = directory.resolve("sample.001");
		byte[] volume = Files.readAllBytes(first);
		byte[] header = Arrays.copyOf(volume, 512);
		header[156] = '7'; // The logical member is contiguous. The physical continuation part is regular.
		byte[] expected = new byte[12501];
		setSizeAndChecksum(header, expected.length);
		System.arraycopy(header, 0, volume, 0, header.length);
		Files.write(first, volume);
		if (gzip) {
			for (String name : List.of("sample.001", "sample.002", "sample.003")) {
				Path part = directory.resolve(name);
				Files.write(part, compress(Files.readAllBytes(part), "gz"));
			}
		}

		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		var framing = gzip ? CompressionFraming.GZIP : CompressionFraming.RAW;
		var tar = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tar, expected, "tail", "after".getBytes(StandardCharsets.US_ASCII));
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(), tar, framing)) {
			Path output = directory.resolve("out");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(output.resolve("payload")));
			assertEquals("after", Files.readString(output.resolve("tail")));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void readsOnePaxMemberAcrossFourVolumes(boolean gzip) throws Exception {
		// GNU tar 1.35, --format=pax --multi-volume --tape-length=8 --blocking-factor=1.
		// The three continuation offsets in payload are 7680, 14336 and 20992.
		writeVolumes(gzip, new String[]{
				"H4sIAAAAAAAC/+3NOQqAMABE0RzFI0SisXbf9QwBS0FxKby9QbSx12bmNR+mmdkc42QG8SVpac+7ar2qpfbdZ7v3QClXOFL8"
						+ "YF83s9hLgSkkaBFBiwlaQtBSgpYRtJygFQStJGgVQasJWkPQWoLWEbSeoJ1l5GPiACAAAA==",
				"H4sIAAAAAAAC/+3UwWrCQBAG4D3nKfIEm5lJsvGSq/Eksa1tbb2suBFhY4KJBX36LlKK9NwKZea7DMxcBn5mkrHtk8p3G+tn"
						+ "zm41qt8Hgcmyaw1+VkAihXkKRKkxhhQgAhoV79QdnIbRHsMqiqcU42q+1B+dP7VON3vvDrZ1ZW/PvrPbiPLb8bC/uBKLlDAi"
						+ "czvommZwY1mYCURK/CM6CTFOQ+y1PY5D8pW7pvvdf4Ymx+9fcO0jQQEqBrn/P1cL1haCtQfB2qNg7UmwthSsPQvWXgRrr4K1"
						+ "lWDtTbD2LlhbC9Y+AfD4C14AIAAA",
				"H4sIAAAAAAAC/+3UwYrCQAwG4Dn3KfoE0yTTjqde1ZN48ajraKdamFqxVdh9egdZRDyrIMl3CSSXwE+SDe0xm4Ru48LUu0qT"
						+ "ej2IbJ7favRcAckoLAwQGWstKUAEApXu1Aec+8Gd4iqKJ4PpZLbQly6cW6/rJviDa315dL+hc1VCxeO4b/58iWBtkdDocdDV"
						+ "de+HEnNjbKLE99BZjHEcY5+709Bn/7lr87n7p9wWeP8Ftz4SjEilIPf/dkvB2kqw9iNYWwvWnGBtI1jbCtYqwZoXrNWCtZ1g"
						+ "bS9YawRrVzkXXkQAIAAA",
				"H4sIAAAAAAAC/+3YsWrDMBAGYM1+Cj+BfDrLMh68NplClz6AQuTgVo5cWym0T18RQkm7dIkN4e5bDk6L4DiB/iIOY7HxYW/9"
						+ "1tmDLMX9QWK0vtTkbwWFKFRVAmJpjEEBSgGCyI9iBec52ildRdBUqnyze5EfwZ8HJ7veu5MdXDvaTx/sIUN9ezz3X67VAE2G"
						+ "9W0/dN3sYovQNJgJ9kBkkeb4lMb+bKc4F9e5S73i/temUj9vwaWvEGotcuD9X9wrI+2NkeYZaQMj7cRIC4y0kZH2zh7DQv//"
						+ "aHu/dMbwX/4LUP3Of8AYxfnPKmwX3cQxKGOMkfMNMXfNtQAeAAA="
		});
		byte[] expected = new byte[PAYLOAD_SIZE];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		var framing = gzip ? CompressionFraming.GZIP : CompressionFraming.RAW;
		var tar = options(TarOptions.SplitType.PAX);
		assertIndexedVolumes(framing, tar, expected, "tail", "after".getBytes(StandardCharsets.US_ASCII));
		Path target = directory.resolve("unpacked");
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(), tar, framing)) {
			archive.extract(target, ExtractOptions.newBuilder().build());
		}
		assertArrayEquals(expected, Files.readAllBytes(target.resolve("payload")));
		assertEquals("after", Files.readString(target.resolve("tail")));
	}

	private void assertIndexedVolumes(CompressionFraming framing, TarOptions options, byte[] payload,
	                                  String lastName, byte[] lastBody) throws Exception {
		assertIndexedVolumes(framing, options, "payload", payload, lastName, lastBody);
	}

	private void assertIndexedVolumes(CompressionFraming framing, TarOptions options, String firstName,
	                                  byte[] payload, String lastName, byte[] lastBody) throws Exception {
		try (var local = new LocalDataFile(directory.resolve("sample.001").toString(), "r")) {
			// The physical stream of the first volume cannot represent the whole archive.
			DataFile volumes = (DataFile) java.lang.reflect.Proxy.newProxyInstance(DataFile.class.getClassLoader(),
					new Class<?>[]{DataFile.class}, (proxy, method, args) -> {
						if (method.getName().equals("inputStream")) {
							throw new AssertionError("Requested a single-file stream for a split archive");
						}
						try {
							return method.invoke(local, args);
						} catch (java.lang.reflect.InvocationTargetException failure) {
							throw failure.getCause();
						}
					});
			try (var archive = ArchiveFile.tarFile(volumes, ArchiveOptions.newBuilder().strict(true).build(), options, framing)) {
				var last = archive.entry(lastName).orElseThrow();
				assertEquals(lastBody.length, last.getUncompressedSize());
				try (var reader = archive.openReader(last).orElseThrow(); var input = reader.openStream()) {
					assertArrayEquals(lastBody, input.readAllBytes());
				}
				var first = archive.entry(firstName).orElseThrow();
				assertEquals(payload.length, first.getUncompressedSize());
				try (var reader = archive.openReader(first).orElseThrow(); var input = reader.openStream()) {
					assertArrayEquals(payload, input.readAllBytes());
				}
			}
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void readsPaxContinuationWithConfiguredHeaderCharset(boolean gzip) throws Exception {
		writeNativePaxVolumes(false);
		String name = "caf\u00e912";
		Path first = directory.resolve("sample.001");
		byte[] volume = Files.readAllBytes(first);
		byte[] header = Arrays.copyOf(volume, 512);
		Arrays.fill(header, 0, 100, (byte) 0);
		byte[] headerName = name.getBytes(StandardCharsets.ISO_8859_1);
		System.arraycopy(headerName, 0, header, 0, headerName.length);
		setSizeAndChecksum(header, 12501);
		System.arraycopy(header, 0, volume, 0, header.length);
		Files.write(first, volume);

		Path second = directory.resolve("sample.002");
		volume = Files.readAllBytes(second);
		String body = new String(volume, 512, 512, StandardCharsets.US_ASCII);
		String prefix = "GNU.volume.filename=";
		int field = body.indexOf(prefix + "payload\n");
		assertTrue(field >= 0);
		byte[] paxName = name.getBytes(StandardCharsets.UTF_8);
		assertEquals(7, paxName.length); // Same byte length as "payload", preserving the PAX record length.
		System.arraycopy(paxName, 0, volume, 512 + field + prefix.length(), paxName.length);
		Files.write(second, volume);
		if (gzip) {
			for (String part : Arrays.asList("sample.001", "sample.002", "sample.003")) {
				Path path = directory.resolve(part);
				Files.write(path, compress(Files.readAllBytes(path), "gz"));
			}
		}

		byte[] expected = new byte[12501];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) ('A' + i / 512);
		}
		var archiveOptions = ArchiveOptions.newBuilder().charset(StandardCharsets.ISO_8859_1).strict(true).build();
		try (var source = new LocalDataFile(first.toString(), "r");
		     var archive = ArchiveFile.tarFile(source, archiveOptions, options(TarOptions.SplitType.PAX),
				     gzip ? CompressionFraming.GZIP : CompressionFraming.RAW)) {
			var entry = archive.entry(name).orElseThrow();
			try (var reader = archive.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path destination = directory.resolve("unpacked");
			archive.extract(destination, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(destination.resolve(name)));
			assertEquals("after", Files.readString(destination.resolve("tail")));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void discoversPaxVolumesUsingConfiguredFilenames(boolean extensionless) throws Exception {
		writeNativePaxVolumes(true);
		String[] names = extensionless ? new String[]{"volA", "volB", "volC"}
				: new String[]{"sample.001.tar.gz", "sample.002.tar.gz", "sample.003.tar.gz"};
		String pattern = extensionless ? "vol[A-Z]" : "sample\\.[0-9]{3}\\.tar\\.gz";
		for (int i = names.length - 1; i >= 0; i--) {
			Files.move(directory.resolve("sample.00" + (i + 1)), directory.resolve(names[i]));
		}
		Files.createDirectory(directory.resolve(extensionless ? "volD" : "sample.004.tar.gz"));
		Files.write(directory.resolve(names[0] + ".bak"), new byte[]{42});
		var tar = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, true, pattern, Comparator.naturalOrder()).build();
		try (var source = new LocalDataFile(directory.resolve(names[1]).toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(), tar, CompressionFraming.GZIP)) {
			var entry = archive.entry("payload").orElseThrow();
			byte[] expected = new byte[12501];
			for (int i = 0; i < expected.length; i++) {
				expected[i] = (byte) ('A' + i / 512);
			}
			try (var reader = archive.openReader(entry).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(expected, input.readAllBytes());
			}
			Path output = directory.resolve("unpacked");
			archive.extract(output, ExtractOptions.newBuilder().build());
			assertArrayEquals(expected, Files.readAllBytes(output.resolve("payload")));
			assertEquals("after", Files.readString(output.resolve("tail")));
		}
	}

	@ParameterizedTest
	@CsvSource({
			"GNU,raw", "GNU,gz", "GNU,bzip2", "GNU,xz",
			"PAX,raw", "PAX,gz", "PAX,bzip2", "PAX,xz"
	})
	void rejectsContinuationWhenInitialVolumeIsMissing(TarOptions.SplitType splitType, String codec)
			throws Exception {
		List<Path> parts = writeNativeContinuationVolumes(splitType);
		CompressionFraming framing = CompressionFraming.RAW;
		if (!codec.equals("raw")) {
			for (Path part : parts) {
				Files.write(part, compress(Files.readAllBytes(part), codec));
			}
			framing = codec.equals("gz") ? CompressionFraming.GZIP
					: codec.equals("xz") ? CompressionFraming.XZ : CompressionFraming.BZIP2_STREAM;
		}
		Files.delete(parts.get(0));
		Path second = parts.get(1);
		CompressionFraming selectedFraming = framing;
		try (var source = new LocalDataFile(second.toString(), "r")) {
			IOException error = assertThrows(IOException.class, () -> {
				try (var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(false).build(),
						options(splitType), selectedFraming)) {
					archive.entry("tail");
				}
			});
			assertTrue(error.getMessage().startsWith("Wrong " + splitType + " continuation"));
		}
		for (int index = 1; index < parts.size(); index++) {
			Files.delete(parts.get(index));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void readsIndexedVolumesAfterEarlierMatchingFileAppears(boolean extract) throws Exception {
		writeNativePaxVolumes(false);
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     options(TarOptions.SplitType.PAX), CompressionFraming.RAW)) {
			var tail = archive.entry("tail").orElseThrow();
			byte[] header = new byte[512];
			new TarArchiveEntry("added-later").writeEntryHeader(header);
			Files.write(directory.resolve("sample.000"), header);

			if (extract) {
				Path target = directory.resolve("unpacked");
				archive.extract(target, ExtractOptions.newBuilder().build());
				assertEquals("after", Files.readString(target.resolve("tail")));
			} else {
				try (var reader = archive.openReader(tail).orElseThrow(); var stream = reader.openStream()) {
					assertArrayEquals("after".getBytes(StandardCharsets.US_ASCII), stream.readAllBytes());
				}
			}
		}
	}

	@Test
	void extractsOverLaterMatchingDestination() throws Exception {
		writeNativePaxVolumes(false);
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, true,
				"sample\\.[0-9]{3}|tail", Comparator.naturalOrder()).build();
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     options, CompressionFraming.RAW)) {
			Path target = Files.writeString(directory.resolve("tail"), "old");
			archive.extract(directory, ExtractOptions.newBuilder().overrideMode(OverrideMode.ALWAYS).build());
			assertEquals("after", Files.readString(target));
		}
	}

	@ParameterizedTest
	@EnumSource(UnsafePolicy.class)
	void protectsIndexedFinalVolumeDuringExtraction(UnsafePolicy policy) throws Exception {
		writeNativePaxVolumes(false);
		Path lastVolume = Files.move(directory.resolve("sample.003"), directory.resolve("tail"));
		byte[] original = Files.readAllBytes(lastVolume);
		var tar = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, true,
				"sample\\.[0-9]{3}|tail", Comparator.naturalOrder()).build();
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
				     tar, CompressionFraming.RAW)) {
			var options = ExtractOptions.newBuilder().unsafePolicy(policy).overrideMode(OverrideMode.ALWAYS).build();
			Path payload = directory.resolve("payload");
			if (policy == UnsafePolicy.REJECT) {
				assertThrows(IOException.class, () -> archive.extract(directory, options));
				assertFalse(Files.exists(payload));
			} else {
				archive.extract(directory, options);
				try (var reader = archive.openReader(archive.entry("payload").orElseThrow()).orElseThrow();
				     var input = reader.openStream()) {
					assertArrayEquals(input.readAllBytes(), Files.readAllBytes(payload));
				}
			}
			assertArrayEquals(original, Files.readAllBytes(lastVolume));
		}
	}

	@Test
	void sortsReadOnlyVolumeList() throws Exception {
		List<String> paths = List.of("sample.002", "sample.001");
		DataFile source = (DataFile) java.lang.reflect.Proxy.newProxyInstance(DataFile.class.getClassLoader(),
				new Class<?>[]{DataFile.class}, (proxy, method, args) -> {
					assertEquals("splitFiles", method.getName());
					return paths;
				});
		Assertions.assertEquals(List.of("sample.001", "sample.002"),
				TarAdaptor.volumePaths(source, options(TarOptions.SplitType.PAX)));
	}

	private void writeNativePaxVolumes(boolean gzip) throws Exception {
		String[] volumes = {
				"H4sIAAAAAAAACu3NOw6CQACE4T0KR5jsrlALKiCvM2xiaQJRLLg9CYHG3o3JzNf8yTQzheU5hof5JQBIvd8K4KsOzp6Obd8zZ71JYCL4vOfwMojy9YfOQi0XaoVQuwi1q1C7CbVSqFVCrRZqd6HWCLVWqHVCrRdqgwzMVuuq/ZMAIAAA",
				"H4sIAAAAAAAACu3ZzWrDMAwAYJ/zFHkCR1Icp5dcl51K2y37OXrUGQFnKYk72J5+UMYovYzBlm6TvotAPghjpIOcxX6X1WF4cOHSu61G9f0AAKwxhwgApxGQUGFBZVlgaZAUIALlKn1UM9hP0Y0KQPGUY1ovG/08hH3vddsF/+R6X+3cSxjcNiFzfDx1r74yC8KE7HF+aNvJx6q0C0jOfSHxJTqrl81FF/zKjXHK3t9d03z9j5hT8TELDnkksLlKZ+lJ5v2/EqytBWsbwdqVYO1asNYI1m4Ea7eCtTvB2v1/dO6l2h8SXRd+usZn/z8AJ/tfsBaN7H/n4Nrox1kqCSHUL/MGDfazLAAgAAA=",
				"H4sIAAAAAAAACmNgGAUMIxgAAHh1qrIAAgAA"
		};
		writeVolumes(gzip, volumes);
	}

	private List<Path> writeNativeContinuationVolumes(TarOptions.SplitType splitType) throws Exception {
		List<Path> parts = new ArrayList<>();
		if (splitType == TarOptions.SplitType.GNU) {
			byte[] tar = tarBytes();
			int cut = 8192;
			int entryOffset = cut - 512;
			parts.add(Files.write(directory.resolve("sample.001"), Arrays.copyOf(tar, cut)));
			ByteArrayOutputStream second = new ByteArrayOutputStream();
			second.write(gnuControl("payload", 'M', PAYLOAD_SIZE - entryOffset, entryOffset));
			second.write(tar, cut, tar.length - cut);
			parts.add(Files.write(directory.resolve("sample.002"), second.toByteArray()));
		} else {
			writeNativePaxVolumes(false);
			parts.add(directory.resolve("sample.001"));
			parts.add(directory.resolve("sample.002"));
			parts.add(directory.resolve("sample.003"));
		}
		return parts;
	}

	private void writeVolumes(boolean gzip, String[] volumes) throws IOException {
		for (int index = 0; index < volumes.length; index++) {
			byte[] bytes = Base64.getDecoder().decode(volumes[index]);
			if (!gzip) {
				try (GZIPInputStream input = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
					bytes = input.readAllBytes();
				}
			}
			Files.write(directory.resolve("sample.00" + (index + 1)), bytes);
		}
	}

	private void assertNativePaxContents(boolean gzip) throws Exception {
		byte[] expected = new byte[12501];
		for (int index = 0; index < expected.length; index++) expected[index] = (byte) ('A' + index / 512);
		try (LocalDataFile file = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     TarSplitInputStream stream = new TarSplitInputStream(file,
				     gzip ? CompressionFraming.GZIP : CompressionFraming.RAW, options(TarOptions.SplitType.PAX), StandardCharsets.UTF_8);
		     var entries = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(stream)) {
			assertEquals("payload", entries.getNextEntry().getName());
			assertArrayEquals(expected, entries.readAllBytes());
			assertEquals("tail", entries.getNextEntry().getName());
			assertArrayEquals("after".getBytes(StandardCharsets.US_ASCII), entries.readAllBytes());
			assertNull(entries.getNextEntry());
		}
	}

	@ParameterizedTest
	@CsvSource({"filename,payload,another", "offset,7680,7681", "size,4821,4820"})
	void rejectsWrongPaxContinuation(String field, String original, String replacement) throws Exception {
		writeNativePaxVolumes(false);
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		String body = new String(volume, 512, 512, StandardCharsets.US_ASCII);
		String prefix = "GNU.volume." + field + "=";
		int position = body.indexOf(prefix + original + "\n");
		assertTrue(position >= 0);
		putAscii(volume, 512 + position + prefix.length(), replacement);
		Files.write(second, volume);
		if (field.equals("size")) {
			// Both headers agree with each other, but the previous volume still requires 4821 bytes.
			setPartHeaderSize(4820);
		}
		assertRejectedAtPaxBoundary();
	}

	@ParameterizedTest
	@CsvSource({"0,13 size=4821,true", "4821,13 size=4820,false",
			"4821,8 size=,true", "4820,8 size=,false", "4821,13 size=48x1,false"})
	void checksEffectiveSizeOfPaxPart(int headerSize, String record, boolean valid) throws Exception {
		writeNativePaxVolumes(false);
		setPartHeaderSize(headerSize);
		insertPartMetadata((record + "\n").getBytes(StandardCharsets.US_ASCII));
		if (valid) {
			assertNativePaxContents(false);
		} else {
			assertRejectedAtPaxBoundary();
		}
	}

	private void setPartHeaderSize(int size) throws IOException {
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		// In this fixture the 512-byte global header and its padded body precede the part header.
		int offset = 1024;
		byte[] header = Arrays.copyOfRange(volume, offset, offset + 512);
		setSizeAndChecksum(header, size);
		System.arraycopy(header, 0, volume, offset, header.length);
		Files.write(second, volume);
	}

	private void replacePaxContinuationName(String original, String replacement) throws IOException {
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		byte[] header = Arrays.copyOf(volume, 512);
		String sizeField = new String(header, 124, 12, StandardCharsets.US_ASCII)
				.replace("\0", "").trim();
		int bodySize = Integer.parseInt(sizeField, 8);
		byte[] body = Arrays.copyOfRange(volume, 512, 512 + bodySize);
		byte[] oldRecord = paxRecord("GNU.volume.filename", original);
		byte[] newRecord = paxRecord("GNU.volume.filename", replacement);
		int position = new String(body, StandardCharsets.UTF_8)
				.indexOf(new String(oldRecord, StandardCharsets.UTF_8));
		assertTrue(position >= 0);

		ByteArrayOutputStream rewrittenBody = new ByteArrayOutputStream();
		rewrittenBody.write(body, 0, position);
		rewrittenBody.write(newRecord);
		rewrittenBody.write(body, position + oldRecord.length, body.length - position - oldRecord.length);
		byte[] metadata = rewrittenBody.toByteArray();
		assertTrue(metadata.length <= 512);
		setSizeAndChecksum(header, metadata.length);

		ByteArrayOutputStream rewrittenVolume = new ByteArrayOutputStream();
		rewrittenVolume.write(header);
		rewrittenVolume.write(metadata);
		rewrittenVolume.write(new byte[512 - metadata.length]);
		rewrittenVolume.write(volume, 1024, volume.length - 1024);
		Files.write(second, rewrittenVolume.toByteArray());
	}

	private void appendPaxContinuationRecord(String key, String value) throws IOException {
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		byte[] header = Arrays.copyOf(volume, 512);
		String sizeField = new String(header, 124, 12, StandardCharsets.US_ASCII)
				.replace("\0", "").trim();
		int bodySize = Integer.parseInt(sizeField, 8);
		ByteArrayOutputStream rewrittenBody = new ByteArrayOutputStream();
		rewrittenBody.write(volume, 512, bodySize);
		rewrittenBody.write(paxRecord(key, value));
		byte[] metadata = rewrittenBody.toByteArray();
		assertTrue(metadata.length <= 512);
		setSizeAndChecksum(header, metadata.length);

		ByteArrayOutputStream rewrittenVolume = new ByteArrayOutputStream();
		rewrittenVolume.write(header);
		rewrittenVolume.write(metadata);
		rewrittenVolume.write(new byte[512 - metadata.length]);
		rewrittenVolume.write(volume, 1024, volume.length - 1024);
		Files.write(second, rewrittenVolume.toByteArray());
	}

	private static byte[] paxRecord(String key, String value) {
		byte[] payload = (key + "=" + value + "\n").getBytes(StandardCharsets.UTF_8);
		int length = payload.length + 2;
		while (true) {
			int updated = payload.length + Integer.toString(length).length() + 1;
			if (updated == length) {
				return (length + " " + new String(payload, StandardCharsets.UTF_8))
						.getBytes(StandardCharsets.UTF_8);
			}
			length = updated;
		}
	}

	private void assertRejectedAtPaxBoundary() throws Exception {
		try (LocalDataFile file = new LocalDataFile(directory.resolve("sample.001").toString(), "r");
		     TarSplitInputStream stream = new TarSplitInputStream(file, CompressionFraming.RAW, options(TarOptions.SplitType.PAX), StandardCharsets.UTF_8);
		     var entries = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(stream)) {
			assertEquals("payload", entries.getNextEntry().getName());
			assertEquals(7680, entries.readNBytes(7680).length);
			assertThrows(IOException.class, entries::read);
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void consumesLocalPaxPartHeader(boolean gzip) throws Exception {
		writeNativePaxVolumes(false);
		String value = "path=GNUFileParts/" + "p".repeat(530) + ".2\n";
		insertPartMetadata(((4 + value.length()) + " " + value).getBytes(StandardCharsets.UTF_8));
		if (gzip) {
			for (String part : Arrays.asList("sample.001", "sample.002", "sample.003")) {
				Path path = directory.resolve(part);
				Files.write(path, compress(Files.readAllBytes(path), "gz"));
			}
		}
		assertNativePaxContents(gzip);
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"22 GNU.sparse.major=1\n",
			"24 SCHILY.realsize=4821\n",
			"26 SCHILY.filetype=sparse\n",
			"21 hdrcharset=BINARY\n",
			"31 GNU.volume.filename=payload\n",
			"26 GNU.volume.offset=7680\n",
			"24 GNU.volume.size=4821\n"
	})
	void rejectsUnsupportedLayoutInLocalPaxPartHeader(String record) throws Exception {
		writeNativePaxVolumes(false);
		insertPartMetadata(record.getBytes(StandardCharsets.US_ASCII));
		var options = options(TarOptions.SplitType.PAX);
		try (var source = new LocalDataFile(directory.resolve("sample.001").toString(), "r")) {
			assertThrows(IOException.class, () -> {
				try (var archive = ArchiveFile.tarFile(source, ArchiveOptions.newBuilder().strict(true).build(),
						options, CompressionFraming.RAW)) {
					archive.entry("tail");
				}
			});
		}
	}

	private void insertPartMetadata(byte[] records) throws IOException {
		Path second = directory.resolve("sample.002");
		byte[] volume = Files.readAllBytes(second);
		byte[] header = Arrays.copyOf(volume, 512);
		header[156] = 'x';
		setSizeAndChecksum(header, records.length);
		ByteArrayOutputStream result = new ByteArrayOutputStream();
		result.write(volume, 0, 1024);
		result.write(header);
		result.write(Arrays.copyOf(records, ((records.length + 511) / 512) * 512));
		result.write(volume, 1024, volume.length - 1024);
		Files.write(second, result.toByteArray());
	}

	private static void setSizeAndChecksum(byte[] header, int size) {
		putAscii(header, 124, String.format(Locale.ROOT, "%011o\0", size));
		Arrays.fill(header, 148, 156, (byte) ' ');
		int checksum = 0;
		for (byte next : header) checksum += next & 255;
		putAscii(header, 148, String.format(Locale.ROOT, "%06o\0 ", checksum));
	}

	private static byte[] memberHeader(String name, int type, long size) {
		byte[] header = new byte[512];
		var entry = new TarArchiveEntry(name, (byte) type);
		entry.setSize(size);
		entry.writeEntryHeader(header);
		return header;
	}

	private static TarOptions options(boolean splitFirst) throws Exception {
		return options(splitFirst ? TarOptions.SplitType.GNU : TarOptions.SplitType.STREAM);
	}

	private static TarOptions options(TarOptions.SplitType type) throws Exception {
		return TarOptions.newBuilder()
				.splitArchive(type, type != TarOptions.SplitType.STREAM, "sample\\.[0-9]{3}", Comparator.naturalOrder())
				.build();
	}

	@Test
	void configuresSplitArchiveThroughPublicBuilder() throws Exception {
		var builder = TarOptions.newBuilder();
		TarOptions single = builder.build();
		assertEquals(TarOptions.SplitType.NONE, single.getSplitType());
		Assertions.assertFalse(single.isSplitArchive());

		Comparator<String> order = Comparator.reverseOrder();
		String pattern = "part[0-9]+";
		builder.splitArchive(TarOptions.SplitType.STREAM, true, pattern, order);
		assertThrows(IllegalArgumentException.class,
				() -> builder.splitArchive(TarOptions.SplitType.GNU, true, "[", null));
		TarOptions stream = builder.build();
		assertTrue(stream.isSplitArchive());
		assertEquals(TarOptions.SplitType.STREAM, stream.getSplitType());
		assertTrue(stream.isSplitFirst());
		assertEquals(pattern, stream.getSplitPattern());
		Assertions.assertSame(order, stream.getSortComparator());
	}

	@Test
	void rejectsNullSplitTypeBeforeChangingOptions() throws Exception {
		Comparator<String> order = Comparator.naturalOrder();
		var builder = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, true, "part[0-9]+", order);
		assertThrows(NullPointerException.class, () -> builder.splitArchive(null, false, "other.*", null));
		var options = builder.build();
		assertEquals(TarOptions.SplitType.PAX, options.getSplitType());
		assertTrue(options.isSplitFirst());
		assertEquals("part[0-9]+", options.getSplitPattern());
		Assertions.assertSame(order, options.getSortComparator());
	}

	private static void putAscii(byte[] buffer, int offset, String text) {
		byte[] bytes = text.getBytes(StandardCharsets.US_ASCII);
		System.arraycopy(bytes, 0, buffer, offset, bytes.length);
	}

	private static byte[] tarBytes() throws Exception {
		byte[] payload = new byte[PAYLOAD_SIZE];
		new Random(137).nextBytes(payload);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (TarArchiveOutputStream output = new TarArchiveOutputStream(bytes)) {
			TarArchiveEntry entry = new TarArchiveEntry("payload");
			entry.setSize(payload.length);
			output.putArchiveEntry(entry);
			output.write(payload);
			output.closeArchiveEntry();
			output.putArchiveEntry(new TarArchiveEntry("empty"));
			output.closeArchiveEntry();
		}
		return bytes.toByteArray();
	}

	private static byte[] compress(byte[] bytes, String codec) throws Exception {
		ByteArrayOutputStream compressed = new ByteArrayOutputStream();
		try (OutputStream output = new CompressorStreamFactory().createCompressorOutputStream(codec, compressed)) {
			output.write(bytes);
		}
		return compressed.toByteArray();
	}
}
