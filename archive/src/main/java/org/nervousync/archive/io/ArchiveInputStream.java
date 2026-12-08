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
package org.nervousync.archive.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

/**
 * <h2 class="en-US">Abstract class of the archive file input stream</h2>
 * <h2 class="zh-CN">归档文件输入流抽象类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public abstract class ArchiveInputStream extends InputStream {

	/**
	 * <span class="en-US">One byte buffer</span>
	 * <span class="zh-CN">单字节缓冲区</span>
	 */
	private final byte[] oneByte = new byte[1];

	@Override
	public final int read() throws IOException {
		this.ensureOpen();
		int readLength = this.read(this.oneByte, 0, 1);
		return readLength < 0 ? -1 : this.oneByte[0] & 0xFF;
	}

	@Override
	public final int read(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
		this.ensureOpen();
		Objects.requireNonNull(buffer);
		if (offset < 0 || length < 0 || offset > (buffer.length - length)) {
			throw new ArchiveException(0x0000001A000FL);
		}
		if (length == 0) {
			return 0;
		}
		return this.readData(buffer, offset, length);
	}

	/**
	 * <h3 class="en-US">Confirm that the current stream has not been closed.</h3>
	 * <h3 class="zh-CN">确认当前流未被关闭</h3>
	 *
	 * @throws IOException <span class="en-US">If current stream closed</span>
	 *                     <span class="zh-CN">当前流被关闭</span>
	 */
	protected abstract void ensureOpen() throws IOException;

	/**
	 * <h3 class="en-US">Read data</h3>
	 * <h3 class="zh-CN">读取数据</h3>
	 *
	 * @param buffer <span class="en-US">Read buffer</span>
	 *               <span class="zh-CN">读取缓冲区</span>
	 * @param offset <span class="en-US">Buffer offset</span>
	 *               <span class="zh-CN">缓冲区偏移值</span>
	 * @param length <span class="en-US">Respect read length</span>
	 *               <span class="zh-CN">预期读取长度</span>
	 * @return <span class="en-US">Actual read length</span>
	 * <span class="zh-CN">实际读取的长度</span>
	 * @throws IOException <span class="en-US">If an error occurs when read data</span>
	 *                     <span class="zh-CN">读取数据出错</span>
	 */
	protected abstract int readData(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException;
}
