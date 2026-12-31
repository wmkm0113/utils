package org.nervousync.archive.tar;

import jakarta.annotation.Nonnull;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.nervousync.archive.ArchiveFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class TarArchiveInputStreamTest {
	private static final String LONG_NAME = "part/".repeat(35) + "last";

	@Nonnull
	private static byte[] archive(int longFileMode) throws IOException {
		var bytes = new ByteArrayOutputStream();
		try (var out = new TarArchiveOutputStream(bytes)) {
			out.setLongFileMode(longFileMode);
			for (String name : new String[]{"first", "empty", LONG_NAME, "first"}) {
				byte[] data = name.equals("empty") ? new byte[0] : new byte[]{7, 8, 9};
				var entry = new TarArchiveEntry(name);
				entry.setSize(data.length);
				out.putArchiveEntry(entry);
				out.write(data);
				out.closeArchiveEntry();
			}
		}
		return bytes.toByteArray();
	}

	@Test
	void readsOneMemberAtATimeWithoutSeekingOrScanningAhead() throws IOException {
		for (int mode : new int[]{TarArchiveOutputStream.LONGFILE_POSIX, TarArchiveOutputStream.LONGFILE_GNU}) {
			var source = new FilterInputStream(new ByteArrayInputStream(archive(mode))) {
				boolean closed;
				int consumed;
				@Override public synchronized int read(@Nonnull byte[] b, int off, int len) throws IOException {
					int n = super.read(b, off, Math.min(len, 7));
					if (n > 0) consumed += n;
					return n;
				}
				@Override public boolean markSupported() { return false; }
				@Override public void reset() { throw new AssertionError("unexpected reset"); }
				@Override public void close() { closed = true; }
			};
			try (var tar = ArchiveFile.tarStream(source)) {
				assertEquals(-1, tar.read());
				var entry = tar.getNextEntry();
				assertNotNull(entry);
				assertEquals("first", entry.getEntryPath());
				assertEquals(512, source.consumed);
				assertEquals(7, tar.read());
				assertEquals("empty", tar.getNextEntry().getEntryPath());
				assertEquals(-1, tar.read());
				assertEquals(LONG_NAME, tar.getNextEntry().getEntryPath());
				assertArrayEquals(new byte[]{7,8,9}, tar.readAllBytes());
				assertEquals("first", tar.getNextEntry().getEntryPath());
				assertNull(tar.getNextEntry());
				assertNull(tar.getNextEntry());
			}
			assertTrue(source.closed);
		}
	}

	@Test
	void detectsTruncatedPayloadPaddingAndHeaderOnAdvance() throws IOException {
		byte[] bytes = archive(TarArchiveOutputStream.LONGFILE_POSIX);
		for (int length : new int[]{513, 520, 1025}) {
			try (var tar = ArchiveFile.tarStream(new ByteArrayInputStream(Arrays.copyOf(bytes, length)))) {
				var entry = tar.getNextEntry();
				assertNotNull(entry);
				assertEquals("first", entry.getEntryPath());
				assertThrows(IOException.class, tar::getNextEntry);
				assertThrows(IOException.class, tar::read);
			}
		}
	}
}
