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
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.AesVersion;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionAlgorithm;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.enumerations.Zip64Mode;
import org.nervousync.archive.enumerations.zip.AesVendor;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;
import org.nervousync.archive.zip.io.ZipArchiveOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class Zip4jInteropTest {
	private static final String NAME = "目录/说明.bin";
	private static final String EMPTY = "empty.bin";
	private static final String PASSWORD = "interop-test-password";
	private static final long VOLUME_BYTES = 65536L;
	private static final ArchiveOptions OPTIONS = ArchiveOptions.newBuilder()
			.passwordProvider(PasswordProvider.fixed(PASSWORD.toCharArray())).build();

	@TempDir
	Path directory;

	enum Protection {
		NONE, ZIP_CRYPTO, AES_128_AE_1, AES_256_AE_2;

		void configure(ZipOptions.Builder options) throws Exception {
			switch (this) {
				case ZIP_CRYPTO:
					options.standardCrypto();
					break;
				case AES_128_AE_1:
					options.aesCrypto(128, AesVendor.AE_1);
					break;
				case AES_256_AE_2:
					options.aesCrypto(256, AesVendor.AE_2);
					break;
				default:
					break;
			}
		}

		void configure(ZipParameters parameters) {
			parameters.setEncryptFiles(this != NONE);
			if (this == ZIP_CRYPTO) {
				parameters.setEncryptionMethod(EncryptionMethod.ZIP_STANDARD);
			} else if (this != NONE) {
				parameters.setEncryptionMethod(EncryptionMethod.AES);
				parameters.setAesKeyStrength(this == AES_128_AE_1
						? AesKeyStrength.KEY_STRENGTH_128 : AesKeyStrength.KEY_STRENGTH_256);
				parameters.setAesVersion(this == AES_128_AE_1 ? AesVersion.ONE : AesVersion.TWO);
			}
		}
	}

	static Stream<Arguments> combinations() {
		return Stream.of(CompressionAlgorithm.STORE, CompressionAlgorithm.DEFLATE)
				.flatMap(method -> Arrays.stream(Protection.values()).map(protection -> Arguments.of(method, protection)));
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void zip4jReadsArchiveWrittenByUtils(CompressionAlgorithm method, Protection protection) throws Exception {
		Path target = directory.resolve("utils.zip");
		byte[] data = data(12017);
		var options = utilsOptions(method, protection, false, Zip64Mode.AUTO);
		try (var archive = openUtils(target, "rw", options)) {
			writeUtils(archive, NAME, data);
			writeUtils(archive, EMPTY, new byte[0]);
		}
		try (var zip = new ZipFile(target.toFile(), PASSWORD.toCharArray())) {
			assertEquals(2, zip.getFileHeaders().size());
			assertZip4jEntry(zip, NAME, data, method, protection);
			assertZip4jEntry(zip, EMPTY, new byte[0], method, protection);
		}
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void utilsReadsArchiveWrittenByZip4j(CompressionAlgorithm method, Protection protection) throws Exception {
		Path source = directory.resolve("zip4j.zip");
		byte[] data = data(12017);
		try (var zip = new ZipFile(source.toFile(), PASSWORD.toCharArray())) {
			zip.addFile(Files.write(directory.resolve("payload"), data).toFile(),
					zip4jParameters(NAME, method, protection));
			zip.addFile(Files.createFile(directory.resolve("empty")).toFile(),
					zip4jParameters(EMPTY, method, protection));
			assertEquals(2, zip.getFileHeaders().size());
			assertZip4jEntry(zip, NAME, data, method, protection);
		}
		try (var archive = openUtils(source, "r", ZipOptions.newBuilder().build())) {
			assertTrue(archive.entryList().containsAll(List.of(NAME, EMPTY)));
			assertUtilsEntry(archive, NAME, data);
			assertUtilsEntry(archive, EMPTY, new byte[0]);
		}
	}

	@ParameterizedTest
	@EnumSource(value = Protection.class, names = {"NONE", "AES_256_AE_2"})
	void exchangesAndMergesNativeSplitZip(Protection protection) throws Exception {
		byte[] data = data(170003);
		var method = CompressionAlgorithm.DEFLATE;
		var options = utilsOptions(method, protection, true, Zip64Mode.AUTO);
		Path utils = directory.resolve("utils-split.zip");
		try (var archive = openUtils(utils, "rw", options)) {
			writeUtils(archive, NAME, data);
		}
		assertTrue(Files.isRegularFile(directory.resolve("utils-split.z01")));
		try (var zip = new ZipFile(utils.toFile(), PASSWORD.toCharArray())) {
			assertTrue(zip.isSplitArchive());
			assertZip4jEntry(zip, NAME, data, method, protection);
		}

		Path zip4j = directory.resolve("zip4j-split.zip");
		Path file = Files.write(directory.resolve("payload"), data);
		try (var writer = new ZipFile(zip4j.toFile(), PASSWORD.toCharArray())) {
			writer.createSplitZipFile(List.of(file.toFile()),
					zip4jParameters(NAME, method, protection), true, VOLUME_BYTES);
		}
		assertTrue(Files.isRegularFile(directory.resolve("zip4j-split.z01")));
		var mergedBytes = new ByteArrayOutputStream();
		try (var archive = openUtils(zip4j, "r", options)) {
			assertUtilsEntry(archive, NAME, data);
			archive.merge(mergedBytes);
		}
		Path merged = Files.write(directory.resolve("merged.zip"), mergedBytes.toByteArray());
		try (var zip = new ZipFile(merged.toFile(), PASSWORD.toCharArray())) {
			assertFalse(zip.isSplitArchive());
			assertZip4jEntry(zip, NAME, data, method, protection);
		}
	}

	@Test
	void zip4jReadsForcedZip64FromCallerStream() throws Exception {
		byte[] data = data(513);
		var output = new ByteArrayOutputStream();
		var options = utilsOptions(CompressionAlgorithm.DEFLATE, Protection.NONE, false, Zip64Mode.ALWAYS);
		var entry = ArchiveEntry.newBuilder().entryType(EntryType.FILE).entryPath(NAME).build();
		try (var writer = new ZipArchiveOutputStream(output, OPTIONS, options)) {
			writer.writeEntry(entry, new ByteArrayInputStream(data));
			writer.finish();
			Path snapshot = Files.write(directory.resolve("stream-zip64.zip"), output.toByteArray());
			try (var zip = new ZipFile(snapshot.toFile())) {
				assertZip4jEntry(zip, NAME, data, CompressionAlgorithm.DEFLATE, Protection.NONE);
				assertNotNull(zip.getFileHeader(NAME).getZip64ExtendedInfo());
			}
		}
	}

	private static ZipOptions utilsOptions(CompressionAlgorithm method, Protection protection,
	                                       boolean split, Zip64Mode zip64Mode) throws Exception {
		var builder = ZipOptions.newBuilder().compressionAlgorithm(method).zip64Mode(zip64Mode);
		if (split) {
			builder.splitArchive(true, VOLUME_BYTES).splitType(ZipOptions.SplitType.NATIVE);
		}
		protection.configure(builder);
		return builder.build();
	}

	private static ZipParameters zip4jParameters(String name, CompressionAlgorithm method, Protection protection) {
		var parameters = new ZipParameters();
		parameters.setFileNameInZip(name);
		parameters.setCompressionMethod(zip4jMethod(method));
		protection.configure(parameters);
		return parameters;
	}

	private static CompressionMethod zip4jMethod(CompressionAlgorithm method) {
		return method == CompressionAlgorithm.STORE ? CompressionMethod.STORE : CompressionMethod.DEFLATE;
	}

	private static ArchiveFile openUtils(Path path, String mode, ZipOptions options) throws Exception {
		return ArchiveFile.zipFile(new LocalDataFile(path.toString(), mode), OPTIONS, options);
	}

	private static void writeUtils(ArchiveFile archive, String name, byte[] data) throws Exception {
		var entry = ArchiveEntry.newBuilder().entryType(EntryType.FILE).entryPath(name)
				.uncompressedSize(data.length).build();
		try (var resource = archive.openWriter(name, "").orElseThrow()) {
			try (var body = resource.openStream(entry)) {
				body.write(data);
			}
			resource.finish();
		}
	}

	private static void assertUtilsEntry(ArchiveFile archive, String name, byte[] data) throws Exception {
		var entry = archive.entry(name).orElseThrow();
		assertEquals(data.length, entry.getUncompressedSize(), name);
		try (var resource = archive.openReader(entry).orElseThrow(); var input = resource.openStream()) {
			assertArrayEquals(data, input.readAllBytes(), name);
		}
	}

	private static void assertZip4jEntry(ZipFile zip, String name, byte[] data,
	                                     CompressionAlgorithm method, Protection protection) throws Exception {
		var header = zip.getFileHeader(name);
		assertNotNull(header, name);
		assertEquals(data.length, header.getUncompressedSize(), name);
		assertEquals(protection != Protection.NONE, header.isEncrypted(), name);
		if (protection == Protection.AES_128_AE_1 || protection == Protection.AES_256_AE_2) {
			var aes = header.getAesExtraDataRecord();
			assertNotNull(aes, name);
			assertEquals(protection == Protection.AES_128_AE_1 ? AesVersion.ONE : AesVersion.TWO, aes.getAesVersion());
			assertEquals(protection == Protection.AES_128_AE_1
					? AesKeyStrength.KEY_STRENGTH_128 : AesKeyStrength.KEY_STRENGTH_256, aes.getAesKeyStrength());
			assertEquals(zip4jMethod(method), aes.getCompressionMethod(), name);
		} else {
			assertEquals(zip4jMethod(method), header.getCompressionMethod(), name);
			if (protection == Protection.ZIP_CRYPTO) {
				assertEquals(EncryptionMethod.ZIP_STANDARD, header.getEncryptionMethod(), name);
			}
		}
		try (var input = zip.getInputStream(header)) {
			assertArrayEquals(data, input.readAllBytes(), name);
		}
	}

	private static byte[] data(int size) {
		byte[] bytes = new byte[size];
		new Random(6140).nextBytes(bytes);
		return bytes;
	}
}
