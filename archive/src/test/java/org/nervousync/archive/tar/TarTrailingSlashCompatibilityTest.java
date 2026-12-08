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

import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.models.header.HeaderBlock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class TarTrailingSlashCompatibilityTest {
	@TempDir Path directory;

	@ParameterizedTest
	@CsvSource({"V7,0", "V7,48", "USTAR,0", "USTAR,48", "GNU,0", "GNU,48"})
	void preservesRegularTypeUntilEffectivePathIsKnown(String format, int type) throws Exception {
		byte[] header = new byte[512];
		new TarArchiveEntry("folder/").writeEntryHeader(header);
		header[156] = (byte) type;
		if (format.equals("V7")) {
			Arrays.fill(header, 257, 265, (byte) 0);
		} else if (format.equals("GNU")) {
			byte[] magic = "ustar  \0".getBytes(StandardCharsets.US_ASCII);
			System.arraycopy(magic, 0, header, 257, magic.length);
		}
		Arrays.fill(header, 148, 156, (byte) ' ');
		TarUtils.formatCheckSumOctalBytes(TarUtils.computeCheckSum(header), header, 148, 8);
		assertEquals(HeaderBlock.Kind.FILE, new HeaderBlock(header).getKind());
	}

	@ParameterizedTest
	@CsvSource({"V7,0", "V7,48", "USTAR,0", "USTAR,48", "GNU,0", "GNU,48"})
	void indexesReadsAndExtractsRegularTrailingSlashAsDirectory(String format, int type) throws Exception {
		Path archive = directory.resolve(format + "-" + type + ".tar");
		try (var output = Files.newOutputStream(archive)) {
			output.write(header(format, "folder/", type, 0));
			output.write(header(format, "folder/item", '0', 2));
			output.write(new byte[]{'o', 'k'});
			output.write(new byte[510]);
			output.write(new byte[1024]);
		}

		Path extracted = directory.resolve("out-" + format + "-" + type);
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var folder = adaptor.entry("folder/").orElseThrow();
			assertEquals(EntryType.DIRECTORY, folder.getEntryType());
			assertTrue(adaptor.openReader(folder).isEmpty());
			var item = adaptor.entry("folder/item").orElseThrow();
			try (var reader = adaptor.openReader(item).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(new byte[]{'o', 'k'}, input.readAllBytes());
			}
			adaptor.extract(extracted, ExtractOptions.newBuilder().build());
		}
		assertTrue(Files.isDirectory(extracted.resolve("folder")));
		assertEquals("ok", Files.readString(extracted.resolve("folder/item")));
	}

	@Test
	void appliesTrailingSlashDirectoryCompatibilityToPaxPath() throws Exception {
		byte[] pax = "16 path=folder/\n".getBytes(StandardCharsets.UTF_8);
		Path archive = directory.resolve("pax-path.tar");
		try (var output = Files.newOutputStream(archive)) {
			output.write(header("USTAR", "PaxHeaders/folder", 'x', pax.length));
			output.write(pax);
			output.write(new byte[512 - pax.length]);
			output.write(header("USTAR", "placeholder", '0', 0));
			output.write(header("USTAR", "folder/item", '0', 2));
			output.write(new byte[]{'o', 'k'});
			output.write(new byte[510]);
			output.write(new byte[1024]);
		}

		Path extracted = directory.resolve("pax-out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			var folder = adaptor.entry("folder/").orElseThrow();
			assertEquals(EntryType.DIRECTORY, folder.getEntryType());
			assertTrue(adaptor.openReader(folder).isEmpty());
			adaptor.extract(extracted, ExtractOptions.newBuilder().build());
		}
		assertTrue(Files.isDirectory(extracted.resolve("folder")));
		assertEquals("ok", Files.readString(extracted.resolve("folder/item")));
	}

	@Test
	void paxPathWithoutTrailingSlashOverridesPhysicalDirectoryMarker() throws Exception {
		byte[] pax = "16 path=renamed\n".getBytes(StandardCharsets.UTF_8);
		Path archive = directory.resolve("pax-file-path.tar");
		try (var output = Files.newOutputStream(archive)) {
			output.write(header("USTAR", "PaxHeaders/file", 'x', pax.length));
			output.write(pax);
			output.write(new byte[512 - pax.length]);
			output.write(header("USTAR", "placeholder/", '0', 2));
			output.write(new byte[]{'o', 'k'});
			output.write(new byte[510]);
			output.write(header("USTAR", "tail", '0', 1));
			output.write(7);
			output.write(new byte[511]);
			output.write(new byte[1024]);
		}

		Path extracted = directory.resolve("pax-file-out");
		try (var source = new LocalDataFile(archive.toString(), "r");
		     var adaptor = new TarAdaptor(source, ArchiveOptions.newBuilder().strict(true).build(),
				     TarOptions.newBuilder().build(), org.nervousync.archive.tar.TarUtils.descriptor(CompressionFraming.RAW))) {
			assertTrue(adaptor.entry("placeholder/").isEmpty());
			var renamed = adaptor.entry("renamed").orElseThrow();
			assertEquals(EntryType.FILE, renamed.getEntryType());
			try (var reader = adaptor.openReader(renamed).orElseThrow(); var input = reader.openStream()) {
				assertArrayEquals(new byte[]{'o', 'k'}, input.readAllBytes());
			}
			adaptor.extract(extracted, ExtractOptions.newBuilder().build());
		}
		assertEquals("ok", Files.readString(extracted.resolve("renamed")));
		assertArrayEquals(new byte[]{7}, Files.readAllBytes(extracted.resolve("tail")));
	}

	private static byte[] header(String format, String name, int type, long size) {
		byte[] header = new byte[512];
		var entry = new TarArchiveEntry(name);
		entry.setSize(size);
		entry.writeEntryHeader(header);
		header[156] = (byte) type;
		if (format.equals("V7")) {
			Arrays.fill(header, 257, 265, (byte) 0);
		} else if (format.equals("GNU")) {
			byte[] magic = "ustar  \0".getBytes(StandardCharsets.US_ASCII);
			System.arraycopy(magic, 0, header, 257, magic.length);
		}
		Arrays.fill(header, 148, 156, (byte) ' ');
		TarUtils.formatCheckSumOctalBytes(TarUtils.computeCheckSum(header), header, 148, 8);
		return header;
	}
}
