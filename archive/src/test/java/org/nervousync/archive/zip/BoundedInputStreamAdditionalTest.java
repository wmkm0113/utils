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
import org.nervousync.archive.zip.io.BoundedInputStream;

import java.io.ByteArrayInputStream;
import java.io.EOFException;

import static org.junit.jupiter.api.Assertions.*;

final class BoundedInputStreamAdditionalTest {

	@Test
	void rejectsNegativeLength() {
		assertThrows(IllegalArgumentException.class,
				() -> new BoundedInputStream(new ByteArrayInputStream(new byte[0]), -1L));
	}

	@Test
	void singleByteReadStopsExactlyAtBoundary() throws Exception {
		BoundedInputStream input = new BoundedInputStream(new ByteArrayInputStream(new byte[]{1, 2, 3}), 2L);

		assertEquals(1, input.read());
		assertEquals(2, input.read());
		assertEquals(-1, input.read());
		assertEquals(0L, input.remaining());
	}

	@Test
	void bulkReadIsClampedToBoundary() throws Exception {
		BoundedInputStream input = new BoundedInputStream(new ByteArrayInputStream(new byte[]{1, 2, 3, 4}), 3L);
		byte[] buffer = new byte[8];

		assertEquals(3, input.read(buffer, 0, buffer.length));
		assertArrayEquals(new byte[]{1, 2, 3}, new byte[]{buffer[0], buffer[1], buffer[2]});
		assertEquals(-1, input.read(buffer, 0, buffer.length));
	}

	@Test
	void prematureEndThrowsEof() throws Exception {
		BoundedInputStream input = new BoundedInputStream(new ByteArrayInputStream(new byte[]{1}), 2L);

		assertEquals(1, input.read());
		assertThrows(EOFException.class, input::read);
	}

	@Test
	void closeDoesNotCloseSharedUnderlyingStream() throws Exception {
		ByteArrayInputStream source = new ByteArrayInputStream(new byte[]{1, 2});
		BoundedInputStream input = new BoundedInputStream(source, 1L);

		input.close();

		assertEquals(1, source.read());
	}
}
