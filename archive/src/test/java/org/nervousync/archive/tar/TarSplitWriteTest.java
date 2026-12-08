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

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.io.TarSplitInputStream;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class TarSplitWriteTest {
	@TempDir Path directory;
	private final ArchiveOptions archiveOptions = ArchiveOptions.newBuilder().strict(true).build();

	private ArchiveFile open(Path path, String mode, TarOptions options, CompressionFraming framing) throws IOException {
		return ArchiveFile.tarFile(new LocalDataFile(path.toString(), mode), archiveOptions, options, framing);
	}

	static Stream<Arguments> streamLayouts() {
		return Stream.of(CompressionFraming.RAW, CompressionFraming.GZIP, CompressionFraming.BZIP2_STREAM,
				CompressionFraming.XZ).flatMap(codec -> Stream.of(false, true)
				.map(first -> Arguments.of(TarOptions.SplitType.STREAM, codec, first)));
	}

	@ParameterizedTest
	@MethodSource("streamLayouts")
	void roundTripsPhysicalVolumes(TarOptions.SplitType type, CompressionFraming codec, boolean splitFirst) throws Exception {
		verifyRoundTrip(type, codec, splitFirst, 2503);
	}

	static Stream<Arguments> nativeLayouts() {
		return Stream.of(TarOptions.SplitType.GNU, TarOptions.SplitType.PAX).flatMap(type ->
				Stream.of(CompressionFraming.RAW, CompressionFraming.GZIP, CompressionFraming.BZIP2_STREAM,
						CompressionFraming.XZ).flatMap(codec -> (codec == CompressionFraming.RAW
						? Stream.of(true, false) : Stream.of(true)).map(first -> Arguments.of(type, codec, first))));
	}

	@ParameterizedTest
	@MethodSource("nativeLayouts")
	void writesNativeContinuations(TarOptions.SplitType type, CompressionFraming codec, boolean first) throws Exception {
		verifyRoundTrip(type, codec, first, 2503);
		if (codec == CompressionFraming.RAW) {
			Path target = directory.resolve("backup.tar");
			byte[] firstVolume = Files.readAllBytes(target.resolve("sample.000001"));
			assertEquals(type == TarOptions.SplitType.GNU ? 'V' : 'g', firstVolume[156]);
			boolean found = false;
			try (var volumes = Files.list(target)) {
				for (Path path : volumes.toList()) {
					byte[] part = Files.readAllBytes(path);
					if (part.length > 156 && (type == TarOptions.SplitType.GNU ? part[156] == 'M' :
							new String(part, StandardCharsets.ISO_8859_1).contains("GNU.volume.offset="))) {
						found = true;
					}
				}
			}
			assertTrue(found, "missing physical continuation");
		}
	}

	@ParameterizedTest
	@EnumSource(value = TarOptions.SplitType.class, names = {"STREAM", "GNU", "PAX"})
	void crossesHeadersExtensionBodyContinuationAndFilePadding(TarOptions.SplitType type) throws Exception {
		verifyRoundTrip(type, CompressionFraming.RAW, true, 247);
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void preservesLinksAcrossVolumes(boolean symbolic) throws Exception {
		Path source = Files.createDirectory(directory.resolve("source"));
		Path original = Files.writeString(source.resolve("data"), "content");
		if (symbolic) {
			try {
				Files.createSymbolicLink(source.resolve("alias"), Path.of("data"));
			} catch (FileSystemException failure) {
				Assumptions.assumeFalse(System.getProperty("os.name").startsWith("Windows"),
						"Windows cannot create symbolic links: " + failure);
				throw failure;
			}
		} else {
			Files.createLink(source.resolve("alias"), original);
		}
		Path target = directory.resolve("set");
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, true, 247, "p").build();
		try (var archive = open(target, "rw", options, CompressionFraming.RAW)) {
			archive.addDirectory("tree", source.toString());
		}
		Path out = directory.resolve("out");
		try (var archive = open(target.resolve(options.volumeName(1)), "r", options, CompressionFraming.RAW)) {
			archive.extract(out, ExtractOptions.newBuilder().allowHardLinks(true).allowSymbolicLinks(true).preserveLastModified(false).build());
		}
		assertTrue(Files.isSameFile(out.resolve("tree/data"), out.resolve("tree/alias")));
		assertEquals(symbolic, Files.isSymbolicLink(out.resolve("tree/alias")));
		assertEquals("content", Files.readString(out.resolve("tree/alias")));
	}

	@Test
	void rejectsCompressedStreamOutsideNativeLayout() throws Exception {
		for (var type : List.of(TarOptions.SplitType.GNU, TarOptions.SplitType.PAX)) {
			var options = TarOptions.newBuilder().splitArchive(type, false, 4096, "part").build();
			Path target = directory.resolve("set");
			assertThrows(IOException.class, () -> open(target, "rw", options, CompressionFraming.GZIP).close());
			assertFalse(Files.exists(target));
		}
	}

	private void verifyRoundTrip(TarOptions.SplitType type, CompressionFraming codec, boolean splitFirst,
	                             int limit) throws Exception {
		var options = TarOptions.newBuilder().splitArchive(type, splitFirst, limit, "sample").build();
		Path target = directory.resolve("backup.tar");
		byte[] payload = new byte[11977];
		new Random(42).nextBytes(payload);
		String name = "long-" + "n".repeat(108);
		Path source = Files.write(directory.resolve("data"), payload);
		try (var archive = open(target, "rw", options, codec)) {
			archive.addFile(name, source.toString(), "");
			archive.addFile("empty", Files.createFile(directory.resolve("empty")).toString(), "");
			archive.addFile("folder", Files.createDirectory(directory.resolve("folder")).toString(), "");
			assertFalse(Files.isDirectory(target));
		}
		List<Path> volumes;
		try (var files = Files.list(target)) {
			volumes = files.sorted().toList();
		}
		assertTrue(volumes.size() >= 4);
		for (int i = 0; i < volumes.size(); i++) {
			assertEquals(options.volumeName(i + 1), volumes.get(i).getFileName().toString());
			assertTrue(Files.size(volumes.get(i)) > 0 && Files.size(volumes.get(i)) <= limit);
		}
		var discovery = TarOptions.newBuilder().splitArchive(type, splitFirst, "sample\\.[0-9]{6}",
				Comparator.naturalOrder()).build();
		try (var file = new LocalDataFile(volumes.get(0).toString(), "r");
		     var logical = new TarSplitInputStream(file, codec, discovery, StandardCharsets.UTF_8)) {
			byte[] bytes = logical.readAllBytes();
			assertEquals(0, bytes.length % 512);
			assertArrayEquals(new byte[1024], Arrays.copyOfRange(bytes, bytes.length - 1024, bytes.length));
		}
		try (var archive = open(volumes.get(0), "r", discovery, codec);
		     var reader = archive.openReader(archive.entry(name).orElseThrow()).orElseThrow();
		     var input = reader.openStream()) {
			assertArrayEquals(payload, input.readAllBytes());
			Path out = directory.resolve("out");
			archive.extract(out, ExtractOptions.newBuilder().build());
			assertArrayEquals(payload, Files.readAllBytes(out.resolve(name)));
			assertTrue(Files.isDirectory(out.resolve("folder")));
			assertEquals(0L, Files.size(out.resolve("empty")));
		}
	}

	@Test
	void publishesEmptyArchiveOnlyAtCommit() throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, false, 511, "part").build();
		Path target = directory.resolve("set");
		try (var archive = open(target, "rw", options, CompressionFraming.RAW)) {
			assertFalse(Files.isDirectory(target));
		}
		try (var archive = open(target.resolve(options.volumeName(1)), "r", options, CompressionFraming.RAW)) {
			assertTrue(archive.entry("none").isEmpty());
		}
		assertEquals(2, Files.size(target.resolve(options.volumeName(3))));
	}

	@Test
	void rollbackAndFailedCommitDiscardOnlyPrivateFiles() throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, 1, "part").build();
		Path target = directory.resolve("set");
		try (var archive = open(target, "rw", options, CompressionFraming.GZIP)) {
			archive.rollback();
		}
		assertFalse(Files.exists(target));
		assertThrows(IOException.class, () -> open(target, "rw", options, CompressionFraming.GZIP).close());
		try (var files = Files.list(directory)) {
			assertEquals(0, files.count());
		}
	}

	@Test
	void protectsDestinationCreatedDuringStaging() throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, 513, "part").build();
		Path target = directory.resolve("set");
		var archive = open(target, "rw", options, CompressionFraming.RAW);
		Files.writeString(target, "other owner");
		assertThrows(IOException.class, archive::close);
		assertEquals("other owner", Files.readString(target));
		try (var files = Files.list(directory)) {
			assertEquals(1, files.count());
		}
	}

	@Test
	void competingCreateSessionsPublishExactlyOneCompleteSet() throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, 511, "p").build();
		Path target = directory.resolve("set");
		var loser = open(target, "rw", options, CompressionFraming.RAW);
		var winner = open(target, "rw", options, CompressionFraming.RAW);
		Path source = Files.writeString(directory.resolve("source"), "data");
		loser.addFile("loser", source.toString(), "");
		winner.addFile("winner", source.toString(), "");
		winner.close();
		assertThrows(IOException.class, loser::close);
		try (var archive = open(target.resolve(options.volumeName(1)), "r", options, CompressionFraming.RAW)) {
			assertTrue(archive.entry("winner").isPresent());
			assertTrue(archive.entry("loser").isEmpty());
		}
	}

	@Test
	void refusesDiscoveryOnlyCreationAndEditingAnExistingSourceVolume() throws Exception {
		Path target = directory.resolve("part.000001");
		var discovery = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, "part.*", null).build();
		assertThrows(IOException.class, () -> open(target, "rw", discovery, CompressionFraming.RAW).close());
		assertFalse(Files.exists(target));
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, 512, "part").build();
		Files.writeString(target, "original");
		assertThrows(IOException.class, () -> {
			try (var archive = open(target, "rw", options, CompressionFraming.RAW)) {
				archive.addFile("data", target.toString(), "");
			}
		});
		assertEquals("original", Files.readString(target));
	}

	@Test
	void generatesNamesInDiscoveryOrderAndTreatsPrefixLiterally() throws Exception {
		var options = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.STREAM, true, 513, "a[1]").build();
		assertEquals(513, options.getSplitLength());
		assertEquals("a[1].000001", options.volumeName(1));
		assertTrue(options.volumeName(10).matches(options.getSplitPattern()));
		assertFalse("a1.000010".matches(options.getSplitPattern()));
		assertTrue(options.getSortComparator().compare(options.volumeName(9), options.volumeName(10)) < 0);
		assertThrows(IllegalArgumentException.class, () -> options.volumeName(0));
		assertThrows(IllegalArgumentException.class, () -> options.volumeName(1000000));
	}

	@Test
	void rejectsInvalidWriteOptionsAndPreservesDiscoveryOnlyConfiguration() throws Exception {
		var builder = TarOptions.newBuilder().splitArchive(TarOptions.SplitType.PAX, false, "part.*", null);
		assertThrows(IllegalArgumentException.class, () -> builder.splitArchive(TarOptions.SplitType.GNU, true, 0, "p"));
		for (String prefix : List.of("", "../part", "a/b", "a\\b")) {
			assertThrows(IllegalArgumentException.class, () -> builder.splitArchive(TarOptions.SplitType.GNU, true, 1024, prefix));
		}
		assertEquals("part.*", builder.build().getSplitPattern());
		assertThrows(IllegalStateException.class, () -> builder.build().volumeName(1));
	}
}
