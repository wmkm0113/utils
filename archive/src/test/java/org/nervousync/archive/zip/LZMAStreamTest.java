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
import org.nervousync.archive.io.lzma.LZMAInputStream;
import org.nervousync.archive.io.lzma.LZMAOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

final class LZMAStreamTest {
    @Test
    void earlyCloseDoesNotDrainDelegate() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (LZMAOutputStream output = new LZMAOutputStream(bytes, 1)) { output.write(new byte[10000]); }
        class Source extends ByteArrayInputStream {
            int closes;
            Source(byte[] packed) { super(packed); }
            @Override public void close() { this.closes++; }
        }
        Source source = new Source(bytes.toByteArray());
        LZMAInputStream decoder = new LZMAInputStream(source, 10000, true);
        int remaining = source.available();
        decoder.close(); decoder.close();
        assertEquals(remaining, source.available()); assertEquals(1, source.closes);
        assertThrows(IOException.class, decoder::read);
    }

    @Test
    void aReadFailureRemainsSticky() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (LZMAOutputStream output = new LZMAOutputStream(bytes, 1)) { output.write(new byte[1000]); }
        byte[] truncated = Arrays.copyOf(bytes.toByteArray(), bytes.size() - 1);
        try (LZMAInputStream input = new LZMAInputStream(new ByteArrayInputStream(truncated), 1000, true)) {
            IOException failure = assertThrows(IOException.class, input::readAllBytes);
            assertSame(failure, assertThrows(IOException.class, input::read));
        }
    }
}
