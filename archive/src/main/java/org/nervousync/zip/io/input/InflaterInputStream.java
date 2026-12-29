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
package org.nervousync.zip.io.input;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.commons.Globals;
import org.nervousync.commons.zip.ZipGlobals;
import org.nervousync.exceptions.zip.ZipException;
import org.nervousync.io.StandardFile;
import org.nervousync.zip.ZipFile;
import org.nervousync.zip.crypto.Cryptor;

import java.io.EOFException;
import java.io.IOException;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * The type Inflater input stream.
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Dec 2, 2017 13:06:01 $
 */
public class InflaterInputStream extends PartInputStream {

	/**
	 * <span class="en-US">Inflater</span>
	 * <span class="zh-CN">DEFLATE 解压器</span>
	 */
	private final Inflater inflater;
	/**
	 * <span class="en-US">Buffer</span>
	 * <span class="zh-CN">数据缓冲区</span>
	 */
	private final byte[] buffer;
	/**
	 * <span class="en-US">One byte buffer</span>
	 * <span class="zh-CN">单字节读取缓冲区</span>
	 */
	private final byte[] oneByteBuffer = new byte[1];
	/**
	 * <span class="en-US">Write bytes</span>
	 * <span class="zh-CN">已输出的字节数</span>
	 */
	private long writeBytes;
	/**
	 * <span class="en-US">Original size</span>
	 * <span class="zh-CN">未压缩长度（字节）</span>
	 */
	private final long originalSize;

	/**
	 * Instantiates a new Inflater input stream.
	 *
	 * @param zipFile            the zip file
	 * @param currentIndex       the current index
	 * @param input              the seek position
	 * @param length             the length
	 * @param originalSize       the original size
	 * @param decryptor          the decryptor
	 * @param isAESEncryptedFile is aes encrypted file
	 */
	private InflaterInputStream(final ZipFile zipFile, final int currentIndex, final StandardFile input, final long length,
	                            final long originalSize, final Cryptor decryptor, final boolean isAESEncryptedFile) {
		super(zipFile, currentIndex, input, length, decryptor, isAESEncryptedFile);
		this.inflater = new Inflater(Boolean.TRUE);
		this.buffer = new byte[ZipGlobals.IO_BUFFER_SIZE];
		this.writeBytes = 0L;
		this.originalSize = originalSize;
	}

	/**
	 * <h3 class="en-US">Create an initialized InflaterInputStream</h3>
	 *
	 * <h3 class="zh-CN">创建已初始化的 InflaterInputStream 实例</h3>
	 *
	 * @param zipFile <span class="en-US">ZIP file</span>
	 *                <span class="zh-CN">正在处理的 ZIP 归档</span>
	 * @param currentIndex <span class="en-US">Current index</span>
	 *                     <span class="zh-CN">当前分卷索引</span>
	 * @param seekPosition <span class="en-US">Seek position</span>
	 *                     <span class="zh-CN">起始读取位置</span>
	 * @param length <span class="en-US">Length</span>
	 *               <span class="zh-CN">数据长度（字节）</span>
	 * @param originalSize <span class="en-US">Original size</span>
	 *                     <span class="zh-CN">未压缩长度（字节）</span>
	 * @param decryptor <span class="en-US">Decryptor</span>
	 *                  <span class="zh-CN">条目解密器</span>
	 * @param isAESEncryptedFile <span class="en-US">Whether the entry uses AES encryption</span>
	 *                           <span class="zh-CN">条目是否使用 AES 加密</span>
	 * @return <span class="en-US">Initialized InflaterInputStream instance</span>
	 *         <span class="zh-CN">已初始化的 InflaterInputStream 实例</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	public static InflaterInputStream newInstance(final ZipFile zipFile, final int currentIndex,
	                                              final long seekPosition, final long length, final long originalSize,
	                                              final Cryptor decryptor, final boolean isAESEncryptedFile)
			throws IOException {
		final StandardFile input = zipFile.openSplitFile(currentIndex);
		input.seek(seekPosition);
		return new InflaterInputStream(zipFile, currentIndex, input, length, originalSize, decryptor, isAESEncryptedFile);
	}

	@Override
	public int read() throws IOException {
		return this.read(this.oneByteBuffer, 0, 1) == Globals.DEFAULT_VALUE_INT ?
				Globals.DEFAULT_VALUE_INT : this.oneByteBuffer[0] & 0xFF;
	}

	@Override
	public int read(@Nonnull final byte[] b) throws IOException {
		return this.read(b, 0, b.length);
	}

	@Override
	public int read(@Nonnull final byte[] b, final int off, final int len) throws IOException {
		if (off < 0 || len < 0 || off + len > b.length) {
			throw new IndexOutOfBoundsException();
		} else if (len == 0) {
			return 0;
		}

		try {
			if (this.writeBytes >= this.originalSize) {
				this.finishInflating();
				return Globals.DEFAULT_VALUE_INT;
			}

			while (true) {
				int readLength = this.inflater.inflate(b, off, len);
				if (readLength > 0) {
					this.writeBytes += readLength;
					return readLength;
				}

				if (this.inflater.finished()) {
					this.finishInflating();
					return Globals.DEFAULT_VALUE_INT;
				}

				if (this.inflater.needsDictionary()) {
					throw new ArchiveException(0x0000001A0254L);
				}

				if (this.inflater.needsInput()) {
					this.fill();
					continue;
				}
				throw new ArchiveException(0x0000001A0253L);
			}
		} catch (DataFormatException | ZipException e) {
			throw new ArchiveException(0x0000001A0299L, e);
		}
	}

	@Override
	public long skip(final long length) throws IOException {
		if (length < 0L) {
			throw new IllegalArgumentException("Negative skip length");
		}

		long remaining = length, skipped = 0L;
		byte[] skipBuffer = new byte[ZipGlobals.IO_BUFFER_SIZE];
		while (remaining > 0L) {
			int expLen = (int) Math.min(skipBuffer.length, remaining);
			int readLength = this.read(skipBuffer, 0, expLen);

			if (readLength < 0) {
				break;
			}

			skipped += readLength;
			remaining -= readLength;
		}

		return skipped;
	}

	@Override
	public int available() {
		return this.inflater.finished() ? 0 : 1;
	}

	@Override
	public void close() throws IOException {
		this.inflater.end();
		super.close();
	}

	/**
	 * <h3 class="en-US">Finish reading the compressed entry</h3>
	 *
	 * <h3 class="zh-CN">完成压缩条目的解码</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private void finishInflating() throws IOException, ZipException {
		super.seekToEnd();
		this.checkAndReadAESMacBytes();
	}

	/**
	 * <h3 class="en-US">Supply compressed input to the inflater</h3>
	 *
	 * <h3 class="zh-CN">向解压器补充压缩数据</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void fill() throws IOException {
		int length = super.read(this.buffer, 0, this.buffer.length);
		if (length <= Globals.INITIALIZE_INT_VALUE) {
			throw new EOFException("Unexpected end of compressed input stream");
		}
		this.inflater.setInput(this.buffer, 0, length);
	}
}
