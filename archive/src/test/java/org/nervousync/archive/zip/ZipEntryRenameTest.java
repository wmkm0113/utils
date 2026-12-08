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
import org.junit.jupiter.params.provider.EnumSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionAlgorithm;
import org.nervousync.archive.enumerations.Zip64Mode;
import org.nervousync.archive.enumerations.zip.PasswordPurpose;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.nervousync.archive.zip.ZipWriteTestSupport.*;

class ZipEntryRenameTest {
	private static final String BEFORE = "old.txt";
	private static final String AFTER = "资料/新名称.txt";

	@TempDir
	Path directory;

	@ParameterizedTest
	@EnumSource(Layout.class)
	void renamesAnIndexedFileAndKeepsTheOthers(Layout layout) throws Exception {
		Path target = directory.resolve("rename.zip");
		byte[] bytes = payload(130015);
		ZipOptions options = options(CompressionAlgorithm.DEFLATE, Zip64Mode.AUTO, layout, Encryption.NONE);
		try (var archive = open(target, "rw", options)) {
			writeEntry(archive, BEFORE, bytes);
			writeEntry(archive, "other.txt", new byte[]{3});
		}
		Path source = readablePath(target, layout);
		try (var archive = open(source, "rw", options)) {
			archive.renameEntry(BEFORE, AFTER);
		}
		assertContent(source, options, Map.of(AFTER, bytes, "other.txt", new byte[]{3}));
		try (var archive = open(source, "r", options)) {
			assertTrue(archive.entry(BEFORE).isEmpty());
		}
		if (layout == Layout.SINGLE) {
			try (var zip = new ZipFile(source.toFile());
			     var sequential = new java.util.zip.ZipInputStream(Files.newInputStream(source))) {
				assertNotNull(zip.getEntry(AFTER));
				var names = new java.util.HashSet<String>();
				for (var entry = sequential.getNextEntry(); entry != null; entry = sequential.getNextEntry()) {
					names.add(entry.getName());
				}
				assertEquals(java.util.Set.of(AFTER, "other.txt"), names);
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = Encryption.class, names = {"STANDARD", "AES", "STRONG"})
	void preservesEncryptedContentsWithoutEntryCredentials(Encryption encryption) throws Exception {
		Path path = directory.resolve("encrypted.zip");
		byte[] bytes = payload(15013);
		ZipOptions options = options(CompressionAlgorithm.DEFLATE, Zip64Mode.ALWAYS, Layout.SINGLE, encryption);
		try (var archive = open(path, "rw", options)) {
			writeEntry(archive, BEFORE, bytes);
		}
		PasswordProvider fixed = PasswordProvider.fixed(PASSWORD.toCharArray());
		var credentials = ArchiveOptions.newBuilder().passwordProvider(request ->
				request.getPurpose() == PasswordPurpose.WRITE_ENTRY || request.getPurpose() == PasswordPurpose.READ_ENTRY
						? Optional.empty() : fixed.credentials(request)).build();
		try (var archive = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"), credentials, options)) {
			archive.renameEntry(BEFORE, AFTER);
		}
		assertContent(path, options, Map.of(AFTER, bytes));
	}

	@Test
	void rejectsConflictsAndRollsBackAStagedRename() throws Exception {
		Path path = directory.resolve("rollback.zip");
		ZipOptions options = ZipOptions.newBuilder().build();
		try (var archive = open(path, "rw", options)) {
			writeEntry(archive, BEFORE, new byte[]{1});
			writeEntry(archive, "occupied", new byte[]{2});
		}
		byte[] original = Files.readAllBytes(path);
		try (var archive = open(path, "rw", options)) {
			assertThrows(IOException.class, () -> archive.renameEntry("missing", AFTER));
			assertThrows(IOException.class, () -> archive.renameEntry(BEFORE, "occupied"));
			assertThrows(IOException.class, () -> archive.renameEntry(BEFORE, "../outside"));
			assertThrows(IOException.class, () -> archive.renameEntry(BEFORE, "dir//entry"));
			archive.renameEntry(BEFORE, AFTER);
			assertThrows(IOException.class, () -> archive.openWriter(AFTER, ""));
			assertThrows(IOException.class, () -> archive.remove(archive.entry(BEFORE).orElseThrow()));
			archive.rollback();
		}
		assertArrayEquals(original, Files.readAllBytes(path));
	}

	private static ArchiveFile open(Path path, String mode, ZipOptions options) throws Exception {
		return ArchiveFile.zipFile(new LocalDataFile(path.toString(), mode), archiveOptions(), options);
	}
}