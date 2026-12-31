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

import jakarta.annotation.Nonnull;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.io.inputstream.ZipInputStream;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.AbstractFileHeader;
import net.lingala.zip4j.model.Zip4jConfig;
import net.lingala.zip4j.model.ZipModel;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.junit.jupiter.api.BeforeEach;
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
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordProvider;
import org.nervousync.archive.zip.io.ZipArchiveOutputStream;
import org.nervousync.enumerations.zip.Zip64Mode;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import java.util.zip.CRC32;

import static net.lingala.zip4j.model.enums.CompressionMethod.DEFLATE;
import static net.lingala.zip4j.model.enums.CompressionMethod.STORE;
import static org.junit.jupiter.api.Assertions.*;

/** Cross-check ZIP files and streams with Zip4j. Each invocation owns its files. */
class Zip4jInteropTest {
	static final String NAME = "目录/数据.bin";
	static final String PASSWORD = "test-123";
	private static final String CHINESE = "测试123";
	private static final int VOLUME = 65536;
	private static final byte[] SECOND = {9, 8, 7};

	@TempDir
	Path directory;
	private Path source;
	private Path archive;
	private final byte[] data = new byte[200_000];

	@BeforeEach
	void prepare() throws IOException {
		new Random(20261215L).nextBytes(data);
		// A STORE reader must not mistake these payload bytes for a descriptor.
		System.arraycopy(new byte[]{0x50, 0x4b, 7, 8}, 0, data, 37, 4);
		source = Files.write(directory.resolve("source.bin"), data);
		archive = directory.resolve("sample.zip");
	}

	enum Protection {
		PLAIN(EncryptionMethod.NONE, null),
		ZIP_CRYPTO(EncryptionMethod.ZIP_STANDARD, null),
		AES_128(EncryptionMethod.AES, AesKeyStrength.KEY_STRENGTH_128),
		AES_256(EncryptionMethod.AES, AesKeyStrength.KEY_STRENGTH_256);

		final EncryptionMethod method;
		final AesKeyStrength strength;

		Protection(EncryptionMethod method, AesKeyStrength strength) {
			this.method = method;
			this.strength = strength;
		}

		@Nonnull
		ZipParameters parameters(String name, CompressionMethod compression, long size) {
			var params = new ZipParameters();
			params.setFileNameInZip(name);
			params.setEntrySize(size);
			params.setCompressionMethod(compression);
			params.setEncryptFiles(this != PLAIN);
			params.setEncryptionMethod(method);
			if (strength != null) {
				params.setAesKeyStrength(strength);
			}
			return params;
		}

		ZipOptions.Builder writer(CompressionMethod compression) throws Exception {
			var builder = ZipOptions.newBuilder().compressionAlgorithm(
					compression == STORE ? CompressionAlgorithm.STORE : CompressionAlgorithm.DEFLATE);
			switch (this) {
				case PLAIN: return builder;
				case ZIP_CRYPTO: return builder.standardCrypto();
				case AES_128: return builder.aesCrypto(128);
				case AES_256: return builder.aesCrypto(256);
				default: throw new AssertionError(this);
			}
		}

		void checkHeader(AbstractFileHeader header, CompressionMethod compression) {
			assertNotNull(header);
			assertEquals(this != PLAIN, header.isEncrypted());
			assertEquals(method, header.getEncryptionMethod());
			if (strength == null) {
				assertEquals(compression, header.getCompressionMethod());
			} else {
				var aes = header.getAesExtraDataRecord();
				assertNotNull(aes);
				assertEquals(strength, aes.getAesKeyStrength());
				assertEquals(compression, aes.getCompressionMethod());
			}
		}
	}

	static Stream<Arguments> combinations() {
		return Arrays.stream(Protection.values())
				.flatMap(p -> Stream.of(STORE, DEFLATE).map(m -> Arguments.of(p, m)));
	}

	@Nonnull
	private static ArchiveOptions options(String password, boolean utf8) {
		// Exercise the public one-argument default for low-byte password encoding.
		var provider = utf8 ? PasswordProvider.fixed(password.toCharArray(), true)
				: PasswordProvider.fixed(password.toCharArray());
		return ArchiveOptions.newBuilder().passwordProvider(provider).build();
	}

	@Nonnull
	private ZipFile zip4j(@Nonnull String password, boolean utf8) {
		var zip = new ZipFile(archive.toFile(), password.toCharArray());
		zip.setUseUtf8CharsetForPasswords(utf8);
		return zip;
	}

	private void writeUtils(ArchiveOptions credentials, ZipOptions format) throws Exception {
		try (var zip = ArchiveFile.zipFile(new LocalDataFile(archive.toString(), "rw"), credentials, format)) {
			zip.addFile(NAME, source.toString(), "");
		}
	}

	@Nonnull
	private byte[] readUtils(ArchiveOptions credentials, ZipOptions format) throws Exception {
		try (var zip = ArchiveFile.zipFile(new LocalDataFile(archive.toString(), "r"), credentials, format);
		     var reader = zip.openReader(zip.entry(NAME).orElseThrow()).orElseThrow();
		     var in = reader.openStream()) {
			return in.readAllBytes();
		}
	}

	@Nonnull
	private static byte[] readZip4j(@Nonnull ZipFile zip, String name, @Nonnull Protection protection,
	                                CompressionMethod compression) throws IOException {
		var header = zip.getFileHeader(name);
		protection.checkHeader(header, compression);
		try (var in = zip.getInputStream(header)) {
			return in.readAllBytes();
		}
	}

	// Since Zip4j 2.12.0, the password encoding flag only affects ZipCrypto.
	private static boolean zip4jUsesUtf8(final Protection protection, final boolean zip4jFlag) {
		return protection.method == EncryptionMethod.AES || zip4jFlag;
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void zip4jFileToUtils(Protection protection, CompressionMethod method) throws Exception {
		try (var zip = zip4j(PASSWORD, true)) {
			zip.addFile(source.toFile(), protection.parameters(NAME, method, data.length));
			protection.checkHeader(zip.getFileHeader(NAME), method);
		}
		assertArrayEquals(data, readUtils(options(PASSWORD, false), ZipOptions.newBuilder().build()));
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void zip4jSeekableOutputToUtilsStream(Protection protection, CompressionMethod method) throws Exception {
		try (var zip = zip4j(PASSWORD, true)) {
			zip.addFile(source.toFile(), protection.parameters(NAME, method, data.length));
		}
		try (var in = ArchiveFile.zipStream(Files.newInputStream(archive), options(PASSWORD, false))) {
			var entry = in.getNextEntry();
			assertNotNull(entry);
			assertEquals(NAME, entry.getEntryPath());
			assertArrayEquals(data, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void utilsFileToZip4j(Protection protection, CompressionMethod method) throws Exception {
		writeUtils(options(PASSWORD, false), protection.writer(method).build());
		try (var zip = zip4j(PASSWORD, true)) {
			assertEquals(1, zip.getFileHeaders().size());
			assertArrayEquals(data, readZip4j(zip, NAME, protection, method));
		}
	}

	static byte[] utilsStream(Path source, byte[] data, Protection protection, CompressionMethod method)
			throws Exception {
		return utilsStream(source, data, protection, method, options(PASSWORD, false));
	}

	private static byte[] utilsStream(Path source, byte[] data, Protection protection, CompressionMethod method,
	                                  ArchiveOptions credentials) throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var out = new ZipArchiveOutputStream(bytes, credentials, protection.writer(method).build())) {
			out.writeEntry(ArchiveEntry.fromPath(source, NAME), new ByteArrayInputStream(data));
			out.finish();
		}
		return bytes.toByteArray();
	}

	@Test
	void zip4jReadsZipCryptoStoreOutputUsingCentralDirectory() throws Exception {
		byte[] bytes = utilsStream(source, data, Protection.ZIP_CRYPTO, STORE);
		Files.write(archive, bytes);
		try (var zip = zip4j(PASSWORD, true)) {
			assertArrayEquals(data, readZip4j(zip, NAME, Protection.ZIP_CRYPTO, STORE));
		}
	}

	@ParameterizedTest
	@MethodSource("combinations")
	void utilsStreamToZip4j(Protection protection, CompressionMethod method) throws Exception {
		byte[] bytes = utilsStream(source, data, protection, method);
		try (var in = new ZipInputStream(new ByteArrayInputStream(bytes), PASSWORD.toCharArray())) {
			var header = in.getNextEntry();
			protection.checkHeader(header, method);
			assertEquals(NAME, header.getFileName());
			assertArrayEquals(data, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@Nonnull
	private byte[] descriptorZip(Protection protection, CompressionMethod method) throws IOException {
		return descriptorZip(protection, method, PASSWORD, true);
	}

	@Nonnull
	private byte[] descriptorZip(@Nonnull Protection protection, CompressionMethod method, @Nonnull String password,
	                             boolean zip4jFlag) throws IOException {
		var bytes = new ByteArrayOutputStream();
		try (var out = new ZipOutputStream(bytes, password.toCharArray(), streamConfig(zip4jFlag), new ZipModel())) {
			var first = protection.parameters(NAME, method, data.length);
			first.setWriteExtendedLocalFileHeader(true);
			out.putNextEntry(first);
			out.write(data);
			out.closeEntry();
			out.putNextEntry(Protection.PLAIN.parameters("next.bin", DEFLATE, SECOND.length));
			out.write(SECOND);
			out.closeEntry();
		}
		byte[] result = bytes.toByteArray();
		assertEquals(8, result[6] & 8, "Zip4j must set bit 3 in the local header");
		return result;
	}

	@ParameterizedTest
	@EnumSource(Protection.class)
	void zip4jDeflateDescriptorToUtils(Protection protection) throws Exception {
		byte[] zip = descriptorZip(protection, DEFLATE);
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(zip), options(PASSWORD, false))) {
			var first = in.getNextEntry();
			assertNotNull(first);
			assertEquals(NAME, first.getEntryPath());
			assertArrayEquals(data, in.readAllBytes());
			assertEquals(data.length, first.getUncompressedSize());
			assertEquals("next.bin", in.getNextEntry().getEntryPath());
			assertArrayEquals(SECOND, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@Test
	void storeDescriptorDrainsAndUpdatesTheSameHeader() throws Exception {
		byte[] zip = descriptorZip(Protection.PLAIN, STORE);
		int localCompressedSize = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN).getInt(18);
		assertEquals(0, localCompressedSize, "The local compressed size is deferred");
		var crc = new CRC32();
		crc.update(data);
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(zip))) {
			var first = in.getNextEntry();
			assertNotNull(first);
			assertEquals(NAME, first.getEntryPath());
			assertEquals(-1L, first.getUncompressedSize());
			assertArrayEquals(Arrays.copyOf(data, 64), in.readNBytes(64));
			var second = in.getNextEntry();
			assertEquals(data.length, first.getCompressedSize());
			assertEquals(data.length, first.getUncompressedSize());
			assertEquals(crc.getValue(), first.getCrc32());
			assertEquals(first.getOffsetStartOfData() + data.length + 16L, second.getOffsetLocalHeader());
			assertEquals("next.bin", second.getEntryPath());
			assertArrayEquals(SECOND, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@Test
	void storeDescriptorReturnsTheFullPayload() throws Exception {
		byte[] zip = descriptorZip(Protection.PLAIN, STORE);
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(zip))) {
			var entry = in.getNextEntry();
			assertNotNull(entry);
			assertEquals(NAME, entry.getEntryPath());
			assertArrayEquals(data, in.readAllBytes());
			assertEquals("next.bin", in.getNextEntry().getEntryPath());
			assertArrayEquals(SECOND, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	@Test
	void badStoreDescriptorCrcFailsOnAdvance() throws Exception {
		byte[] zip = descriptorZip(Protection.PLAIN, STORE);
		ByteBuffer local = ByteBuffer.wrap(zip).order(ByteOrder.LITTLE_ENDIAN);
		int descriptor = 30 + Short.toUnsignedInt(local.getShort(26))
				+ Short.toUnsignedInt(local.getShort(28)) + data.length;
		assertEquals(0x08074b50, local.getInt(descriptor));
		zip[descriptor + 4] ^= 1;
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(zip))) {
			var first = in.getNextEntry();
			assertArrayEquals(data, in.readNBytes(data.length));
			assertThrows(IOException.class, in::getNextEntry);
			assertNotNull(first);
			assertEquals(-1L, first.getCrc32());
			assertThrows(IOException.class, in::read);
		}
	}

	// File names stay UTF-8. Only the password encoding varies between cases.
	@Nonnull
	private static Zip4jConfig streamConfig(boolean zip4jFlag) {
		return new Zip4jConfig(StandardCharsets.UTF_8, 8192, zip4jFlag);
	}

	static Stream<Arguments> chineseStreamCases() {
		return passwordProtections().flatMap(p -> Stream.of(false, true)
				.flatMap(flag -> Stream.of(STORE, DEFLATE).map(method -> Arguments.of(p, flag, method))));
	}

	@ParameterizedTest(name = "{0}, Zip4j UTF-8 flag={1}, {2}")
	@MethodSource("chineseStreamCases")
	void zip4jChinesePasswordToUtilsStream(@Nonnull Protection protection, boolean zip4jFlag,
	                                       CompressionMethod method) throws Exception {
		try (var zip = zip4j(CHINESE, zip4jFlag)) {
			zip.addFile(source.toFile(), protection.parameters(NAME, method, data.length));
		}
		byte[] bytes = Files.readAllBytes(archive);
		boolean utilsUtf8 = zip4jUsesUtf8(protection, zip4jFlag);
		assertUtilsStream(bytes, utilsUtf8);
		assertWrongStreamEncoding(bytes, !utilsUtf8);
	}

	@ParameterizedTest(name = "{0}, Zip4j UTF-8 flag={1}, DEFLATE + descriptor")
	@MethodSource("passwordCases")
	void zip4jChinesePasswordDescriptorToUtilsStream(Protection protection, boolean zip4jFlag) throws Exception {
		byte[] bytes = descriptorZip(protection, DEFLATE, CHINESE, zip4jFlag);
		boolean utilsUtf8 = zip4jUsesUtf8(protection, zip4jFlag);
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(bytes), options(CHINESE, utilsUtf8))) {
			var first = in.getNextEntry();
			assertNotNull(first);
			assertEquals(NAME, first.getEntryPath());
			assertEquals(-1L, first.getUncompressedSize());
			assertArrayEquals(data, in.readAllBytes());
			assertEquals(data.length, first.getUncompressedSize());
			var entry = in.getNextEntry();
			assertNotNull(entry);
			assertEquals("next.bin", entry.getEntryPath());
			assertArrayEquals(SECOND, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
		assertWrongStreamEncoding(bytes, !utilsUtf8);
	}

	private void assertUtilsStream(byte[] bytes, boolean utilsUtf8) throws IOException {
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(bytes), options(CHINESE, utilsUtf8))) {
			var entry = in.getNextEntry();
			assertNotNull(entry);
			assertEquals(NAME, entry.getEntryPath());
			assertArrayEquals(data, in.readAllBytes());
			assertNull(in.getNextEntry());
		}
	}

	private static void assertWrongStreamEncoding(byte[] bytes, boolean wrongUtf8) throws IOException {
		try (var in = ArchiveFile.zipStream(new ByteArrayInputStream(bytes), options(CHINESE, wrongUtf8))) {
			// ZipCrypto may reject the password only when reading or verifying the payload.
			assertThrows(IOException.class, () -> {
				in.getNextEntry();
				in.readAllBytes();
			});
		}
	}

	@ParameterizedTest(name = "{0}, utils UTF-8={1}, {2}")
	@MethodSource("chineseStreamCases")
	void utilsChinesePasswordToZip4jStream(Protection protection, boolean utilsUtf8,
	                                       CompressionMethod method) throws Exception {
		byte[] bytes = utilsStream(source, data, protection, method, options(CHINESE, utilsUtf8));
		// Ensure a legacy AES stream is valid even when neither Zip4j setting can read it.
		assertUtilsStream(bytes, utilsUtf8);
		for (boolean zip4jFlag : new boolean[]{false, true}) {
			try (var in = new ZipInputStream(new ByteArrayInputStream(bytes), CHINESE.toCharArray(),
					streamConfig(zip4jFlag))) {
				if (zip4jUsesUtf8(protection, zip4jFlag) == utilsUtf8) {
					var header = in.getNextEntry();
					protection.checkHeader(header, method);
					assertEquals(NAME, header.getFileName());
					assertArrayEquals(data, in.readAllBytes());
					assertNull(in.getNextEntry());
				} else {
					assertThrows(IOException.class, () -> {
						in.getNextEntry();
						in.readAllBytes();
					});
				}
			}
		}
	}

	@Nonnull
	private static Stream<Protection> passwordProtections() {
		return Stream.of(Protection.ZIP_CRYPTO, Protection.AES_128, Protection.AES_256);
	}

	static Stream<Arguments> passwordCases() {
		return passwordProtections()
				.flatMap(p -> Stream.of(false, true).map(utf8 -> Arguments.of(p, utf8)));
	}

	@ParameterizedTest(name = "{0}, UTF-8={1}")
	@MethodSource("passwordCases")
	void zip4jChinesePasswordToUtils(Protection protection, boolean zip4jFlag) throws Exception {
		try (var zip = zip4j(CHINESE, zip4jFlag)) {
			zip.addFile(source.toFile(), protection.parameters(NAME, DEFLATE, data.length));
		}

		boolean utilsUtf8 = zip4jUsesUtf8(protection, zip4jFlag);
		var format = ZipOptions.newBuilder().build();

		assertArrayEquals(data, readUtils(options(CHINESE, utilsUtf8), format));
		assertThrows(IOException.class, () -> readUtils(options(CHINESE, !utilsUtf8), format));
	}

	@ParameterizedTest(name = "{0}, UTF-8={1}")
	@MethodSource("passwordCases")
	void utilsChinesePasswordToZip4j(Protection protection,
	                                 boolean utilsUtf8) throws Exception {
		writeUtils(options(CHINESE, utilsUtf8), protection.writer(DEFLATE).build());

		// Legacy AES archives must still round-trip with the utils default.
		assertArrayEquals(data, readUtils(options(CHINESE, utilsUtf8), ZipOptions.newBuilder().build()));

		for (boolean zip4jFlag : new boolean[]{false, true}) {
			Path target = Files.createDirectory(directory.resolve("zip4j-" + zip4jFlag));

			try (var zip = zip4j(CHINESE, zip4jFlag)) {
				protection.checkHeader(zip.getFileHeader(NAME), DEFLATE);

				if (zip4jUsesUtf8(protection, zip4jFlag) == utilsUtf8) {
					zip.extractFile(NAME, target.toString());
					assertArrayEquals(data, Files.readAllBytes(target.resolve(NAME)));
				} else {
					assertThrows(ZipException.class, () -> zip.extractFile(NAME, target.toString()));
				}
			}
		}
	}

	@ParameterizedTest
	@EnumSource(value = Protection.class, names = {"PLAIN", "AES_256"})
	void zip4jNativeSplitToUtils(Protection protection) throws Exception {
		try (var zip = zip4j(PASSWORD, true)) {
			zip.createSplitZipFile(List.of(source.toFile()),
					protection.parameters(NAME, DEFLATE, data.length), true, VOLUME);
		}
		assertEquals(VOLUME, Files.size(directory.resolve("sample.z01")));
		var format = ZipOptions.newBuilder().splitArchive(true, VOLUME)
				.splitType(ZipOptions.SplitType.NATIVE).build();
		assertArrayEquals(data, readUtils(options(PASSWORD, false), format));
	}

	@ParameterizedTest
	@EnumSource(value = Protection.class, names = {"PLAIN", "AES_256"})
	void utilsNativeSplitToZip4j(Protection protection) throws Exception {
		var format = protection.writer(DEFLATE).splitArchive(true, VOLUME)
				.splitType(ZipOptions.SplitType.NATIVE).build();
		writeUtils(options(PASSWORD, false), format);
		assertEquals(VOLUME, Files.size(directory.resolve("sample.z01")));
		try (var zip = zip4j(PASSWORD, true)) {
			assertTrue(zip.isSplitArchive());
			assertArrayEquals(data, readZip4j(zip, NAME, protection, DEFLATE));
		}
	}

	@Test
	void zip4jReadsForcedZip64() throws Exception {
		writeUtils(options(PASSWORD, false), ZipOptions.newBuilder().zip64Mode(Zip64Mode.ALWAYS).build());
		// No archive comment. The 20-byte ZIP64 locator immediately precedes the 22-byte EOCD.
		ByteBuffer bytes = ByteBuffer.wrap(Files.readAllBytes(archive)).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals(0x06054b50, bytes.getInt(bytes.limit() - 22));
		assertEquals(0x07064b50, bytes.getInt(bytes.limit() - 42));
		try (var zip = zip4j(PASSWORD, true)) {
			assertArrayEquals(data, readZip4j(zip, NAME, Protection.PLAIN, DEFLATE));
		}
	}

	@ParameterizedTest
	@EnumSource(Protection.class)
	void zip4jReadsArchiveEditedByUtils(Protection protection) throws Exception {
		try (var zip = zip4j(PASSWORD, true)) {
			zip.addFile(source.toFile(), protection.parameters(NAME, DEFLATE, data.length));
			zip.addFile(source.toFile(), protection.parameters("remove.bin", DEFLATE, data.length));
			zip.setComment("edit-test");
		}
		Path added = Files.write(directory.resolve("added.bin"), SECOND);
		try (var zip = ArchiveFile.zipFile(new LocalDataFile(archive.toString(), "rw"),
				options(PASSWORD, false), protection.writer(DEFLATE).build())) {
			zip.renameEntry(NAME, "renamed.bin");
			zip.remove(zip.entry("remove.bin").orElseThrow());
			zip.addFile("new.bin", added.toString(), "");
		}
		try (var zip = zip4j(PASSWORD, true)) {
			assertEquals("edit-test", zip.getComment());
			assertEquals(2, zip.getFileHeaders().size());
			assertNull(zip.getFileHeader(NAME));
			assertNull(zip.getFileHeader("remove.bin"));
			assertArrayEquals(data, readZip4j(zip, "renamed.bin", protection, DEFLATE));
			assertArrayEquals(SECOND, readZip4j(zip, "new.bin", protection, DEFLATE));
		}
	}
}
