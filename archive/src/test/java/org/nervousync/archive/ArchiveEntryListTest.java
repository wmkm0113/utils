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

package org.nervousync.archive;

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.DuplicatePolicy;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.zip.ZipOptions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ArchiveEntryListTest {
	private static final String LONG_PATH = "docs/" + "条目".repeat(22);
	private static final List<String> PATHS = List.of("z", "folder/", LONG_PATH, "z");

	@TempDir
	Path directory;

	@ParameterizedTest
	@EnumSource(value = DuplicatePolicy.class, names = {"FIRST", "LAST"})
	void listsZipCentralDirectoryPathsInOrder(DuplicatePolicy policy) throws Exception {
		Path path = directory.resolve("entries.zip");
		try (var out = new ZipArchiveOutputStream(path)) {
			out.setUseZip64(org.apache.commons.compress.archivers.zip.Zip64Mode.Never);
			for (int i = 0; i < PATHS.size(); i++) {
				var entry = new ZipArchiveEntry(PATHS.get(i));
				out.putArchiveEntry(entry);
				if (!entry.isDirectory()) {
					out.write(i);
				}
				out.closeArchiveEntry();
			}
		}
		try (var archive = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "r"),
				ZipOptions.newBuilder().duplicatePolicy(policy).build())) {
			assertListing(archive, policy == DuplicatePolicy.FIRST ? 0 : 3);
		}
	}

	@Test
	void listsTarMembersWithResolvedPaxNamesInOrder() throws Exception {
		Path path = directory.resolve("entries.tar");
		try (var out = new TarArchiveOutputStream(Files.newOutputStream(path), "UTF-8")) {
			out.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
			for (int i = 0; i < PATHS.size(); i++) {
				var entry = new TarArchiveEntry(PATHS.get(i));
				entry.setSize(entry.isDirectory() ? 0 : 1);
				out.putArchiveEntry(entry);
				if (!entry.isDirectory()) {
					out.write(i);
				}
				out.closeArchiveEntry();
			}
		}
		try (var archive = ArchiveFile.tarFile(new LocalDataFile(path.toString(), "r"),
				ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			assertListing(archive, 3);
		}
	}

	private static void assertListing(ArchiveFile archive, int selectedByte) throws Exception {
		List<String> names = archive.entryList();
		assertEquals(PATHS, names);
		names.clear();
		assertEquals(PATHS, archive.entryList());
		for (String path : PATHS) {
			assertTrue(archive.entry(path).isPresent(), path);
		}
		try (var reader = archive.openReader(archive.entry("z").orElseThrow()).orElseThrow();
		     var input = reader.openStream()) {
			assertArrayEquals(new byte[]{(byte) selectedByte}, input.readAllBytes());
		}
	}

	@Test
	void emptyArchivesReturnEmptyLists() throws Exception {
		Path zip = directory.resolve("empty.zip");
		try (var out = new ZipArchiveOutputStream(zip)) {
			out.finish();
		}
		Path tar = directory.resolve("empty.tar");
		try (var out = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
			out.finish();
		}
		try (var zipFile = ArchiveFile.zipFile(new LocalDataFile(zip.toString(), "r"), ZipOptions.newBuilder().build());
		     var tarFile = ArchiveFile.tarFile(new LocalDataFile(tar.toString(), "r"),
				     ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), CompressionFraming.RAW)) {
			assertTrue(zipFile.entryList().isEmpty());
			assertTrue(tarFile.entryList().isEmpty());
		}
	}
}