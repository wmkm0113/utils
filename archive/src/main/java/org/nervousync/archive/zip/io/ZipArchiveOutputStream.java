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

package org.nervousync.archive.zip.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.commons.ZipGlobals;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.zip.ZipAdaptor;
import org.nervousync.archive.zip.ZipOptions;
import org.nervousync.archive.zip.models.central.EndCentralDirectoryRecord;
import org.nervousync.archive.zip.models.header.GeneralFileHeader;
import org.nervousync.commons.Globals;
import org.nervousync.enumerations.archive.OpenMode;
import org.nervousync.utils.commons.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.*;

/**
 * <h2 class="en-US">Zip archive file output stream</h2>
 * <h2 class="zh-CN">Zip 归档文件输出流</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class ZipArchiveOutputStream extends OutputStream {

	/**
	 * <span class="en-US">One byte buffer</span>
	 * <span class="zh-CN">单字节缓冲区</span>
	 */
	private final byte[] oneByte = new byte[1];
	/**
	 * <span class="en-US">Archive file path</span>
	 * <span class="zh-CN">归档文件地址</span>
	 */
	private final String archivePath;
	/**
	 * <span class="en-US">Archive file template path</span>
	 * <span class="zh-CN">归档文件模板地址</span>
	 */
	private final String templatePath;
	/**
	 * <span class="en-US">Split limit size</span>
	 * <span class="zh-CN">分卷大小</span>
	 */
	private final ZipOptions zipOptions;
	/**
	 * <span class="en-US">Split count of archive</span>
	 * <span class="zh-CN">分卷计数</span>
	 */
	private long splitCount = 1L;
	/**
	 * <span class="en-US">Current index value</span>
	 * <span class="zh-CN">当前索引值</span>
	 */
	private long diskNumber = 0L;
	/**
	 * <span class="en-US">Current disk entries count</span>
	 * <span class="zh-CN">当前分卷条目计数</span>
	 */
	private long diskEntries = 0L;
	/**
	 * <span class="en-US">Total size</span>
	 * <span class="zh-CN">总文件长度</span>
	 */
	private long totalSize = 0L;
	/**
	 * <span class="en-US">Processing central directory flag</span>
	 * <span class="zh-CN">处理中央目录标记</span>
	 */
	private boolean processingCentralDirectory = false;
	/**
	 * <span class="en-US">Disk number of central directory start</span>
	 * <span class="zh-CN">中央目录起始磁盘编号</span>
	 */
	private long centralDirectoryStartDisk = Globals.DEFAULT_VALUE_LONG;
	/**
	 * <span class="en-US">Offset of central directory start</span>
	 * <span class="zh-CN">中央目录起始偏移值</span>
	 */
	private long centralDirectoryOffset = Globals.DEFAULT_VALUE_LONG;
	/**
	 * <span class="en-US">Current standard file instance object</span>
	 * <span class="zh-CN">当前文件实例对象</span>
	 */
	private DataFile dataFile = null;
	/**
	 * <span class="en-US">Caller-owned destination for single-volume stream output.</span>
	 * <span class="zh-CN">单卷流输出时由调用方持有的目标流。</span>
	 */
	private final OutputStream destination;
	/**
	 * <span class="en-US">Options for writing a complete archive. Raw record output leaves this unset.</span>
	 * <span class="zh-CN">写出完整归档时使用的配置。直接输出记录时此字段为空。</span>
	 */
	private ArchiveOptions archiveOptions;
	/**
	 * <span class="en-US">Entry headers</span>
	 * <span class="zh-CN">条目文件头集合</span>
	 */
	private final Queue<GeneralFileHeader> entryHeaders = new ArrayDeque<>();
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed = false;
	/**
	 * <span class="en-US">Finished flag</span>
	 * <span class="zh-CN">完成标记</span>
	 */
	private boolean finished = false;

	/**
	 * <h3 class="en-US">Constructor method for the zip archive file output stream</h3>
	 * <h3 class="zh-CN">Zip 归档文件输出流的构造方法</h3>
	 *
	 * @param tempDirectory <span class="en-US">Output temporary directory</span>
	 *                      <span class="zh-CN">输出临时目录</span>
	 * @param dataFile      <span class="en-US">Data file</span>
	 *                      <span class="zh-CN">数据文件</span>
	 * @param zipOptions    <span class="en-US">Zip options</span>
	 *                      <span class="zh-CN">Zip 选项</span>
	 */
	public ZipArchiveOutputStream(@Nonnull final Path tempDirectory, final DataFile dataFile,
	                              @Nonnull final ZipOptions zipOptions) throws IOException {
		if (zipOptions.isSplitArchive() && zipOptions.getSplitType() == ZipOptions.SplitType.DETECT) {
			throw new ArchiveException(0x0000001A0041L);
		}
		this.destination = null;
		this.archivePath = numberedEditTarget(dataFile, zipOptions);
		this.zipOptions = zipOptions;
		String fileName = StringUtils.getFilename(this.archivePath);
		if (this.zipOptions.isSplitArchive()) {
			long splitLength = this.zipOptions.getSplitLength();
			if (splitLength <= 0L) {
				throw new IllegalArgumentException("Split length must be positive");
			}

			if (this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE
					&& (splitLength < 0x10000L || splitLength > ZipGlobals.ZIP_64_LIMIT)) {
				throw new IllegalArgumentException("Native ZIP split length must be between 65536 and 0xFFFFFFFF");
			}
			if (this.zipOptions.getSplitType() == ZipOptions.SplitType.NUMBERED) {
				this.templatePath =
						tempDirectory.toAbsolutePath().normalize() + Globals.DEFAULT_PAGE_SEPARATOR + fileName + ".";
			} else {
				this.templatePath =
						tempDirectory.toAbsolutePath().normalize() + Globals.DEFAULT_PAGE_SEPARATOR
								+ fileName.substring(0, fileName.lastIndexOf('.')) + ".z";
			}
		} else {
			this.templatePath = tempDirectory.toAbsolutePath().normalize() + Globals.DEFAULT_PAGE_SEPARATOR + fileName;
		}
		this.dataFile = dataFile.newFile(this.currentPath());
		if (this.zipOptions.isSplitArchive() && this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE) {
			//  Write temporary header id
			this.dataFile.write(ByteBuffer.allocate(Integer.BYTES)
					.order(ByteOrder.LITTLE_ENDIAN)
					.putInt((int) ZipGlobals.TEMP_SPLIT_SIGNATURE)
					.array());
			this.totalSize += Integer.BYTES;
		}
	}

	/**
	 * <h3 class="en-US">Write a single ZIP volume to a caller-owned stream.</h3>
	 * <h3 class="zh-CN">向调用方持有的输出流写入单卷 ZIP 数据。</h3>
	 *
	 * @param destination <span class="en-US">Destination flushed when the writer closes.</span>
	 *                    <span class="zh-CN">写入器关闭时刷新的目标输出流。</span>
	 * @param zipOptions  <span class="en-US">Options for a single volume.</span>
	 *                    <span class="zh-CN">单卷写入配置。</span>
	 * @throws IOException <span class="en-US">If split output is requested.</span>
	 *                     <span class="zh-CN">配置了分卷输出时抛出。</span>
	 */
	public ZipArchiveOutputStream(@Nonnull final OutputStream destination, @Nonnull final ZipOptions zipOptions)
			throws IOException {
		this.destination = Objects.requireNonNull(destination, "destination");
		this.zipOptions = Objects.requireNonNull(zipOptions, "zipOptions");
		if (zipOptions.isSplitArchive()) {
			throw new ArchiveException(0x0000001A0201L);
		}
		this.archivePath = Globals.DEFAULT_VALUE_STRING;
		this.templatePath = null;
	}

	/**
	 * <h3 class="en-US">Write a single ZIP volume to a caller-owned stream.</h3>
	 * <h3 class="zh-CN">向调用方持有的输出流写入单卷 ZIP 数据。</h3>
	 *
	 * @param destination    <span class="en-US">Destination flushed when the writer closes.</span>
	 *                       <span class="zh-CN">写入器关闭时刷新的目标输出流。</span>
	 * @param archiveOptions <span class="en-US">Archive charset and credentials.</span>
	 *                       <span class="zh-CN">归档字符集及凭据配置。</span>
	 * @param zipOptions     <span class="en-US">Options for a single volume.</span>
	 *                       <span class="zh-CN">单卷写入配置。</span>
	 * @throws IOException <span class="en-US">If split output is requested.</span>
	 *                     <span class="zh-CN">配置了分卷输出时抛出。</span>
	 */
	public ZipArchiveOutputStream(@Nonnull final OutputStream destination, @Nonnull final ArchiveOptions archiveOptions,
	                              @Nonnull final ZipOptions zipOptions) throws IOException {
		this(destination, zipOptions);
		this.archiveOptions = Objects.requireNonNull(archiveOptions, "archiveOptions");
	}

	/**
	 * <h3 class="en-US">Append a regular file to a single-volume ZIP.</h3>
	 * <h3 class="zh-CN">向单卷 ZIP 追加普通文件。</h3>
	 *
	 * @param entry File metadata. The size may be -1. 文件元数据，长度未知时可传 -1。
	 * @param input Caller-owned stream containing the entire file. 调用方持有的完整文件输入流。
	 * @throws IOException If encoding or writing fails, or this writer only accepts raw ZIP records.
	 *                     编码、写入失败或此写入器仅接收底层 ZIP 记录时抛出。
	 */
	public void writeEntry(@Nonnull final ArchiveEntry entry, @Nonnull final InputStream input) throws IOException {
		this.ensureOpen();
		if (this.archiveOptions == null) {
			throw new ArchiveException(0x0000001A0349L);
		}
		Objects.requireNonNull(entry, "entry");
		Objects.requireNonNull(input, "input");
		try {
			GeneralFileHeader header = ZipAdaptor.writeStreamEntry(this, entry, input,
					this.archiveOptions, this.zipOptions);
			this.entryHeaders.add(header);
		} catch (IOException | RuntimeException failure) {
			this.closed = true;
			throw ArchiveException.propagate(0x0000001A03ACL, failure);
		}
	}

	/**
	 * <h3 class="en-US">Begin processing central directory</h3>
	 * <h3 class="zh-CN">开始处理中央目录</h3>
	 */
	public void beginCentralDirectory() {
		if (this.processingCentralDirectory) {
			throw new IllegalStateException("Central directory already processing");
		}

		this.processingCentralDirectory = true;
		this.diskEntries = 0L;
		this.centralDirectoryStartDisk = Globals.DEFAULT_VALUE_LONG;
		this.centralDirectoryOffset = Globals.DEFAULT_VALUE_LONG;
	}

	/**
	 * <h3 class="en-US">End process central directory</h3>
	 * <h3 class="zh-CN">完成处理中央目录</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when read offset value</span>
	 *                     <span class="zh-CN">读取偏移值出错</span>
	 */
	public void endCentralDirectory() throws IOException {
		if (!this.processingCentralDirectory) {
			throw new IllegalStateException("Central directory not processed");
		}

		if (this.centralDirectoryStartDisk < 0L) {
			this.centralDirectoryStartDisk = this.diskNumber();
			this.centralDirectoryOffset = this.offset();
		}

		this.processingCentralDirectory = false;
	}

	/**
	 * <h3 class="en-US">Getter method for the disk number of central directory start</h3>
	 * <h3 class="zh-CN">中央目录起始磁盘编号的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Disk number of central directory start</span>
	 * <span class="zh-CN">中央目录起始磁盘编号</span>
	 */
	public long getCentralDirectoryStartDisk() {
		return this.centralDirectoryStartDisk;
	}

	/**
	 * <h3 class="en-US">Getter method for the offset of central directory start</h3>
	 * <h3 class="zh-CN">中央目录起始偏移值的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Offset of central directory start</span>
	 * <span class="zh-CN">中央目录起始偏移值</span>
	 */
	public long getCentralDirectoryOffset() {
		return this.centralDirectoryOffset;
	}

	/**
	 * <h3 class="en-US">Get the current file path</h3>
	 * <h3 class="zh-CN">获取当前文件地址</h3>
	 *
	 * @return <span class="en-US">Current ZIP file path, or an empty string for stream output.</span>
	 * <span class="zh-CN">当前 ZIP 文件路径，流输出时为空字符串。</span>
	 */
	private String currentPath() {
		String splitPath = this.templatePath;
		if (this.zipOptions.isSplitArchive()) {
			splitPath += this.numberSuffix(this.splitCount);
		}
		return splitPath;
	}

	/**
	 * <h3 class="en-US">Process split number</h3>
	 * <h3 class="zh-CN">处理分卷序号</h3>
	 *
	 * @param splitCount <span class="en-US">Split count of archive</span>
	 *                   <span class="zh-CN">分卷计数</span>
	 * @return <span class="en-US">Split number string</span>
	 * <span class="zh-CN">分卷序号</span>
	 */
	private String numberSuffix(final long splitCount) {
		if (!this.zipOptions.isSplitArchive()) {
			return Globals.DEFAULT_VALUE_STRING;
		}
		StringBuilder number = new StringBuilder(Long.toString(splitCount));
		int minLength = (this.zipOptions.getSplitType() == ZipOptions.SplitType.NUMBERED) ? 3 : 2;
		while (number.length() < minLength) {
			number.insert(0, "0");
		}
		return number.toString();
	}

	/**
	 * <h3 class="en-US">Get current archive file path</h3>
	 * <h3 class="zh-CN">获取当前归档文件路径</h3>
	 *
	 * @return <span class="en-US">Current zip file path</span>
	 * <span class="zh-CN">当前压缩文件路径</span>
	 */
	public String archivePath() {
		return this.archivePath;
	}

	@Override
	public void write(final int b) throws IOException {
		this.oneByte[0] = (byte) b;
		this.write(this.oneByte, 0, 1);
	}

	@Override
	public void write(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
		Objects.requireNonNull(buffer, "buffer");
		Objects.checkFromIndexSize(offset, length, buffer.length);
		this.ensureOpen();

		if (length == 0) {
			return;
		}

		if (this.zipOptions.isSplitArchive()) {
			final long splitLength = this.zipOptions.getSplitLength();
			int position = offset;
			int remaining = length;

			while (remaining > 0) {
				long available = splitLength - this.dataFile.getFilePointer();
				if (available < 0L) {
					throw new ArchiveException(0x0000001A001DL);
				}

				if (available == 0L) {
					this.nextSplitFile();
					continue;
				}

				int chunkLength = (int) Math.min(available, remaining);
				this.writeChunk(buffer, position, chunkLength);

				position += chunkLength;
				remaining -= chunkLength;
			}
		} else {
			this.writeChunk(buffer, offset, length);
		}
	}

	@Override
	public void flush() throws IOException {
		if (this.destination != null) {
			this.ensureOpen();
			try {
				this.destination.flush();
			} catch (IOException | RuntimeException failure) {
				this.closed = true;
				throw ArchiveException.propagate(0x0000001A03A9L, failure);
			}
		}
	}

	@Override
	public void close() throws IOException {
		if (this.closed) {
			return;
		}
		if (this.archiveOptions != null) {
			this.finish();
			return;
		}
		this.closeTarget();
	}

	/**
	 * <h3 class="en-US">Close target instance object</h3>
	 * <h3 class="zh-CN">关闭目标对象</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when close target instance object</span>
	 *                     <span class="zh-CN">关闭时出现异常</span>
	 */
	private void closeTarget() throws IOException {
		try {
			if (this.destination == null) {
				this.dataFile.close();
			} else {
				this.flush();
			}
		} catch (IOException e) {
			throw ArchiveException.propagate(0x0000001A03AAL, e);
		} finally {
			this.closed = true;
		}
	}

	/**
	 * <h3 class="en-US">Finish writing the ZIP output</h3>
	 * <h3 class="zh-CN">完成 ZIP 输出</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	public void finish() throws IOException {
		if (this.finished) {
			return;
		}

		this.ensureOpen();

		if (this.zipOptions.isSplitArchive()
				&& this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE
				&& this.splitCount > 1L) {
			try (DataFile dataFile = this.dataFile.newFile(this.templatePath + this.numberSuffix(1L))) {
				dataFile.seek(0L);
				dataFile.write(ByteBuffer.allocate(Integer.BYTES)
						.order(ByteOrder.LITTLE_ENDIAN)
						.putInt((int) ZipGlobals.NATIVE_SPLIT_SIGNATURE)
						.array());
			}
		}

		if (this.archiveOptions != null) {
			try {
				ZipAdaptor.writeCentralDirectory(this, this.entryHeaders, this.archiveOptions,
						this.zipOptions, new EndCentralDirectoryRecord());
			} catch (IOException | RuntimeException failure) {
				this.closed = true;
				throw ArchiveException.propagate(0x0000001A03A8L, failure);
			}
		}
		this.closeTarget();
		this.finished = true;
	}

	/**
	 * <h3 class="en-US">Publish files mapping table</h3>
	 * <h3 class="zh-CN">发布文件映射表</h3>
	 *
	 * @return <span class="en-US">Files to publish, empty for a caller-owned output stream.</span>
	 * <span class="zh-CN">待发布文件的映射表，流输出时为空。</span>
	 * @throws IOException <span class="en-US">Published</span>
	 *                     <span class="zh-CN">已经发布过</span>
	 */
	@Nonnull
	public Map<Path, Path> publishFiles() throws IOException {
		if (!this.finished) {
			throw new ArchiveException(0x0000001A0048L);
		}
		if (this.destination != null) {
			return Collections.emptyMap();
		}
		Path target = Path.of(this.archivePath).toAbsolutePath().normalize();
		Map<Path, Path> files = new LinkedHashMap<>();

		if (!this.zipOptions.isSplitArchive()) {
			files.put(Path.of(this.templatePath), target);
		} else {
			String name = target.getFileName().toString();
			String stem = name.substring(0, name.lastIndexOf('.'));
			for (long number = 1L; number <= this.splitCount; number++) {
				String numberSuffix = this.numberSuffix(number);
				Path temporary = Path.of(this.templatePath + numberSuffix);
				Path destination;
				if (this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE) {
					destination =
							(number == this.splitCount) ? target : target.resolveSibling(stem + ".z" + numberSuffix);
				} else {
					destination = target.resolveSibling(name + "." + numberSuffix);
				}
				files.put(temporary, destination);
			}
		}
		return Collections.unmodifiableMap(files);
	}

	/**
	 * <h3 class="en-US">Write general file header data bytes</h3>
	 * <h3 class="zh-CN">写入通用文件头信息</h3>
	 *
	 * @param headerBytes <span class="en-US">General file header data bytes</span>
	 *                    <span class="zh-CN">通用文件头数据</span>
	 * @throws IOException <span class="en-US">If an error occurs when write data</span>
	 *                     <span class="zh-CN">写入数据出错</span>
	 */
	public void writeHeader(final byte[] headerBytes) throws IOException {
		Objects.requireNonNull(headerBytes, "headerBytes");
		this.ensureFits(headerBytes.length);
		this.write(headerBytes, 0, headerBytes.length);
		if (this.processingCentralDirectory) {
			this.diskEntries++;
		}
	}

	/**
	 * <h3 class="en-US">Ensure available length</h3>
	 * <h3 class="zh-CN">确认剩余长度</h3>
	 *
	 * @param length <span class="en-US">Need available length</span>
	 *               <span class="zh-CN">需要的长度</span>
	 * @throws IOException <span class="en-US">If length invalid or an error occurs when switch split archive file</span>
	 *                     <span class="zh-CN">长度错误或切换分卷文件出错</span>
	 */
	public void ensureFits(final long length) throws IOException {
		this.ensureOpen();

		if (length < 0L) {
			throw new ArchiveException(0x0000001A0011L);
		}

		if (this.zipOptions.isSplitArchive() && this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE) {
			final long splitLength = this.zipOptions.getSplitLength();
			if (length > splitLength) {
				throw new ArchiveException(0x0000001A0047L);
			}

			long available = splitLength - this.dataFile.getFilePointer();
			if (available < 0L) {
				throw new ArchiveException(0x0000001A0047L);
			}

			if (available < length) {
				this.nextSplitFile();
			}
		}
	}

	/**
	 * <h3 class="en-US">Getter method for the total size</h3>
	 * <h3 class="zh-CN">总文件长度的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Total size</span>
	 * <span class="zh-CN">总文件长度</span>
	 */
	public long getTotalSize() {
		return this.totalSize;
	}

	/**
	 * <h3 class="en-US">Get the entry count for the current disk</h3>
	 * <h3 class="zh-CN">获取当前分卷的条目数</h3>
	 *
	 * @return <span class="en-US">Entry count on this disk</span>
	 *         <span class="zh-CN">当前分卷条目数</span>
	 */
	public long diskEntries() {
		return this.diskEntries;
	}

	/**
	 * <h3 class="en-US">Get the ZIP disk count</h3>
	 * <h3 class="zh-CN">获取 ZIP 分卷总数</h3>
	 *
	 * @return <span class="en-US">Number of logical ZIP disks</span>
	 *         <span class="zh-CN">ZIP 逻辑分卷数</span>
	 */
	public long diskCount() {
		return (this.zipOptions.isSplitArchive() && this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE)
				? this.splitCount
				: 1L;
	}

	/**
	 * <h3 class="en-US">Get the current ZIP disk number</h3>
	 * <h3 class="zh-CN">获取当前 ZIP 分卷编号</h3>
	 *
	 * @return <span class="en-US">Current disk number</span>
	 *         <span class="zh-CN">当前分卷编号</span>
	 */
	public long diskNumber() {
		return this.diskNumber;
	}

	/**
	 * <h3 class="en-US">Get the output offset used by ZIP headers</h3>
	 * <h3 class="zh-CN">获取 ZIP 头使用的输出偏移量</h3>
	 *
	 * @return <span class="en-US">Current output offset in bytes</span>
	 *         <span class="zh-CN">当前输出的字节偏移量</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	public long offset() throws IOException {
		if (this.destination != null
				|| (this.zipOptions.isSplitArchive() && this.zipOptions.getSplitType() == ZipOptions.SplitType.NUMBERED)) {
			return this.totalSize;
		}
		return this.dataFile.getFilePointer();
	}

	/**
	 * <h3 class="en-US">Resolve the target path for numbered-volume editing</h3>
	 * <h3 class="zh-CN">解析编号分卷编辑操作的目标路径</h3>
	 *
	 * @param dataFile <span class="en-US">Archive data file</span>
	 *                 <span class="zh-CN">归档数据文件</span>
	 * @param options <span class="en-US">Options controlling this operation</span>
	 *                <span class="zh-CN">操作使用的配置</span>
	 * @return <span class="en-US">Target archive path for numbered volumes</span>
	 *         <span class="zh-CN">编号分卷的归档目标路径</span>
	 */
	private static String numberedEditTarget(final DataFile dataFile, final ZipOptions options) {
		String path = dataFile.filePath();
		if (dataFile.openMode() == OpenMode.EDIT && options.isSplitArchive()
				&& options.getSplitType() == ZipOptions.SplitType.NUMBERED) {
			var volume = ZipSplitInputStream.NUMBER_PART_PATTERN.matcher(StringUtils.getFilename(path));
			if (volume.matches()) {
				return path.substring(0, path.length() - volume.group(2).length() - 1);
			}
		}
		return path;
	}

	/**
	 * <h3 class="en-US">Switch to the next split archive file</h3>
	 * <h3 class="zh-CN">切换到下一分卷文件</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when close current split archive file</span>
	 *                     <span class="zh-CN">关闭现有文件出错</span>
	 */
	private void nextSplitFile() throws IOException {
		this.ensureOpen();

		if (!this.zipOptions.isSplitArchive()) {
			return;
		}

		long nextCount = Math.addExact(this.splitCount, 1L);
		String nextPath = this.templatePath + this.numberSuffix(nextCount);

		DataFile splitFile = this.dataFile.newFile(nextPath);

		try {
			this.dataFile.close();
		} catch (IOException e) {
			try {
				splitFile.close();
			} catch (IOException ex) {
				e.addSuppressed(ex);
			}
			throw ArchiveException.propagate(0x0000001A03B4L, e);
		}

		this.dataFile = splitFile;
		this.splitCount = nextCount;

		if (this.zipOptions.getSplitType() == ZipOptions.SplitType.NATIVE) {
			this.diskNumber = nextCount - 1L;
			this.diskEntries = 0L;
		}
	}

	/**
	 * <h3 class="en-US">Write a byte range and update output counters</h3>
	 * <h3 class="zh-CN">写出一段字节并更新输出计数</h3>
	 *
	 * @param buffer <span class="en-US">Buffer</span>
	 *               <span class="zh-CN">数据缓冲区</span>
	 * @param offset <span class="en-US">Offset</span>
	 *               <span class="zh-CN">缓冲区或数据的字节偏移量</span>
	 * @param length <span class="en-US">Length</span>
	 *               <span class="zh-CN">数据长度（字节）</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void writeChunk(final byte[] buffer, final int offset, final int length) throws IOException {
		final long totalSize;
		try {
			totalSize = Math.addExact(this.totalSize, length);
		} catch (ArithmeticException e) {
			throw new ArchiveException(0x0000001A001BL);
		}

		long diskNumber = this.diskNumber();
		long diskOffset = this.offset();

		if (this.destination == null) {
			this.dataFile.write(buffer, offset, length);
		} else {
			try {
				this.destination.write(buffer, offset, length);
			} catch (IOException | RuntimeException failure) {
				this.closed = true;
				throw ArchiveException.propagate(0x0000001A03A7L, failure);
			}
		}
		if (this.processingCentralDirectory && this.centralDirectoryStartDisk == Globals.DEFAULT_VALUE_LONG) {
			this.centralDirectoryStartDisk = diskNumber;
			this.centralDirectoryOffset = diskOffset;
		}

		this.totalSize = totalSize;
	}

	/**
	 * <h3 class="en-US">Check that the output stream is open</h3>
	 * <h3 class="zh-CN">检查输出流是否已打开</h3>
	 *
	 * @throws IOException <span class="en-US">If the output stream is closed or unusable</span>
	 *                     <span class="zh-CN">输出流已关闭或不可用时抛出</span>
	 */
	private void ensureOpen() throws IOException {
		if (this.closed) {
			throw new ArchiveException(0x0000001A0046L);
		}
	}
}
