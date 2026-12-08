package org.nervousync.archive.tar;


import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.options.ArchiveOptions;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class TarRenameCommitTest {
    @TempDir Path directory;

    private ArchiveFile open(Path tar, String mode, CompressionFraming framing) throws Exception {
        return ArchiveFile.tarFile(new LocalDataFile(tar.toString(), mode),
                ArchiveOptions.newBuilder().build(), TarOptions.newBuilder().build(), framing);
    }

    @ParameterizedTest
    @EnumSource(value = CompressionFraming.class, names = {"RAW", "GZIP", "BZIP2_STREAM", "XZ"})
    void renameAndProgress(CompressionFraming framing) throws Exception {
        Path tar = directory.resolve("example.tar");
        byte[] bytes = new byte[170001];
        new java.util.Random(42).nextBytes(bytes);
        Path source = Files.write(directory.resolve("payload"), bytes);
        String leaf = "name".repeat(40);
        try (var archive = open(tar, "rw", framing)) {
            archive.addFile("src/" + leaf, source.toString(), "");
            archive.addFile("src2/file", source.toString(), "");
            var counts = new ArrayList<Long>();
            archive.commit((name, copied) -> {
                if (name.equals("src2/file")) counts.add(copied);
                return true;
            });
            assertEquals(0L, counts.get(0).longValue());
            assertEquals(bytes.length, counts.get(counts.size() - 1).longValue());
        }
        byte[] original = Files.readAllBytes(tar);
        try (var archive = open(tar, "rw", framing)) {
            assertThrows(IOException.class, () -> archive.renameEntry("src/", "src2/"));
            archive.renameEntry("src/", "dst/");
            var counts = new ArrayList<Long>();
            assertThrows(InterruptedIOException.class, () -> archive.commit((name, copied) -> {
                if (!name.startsWith("dst/")) return true;
                counts.add(copied);
                return copied == 0;
            }));
            assertEquals(2, counts.size());
            assertTrue(counts.get(1) > 0 && counts.get(1) < bytes.length);
        }
        assertArrayEquals(original, Files.readAllBytes(tar));
        try (var archive = open(tar, "rw", framing)) {
            archive.renameEntry("src/", "dst/");
            archive.renameEntry("src2/file", "file");
        }
        try (var archive = open(tar, "r", framing)) {
            assertTrue(archive.entry("src/" + leaf).isEmpty());
            assertTrue(archive.entry("file").isPresent());
            try (var reader = archive.openReader(archive.entry("dst/" + leaf).orElseThrow()).orElseThrow();
                 var stream = reader.openStream()) {
                assertArrayEquals(bytes, stream.readAllBytes());
            }
        }
    }
    @Test
    void preservesForeignMetadataAndTrailingSpace() throws Exception {
        Path tar = directory.resolve("foreign.tar");
        String suffix = "long-name".repeat(20) + " ";
        try (var out = new TarArchiveOutputStream(Files.newOutputStream(tar))) {
            out.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
            var entry = new TarArchiveEntry("tree/" + suffix);
            entry.setUserId(1234);
            entry.setGroupId(5678);
            entry.setMode(0751);
            entry.addPaxHeader("vendor.note", "original");
            entry.setSize(3);
            out.putArchiveEntry(entry);
            out.write(new byte[]{1, 2, 3});
            out.closeArchiveEntry();
        }
        try (var archive = open(tar, "rw", CompressionFraming.RAW)) {
            archive.renameEntry("tree/", "moved/");
        }
        try (var in = new TarArchiveInputStream(Files.newInputStream(tar))) {
            var entry = in.getNextEntry();
            assertEquals("moved/" + suffix, entry.getName());
            assertTrue(entry.isCheckSumOK());
            assertEquals(1234, entry.getLongUserId());
            assertEquals(5678, entry.getLongGroupId());
            assertEquals(0751, entry.getMode());
            assertEquals("original", entry.getExtraPaxHeader("vendor.note"));
            assertArrayEquals(new byte[]{1, 2, 3}, in.readAllBytes());
            assertNull(in.getNextEntry());
        }
    }
}


