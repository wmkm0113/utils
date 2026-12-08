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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.nervousync.archive.tar.resource.TarEntryResourceWriter;
import org.nervousync.utils.commons.DateTimeUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TarEntryResourceWriterTest {
	@TempDir Path directory;

	@Test
	void retainsFinishedPayloadAndSourceMetadata() throws Exception {
		Path source = Files.write(directory.resolve("source"), new byte[513]);
		Path payload;
		try (var writer = new TarEntryResourceWriter(TarOptions.newBuilder().build(), "nested/file", directory)) {
			writer.write(source);
			assertThrows(IOException.class, writer::finishedPayload);
			writer.finish();
			writer.finish();
			assertEquals("nested/file", writer.path());
			assertEquals(Files.getLastModifiedTime(source).toInstant(), writer.lastModified());
			assertEquals(513, writer.sourceMetadata().getUncompressedSize());
			payload = writer.finishedPayload();
		}
		assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(payload));
	}

	@Test
	void finishesEmptyStreamUsingDosTimestamp() throws Exception {
		long dosTime = DateTimeUtils.toDosTime(1_600_000_000_000L);
		try (var writer = new TarEntryResourceWriter(TarOptions.newBuilder().build(), "empty", directory)) {
			assertThrows(IOException.class, writer::finish);
			OutputStream stream = writer.openStream(dosTime);
			assertThrows(IOException.class, () -> writer.openStream(dosTime));
			writer.finish();
			assertEquals(0, Files.size(writer.finishedPayload()));
			assertEquals(DateTimeUtils.dosToJavaTime(dosTime), writer.lastModified().toEpochMilli());
			assertThrows(IOException.class, () -> stream.write(1));
		}
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void discardsUnfinishedPayload(boolean explicitAbort) throws Exception {
		try (var writer = new TarEntryResourceWriter(TarOptions.newBuilder().build(), "partial", directory)) {
			var stream = writer.openStream(DateTimeUtils.toDosTime(1_600_000_000_000L));
			stream.write(11);
			if (explicitAbort) {
				writer.abort();
			} else {
				writer.close();
			}
			assertThrows(IOException.class, writer::finish);
			assertThrows(IOException.class, () -> stream.write(22));
		}
		try (var children = Files.list(directory)) {
			assertEquals(0, children.count());
		}
	}
}
