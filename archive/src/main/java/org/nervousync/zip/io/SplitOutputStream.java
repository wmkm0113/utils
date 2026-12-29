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
package org.nervousync.zip.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.commons.Globals;
import org.nervousync.commons.zip.ZipGlobals;
import org.nervousync.exceptions.utils.DataInvalidException;
import org.nervousync.exceptions.zip.ZipException;
import org.nervousync.io.StandardFile;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.RawUtils;
import org.nervousync.utils.commons.StringUtils;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteOrder;
import java.util.Objects;

/**
 * The type Split output stream.
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 @date: Nov 29, 2017 14:57:01 $
 */
public class SplitOutputStream extends OutputStream {

	/**
	 * <span class="en-US">Header signatures</span>
	 * <span class="zh-CN">可识别的 ZIP 头签名</span>
	 */
	private static final long[] HEADER_SIGNATURES = new long[11];

	static {
		HEADER_SIGNATURES[0] = ZipGlobals.LOCSIG;
		HEADER_SIGNATURES[1] = ZipGlobals.EXTSIG;
		HEADER_SIGNATURES[2] = ZipGlobals.CENSIG;
		HEADER_SIGNATURES[3] = ZipGlobals.ENDSIG;
		HEADER_SIGNATURES[4] = ZipGlobals.DIGSIG;
		HEADER_SIGNATURES[5] = ZipGlobals.ARCEXTDATREC;
		HEADER_SIGNATURES[6] = ZipGlobals.EXTSIG;
		HEADER_SIGNATURES[7] = ZipGlobals.ZIP64ENDCENDIRLOC;
		HEADER_SIGNATURES[8] = ZipGlobals.ZIP64ENDCENDIRREC;
		HEADER_SIGNATURES[9] = ZipGlobals.EXTRAFIELDZIP64LENGTH;
		HEADER_SIGNATURES[10] = ZipGlobals.AESSIG;
	}

	/**
	 * One byte buffer
	 */
	private final byte[] oneByteBuffer = new byte[1];

	/**
	 * <span class="en-US">Data output</span>
	 * <span class="zh-CN">分卷数据输出目标</span>
	 */
	private StandardFile dataOutput;
	/**
	 * <span class="en-US">File name</span>
	 * <span class="zh-CN">文件名称</span>
	 */
	private final String fileName;
	/**
	 * <span class="en-US">File path</span>
	 * <span class="zh-CN">文件路径</span>
	 */
	private final String filePath;
	/**
	 * <span class="en-US">Current full path</span>
	 * <span class="zh-CN">当前分卷的完整路径</span>
	 */
	private final String currentFullPath;
	/**
	 * <span class="en-US">Maximum volume length in bytes</span>
	 * <span class="zh-CN">分卷长度（字节）</span>
	 */
	private final long splitLength;
	/**
	 * <span class="en-US">Current split file index</span>
	 * <span class="zh-CN">当前输出分卷索引</span>
	 */
	private int currentSplitFileIndex;
	/**
	 * <span class="en-US">Bytes written for this part</span>
	 * <span class="zh-CN">当前分卷已经写入的字节数</span>
	 */
	private long bytesWrittenForThisPart;

	/**
	 * Instantiates a new Split output stream.
	 *
	 * @param savePath    the save path
	 * @param splitLength the split length
	 * @throws FileNotFoundException the file was not found exception
	 */
	private SplitOutputStream(final String savePath, final long splitLength) throws FileNotFoundException {
		int beginIndex;
//		if (savePath.startsWith(EnhanceFileUtils.SAMBA_PROTOCOL)) {
//			beginIndex = savePath.lastIndexOf(Globals.DEFAULT_URL_SEPARATOR);
//		} else {
			beginIndex = savePath.lastIndexOf(Globals.DEFAULT_PAGE_SEPARATOR);
//		}
		this.filePath = savePath.substring(0, beginIndex);
		this.fileName = StringUtils.stripFilenameExtension(savePath.substring(beginIndex + 1));
		this.dataOutput = new StandardFile(savePath, Boolean.TRUE);
		this.currentFullPath = savePath;
		this.splitLength = splitLength;
		this.currentSplitFileIndex = 0;
		this.bytesWrittenForThisPart = 0L;
	}

	/**
	 * <h3 class="en-US">Create an initialized SplitOutputStream</h3>
	 *
	 * <h3 class="zh-CN">创建已初始化的 SplitOutputStream 实例</h3>
	 *
	 * @param savePath <span class="en-US">Save path</span>
	 *                 <span class="zh-CN">输出文件路径</span>
	 * @return <span class="en-US">Initialized SplitOutputStream instance</span>
	 *         <span class="zh-CN">已初始化的 SplitOutputStream 实例</span>
	 * @throws FileNotFoundException <span class="en-US">If the required file cannot be opened</span>
	 *                               <span class="zh-CN">无法打开所需文件时抛出</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static SplitOutputStream newInstance(final String savePath) throws FileNotFoundException, ZipException {
		return new SplitOutputStream(savePath, Globals.DEFAULT_VALUE_LONG);
	}

	/**
	 * <h3 class="en-US">Create an initialized SplitOutputStream</h3>
	 *
	 * <h3 class="zh-CN">创建已初始化的 SplitOutputStream 实例</h3>
	 *
	 * @param savePath <span class="en-US">Save path</span>
	 *                 <span class="zh-CN">输出文件路径</span>
	 * @param splitLength <span class="en-US">Maximum volume length in bytes</span>
	 *                    <span class="zh-CN">分卷长度（字节）</span>
	 * @return <span class="en-US">Initialized SplitOutputStream instance</span>
	 *         <span class="zh-CN">已初始化的 SplitOutputStream 实例</span>
	 * @throws FileNotFoundException <span class="en-US">If the required file cannot be opened</span>
	 *                               <span class="zh-CN">无法打开所需文件时抛出</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static SplitOutputStream newInstance(final String savePath, final long splitLength)
			throws FileNotFoundException, ZipException {
		if (splitLength >= 0 && splitLength < ZipGlobals.MIN_SPLIT_LENGTH) {
			throw new ZipException(0x0000001B0057L, ZipGlobals.MIN_SPLIT_LENGTH);
		}
		return new SplitOutputStream(savePath, splitLength);
	}

	@Override
	public void write(final int b) throws IOException {
		this.oneByteBuffer[0] = (byte) b;
		this.write(this.oneByteBuffer, 0, 1);
	}

	@Override
	public void write(@Nonnull final byte[] b) throws IOException {
		this.write(b, 0, b.length);
	}

	@Override
	public void close() throws IOException {
		this.dataOutput.close();
		super.close();
	}

	@Override
	public void write(@Nonnull final byte[] b, final int off, final int len) throws IOException {
		Objects.checkFromIndexSize(off, len, b.length);
		if (len < 0) {
			return;
		}

		if (this.splitLength == Globals.DEFAULT_VALUE_LONG) {
			this.dataOutput.write(b, off, len);
			this.bytesWrittenForThisPart += len;
			return;
		}

		int offset = off, remaining = len;
		boolean headerData = this.isHeaderData(b, off, len);

		while (remaining > 0) {
			long available = this.splitLength - this.bytesWrittenForThisPart;
			if (available == 0L) {
				this.startNextSplitFile();
				available = this.splitLength;
			}

			if (headerData && remaining > available) {
				if (remaining > this.splitLength) {
					throw new ArchiveException(0x0000001A0369L);
				}
				this.startNextSplitFile();
				continue;
			}

			int writeLength = (int) Math.min(remaining, available);
			this.dataOutput.write(b, offset, writeLength);
			this.bytesWrittenForThisPart += writeLength;
			offset += writeLength;
			remaining -= writeLength;
			headerData = Boolean.FALSE;
		}
	}

	/**
	 * Check buffer size and start next split file boolean.
	 *
	 * @param bufferSize the buffer size
	 * @throws ZipException the zip exception
	 */
	public void checkBufferSizeAndStartNextSplitFile(final int bufferSize) throws ZipException {
		if (bufferSize < 0) {
			throw new ZipException(0x0000001B0056L);
		}

		if (!this.isBufferSizeFitForCurrentSplitFile(bufferSize)) {
			try {
				this.startNextSplitFile();
				this.bytesWrittenForThisPart = 0;
			} catch (IOException e) {
				throw new ZipException(0x0000001B0058L, e);
			}
		}
	}

	/**
	 * <h3 class="en-US">Check whether the current volume has room for the buffer</h3>
	 *
	 * <h3 class="zh-CN">判断当前分卷能否容纳缓冲区数据</h3>
	 *
	 * @param bufferSize <span class="en-US">Buffer size</span>
	 *                   <span class="zh-CN">待写入缓冲区的字节数</span>
	 * @return <span class="en-US">Whether the bytes fit on the current volume</span>
	 *         <span class="zh-CN">当前分卷能否容纳指定字节数</span>
	 * @throws ZipException <span class="en-US">If the requested buffer size is negative</span>
	 *                      <span class="zh-CN">请求的缓冲区大小为负数时抛出</span>
	 */
	private boolean isBufferSizeFitForCurrentSplitFile(final int bufferSize) throws ZipException {
		if (bufferSize < 0) {
			throw new ZipException(0x0000001B0056L);
		}

		if (this.splitLength >= ZipGlobals.MIN_SPLIT_LENGTH) {
			return (this.bytesWrittenForThisPart + bufferSize <= this.splitLength);
		} else {
			return Boolean.TRUE;
		}
	}

	/**
	 * Seek.
	 *
	 * @param pos the pos
	 * @throws IOException the io exception
	 */
	public void seek(final long pos) throws IOException {
		this.dataOutput.seek(pos);
	}

	/**
	 * Gets the file pointer.
	 *
	 * @return the file pointer
	 * @throws IOException the io exception
	 */
	public long getFilePointer() throws IOException {
		return this.dataOutput.getFilePointer();
	}

	@Override
	public void flush() {
	}

	/**
	 * Is split zip file boolean.
	 *
	 * @return the boolean
	 */
	public boolean isSplitZipFile() {
		return this.splitLength != Globals.DEFAULT_VALUE_LONG;
	}

	/**
	 * Gets split length.
	 *
	 * @return the splitLength
	 */
	public long getSplitLength() {
		return splitLength;
	}

	/**
	 * Gets current split file index.
	 *
	 * @return the currentSplitFileIndex
	 */
	public int getCurrentSplitFileIndex() {
		return currentSplitFileIndex;
	}

	/**
	 * <h3 class="en-US">Switch output to the next ZIP volume</h3>
	 *
	 * <h3 class="zh-CN">将输出切换到下一个 ZIP 分卷</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void startNextSplitFile() throws IOException {
		String splitFile = splitPath();

		this.dataOutput.close();

		if (FileUtils.isExists(splitFile)) {
			throw new ArchiveException(0x0000001A0376L, splitFile);
		}

		if (!FileUtils.moveFile(this.currentFullPath, splitFile)) {
			throw new ArchiveException(0x0000001A0211L);
		}

		this.dataOutput = new StandardFile(this.currentFullPath, Boolean.TRUE);
		this.currentSplitFileIndex++;
		this.bytesWrittenForThisPart = 0L;
	}

	/**
	 * <h3 class="en-US">Resolve the split-volume path</h3>
	 *
	 * <h3 class="zh-CN">解析分卷路径</h3>
	 *
	 * @return <span class="en-US">Path of the split volume</span>
	 *         <span class="zh-CN">分卷路径</span>
	 */
	private String splitPath() {
		String folderPath;

//		if (this.filePath.startsWith(EnhanceFileUtils.SAMBA_PROTOCOL)) {
//			folderPath = this.filePath + Globals.DEFAULT_URL_SEPARATOR;
//		} else {
			folderPath = this.filePath + Globals.DEFAULT_PAGE_SEPARATOR;
//		}

		if (this.currentSplitFileIndex < 9) {
			return folderPath + fileName + ".zip.0" + (this.currentSplitFileIndex + 1);
		} else {
			return folderPath + fileName + ".zip." + (this.currentSplitFileIndex + 1);
		}
	}

	/**
	 * <h3 class="en-US">Identify a ZIP header by its signature</h3>
	 *
	 * <h3 class="zh-CN">根据签名识别 ZIP 头部</h3>
	 *
	 * @param buffer <span class="en-US">Buffer</span>
	 *               <span class="zh-CN">数据缓冲区</span>
	 * @param offset <span class="en-US">Offset</span>
	 *               <span class="zh-CN">缓冲区或数据的字节偏移量</span>
	 * @param length <span class="en-US">Length</span>
	 *               <span class="zh-CN">数据长度（字节）</span>
	 * @return <span class="en-US">Whether the data begins with a recognized header signature</span>
	 *         <span class="zh-CN">数据是否以可识别的头签名开头</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private boolean isHeaderData(final byte[] buffer, final int offset, final int length) throws IOException {
		if (buffer == null || length < Integer.BYTES) {
			return Boolean.FALSE;
		}
		try {
			long signature = RawUtils.readUnsignedInt(buffer, offset, ByteOrder.LITTLE_ENDIAN);

			for (long headerSignature : HEADER_SIGNATURES) {
				if (headerSignature != ZipGlobals.EXTSIG && headerSignature == signature) {
					return Boolean.TRUE;
				}
			}
			return Boolean.FALSE;
		} catch (DataInvalidException e) {
			throw ArchiveException.wrap(0x0000001A03A2L, e);
		}
	}
}
