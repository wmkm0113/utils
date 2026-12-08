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

package org.nervousync.archive.tar.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.commons.TarGlobals;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.io.ArchiveInputStream;
import org.nervousync.archive.io.bzip2.BZip2InputStream;
import org.nervousync.archive.io.xz.XZInputStream;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.tar.models.header.HeaderBlock;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.RawUtils;
import org.nervousync.utils.commons.StringUtils;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * <h2 class="en-US">Tar archive file input stream</h2>
 * <h2 class="zh-CN">Tar 归档文件输入流</h2>
 *
 * <p class="en-US">Reads logical TAR bytes across any configured volume and compression boundaries. Instances are not thread-safe.</p>
 * <p class="zh-CN">按配置处理卷边界和压缩格式，读取连续的逻辑 TAR 字节。实例不是线程安全的。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarSplitInputStream extends InputStream {

	/**
	 * <span class="en-US">Archive file path</span>
	 * <span class="zh-CN">归档文件地址</span>
	 */
	private final String archivePath;
	/**
	 * <span class="en-US">Underlying TAR input stream</span>
	 * <span class="zh-CN">底层 TAR 输入流</span>
	 */
	@Nonnull
	private final InputStream inputStream;
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed = false;

	/**
	 * <h3 class="en-US">Open a logical TAR stream, discovering the volume set when configured.</h3>
	 * <h3 class="zh-CN">打开逻辑 TAR 流，启用分卷配置时自动发现各卷。</h3>
	 *
	 * @param dataFile <span class="en-US">TAR source or an individual volume.</span>
	 *                 <span class="zh-CN">TAR 源文件或其中一个卷。</span>
	 * @param framing <span class="en-US">Archive or per-volume compression framing.</span>
	 *                <span class="zh-CN">归档或逐卷压缩格式。</span>
	 * @param options <span class="en-US">TAR volume layout and compression order.</span>
	 *                <span class="zh-CN">TAR 卷布局与压缩顺序。</span>
	 * @param charset <span class="en-US">Charset used for TAR names and continuation validation.</span>
	 *                <span class="zh-CN">用于 TAR 名称和续卷校验的字符集。</span>
	 * @throws IOException <span class="en-US">If discovery, opening the stream or initializing decompression fails.</span>
	 *                     <span class="zh-CN">发现卷、打开流或初始化解压失败时抛出。</span>
	 */
	public TarSplitInputStream(@Nonnull final DataFile dataFile, @Nonnull final CompressionFraming framing,
	                           @Nonnull final TarOptions options, final Charset charset) throws IOException {
		this(dataFile, framing, options, charset, TarAdaptor.volumePaths(dataFile, options));
	}

	/**
	 * <h3 class="en-US">Open a logical TAR stream using a previously ordered volume list.</h3>
	 * <h3 class="zh-CN">使用预先排序的卷列表打开逻辑 TAR 流。</h3>
	 *
	 * @param dataFile <span class="en-US">TAR source or an individual volume.</span>
	 *                 <span class="zh-CN">TAR 源文件或其中一个卷。</span>
	 * @param framing <span class="en-US">Archive or per-volume compression framing.</span>
	 *                <span class="zh-CN">归档或逐卷压缩格式。</span>
	 * @param options <span class="en-US">TAR volume layout and compression order.</span>
	 *                <span class="zh-CN">TAR 卷布局与压缩顺序。</span>
	 * @param charset <span class="en-US">Charset used for TAR names and continuation validation.</span>
	 *                <span class="zh-CN">用于 TAR 名称和续卷校验的字符集。</span>
	 * @param splitFiles <span class="en-US">Physical volumes in read order. Required for split input and ignored for single input.</span>
	 *                   <span class="zh-CN">按读取顺序排列的物理卷。分卷时必须非空，单卷时忽略。</span>
	 * @throws IOException <span class="en-US">If the source, first volume or decompression stream cannot be opened.</span>
	 *                     <span class="zh-CN">源文件、首卷或解压流无法打开时抛出。</span>
	 */
	public TarSplitInputStream(@Nonnull final DataFile dataFile, @Nonnull final CompressionFraming framing,
	                           @Nonnull final TarOptions options, final Charset charset,
	                           @Nonnull final List<String> splitFiles) throws IOException {
		this.archivePath = dataFile.filePath();
		InputStream inputStream;
		if (options.isSplitArchive()) {
			try {
				if (splitFiles.isEmpty()) {
					throw new ArchiveException(0x0000001A0007L);
				}
				if (options.isSplitFirst()) {
					this.inputStream = new VolumeInputStream(splitFiles, framing, options.getSplitType(), charset);
					return;
				} else {
					inputStream = new VolumeInputStream(splitFiles, CompressionFraming.RAW, options.getSplitType(), charset);
				}
			} catch (Exception e) {
				if (e instanceof ArchiveException) {
					throw (ArchiveException) e;
				}
				throw new ArchiveException(0x0000001A0007L, e);
			}
		} else {
			inputStream = FileUtils.loadFile(dataFile.filePath());
		}
		try {
			switch (framing) {
				case RAW:
					this.inputStream = inputStream;
					break;
				case BZIP2_STREAM:
					this.inputStream = new BZip2InputStream(inputStream);
					break;
				case GZIP:
					this.inputStream = new GZIPInputStream(inputStream);
					break;
				case XZ:
					this.inputStream = new XZInputStream(inputStream);
					break;
				default:
					throw new ArchiveException(0x0000001A0007L);
			}
		} catch (IOException | RuntimeException e) {
			try {
				inputStream.close();
			} catch (IOException | RuntimeException ex) {
				if (ex != e) {
					e.addSuppressed(ex);
				}
			}
			throw e;
		}
	}

	/**
	 * <h3 class="en-US">Wrap an existing logical TAR stream and close it when this wrapper closes.</h3>
	 * <h3 class="zh-CN">包装已有的逻辑 TAR 输入流，关闭包装流时一并关闭底层流。</h3>
	 *
	 * @param archivePath <span class="en-US">Source path reported by archivePath().</span>
	 *                    <span class="zh-CN">archivePath() 返回的源路径。</span>
	 * @param inputStream <span class="en-US">Positioned source stream to read directly.</span>
	 *                    <span class="zh-CN">可直接读取的已定位输入流。</span>
	 */
	public TarSplitInputStream(@Nonnull final String archivePath, @Nonnull final InputStream inputStream) {
		this.archivePath = archivePath;
		this.inputStream = inputStream;
	}

	/**
	 * <h3 class="en-US">Get the archive path supplied at construction.</h3>
	 * <h3 class="zh-CN">获取构造时传入的归档路径。</h3>
	 *
	 * @return <span class="en-US">Source TAR path or the supplied volume path.</span>
	 *         <span class="zh-CN">TAR 源路径或传入的卷路径。</span>
	 */
	public String archivePath() {
		return this.archivePath;
	}

	/** {@inheritDoc} */
	@Override
	public int read() throws IOException {
		this.ensureOpen();
		byte[] singleByte = new byte[1];
		int readLength = this.read(singleByte, 0, 1);
		return readLength < 0 ? -1 : singleByte[0] & 0xFF;
	}

	/** {@inheritDoc} */
	@Override
	public int read(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
		return this.inputStream.read(buffer, offset, length);
	}

	/** {@inheritDoc} */
	@Override
	public void close() throws IOException {
		if (this.closed) {
			return;
		}
		this.closed = true;
		this.inputStream.close();
	}

	/**
	 * <h3 class="en-US">Confirm that the current stream is open</h3>
	 * <h3 class="zh-CN">确认当前流处于打开状态</h3>
	 *
	 * @throws IOException <span class="en-US">If the current stream is closed</span>
	 *                     <span class="zh-CN">当前流已被关闭</span>
	 */
	private void ensureOpen() throws IOException {
		if (this.closed) {
			throw new IOException("Stream closed");
		}
	}

	/**
	 * <h2 class="en-US">Tar split file input stream</h2>
	 * <h2 class="zh-CN">Tar 分卷文件输入流</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	static final class VolumeInputStream extends ArchiveInputStream {

		/**
		 * <span class="en-US">Compression framing</span>
		 * <span class="zh-CN">压缩架构</span>
		 */
		private final CompressionFraming framing;
		/**
		 * <span class="en-US">Archive split files path list</span>
		 * <span class="zh-CN">归档分卷文件列表</span>
		 */
		private final List<String> splitFiles;
		/**
		 * <span class="en-US">Split type</span>
		 * <span class="zh-CN">分卷类型</span>
		 */
		private final TarOptions.SplitType splitType;
		/**
		 * <span class="en-US">Split archive cursor</span>
		 * <span class="zh-CN">分卷归档游标</span>
		 */
		private final Cursor cursor;
		/**
		 * <span class="en-US">Failure information</span>
		 * <span class="zh-CN">异常信息</span>
		 */
		private IOException failure;
		/**
		 * <span class="en-US">Read buffer</span>
		 * <span class="zh-CN">读取缓冲区</span>
		 */
		private final byte[] readBuffer = new byte[TarGlobals.LENGTH];
		/**
		 * <span class="en-US">Buffer position value</span>
		 * <span class="zh-CN">缓冲区坐标值</span>
		 */
		private int bufferPos = Globals.DEFAULT_VALUE_INT;
		/**
		 * <span class="en-US">Current split volume number</span>
		 * <span class="zh-CN">当前分卷编号</span>
		 */
		private int volumeNumber;
		/**
		 * <span class="en-US">Current split volume input stream</span>
		 * <span class="zh-CN">当前分卷输入流</span>
		 */
		private InputStream inputStream;
		/**
		 * <span class="en-US">Initial volume header pending flag</span>
		 * <span class="zh-CN">首卷头等待处理标记</span>
		 */
		private boolean initialVolumeHeaderPending = true;
		/**
		 * <span class="en-US">Closed flag</span>
		 * <span class="zh-CN">关闭标记</span>
		 */
		private boolean closed = false;

		/**
		 * <h3 class="en-US">Open the first physical volume and initialize continuation tracking.</h3>
		 * <h3 class="zh-CN">打开首个物理卷并初始化续卷跟踪。</h3>
		 *
		 * @param splitFiles <span class="en-US">Physical volumes in read order.</span>
		 *                   <span class="zh-CN">按读取顺序排列的物理卷。</span>
		 * @param framing <span class="en-US">Compression of each physical volume.</span>
		 *                <span class="zh-CN">每个物理卷的压缩格式。</span>
		 * @param splitType <span class="en-US">Volume layout.</span>
		 *                  <span class="zh-CN">卷布局。</span>
		 * @param charset <span class="en-US">Charset for member names.</span>
		 *                <span class="zh-CN">条目名称字符集。</span>
		 * @throws IOException <span class="en-US">If the first volume cannot be opened or processed.</span>
		 *                     <span class="zh-CN">首卷无法打开或处理时抛出。</span>
		 */
		VolumeInputStream(final List<String> splitFiles, final CompressionFraming framing,
		                          final TarOptions.SplitType splitType, final Charset charset) throws IOException {
			this.framing = framing;
			this.splitFiles = List.copyOf(splitFiles);
			this.splitType = splitType;
			this.cursor = (splitType == TarOptions.SplitType.PAX || splitType == TarOptions.SplitType.GNU)
					? new Cursor(splitType, charset)
					: null;
			this.inputStream = this.openStream(0);
			this.volumeNumber = 1;
		}

		/** {@inheritDoc} */
		@Override
		protected int readData(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
			if (this.failure != null) {
				throw new IOException("TAR stream failed", this.failure);
			}

			try {
				if (this.initialVolumeHeaderPending) {
					this.processVolumeHeader();
					this.initialVolumeHeaderPending = false;
				}
				int readLength = 0;
				while (readLength < length) {
					if (this.bufferPos != Globals.DEFAULT_VALUE_INT && this.bufferPos < TarGlobals.LENGTH) {
						int copyLength = Math.min(length - readLength, TarGlobals.LENGTH - this.bufferPos);
						System.arraycopy(this.readBuffer, this.bufferPos, buffer, offset + readLength, copyLength);
						if (this.cursor != null) {
							this.cursor.accept(buffer, offset + readLength, copyLength);
						}
						this.bufferPos += copyLength;
						readLength += copyLength;
						if (this.bufferPos == TarGlobals.LENGTH) {
							this.bufferPos = Globals.DEFAULT_VALUE_INT;
						}
						continue;
					}
					int readLen = this.inputStream.read(buffer, offset + readLength, length - readLength);
					if (readLen == Globals.DEFAULT_VALUE_INT) {
						if (this.hasNext()) {
							this.nextFile();
							continue;
						} else {
							if (this.cursor != null) {
								this.cursor.checkEndOfInput();
							}
							break;
						}
					}
					if (this.cursor != null) {
						this.cursor.accept(buffer, offset + readLength, readLen);
					}
					readLength += readLen;
				}
				return (readLength == 0L) ? -1 : readLength;
			} catch (IOException e) {
				this.failure = e;
				throw e;
			}
		}

		/** {@inheritDoc} */
		@Override
		public void close() throws IOException {
			if (this.closed) {
				return;
			}

			this.closed = true;
			RawUtils.clear(this.readBuffer);
			this.bufferPos = Globals.DEFAULT_VALUE_INT;
			this.inputStream.close();
			this.inputStream = null;
			this.failure = null;
		}

		/**
		 * <h3 class="en-US">Confirm that the current stream is open</h3>
		 * <h3 class="zh-CN">确认当前流处于打开状态</h3>
		 *
		 * @throws IOException <span class="en-US">If the current stream is closed</span>
		 *                     <span class="zh-CN">当前流已被关闭</span>
		 */
		@Override
		protected void ensureOpen() throws IOException {
			if (this.closed) {
				throw new IOException("Stream closed");
			}
		}

		/**
		 * <h3 class="en-US">Check whether another archive split file is available</h3>
		 * <h3 class="zh-CN">检查是否还有可用的归档分卷文件</h3>
		 *
		 * @return <span class="en-US">Check result</span>
		 * <span class="zh-CN">检查结果</span>
		 */
		private boolean hasNext() {
			return this.volumeNumber < this.splitFiles.size();
		}

		/**
		 * <h3 class="en-US">Open the next archive split file</h3>
		 * <h3 class="zh-CN">打开下一个归档分卷文件</h3>
		 *
		 * @throws IOException <span class="en-US">If the next volume is unavailable or cannot be opened or processed</span>
		 *                     <span class="zh-CN">下一分卷不可用，或打开、处理下一分卷时出错</span>
		 */
		private void nextFile() throws IOException {
			if (this.hasNext()) {
				this.openFile(this.volumeNumber + 1);
			} else {
				throw new ArchiveException(0x0000001A000AL);
			}
		}

		/**
		 * <h3 class="en-US">Process GNU header block data</h3>
		 * <h3 class="zh-CN">处理 GNU 头块数据</h3>
		 *
		 * @throws IOException <span class="en-US">If GNU volume header data is truncated or invalid</span>
		 *                     <span class="zh-CN">GNU 分卷头数据截断或无效时</span>
		 */
		private void processGnuHeader() throws IOException {
			if (this.cursor.hasPendingRawData()) {
				return;
			}
			this.readSplitBlock();
			HeaderBlock block = new HeaderBlock(this.readBuffer);
			while (block.getKind() == HeaderBlock.Kind.VOLUME_LABEL) {
				this.readSplitBlock();
				block = new HeaderBlock(this.readBuffer);
			}
			if (block.getKind() == HeaderBlock.Kind.CONTINUATION) {
				this.cursor.validate(block);
				this.bufferPos = Globals.DEFAULT_VALUE_INT;
				RawUtils.clear(this.readBuffer);
			} else {
				this.cursor.requireNoOpenFile();
				this.bufferPos = 0;
			}
		}

		/**
		 * <h3 class="en-US">Process PAX header block data</h3>
		 * <h3 class="zh-CN">处理 PAX 头块数据</h3>
		 *
		 * @throws IOException <span class="en-US">If PAX volume header data is truncated, invalid, or unsupported</span>
		 *                     <span class="zh-CN">PAX 分卷头数据截断、无效或不受支持时</span>
		 */
		private void processPaxHeader() throws IOException {
			if (this.cursor.hasPendingRawData()) {
				return;
			}
			while (true) {
				this.readSplitBlock();
				HeaderBlock block = new HeaderBlock(this.readBuffer);
				if (block.getKind() != HeaderBlock.Kind.PAX_GLOBAL) {
					this.cursor.requireNoOpenFile();
					this.bufferPos = 0;
					return;
				}

				long size = block.getSize();

				byte[] body = this.readPaxBody(size);
				Map<String, String> records = TarAdaptor.parsePaxRecords(body, (int) size);
				String name = records.get("GNU.volume.filename");
				String offsetText = records.get("GNU.volume.offset");
				String sizeText = records.get("GNU.volume.size");

				if (name == null && offsetText == null && sizeText == null) {
					if (records.size() == 1 && records.containsKey("GNU.volume.label")) {
						continue;
					}
					this.cursor.requireNoOpenFile();
					this.inputStream = new SequenceInputStream(new ByteArrayInputStream(body), this.inputStream);
					this.bufferPos = 0;
					return;
				}
				if (name == null || name.isEmpty() || offsetText == null || sizeText == null) {
					throw new IOException("Incomplete GNU PAX continuation metadata");
				}
				if (records.keySet().stream().anyMatch(key -> !key.startsWith("GNU.volume."))) {
					throw new IOException("Mixed PAX global metadata on a continuation is not supported");
				}

				long entryOffset = TarAdaptor.parsePaxNumber(offsetText);
				long remaining = TarAdaptor.parsePaxNumber(sizeText);

				this.cursor.validate(name, entryOffset, remaining);

				this.readSplitBlock();
				HeaderBlock part = new HeaderBlock(this.readBuffer);
				String partSize = null;
				if (part.getKind() == HeaderBlock.Kind.PAX_LOCAL) {
					long localSize = part.getSize();
					Map<String, String> localMapping =
							TarAdaptor.parseEntryPaxRecords(this.readPaxBody(localSize), (int) localSize);
					partSize = localMapping.get("size");
					this.readSplitBlock();
					part = new HeaderBlock(this.readBuffer);
				}

				long effectiveSize = StringUtils.isEmpty(partSize)
						? part.getSize()
						: TarAdaptor.parsePaxNumber(partSize);
				if (part.getKind() != HeaderBlock.Kind.FILE || effectiveSize != remaining) {
					throw new IOException("Unexpected PAX continuation header for " + name + " at entry offset " + entryOffset);
				}
				this.bufferPos = Globals.DEFAULT_VALUE_INT;
				return;
			}
		}

		/**
		 * <h3 class="en-US">Read padded PAX body data across split volumes</h3>
		 * <h3 class="zh-CN">跨分卷读取补齐后的 PAX 正文数据</h3>
		 *
		 * @param size <span class="en-US">Data size</span>
		 *             <span class="zh-CN">数据大小</span>
		 * @return <span class="en-US">Read data bytes</span>
		 * <span class="zh-CN">读取的数据</span>
		 * @throws IOException <span class="en-US">If the PAX body size is invalid, truncated, or a volume cannot be opened</span>
		 *                     <span class="zh-CN">PAX 正文长度无效、数据截断或分卷无法打开时</span>
		 */
		@Nonnull
		private byte[] readPaxBody(final long size) throws IOException {
			if (size < 0 || size > TarGlobals.MAX_PAX_BODY) {
				throw new IOException("PAX metadata exceeds limit: " + size);
			}
			int paddedLength = (int) size + (int) ((TarGlobals.LENGTH - size % TarGlobals.LENGTH) % TarGlobals.LENGTH);
			byte[] body = new byte[paddedLength];
			int readLength = 0;
			while (readLength < paddedLength) {
				readLength += this.inputStream.readNBytes(body, readLength, paddedLength - readLength);
				if (readLength < paddedLength) {
					if (!this.hasNext()) {
						throw new EOFException("Truncated PAX metadata");
					}
					this.inputStream.close();
					this.inputStream = this.openStream(this.volumeNumber);
					this.volumeNumber++;
				}
			}
			return body;
		}

		/**
		 * <h3 class="en-US">Read one TAR block across split volumes</h3>
		 * <h3 class="zh-CN">跨分卷读取一个 TAR 数据块</h3>
		 *
		 * @throws IOException <span class="en-US">If the TAR block is truncated or a volume cannot be opened</span>
		 *                     <span class="zh-CN">TAR 数据块截断或分卷无法打开时</span>
		 */
		private void readSplitBlock() throws IOException {
			int readLength = 0;
			while (readLength < TarGlobals.LENGTH) {
				readLength += this.inputStream.readNBytes(this.readBuffer, readLength, TarGlobals.LENGTH - readLength);
				if (readLength < TarGlobals.LENGTH) {
					if (!this.hasNext()) {
						throw new ArchiveException(0x0000001A001DL);
					}
					this.inputStream.close();
					this.inputStream = this.openStream(this.volumeNumber);
					this.volumeNumber++;
				}
			}
		}

		/**
		 * <h3 class="en-US">Open an archive split file by volume number</h3>
		 * <h3 class="zh-CN">按分卷编号打开归档分卷文件</h3>
		 *
		 * @param volumeNumber <span class="en-US">One-based volume number</span>
		 *                     <span class="zh-CN">从一开始的分卷编号</span>
		 * @throws IOException <span class="en-US">If the volume number is invalid or the volume cannot be opened or processed</span>
		 *                     <span class="zh-CN">分卷编号无效，或分卷无法打开、处理时</span>
		 */
		private synchronized void openFile(final int volumeNumber) throws IOException {
			if (volumeNumber < 1 || volumeNumber > this.splitFiles.size()) {
				throw new ArchiveException(0x0000001A0005L);
			}
			if (this.volumeNumber == volumeNumber) {
				return;
			}
			this.inputStream.close();
			this.inputStream = this.openStream(volumeNumber - 1);
			this.volumeNumber = volumeNumber;
			this.processVolumeHeader();
		}

		/**
		 * <h3 class="en-US">Process volume header data</h3>
		 * <h3 class="zh-CN">处理分卷头数据</h3>
		 *
		 * @throws IOException <span class="en-US">If an error occurs while processing the volume header</span>
		 *                     <span class="zh-CN">处理分卷头数据时出错</span>
		 */
		private void processVolumeHeader() throws IOException {
			switch (this.splitType) {
				case GNU:
					this.processGnuHeader();
					break;
				case PAX:
					this.processPaxHeader();
					break;
				case STREAM:
				case NONE:
					break;
			}
		}

		/**
		 * <h3 class="en-US">Open input stream</h3>
		 * <h3 class="zh-CN">打开输入流</h3>
		 *
		 * @param index <span class="en-US">Zero-based split file index</span>
		 *              <span class="zh-CN">从零开始的分卷文件索引</span>
		 * @return <span class="en-US">Input stream</span>
		 * <span class="zh-CN">输入流</span>
		 * @throws IOException <span class="en-US">If the index is invalid or the input stream cannot be opened</span>
		 *                     <span class="zh-CN">索引无效或输入流无法打开时</span>
		 */
		private InputStream openStream(final int index) throws IOException {
			if (index < 0 || this.splitFiles.size() <= index) {
				throw new ArchiveException(0x0000001A0007L);
			}
			InputStream inputStream = FileUtils.loadFile(this.splitFiles.get(index));
			try {
				return switch (this.framing) {
					case GZIP -> new GZIPInputStream(inputStream);
					case BZIP2_STREAM -> new BZip2InputStream(inputStream);
					case XZ -> new XZInputStream(inputStream);
					case RAW -> inputStream;
					default -> throw new ArchiveException(0x0000001A0007L);
				};
			} catch (IOException | RuntimeException e) {
				try {
					inputStream.close();
				} catch (IOException | RuntimeException ex) {
					if (ex != e) {
						e.addSuppressed(ex);
					}
				}
				throw e;
			}
		}
	}

	/**
	 * <h2 class="en-US">Split archive cursor</h2>
	 * <h2 class="zh-CN">分卷归档游标</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	private static final class Cursor {

		/**
		 * <span class="en-US">Split type</span>
		 * <span class="zh-CN">分卷类型</span>
		 */
		private final TarOptions.SplitType splitType;
		/**
		 * <span class="en-US">Charset</span>
		 * <span class="zh-CN">字符集</span>
		 */
		private final Charset charset;
		/**
		 * <span class="en-US">Header block bytes</span>
		 * <span class="zh-CN">头块字节数组</span>
		 */
		private final byte[] header = new byte[TarGlobals.LENGTH];
		/**
		 * <span class="en-US">Global PAX record mapping</span>
		 * <span class="zh-CN">全局 PAX 记录映射</span>
		 */
		private final Map<String, String> globalMapping = new HashMap<>();
		/**
		 * <span class="en-US">Local PAX record mapping</span>
		 * <span class="zh-CN">本地 PAX 记录映射</span>
		 */
		private final Map<String, String> localMapping = new HashMap<>();
		/**
		 * <span class="en-US">Header used length</span>
		 * <span class="zh-CN">已使用数据长度</span>
		 */
		private int headerUsed;
		/**
		 * <span class="en-US">Padding length</span>
		 * <span class="zh-CN">填充长度</span>
		 */
		private int padding;
		/**
		 * <span class="en-US">Header block data</span>
		 * <span class="zh-CN">头数据块</span>
		 */
		private HeaderBlock member;
		/**
		 * <span class="en-US">Current member data size</span>
		 * <span class="zh-CN">当前成员数据长度</span>
		 */
		private long total;
		/**
		 * <span class="en-US">Remaining current member data length</span>
		 * <span class="zh-CN">当前成员剩余数据长度</span>
		 */
		private long remaining;
		/**
		 * <span class="en-US">PAX metadata bytes</span>
		 * <span class="zh-CN">PAX 元数据字节数组</span>
		 */
		private byte[] metadata;
		/**
		 * <span class="en-US">Effective PAX entry path</span>
		 * <span class="zh-CN">PAX 有效条目路径</span>
		 */
		private String path;
		/**
		 * <span class="en-US">Pending name data bytes</span>
		 * <span class="zh-CN">待处理名称数据</span>
		 */
		private byte[] pendingName;
		/**
		 * <span class="en-US">Last non-zero byte of the pending GNU long name</span>
		 * <span class="zh-CN">待处理 GNU 长名称的最后一个非零字节</span>
		 */
		private int pendingNameLast = -1;
		/**
		 * <span class="en-US">Effective GNU entry name bytes</span>
		 * <span class="zh-CN">GNU 有效条目名称字节数组</span>
		 */
		private byte[] gnuName;
		/**
		 * <span class="en-US">Whether the pending GNU long name denotes a directory</span>
		 * <span class="zh-CN">待处理 GNU 长名称是否表示目录</span>
		 */
		private Boolean gnuDirectory;

		/**
		 * <h3 class="en-US">Constructor method for the split archive cursor</h3>
		 * <h3 class="zh-CN">分卷归档游标的构造方法</h3>
		 *
		 * @param splitType <span class="en-US">Split type</span>
		 *                  <span class="zh-CN">分卷类型</span>
		 * @param charset   <span class="en-US">Charset</span>
		 *                  <span class="zh-CN">字符集</span>
		 */
		Cursor(final TarOptions.SplitType splitType, final Charset charset) {
			this.splitType = splitType;
			this.charset = charset;
		}

		/**
		 * <h3 class="en-US">Check whether file data remains</h3>
		 * <h3 class="zh-CN">检查是否仍有文件数据</h3>
		 *
		 * @return <span class="en-US">Check result</span>
		 * <span class="zh-CN">检查结果</span>
		 */
		private boolean hasOpenFileData() {
			return this.remaining > 0
					&& (this.member.getKind() == HeaderBlock.Kind.FILE
					|| this.member.getKind() == HeaderBlock.Kind.CONTIGUOUS_FILE);
		}

		/**
		 * <h3 class="en-US">Check whether raw member data remains before the next volume header</h3>
		 * <h3 class="zh-CN">检查下一个分卷头前是否仍有成员原始数据</h3>
		 *
		 * @return <span class="en-US">Check result</span>
		 * <span class="zh-CN">检查结果</span>
		 */
		private boolean hasPendingRawData() {
			return (this.remaining > 0 && !this.hasOpenFileData()) || (this.remaining == 0 && this.padding > 0);
		}

		/**
		 * <h3 class="en-US">Ensure that no file continuation is pending</h3>
		 * <h3 class="zh-CN">确认没有等待处理的文件续卷</h3>
		 *
		 * @throws IOException <span class="en-US">If a required continuation header is missing</span>
		 *                     <span class="zh-CN">缺失必须的续卷头时</span>
		 */
		private void requireNoOpenFile() throws IOException {
			if (this.hasOpenFileData()) {
				throw new IOException("Missing " + this.splitType + " continuation header");
			}
		}

		/**
		 * <h3 class="en-US">Validate a GNU continuation header</h3>
		 * <h3 class="zh-CN">验证 GNU 续卷头</h3>
		 *
		 * @param continuation <span class="en-US">Matched header block data</span>
		 *                     <span class="zh-CN">比对的头数据块</span>
		 * @throws IOException <span class="en-US">If the continuation does not match the pending file data</span>
		 *                     <span class="zh-CN">续卷头与待处理文件数据不匹配时</span>
		 */
		private void validate(final HeaderBlock continuation) throws IOException {
			if (!this.hasOpenFileData()
					|| continuation.getEntryOffset() != this.total - this.remaining
					|| continuation.getSize() != this.remaining
					|| !continuation.continuesName(this.gnuContinuationName())) {
				throw new IOException("Wrong GNU continuation at entry offset " + continuation.getEntryOffset());
			}
		}

		/**
		 * <h3 class="en-US">Resolve the GNU continuation name</h3>
		 * <h3 class="zh-CN">解析 GNU 续卷名称</h3>
		 *
		 * @return <span class="en-US">GNU continuation name bytes</span>
		 * <span class="zh-CN">GNU 续卷名称字节数组</span>
		 * @throws IOException <span class="en-US">If the effective PAX path cannot be encoded</span>
		 *                     <span class="zh-CN">PAX 有效路径无法编码时</span>
		 */
		private byte[] gnuContinuationName() throws IOException {
			if (this.path == null) {
				return this.gnuName;
			}
			return this.encodeName(this.path);
		}

		/**
		 * <h3 class="en-US">Encode name</h3>
		 * <h3 class="zh-CN">编码名称</h3>
		 *
		 * @param name <span class="en-US">Name string</span>
		 *             <span class="zh-CN">名称字符串</span>
		 * @return <span class="en-US">Encoded name data bytes</span>
		 * <span class="zh-CN">编码后的名称数据</span>
		 * @throws IOException <span class="en-US">If the name cannot be encoded with the configured charset</span>
		 *                     <span class="zh-CN">名称无法使用配置的字符集编码时</span>
		 */
		@Nonnull
		private byte[] encodeName(final String name) throws IOException {
			ByteBuffer encoded = this.charset.newEncoder().encode(CharBuffer.wrap(name));
			byte[] nameBytes = new byte[encoded.remaining()];
			encoded.get(nameBytes);
			return nameBytes;
		}

		/**
		 * <h3 class="en-US">Validate PAX continuation metadata</h3>
		 * <h3 class="zh-CN">验证 PAX 续卷元数据</h3>
		 *
		 * @param name   <span class="en-US">Name</span>
		 *               <span class="zh-CN">名称</span>
		 * @param offset <span class="en-US">Offset value</span>
		 *               <span class="zh-CN">偏移值</span>
		 * @param size   <span class="en-US">Data size</span>
		 *               <span class="zh-CN">数据大小</span>
		 * @throws IOException <span class="en-US">If the continuation metadata does not match the pending file data</span>
		 *                     <span class="zh-CN">续卷元数据与待处理文件数据不匹配时</span>
		 */
		private void validate(final String name, final long offset, final long size) throws IOException {
			if (!this.hasOpenFileData()) {
				throw new IOException("Wrong PAX continuation: " + name + " at " + offset);
			}
			String effectiveName;
			if (this.path != null) {
				effectiveName = this.path;
			} else if (this.gnuName != null) {
				effectiveName = this.charset.newDecoder().decode(ByteBuffer.wrap(this.gnuName)).toString();
			} else {
				effectiveName = this.member.path(this.charset);
			}
			if (size != this.remaining || offset != this.total - this.remaining || !name.equals(effectiveName)) {
				throw new IOException("Wrong PAX continuation: " + name + " at " + offset);
			}
		}

		/**
		 * <h3 class="en-US">Accept logical TAR data</h3>
		 * <h3 class="zh-CN">接收逻辑 TAR 数据</h3>
		 *
		 * @param dataBytes <span class="en-US">Data bytes</span>
		 *                  <span class="zh-CN">字节数组</span>
		 * @param offset    <span class="en-US">Offset value</span>
		 *                  <span class="zh-CN">偏移值</span>
		 * @param length    <span class="en-US">Data size</span>
		 *                  <span class="zh-CN">数据大小</span>
		 * @throws IOException <span class="en-US">If a TAR header or metadata record is invalid</span>
		 *                     <span class="zh-CN">TAR 头或元数据记录无效时</span>
		 */
		private void accept(final byte[] dataBytes, final int offset, final int length) throws IOException {
			int start = offset, count = length;
			while (count > 0) {
				int consumed;
				if (this.remaining > 0) {
					consumed = (int) Math.min(count, this.remaining);
					if (this.pendingName != null && this.member.getKind() == HeaderBlock.Kind.LONG_NAME) {
						long written = this.total - this.remaining;
						if (written < this.pendingName.length) {
							int position = (int) written;
							System.arraycopy(dataBytes, start, this.pendingName, position,
									Math.min(consumed, this.pendingName.length - position));
						}
						for (int i = 0; i < consumed; i++) {
							if (dataBytes[start + i] != 0) {
								this.pendingNameLast = dataBytes[start + i];
							}
						}
					}
					if (this.metadata != null) {
						System.arraycopy(dataBytes, start, this.metadata, (int) (this.total - this.remaining), consumed);
					}
					this.remaining -= consumed;
					if (this.remaining == 0 && this.metadata != null) {
						this.finishMetadata();
					}
				} else if (this.padding != 0) {
					consumed = Math.min(count, this.padding);
					this.padding -= consumed;
				} else {
					consumed = Math.min(count, this.header.length - this.headerUsed);
					System.arraycopy(dataBytes, start, this.header, this.headerUsed, consumed);
					this.headerUsed += consumed;
					if (this.headerUsed == this.header.length) {
						this.startMember();
					}
				}
				start += consumed;
				count -= consumed;
			}
		}

		/**
		 * <h3 class="en-US">Start tracking a TAR member</h3>
		 * <h3 class="zh-CN">开始跟踪 TAR 成员</h3>
		 *
		 * @throws IOException <span class="en-US">If the member header, size, path, or metadata is invalid or unsupported</span>
		 *                     <span class="zh-CN">成员头、长度、路径或元数据无效或不受支持时</span>
		 */
		private void startMember() throws IOException {
			this.headerUsed = 0;
			this.member = new HeaderBlock(this.header);
			this.total = this.member.getSize();
			boolean hasPendingName = this.pendingName != null;
			switch (this.member.getKind()) {
				case CONTINUATION:
					throw new IOException("GNU continuation outside a volume switch");
				case GNU_SPARSE:
					throw new IOException("Old GNU sparse layout is not supported");
				case LONG_NAME:
					if (this.total < 0 || this.total > TarGlobals.MAX_PAX_BODY) {
						throw new IOException("GNU long name exceeds limit: " + this.total);
					}
					this.pendingName = new byte[(int) this.total];
					this.pendingNameLast = Globals.DEFAULT_VALUE_INT;
					break;
				case VOLUME_LABEL:
				case LONG_LINK:
				case PAX_LOCAL:
				case PAX_GLOBAL:
					break;
				default:
					this.gnuName = (this.pendingName == null)
							? this.encodeName(this.member.path(this.charset))
							: this.pendingName;
					this.gnuDirectory = (this.pendingName == null) ? null : this.pendingNameLast == '/';
					if (this.pendingName != null) {
						int length = 0;
						while (length < this.gnuName.length && this.gnuName[length] != 0) {
							length++;
						}
						this.gnuName = Arrays.copyOf(this.gnuName, length);
					}
					this.pendingName = null;
					this.pendingNameLast = Globals.DEFAULT_VALUE_INT;
					break;
			}
			this.path = null;
			switch (this.member.getKind()) {
				case PAX_GLOBAL:
				case PAX_LOCAL:
					if (this.total < 0 || this.total > TarGlobals.MAX_PAX_BODY) {
						throw new IOException("PAX metadata exceeds limit: " + this.total);
					}
					this.metadata = new byte[(int) this.total];
					if (this.total == 0) {
						this.finishMetadata();
					}
					break;
				case LONG_NAME:
					this.localMapping.remove("path");
					break;
				case VOLUME_LABEL:
					this.total = 0L;
					break;
				case LONG_LINK:
				case ZERO_BLOCK:
					break;
				default:
					if (this.localMapping.containsKey("path")) {
						this.path = this.localMapping.get("path");
						if (StringUtils.isEmpty(this.path) && hasPendingName) {
							this.gnuName = this.encodeName(this.member.path(this.charset));
							this.gnuDirectory = null;
						}
					} else if (!hasPendingName) {
						this.path = this.globalMapping.get("path");
					}
					if (StringUtils.isEmpty(this.path)) {
						this.path = null;
					}
					String size = this.localMapping.getOrDefault("size", this.globalMapping.get("size"));
					if (StringUtils.notBlank(size)) {
						this.total = TarAdaptor.parsePaxNumber(size);
					}
					HeaderBlock.Kind kind = this.member.getKind();
					boolean trailingDirectory;
					if (this.path == null) {
						trailingDirectory = (this.gnuDirectory == null)
								? this.member.path(this.charset).endsWith("/")
								: this.gnuDirectory;
					} else {
						trailingDirectory = this.path.endsWith("/");
					}
					if (kind == HeaderBlock.Kind.DIRECTORY
							|| ((kind == HeaderBlock.Kind.FILE || kind == HeaderBlock.Kind.CONTIGUOUS_FILE) && trailingDirectory)) {
						this.total = 0L;
					}
					this.localMapping.clear();
					break;
			}
			this.remaining = this.total;
			this.padding = (int) ((TarGlobals.LENGTH - this.total % TarGlobals.LENGTH) % TarGlobals.LENGTH);
		}

		/**
		 * <h3 class="en-US">Apply PAX metadata</h3>
		 * <h3 class="zh-CN">应用 PAX 元数据</h3>
		 *
		 * @throws IOException <span class="en-US">If the PAX metadata records are invalid</span>
		 *                     <span class="zh-CN">PAX 元数据记录无效时</span>
		 */
		private void finishMetadata() throws IOException {
			Map<String, String> targetMapping =
					(this.member.getKind() == HeaderBlock.Kind.PAX_GLOBAL) ? this.globalMapping : this.localMapping;
			Map<String, String> records = TarAdaptor.parsePaxRecords(this.metadata, this.metadata.length);

			for (String key : new String[]{"path", "size"}) {
				if (records.containsKey(key)) {
					String value = records.get(key);
					if (targetMapping == this.globalMapping && StringUtils.isEmpty(value)) {
						targetMapping.remove(key);
					} else {
						targetMapping.put(key, value);
					}
				}
			}
			this.metadata = null;
		}

		/**
		 * <h3 class="en-US">Validate the end-of-input state</h3>
		 * <h3 class="zh-CN">验证输入结束状态</h3>
		 *
		 * @throws EOFException <span class="en-US">If member data, padding, or a header block is truncated</span>
		 *                      <span class="zh-CN">成员数据、填充或头块截断时</span>
		 */
		private void checkEndOfInput() throws EOFException {
			if (this.remaining > 0) {
				throw new EOFException("Missing final " + this.splitType + " volume or member data");
			}
			if (this.padding > 0) {
				throw new EOFException("Truncated " + this.splitType + " member padding");
			}
			if (this.headerUsed > 0) {
				throw new EOFException("Truncated " + this.splitType + " header block");
			}
		}
	}
}
