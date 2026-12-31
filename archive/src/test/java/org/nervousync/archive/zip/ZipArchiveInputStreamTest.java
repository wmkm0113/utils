package org.nervousync.archive.zip;

import org.junit.jupiter.api.Test;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.zip.io.ZipArchiveInputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ZipArchiveInputStreamTest {
	private static final byte[] FIRST = {1, 2, 3};
	private static final byte[] SECOND = {4, 5};

	// Zip4j 2.11.6: STORE with an embedded descriptor signature, then DEFLATE.
	private static final String STORE_THEN_DEFLATE =
			"UEsDBAoACAgAALutj10AAAAAAAAAAAYAAAAJAAAAZmlyc3QuYmluAVBLBwgDUEsHCMavB1oGAAAABgAA"
					+ "AFBLAwQUAAgICAC7rY9dAAAAAAAAAAACAAAACgAAAHNlY29uZC5iaW5jYQUAUEsHCHQj31UEAAAAAgAA"
					+ "AFBLAQIzAAoACAgAALutj13GrwdaBgAAAAYAAAAJAAAAAAAAAAAAAAAAAAAAAABmaXJzdC5iaW5QSwEC"
					+ "MwAUAAgICAC7rY9ddCPfVQQAAAACAAAACgAAAAAAAAAAAAAAAAA9AAAAc2Vjb25kLmJpblBLBQYAAAAA"
					+ "AgACAG8AAAB5AAAAAAA=";

	@Test
	void drainsStoredDescriptorBeforeReadingDeflate() throws IOException {
		byte[] archive = Base64.getDecoder().decode(STORE_THEN_DEFLATE);
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive))) {
			var first = zip.getNextEntry();
			assertNotNull(first);
			assertEquals(-1L, first.getUncompressedSize());
			assertEquals(1, zip.read());
			var second = zip.getNextEntry();
			assertEquals(6L, first.getCompressedSize());
			assertEquals(6L, first.getUncompressedSize());
			assertEquals(crc32(new byte[]{1, 80, 75, 7, 8, 3}), first.getCrc32());
			assertEquals(61L, second.getOffsetLocalHeader());
			assertEquals("second.bin", second.getEntryPath());
			assertArrayEquals(SECOND, zip.readAllBytes());
			assertNull(zip.getNextEntry());
		}
	}

	@Test
	void acceptsStoredDescriptorWithoutSignature() throws IOException {
		byte[] archive = Base64.getDecoder().decode(STORE_THEN_DEFLATE);
		// Remove only the signature at the end of the first payload in this local-record stream.
		System.arraycopy(archive, 49, archive, 45, archive.length - 49);
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive, 0, 117))) {
			zip.getNextEntry();
			assertArrayEquals(new byte[]{1, 80, 75, 7, 8, 3}, zip.readAllBytes());
			var entry = zip.getNextEntry();
			assertNotNull(entry);
			assertEquals(57L, entry.getOffsetLocalHeader());
			assertArrayEquals(SECOND, zip.readAllBytes());
		}
	}

	@Test
	void rejectsInvalidStoredDescriptorAndStops() throws IOException {
		for (int field : new int[]{49, 53, 57}) {
			byte[] archive = Base64.getDecoder().decode(STORE_THEN_DEFLATE);
			archive[field] ^= 1;
			try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive))) {
				var first = zip.getNextEntry();
				assertNotNull(first);
				assertThrows(IOException.class, zip::readAllBytes);
				assertEquals(-1L, first.getCompressedSize());
				assertThrows(IOException.class, zip::getNextEntry);
			}
		}
	}

	@Test
	void rejectsMissingStoredBoundaryAndTruncatedDescriptor() throws IOException {
		byte[] archive = Base64.getDecoder().decode(STORE_THEN_DEFLATE);
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive, 0, 60))) {
			zip.getNextEntry();
			assertThrows(IOException.class, zip::readAllBytes);
		}
		archive[22] = 0;
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive))) {
			assertThrows(IOException.class, zip::getNextEntry);
		}
	}

	@Test
	void advancesFromPartiallyReadDeflateEntryToStoredEntry() throws IOException {
		var source = new FilterInputStream(new ByteArrayInputStream(archive(FIRST, false))) {
			boolean closed;

			@Override
			public boolean markSupported() {
				return false;
			}

			@Override
			public void reset() {
				throw new AssertionError("Unexpected reset");
			}

			@Override
			public void close() throws IOException {
				closed = true;
				super.close();
			}
		};
		try (var zip = ArchiveFile.zipStream(source, ArchiveOptions.newBuilder().build())) {
			var first = zip.getNextEntry();
			assertNotNull(first);
			assertEquals("first.bin", first.getEntryPath());
			assertEquals(-1L, first.getUncompressedSize());
			assertEquals(1, zip.read());

			assertEquals("second.bin", zip.getNextEntry().getEntryPath());
			assertEquals(FIRST.length, first.getUncompressedSize());
			assertEquals(crc32(FIRST), first.getCrc32());
			assertArrayEquals(SECOND, zip.readAllBytes());
			assertEquals(-1, zip.read());
			assertNull(zip.getNextEntry());
			assertNull(zip.getNextEntry());
		}
		assertTrue(source.closed);
	}

	@Test
	void corruptDescriptorFailsDuringAdvanceAndLeavesReaderFailed() throws IOException {
		try (var zip = ArchiveFile.zipStream(new ByteArrayInputStream(archive(FIRST, true)))) {
			var entry = zip.getNextEntry();
			assertNotNull(entry);
			assertEquals("first.bin", entry.getEntryPath());
			assertEquals(1, zip.read());
			assertThrows(IOException.class, zip::getNextEntry);
			assertThrows(IOException.class, zip::read);
			assertThrows(IOException.class, zip::getNextEntry);
		}
	}

	@Test
	void acceptsCompressiblePrefixWhenFinalRatioIsWithinLimit() throws IOException {
		byte[] noise = new byte[65536];
		new Random(42).nextBytes(noise);
		byte[] payload = new byte[2 * noise.length];
		System.arraycopy(noise, 0, payload, noise.length, noise.length);
		try (var zip = limitedReader(payload)) {
			var entry = zip.getNextEntry();
			assertNotNull(entry);
			assertArrayEquals(payload, zip.readAllBytes());
			assertTrue((double) payload.length / entry.getCompressedSize() < 10);
			assertEquals("second.bin", zip.getNextEntry().getEntryPath());
		}
	}

	@Test
	void rejectsExcessiveFinalRatioWhenAdvancing() throws IOException {
		try (var zip = limitedReader(new byte[131072])) {
			var entry = zip.getNextEntry();
			assertNotNull(entry);
			assertEquals("first.bin", entry.getEntryPath());
			assertEquals(0, zip.read());
			assertThrows(IOException.class, zip::getNextEntry);
		}
	}

	private static ZipArchiveInputStream limitedReader(byte[] payload) throws IOException {
		var options = ArchiveOptions.newBuilder().limitBuilder().maxCompressionRatio(10).confirm().build();
		return new ZipArchiveInputStream(new ByteArrayInputStream(archive(payload, false)), options);
	}

	private static byte[] archive(byte[] first, boolean corruptFirstCrc) throws IOException {
		var bytes = new ByteArrayOutputStream();
		int firstEnd;
		try (var out = new ZipOutputStream(bytes)) {
			out.putNextEntry(new ZipEntry("first.bin"));
			out.write(first);
			out.closeEntry();
			firstEnd = bytes.size();

			var stored = new ZipEntry("second.bin");
			stored.setMethod(ZipEntry.STORED);
			stored.setSize(SECOND.length);
			stored.setCrc(crc32(SECOND));
			out.putNextEntry(stored);
			out.write(SECOND);
		}
		byte[] result = bytes.toByteArray();
		if (corruptFirstCrc) {
			// JDK writes a signed 16-byte descriptor for this small DEFLATE entry.
			int descriptor = firstEnd - 16;
			assertArrayEquals(new byte[]{0x50, 0x4b, 7, 8},
					Arrays.copyOfRange(result, descriptor, descriptor + 4));
			result[descriptor + 4] ^= 1;
		}
		return result;
	}

	private static long crc32(byte[] payload) {
		CRC32 crc = new CRC32();
		crc.update(payload);
		return crc.getValue();
	}
}

