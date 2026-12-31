package org.nervousync.archive.zip;

import jakarta.annotation.Nonnull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.enumerations.zip.StrongAccessMode;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.*;
import static org.nervousync.archive.zip.StrongCertificateTestSupport.*;

class StrongSequentialTest {
	@ParameterizedTest(name = "{0}")
	@MethodSource("org.nervousync.archive.zip.StrongCertificateTestSupport#algorithms")
	void readsEncryptedEntries(String name, int algorithm, int bits) throws Exception {
		for (int size : new int[]{0, 11, 230}) {
			byte[] data = payload(size);
			for (boolean descriptor : new boolean[]{true, false}) {
				byte[] entry = entry(algorithm, bits, StrongAccessMode.PASSWORD, data, descriptor, false);
				var bytes = new ByteArrayOutputStream();
				bytes.write(entry);
				bytes.write(entry);
				bytes.write(new byte[]{0x50,0x4b,5,6});
				try (var zip = ArchiveFile.zipStream(shortReads(bytes.toByteArray()), passwordOptions())) {
					var first = zip.getNextEntry();
					assertNotNull(first);
					zip.read();
					var second = zip.getNextEntry();
					assertEquals(size, first.getUncompressedSize());
					assertEquals(entry.length, second.getOffsetLocalHeader());
					assertArrayEquals(data, zip.readAllBytes());
					assertNull(zip.getNextEntry());
				}
			}
		}
	}

	@Test
	void decryptsUsingRecipientPrivateKey() throws Exception {
		byte[] data = payload(45);
		byte[] entry = entry(AES256, 256, StrongAccessMode.CERTIFICATE, data, true, false);
		try (var zip = ArchiveFile.zipStream(shortReads(entry), certificateOptions())) {
			var next = zip.getNextEntry();
			assertNotNull(next);
			assertEquals("x", next.getEntryPath());
			assertArrayEquals(data, zip.readAllBytes());
		}
	}

	@Test
	void rejectsExtraDecryptedByteBeforePadding() throws Exception {
		byte[] entry = entry(AES256, 256, StrongAccessMode.PASSWORD, payload(11), true, true);
		try (var zip = ArchiveFile.zipStream(shortReads(entry), passwordOptions())) {
			zip.getNextEntry();
			assertThrows(IOException.class, zip::readAllBytes);
			assertThrows(IOException.class, zip::getNextEntry);
		}
	}

	private static InputStream shortReads(byte[] data) {
		return new FilterInputStream(new ByteArrayInputStream(data)) {
			@Override public int read(@Nonnull byte[] b, int off, int len) throws IOException {
				return super.read(b, off, Math.min(3, len));
			}
			@Override public boolean markSupported() { return false; }
			@Override public void reset() { throw new AssertionError("unexpected reset"); }
		};
	}

	private static byte[] entry(int algorithm, int bits, StrongAccessMode mode, byte[] data,
	                            boolean descriptor, boolean extra) throws Exception {
		// One final uncompressed DEFLATE block; eleven data bytes exactly fill one AES block.
		var deflate = ByteBuffer.allocate(5 + data.length + (extra ? 1 : 0)).order(ByteOrder.LITTLE_ENDIAN);
		deflate.put((byte) 1).putShort((short) data.length).putShort((short) ~data.length).put(data);
		byte[] stored = encrypt(algorithm, bits, mode, deflate.array()).bytes();
		var crc = new CRC32();
		crc.update(data);
		var record = ByteBuffer.allocate(31 + stored.length + (descriptor ? 16 : 0)).order(ByteOrder.LITTLE_ENDIAN);
		record.putInt(0x04034b50).putShort((short) 63).putShort((short) (descriptor ? 73 : 65))
				.putShort((short) 8).putInt(0).putInt(descriptor ? 0 : (int) crc.getValue())
				.putInt(descriptor ? 0 : stored.length).putInt(descriptor ? 0 : data.length)
				.putShort((short) 1).putShort((short) 0).put((byte) 'x').put(stored);
		if (descriptor) {
			record.putInt(0x08074b50).putInt((int) crc.getValue()).putInt(stored.length).putInt(data.length);
		}
		return record.array();
	}
}
