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

import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * <h2 class="en-US">Raw LZMA2 interoperability and stream contract tests.</h2>
 * <h2 class="zh-CN">原始 LZMA2 互操作和流接口契约测试。</h2>
 */
final class LZMA2StreamTest {

    /**
     * <h3 class="en-US">Decode the independent preset-6 fixture.</h3>
     * <h3 class="zh-CN">解码独立生成的 preset-6 固定样本。</h3>
     */
    @Test
    void readsIndependentRawLzma2() throws Exception {
        Class<?> type=assertDoesNotThrow(() -> Class.forName("org.nervousync.archive.io.lzma.LZMA2InputStream"));
        try (InputStream source=this.getClass().getResourceAsStream("/lzma2/python-6.lzma2");
            InputStream input=(InputStream)type.getConstructor(InputStream.class,int.class).newInstance(source,65536);
            InputStream expected=this.getClass().getResourceAsStream("/lzma2/payload.bin")) {
            assertArrayEquals(expected.readAllBytes(),input.readAllBytes());
        }
    }
}
