package org.nervousync.archive.zip;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.nervousync.archive.zip.ZipWriteTestSupport.*;

class ZipWorkflowAcceptanceTest {
    @TempDir Path directory;
    private final ZipOptions options = ZipOptions.newBuilder().build();

    private ArchiveFile edit(Path path) throws Exception {
        return ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"), archiveOptions(), options);
    }

    @Test
    void movesImplicitDirectoryAtSegmentBoundary() throws Exception {
        Path path = directory.resolve("tree.zip");
        createJdkArchive(path, Map.of("src/a", new byte[]{1}, "src/sub/b", new byte[]{2}, "src2/c", new byte[]{3}));
        try (var archive = edit(path)) {
            archive.renameEntry("src/", "dst/");
        }
        assertContent(path, options, Map.of("dst/a", new byte[]{1}, "dst/sub/b", new byte[]{2}, "src2/c", new byte[]{3}));
        try (var zip = new ZipFile(path.toFile())) {
            assertNull(zip.getEntry("src/a"));
            assertNull(zip.getEntry("src/sub/b"));
        }
    }

    @Test
    void conflictLeavesNoPartialRenameOnClose() throws Exception {
        Path path = directory.resolve("conflict.zip");
        createJdkArchive(path, Map.of("src/a", new byte[]{1}, "src/b", new byte[]{2}, "dst/b", new byte[]{3}));
        byte[] original = Files.readAllBytes(path);
        try (var archive = edit(path)) {
            assertThrows(IOException.class, () -> archive.renameEntry("src/", "dst/"));
        }
        assertArrayEquals(original, Files.readAllBytes(path));
    }

    @Test
    void cancelsInsideAnEntryBeforePublication() throws Exception {
        Path path = directory.resolve("cancel.zip");
        byte[] data = payload(2 * 1024 * 1024);
        createJdkArchive(path, Map.of("source", data));
        byte[] original = Files.readAllBytes(path);
        AtomicLong observed = new AtomicLong();
        try (var archive = edit(path)) {
            archive.renameEntry("source", "destination");
            assertThrows(InterruptedIOException.class, () -> archive.commit((entry, copied) -> {
                if (copied == 0) return true;
                assertEquals("destination", entry);
                observed.set(copied);
                return false;
            }));
        }
        assertTrue(observed.get() > 0 && observed.get() < data.length);
        assertArrayEquals(original, Files.readAllBytes(path));
    }
}
