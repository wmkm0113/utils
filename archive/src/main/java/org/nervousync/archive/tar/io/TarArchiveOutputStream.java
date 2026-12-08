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
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.commons.TarGlobals;
import org.nervousync.archive.core.CommitListener;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.io.bzip2.BZip2OutputStream;
import org.nervousync.archive.io.xz.XZOutputStream;
import org.nervousync.archive.options.ArchiveLimit;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.tar.models.header.HeaderBlock;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.RawUtils;
import org.nervousync.utils.commons.StringUtils;

import java.io.*;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.charset.UnmappableCharacterException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.zip.GZIPOutputStream;

/**
 * <h2 class="en-US">Tar archive file output stream</h2>
 * <h2 class="zh-CN">Tar 归档文件输出流</h2>
 *
 * <p class="en-US">Stages logical TAR bytes and publishes a single archive or a numbered volume set. Instances are not thread-safe.</p>
 * <p class="zh-CN">暂存逻辑 TAR 字节并发布单卷归档或编号分卷。实例不是线程安全的。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarArchiveOutputStream extends OutputStream {

	/**
	 * <span class="en-US">Two zero-filled end blocks, also used as a source of padding bytes.</span>
	 * <span class="zh-CN">两个全零的结束块，也用于提供填充字节。</span>
	 */
	private static final byte[] END = new byte[TarGlobals.LENGTH * 2];

	/**
	 * <span class="en-US">One byte buffer</span>
	 * <span class="zh-CN">单字节缓冲区</span>
	 */
	private final byte[] oneByte = new byte[1];
	/**
	 * <span class="en-US">Archive file path</span>
	 * <span class="zh-CN">归档文件路径</span>
	 */
	private final String filePath;
	/**
	 * <span class="en-US">Archive options</span>
	 * <span class="zh-CN">归档选项</span>
	 */
	private final ArchiveOptions options;
	/**
	 * <span class="en-US">Tar options</span>
	 * <span class="zh-CN">Tar 选项</span>
	 */
	private final TarOptions tarOptions;
	/**
	 * <span class="en-US">Volume writer for split output, or null for single-file output.</span>
	 * <span class="zh-CN">用于分卷输出的写入器，单卷输出时为 null。</span>
	 */
	private final TarVolumeWriter volumeWriter;
	/**
	 * <span class="en-US">Number of processed members</span>
	 * <span class="zh-CN">已处理的条目数</span>
	 */
	private long entryCount;
	/**
	 * <span class="en-US">Stored body bytes</span>
	 * <span class="zh-CN">已存储的正文总字节数</span>
	 */
	private long storedBodyBytes;
	/**
	 * <span class="en-US">Original body bytes</span>
	 * <span class="zh-CN">原始正文总字节数</span>
	 */
	private long originalBodyBytes;
	/**
	 * <span class="en-US">Bytes written</span>
	 * <span class="zh-CN">写入字节数</span>
	 */
	private long bytesWritten;
	/**
	 * <span class="en-US">Body offset</span>
	 * <span class="zh-CN">偏移值</span>
	 */
	private long bodyOffset;
	/**
	 * <span class="en-US">Finished flag</span>
	 * <span class="zh-CN">完成标记</span>
	 */
	private boolean finished;
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed;
	/**
	 * <span class="en-US">Failed flag</span>
	 * <span class="zh-CN">失败标记</span>
	 */
	private boolean failed;
	/**
	 * <span class="en-US">Destination output stream</span>
	 * <span class="zh-CN">目标输出流</span>
	 */
	private OutputStream outputStream = null;
	/**
	 * <span class="en-US">Remaining header bytes length</span>
	 * <span class="zh-CN">剩余头数据长度</span>
	 */
	private long remainingHeaderBytes;
	/**
	 * <span class="en-US">Volume file path list</span>
	 * <span class="zh-CN">分卷文件列表</span>
	 */
	private List<String> volumes = Collections.emptyList();

	/**
	 * <h3 class="en-US">Open a staging file for a new TAR archive. Finish and close the stream before publishing it.</h3>
	 * <h3 class="zh-CN">为新 TAR 归档打开暂存文件，发布前须完成写入并关闭流。</h3>
	 *
	 * @param filePath       <span class="en-US">File for the staged TAR byte stream.</span>
	 *                       <span class="zh-CN">存放暂存 TAR 字节流的文件。</span>
	 * @param options        <span class="en-US">Filename charset and archive limits.</span>
	 *                       <span class="zh-CN">文件名字符集与归档限制。</span>
	 * @param tarOptions     <span class="en-US">TAR member compression and volume settings.</span>
	 *                       <span class="zh-CN">TAR 条目正文压缩与分卷配置。</span>
	 * @param archiveFraming <span class="en-US">Archive or per-volume compression. Use RAW when requesting member compression.</span>
	 *                       <span class="zh-CN">整包或逐卷压缩格式。启用条目正文压缩时使用 RAW。</span>
	 * @throws IOException <span class="en-US">If staging cannot start or the requested compression and volume settings are incompatible.</span>
	 *                     <span class="zh-CN">无法开始暂存，或压缩与分卷设置不兼容时抛出。</span>
	 */
	public TarArchiveOutputStream(@Nonnull final String filePath, @Nonnull final ArchiveOptions options,
	                              @Nonnull final TarOptions tarOptions, final CompressionFraming archiveFraming)
			throws IOException {
		this.filePath = Objects.requireNonNull(filePath, "filePath");
		this.options = Objects.requireNonNull(options, "options");
		this.tarOptions = Objects.requireNonNull(tarOptions, "tarOptions");
		Objects.requireNonNull(archiveFraming, "archiveFraming");
		if (archiveFraming != CompressionFraming.RAW && tarOptions.getFraming() != CompressionFraming.RAW) {
			throw new IOException("Choose member compression or whole archive compression");
		}
		this.remainingHeaderBytes = options.getArchiveLimit().getMaxHeaderBytes();
		boolean splitArchive = this.tarOptions.isSplitArchive();
		this.volumeWriter = splitArchive ? new TarVolumeWriter(tarOptions, options.getCharset(), archiveFraming) : null;
		CompressionFraming stagingFraming =
				splitArchive && tarOptions.isSplitFirst() ? CompressionFraming.RAW : archiveFraming;
		this.openStream(stagingFraming);
	}

	/**
	 * <h3 class="en-US">Open a staging file for a new TAR archive. Finish and close the stream before publishing it.</h3>
	 * <h3 class="zh-CN">为新 TAR 归档打开暂存文件，发布前须完成写入并关闭流。</h3>
	 *
	 * @param destination    <span class="en-US">Destination output stream</span>
	 *                       <span class="zh-CN">目标输出流</span>
	 * @param options        <span class="en-US">Filename charset and archive limits.</span>
	 *                       <span class="zh-CN">文件名字符集与归档限制。</span>
	 * @param tarOptions     <span class="en-US">TAR member compression and volume settings.</span>
	 *                       <span class="zh-CN">TAR 条目正文压缩与分卷配置。</span>
	 * @param archiveFraming <span class="en-US">Archive or per-volume compression. Use RAW when requesting member compression.</span>
	 *                       <span class="zh-CN">整包或逐卷压缩格式。启用条目正文压缩时使用 RAW。</span>
	 * @throws IOException <span class="en-US">If staging cannot start or the requested compression and volume settings are incompatible.</span>
	 *                     <span class="zh-CN">无法开始暂存，或压缩与分卷设置不兼容时抛出。</span>
	 */
	public TarArchiveOutputStream(final OutputStream destination, @Nonnull final ArchiveOptions options,
	                              @Nonnull final TarOptions tarOptions, final CompressionFraming archiveFraming)
			throws IOException {
		Objects.requireNonNull(destination, "destination");
		this.options = Objects.requireNonNull(options, "options");
		this.tarOptions = Objects.requireNonNull(tarOptions, "tarOptions");
		Objects.requireNonNull(archiveFraming, "archiveFraming");

		if (tarOptions.isSplitArchive()) {
			throw new IOException("A single output stream cannot publish TAR volumes");
		}
		if (archiveFraming != CompressionFraming.RAW
				&& tarOptions.getFraming() != CompressionFraming.RAW) {
			throw new IOException("Choose member compression or whole archive compression");
		}

		this.filePath = null;
		this.volumeWriter = null;
		this.remainingHeaderBytes = options.getArchiveLimit().getMaxHeaderBytes();

		OutputStream borrowed = new FilterOutputStream(destination) {
			@Override
			public void write(@Nonnull byte[] bytes, int offset, int length) throws IOException {
				out.write(bytes, offset, length);
			}

			@Override
			public void close() throws IOException {
				flush();
			}
		};
		this.outputStream = outputStream(borrowed, archiveFraming, tarOptions.getCompressionLevel());
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void write(final int b) throws IOException {
		this.oneByte[0] = (byte) b;
		this.write(this.oneByte, 0, 1);
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void write(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
		Objects.checkFromIndexSize(offset, length, buffer.length);
		if (this.finished || this.closed || this.failed) {
			throw new IOException("TAR output is not writable");
		}
		long next = RawUtils.add(this.bytesWritten, length);
		this.failed = true;
		this.outputStream.write(buffer, offset, length);
		this.bytesWritten = next;
		this.failed = false;
	}

	/**
	 * {@inheritDoc}
	 */
	@Override
	public void flush() throws IOException {
		if (this.closed || this.failed) {
			throw new IOException("TAR output is not open");
		}
		this.failed = true;
		this.outputStream.flush();
		this.failed = false;
	}

	/**
	 * <h3 class="en-US">Finish the TAR if writing has succeeded, then close its staging stream. A failed write or close prevents publication.</h3>
	 * <h3 class="zh-CN">写入成功时结束 TAR 并关闭暂存流。写入或关闭失败后禁止发布。</h3>
	 *
	 * @throws IOException <span class="en-US">If writing the end blocks or closing the staging stream fails.</span>
	 *                     <span class="zh-CN">写入结束块或关闭暂存流失败时抛出。</span>
	 */
	@Override
	public void close() throws IOException {
		if (!this.closed) {
			try (OutputStream ignore = this.outputStream) {
				if (!this.failed) {
					this.finishTarBlocks();
				}
			} catch (IOException | RuntimeException e) {
				this.failed = true;
				throw e;
			} finally {
				this.closed = true;
			}
		}
	}

	/**
	 * <h3 class="en-US">Append the two 512-byte TAR end blocks once. The stream must still be closed before publication.</h3>
	 * <h3 class="zh-CN">写入两个 512 字节的 TAR 结束块，重复调用不会追加。发布前仍须关闭流。</h3>
	 *
	 * @throws IOException <span class="en-US">If the end blocks cannot be written.</span>
	 *                     <span class="zh-CN">无法写入结束块时抛出。</span>
	 */
	public void finish() throws IOException {
		if (this.failed) {
			throw new IOException("TAR output has failed");
		}
		if (this.filePath == null) {
			this.close();
		} else {
			this.finishTarBlocks();
		}
	}

	/**
	 * <h3 class="en-US">Append the two 512-byte TAR end blocks once. The stream must still be closed before publication.</h3>
	 * <h3 class="zh-CN">写入两个 512 字节的 TAR 结束块，重复调用不会追加。发布前仍须关闭流。</h3>
	 *
	 * @throws IOException <span class="en-US">If the end blocks cannot be written.</span>
	 *                     <span class="zh-CN">无法写入结束块时抛出。</span>
	 */
	private void finishTarBlocks() throws IOException {
		if (!this.finished) {
			this.write(END);
			this.finished = true;
		}
	}

	/**
	 * <h3 class="en-US">Get the paths from the last successful publication.</h3>
	 * <h3 class="zh-CN">获取最近一次成功发布的文件路径。</h3>
	 *
	 * @return <span class="en-US">An independent queue in volume order, empty before publication. A single archive contributes its target path.</span>
	 * <span class="zh-CN">按卷号排列的独立队列，发布前为空。单卷归档仅含目标文件路径。</span>
	 */
	@Nonnull
	public Queue<String> getVolumes() {
		return new ArrayDeque<>(this.volumes);
	}

	/**
	 * <h3 class="en-US">Get the number of logical TAR bytes successfully written.</h3>
	 * <h3 class="zh-CN">获取成功写入的逻辑 TAR 字节数。</h3>
	 *
	 * @return <span class="en-US">Byte count before archive compression and physical volume headers.</span>
	 * <span class="zh-CN">归档压缩和附加物理卷头之前的字节数。</span>
	 */
	public long getBytesWritten() {
		return this.bytesWritten;
	}

	/**
	 * <h3 class="en-US">Get the start of the most recently written member body.</h3>
	 * <h3 class="zh-CN">获取最近写入的条目正文起点。</h3>
	 *
	 * @return <span class="en-US">Byte offset in the logical TAR stream after the member header, or zero before the first header.</span>
	 * <span class="zh-CN">逻辑 TAR 流中条目头之后的字节偏移，首个条目头写入前为零。</span>
	 */
	public long getBodyOffset() {
		return this.bodyOffset;
	}

	/**
	 * <h3 class="en-US">Atomically publish a finished, successfully closed archive. For split output, move the complete volume directory into place.</h3>
	 * <h3 class="zh-CN">原子发布已完成且成功关闭的归档。分卷输出将完整的卷目录移至目标路径。</h3>
	 *
	 * @param target   <span class="en-US">Destination file for a single archive, or a new directory path for split output.</span>
	 *                 <span class="zh-CN">单卷的目标文件，或分卷的新目录路径。</span>
	 * @param dataFile <span class="en-US">Data file</span>
	 *                 <span class="zh-CN">数据文件</span>
	 * @throws IOException <span class="en-US">If the stream is unfinished, open or failed, a split destination exists, a volume cannot fit, or publication fails.</span>
	 *                     <span class="zh-CN">流未完成、未关闭或已失败，分卷目标已存在、卷容量不足或发布失败时抛出。</span>
	 */
	public void publish(final Path target, final DataFile dataFile) throws IOException {
		if (!this.closed || !this.finished || this.failed) {
			throw new IOException("TAR output must be finished and closed successfully before publishing");
		}
		if (this.filePath == null) {
			throw new IOException("Stream output has no staged file to publish");
		}
		Path stagedArchive = Path.of(this.filePath);
		if (this.volumeWriter == null) {
			dataFile.publishArchive(stagedArchive, target.toString(), true);
			this.volumes = Collections.singletonList(target.toString());
		} else {
			this.volumes = this.volumeWriter.publish(stagedArchive, target, dataFile);
		}
	}

	/**
	 * <h3 class="en-US">Write the member header, stored payload and block padding.</h3>
	 * <h3 class="zh-CN">写入条目头、已存储的正文及块填充。</h3>
	 *
	 * @param type       <span class="en-US">Regular file, directory, symbolic link or hard link.</span>
	 *                   <span class="zh-CN">普通文件、目录、符号链接或硬链接。</span>
	 * @param path       <span class="en-US">Archive member path.</span>
	 *                   <span class="zh-CN">归档内的条目路径。</span>
	 * @param linkPath   <span class="en-US">Link destination for a link member.</span>
	 *                   <span class="zh-CN">链接条目的目标路径。</span>
	 * @param modified   <span class="en-US">Last modification time.</span>
	 *                   <span class="zh-CN">最后修改时间。</span>
	 * @param lastAccess <span class="en-US">Optional access time for the PAX header.</span>
	 *                   <span class="zh-CN">可选的 PAX 访问时间。</span>
	 * @param creation   <span class="en-US">Optional creation time for the PAX header.</span>
	 *                   <span class="zh-CN">可选的 PAX 创建时间。</span>
	 * @param unixMode   <span class="en-US">Unix mode, or -1 for the member type's default.</span>
	 *                   <span class="zh-CN">Unix 模式；-1 表示使用该类型的默认值。</span>
	 * @param payload    <span class="en-US">Staged file containing the stored bytes of a regular member.</span>
	 *                   <span class="zh-CN">存放普通文件条目实际正文字节的暂存文件。</span>
	 * @param storedSize <span class="en-US">Stored payload bytes, zero for directories and links.</span>
	 *                   <span class="zh-CN">实际正文的字节数，目录和链接取零。</span>
	 * @throws IOException <span class="en-US">If the header is invalid, the payload size changes, or writing fails.</span>
	 *                     <span class="zh-CN">条目头无效、正文大小变化或写入失败时抛出。</span>
	 */
	public void writeEntry(final EntryType type, final String path, final String linkPath, final Path payload,
	                       final long storedSize, final Instant modified, final Instant lastAccess,
	                       final Instant creation, final int unixMode, final CommitListener listener) throws IOException {
		try {
			this.writeHeader(type, path, linkPath, storedSize, modified, lastAccess, creation, unixMode);
			try (InputStream input = type == EntryType.FILE ? Files.newInputStream(payload) : InputStream.nullInputStream()) {
				this.copyPayload(input, storedSize, path, listener, new byte[65536]);
				if (input.read() != -1) {
					throw new IOException("Staged TAR entry size changed: " + path);
				}
			}
			this.writePadding(storedSize);
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw e;
		}
	}

	/**
	 * <h3 class="en-US">Write the archive entry data</h3>
	 * <h3 class="zh-CN">写入条目信息</h3>
	 *
	 * @param archiveEntry <span class="en-US">Archive entry</span>
	 *                     <span class="zh-CN">归档条目</span>
	 * @param inputStream  <span class="en-US">Caller-owned stream containing the entire file. Members with unknown size ({@code -1}) or member compression are staged before their header is written.</span>
	 *                     <span class="zh-CN">普通文件的完整正文，由调用方关闭。长度未知（{@code -1}）或启用条目压缩时，先暂存本条目，再写入条目头。</span>
	 * @throws IOException <span class="en-US">Data invalid or an error occurs when write data</span>
	 *                     <span class="zh-CN">数据错误或写数据过程中出错</span>
	 */
	public void writeEntry(@Nonnull final ArchiveEntry archiveEntry, @Nonnull final InputStream inputStream)
			throws IOException {
		Objects.requireNonNull(archiveEntry, "archiveEntry");
		Objects.requireNonNull(inputStream, "inputStream");

		if (this.closed || this.finished || this.failed) {
			throw new IOException("TAR output is not writable");
		}

		long size = archiveEntry.getUncompressedSize();
		if (archiveEntry.getEntryType() != EntryType.FILE || size < Globals.DEFAULT_VALUE_LONG) {
			throw new IOException("Expected a regular TAR file with a non-negative size or -1");
		}

		CompressionFraming memberFraming =
				this.tarOptions.isSplitFirst() ? CompressionFraming.RAW : this.tarOptions.getFraming();
		String path = archiveEntry.getEntryPath();
		try {
			ArchiveLimit limit = this.options.getArchiveLimit();
			long inputBudget = Math.min(limit.getMaxEntryBytes(), limit.getMaxTotalBytes() - this.originalBodyBytes);
			if (size > inputBudget) {
				throw new IOException("TAR input exceeds archive limit: " + path);
			}
			if (memberFraming == CompressionFraming.RAW && size >= 0) {
				this.writeHeader(EntryType.FILE, path, null, size, archiveEntry.getLastModified(),
						archiveEntry.getLastAccessTime(), archiveEntry.getCreationTime(), archiveEntry.getUnixMode());
				copyBody(inputStream, this, size, inputBudget, path);
				this.writePadding(size);
				this.originalBodyBytes += size;
			} else {
				this.originalBodyBytes += this.writeStagedEntry(archiveEntry, inputStream, memberFraming, inputBudget);
			}
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw e;
		}
	}

	/**
	 * <h3 class="en-US">Stage the payload and write the TAR member with its stored size</h3>
	 *
	 * <h3 class="zh-CN">暂存正文并按实际存储长度写出 TAR 成员</h3>
	 *
	 * @param entry       <span class="en-US">Archive member metadata</span>
	 *                    <span class="zh-CN">条目元数据</span>
	 * @param source      <span class="en-US">Source</span>
	 *                    <span class="zh-CN">输入源</span>
	 * @param framing     <span class="en-US">Compression stream framing</span>
	 *                    <span class="zh-CN">压缩封装格式</span>
	 * @param inputBudget <span class="en-US">Maximum number of input bytes</span>
	 *                    <span class="zh-CN">允许读入的最大字节数</span>
	 * @return <span class="en-US">Number of original payload bytes</span>
	 * <span class="zh-CN">原始正文字节数</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private long writeStagedEntry(@Nonnull final ArchiveEntry entry, final InputStream source,
	                              final CompressionFraming framing, final long inputBudget) throws IOException {
		String path = entry.getEntryPath();
		long storedBudget = this.storedSizeBudget(path);
		Path payload = Files.createTempFile("nervousync-tar-entry-", ".tmp");
		try (Closeable ignore = () -> Files.deleteIfExists(payload)) {
			long originalSize;
			try (OutputStream file = Files.newOutputStream(payload);
			     OutputStream encoder = outputStream(limitedPayload(file, storedBudget, path),
					     framing, this.tarOptions.getCompressionLevel())) {
				originalSize = copyBody(source, encoder, entry.getUncompressedSize(), inputBudget, path);
			}
			this.writeEntry(EntryType.FILE, path, null, payload, Files.size(payload), entry.getLastModified(),
					entry.getLastAccessTime(), entry.getCreationTime(), entry.getUnixMode(), null);
			return originalSize;
		}
	}

	/**
	 * <h3 class="en-US">Copy the member body within its input budget</h3>
	 *
	 * <h3 class="zh-CN">在输入限额内复制成员正文</h3>
	 *
	 * @param input        <span class="en-US">Source of the input data</span>
	 *                     <span class="zh-CN">输入数据源</span>
	 * @param output       <span class="en-US">Destination for output data</span>
	 *                     <span class="zh-CN">数据输出目标</span>
	 * @param declaredSize <span class="en-US">Declared size</span>
	 *                     <span class="zh-CN">声明的正文长度</span>
	 * @param inputBudget  <span class="en-US">Maximum number of input bytes</span>
	 *                     <span class="zh-CN">允许读入的最大字节数</span>
	 * @param path         <span class="en-US">Path</span>
	 *                     <span class="zh-CN">路径</span>
	 * @return <span class="en-US">Number of bytes copied</span>
	 * <span class="zh-CN">实际复制的字节数</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private static long copyBody(final InputStream input, final OutputStream output, final long declaredSize,
	                             final long inputBudget, final String path) throws IOException {
		long maximum = declaredSize >= 0 ? declaredSize : inputBudget;
		long copied = 0;
		byte[] buffer = new byte[Globals.DEFAULT_BUFFER_SIZE];
		while (copied < maximum) {
			int count = input.read(buffer, 0, (int) Math.min(maximum - copied, buffer.length));
			if (count < 0) {
				if (declaredSize >= 0) {
					throw new EOFException("TAR entry shorter than declared: " + path);
				}
				return copied;
			}
			output.write(buffer, 0, count);
			copied += count;
		}
		if (input.read() != -1) {
			throw new IOException((declaredSize >= 0 ? "TAR entry exceeds declared size: "
					: "TAR input exceeds archive limit: ") + path);
		}
		return copied;
	}

	/**
	 * <h3 class="en-US">Wrap the destination with a payload byte limit</h3>
	 *
	 * <h3 class="zh-CN">为目标输出流设置正文大小上限</h3>
	 *
	 * @param target <span class="en-US">Destination</span>
	 *               <span class="zh-CN">目标</span>
	 * @param budget <span class="en-US">Budget</span>
	 *               <span class="zh-CN">可用字节数</span>
	 * @param path   <span class="en-US">Path</span>
	 *               <span class="zh-CN">路径</span>
	 * @return <span class="en-US">Output stream enforcing the byte budget</span>
	 * <span class="zh-CN">执行字节限额检查的输出流</span>
	 */
	@Nonnull
	private static OutputStream limitedPayload(final OutputStream target, final long budget, final String path) {
		return new FilterOutputStream(target) {
			/**
			 * <span class="en-US">Remaining byte allowance</span>
			 * <span class="zh-CN">剩余字节数</span>
			 */
			private long remaining = budget;

			@Override
			public void write(final int value) throws IOException {
				if (remaining == 0) {
					throw new IOException("Stored TAR entry exceeds archive limit: " + path);
				}
				out.write(value);
				remaining--;
			}

			@Override
			public void write(@Nonnull final byte[] bytes, final int offset, final int length) throws IOException {
				Objects.checkFromIndexSize(offset, length, bytes.length);
				if (length > remaining) {
					throw new IOException("Stored TAR entry exceeds archive limit: " + path);
				}
				out.write(bytes, offset, length);
				remaining -= length;
			}
		};
	}

	/**
	 * <h3 class="en-US">Calculate the remaining stored payload allowance</h3>
	 *
	 * <h3 class="zh-CN">计算当前成员可用的存储字节数</h3>
	 *
	 * @param path <span class="en-US">Path</span>
	 *             <span class="zh-CN">路径</span>
	 * @return <span class="en-US">Remaining stored bytes allowed for this member</span>
	 * <span class="zh-CN">该成员可用的剩余存储字节数</span>
	 * @throws IOException <span class="en-US">If the archive entry count or path length exceeds its limit</span>
	 *                     <span class="zh-CN">条目数或路径长度超过限额时抛出</span>
	 */
	private long storedSizeBudget(final String path) throws IOException {
		ArchiveLimit limit = this.options.getArchiveLimit();
		if (this.entryCount >= limit.getMaxEntries() || path.length() > limit.getMaxNameCharacters()) {
			throw new IOException("TAR write limit exceeded: " + path);
		}
		return Math.min(limit.getMaxEntryBytes(), limit.getMaxTotalBytes() - this.storedBodyBytes);
	}

	/**
	 * <h3 class="en-US">Copy entry data and report commit progress</h3>
	 *
	 * <h3 class="zh-CN">复制条目数据并报告提交进度</h3>
	 *
	 * @param input    <span class="en-US">Source of the input data</span>
	 *                 <span class="zh-CN">输入数据源</span>
	 * @param size     <span class="en-US">Size</span>
	 *                 <span class="zh-CN">大小（字节）</span>
	 * @param path     <span class="en-US">Path</span>
	 *                 <span class="zh-CN">路径</span>
	 * @param listener <span class="en-US">Progress callback that can cancel the copy</span>
	 *                 <span class="zh-CN">可取消复制的进度回调</span>
	 * @param buffer   <span class="en-US">Buffer</span>
	 *                 <span class="zh-CN">数据缓冲区</span>
	 * @throws IOException <span class="en-US">If copying fails or the listener cancels the commit</span>
	 *                     <span class="zh-CN">复制失败或监听器取消提交时抛出</span>
	 */
	public void copyPayload(final InputStream input, final long size, final String path,
	                        final CommitListener listener, final byte[] buffer) throws IOException {
		long copied = 0;
		while (true) {
			if (listener != null && !listener.onProgress(path, copied)) {
				throw new InterruptedIOException("TAR commit cancelled at " + path);
			}
			if (copied == size) {
				return;
			}
			int count = input.read(buffer, 0, (int) Math.min(size - copied, buffer.length));
			if (count <= 0) {
				throw new EOFException("Truncated TAR member: " + path);
			}
			this.write(buffer, 0, count);
			copied += count;
		}
	}

	/**
	 * Copies original member metadata, overriding only the effective name for a renamed member.
	 */
	public void copyMemberHeaders(final InputStream input, long length, final String renamed) throws IOException {
		DataInputStream data = new DataInputStream(input);
		boolean localPath = false;
		while (length >= 512) {
			byte[] header = new byte[512];
			data.readFully(header);
			length -= 512;
			if (length == 0) {
				if (renamed != null && !localPath) {
					byte[] pax = encodePaxHeader(renamed, null, null, null, null, null);
					this.writeExtension(pax);
				}
				this.write(header);
				return;
			}
			HeaderBlock block = new HeaderBlock(header);
			if (block.getKind() == HeaderBlock.Kind.VOLUME_LABEL) {
				this.write(header);
				continue;
			}
			long size = block.getSize();
			if (size < 0 || size > TarGlobals.MAX_PAX_BODY) {
				throw new IOException("Invalid TAR extension size");
			}
			int padded = ((int) size + 511) / 512 * 512;
			if (padded > length) {
				throw new IOException("Invalid TAR extension offset");
			}
			byte[] body = new byte[padded];
			data.readFully(body);
			length -= padded;
			if (renamed != null && block.getKind() == HeaderBlock.Kind.LONG_NAME) {
				continue; // The local PAX path supplies the replacement name.
			}
			if (renamed != null && block.getKind() == HeaderBlock.Kind.PAX_LOCAL) {
				ByteArrayOutputStream records = new ByteArrayOutputStream();
				records.write(body, 0, (int) size);
				writePaxRecord(records, "path", renamed);
				if (records.size() > TarGlobals.MAX_PAX_BODY) {
					throw new IOException("Renamed TAR extension exceeds limit");
				}
				writeOctal(header, 124, 12, records.size());
				checksum(header);
				body = Arrays.copyOf(records.toByteArray(), (records.size() + 511) / 512 * 512);
				localPath = true;
			}
			this.writeExtension(header);
			this.writeExtension(body);
		}
		throw new IOException("Missing TAR member header");
	}

	/**
	 * <h3 class="en-US">Write TAR extension bytes</h3>
	 *
	 * <h3 class="zh-CN">写出 TAR 扩展数据</h3>
	 *
	 * @param bytes <span class="en-US">Bytes</span>
	 *              <span class="zh-CN">字节数组</span>
	 * @throws IOException <span class="en-US">If the extension exceeds the header budget or writing fails</span>
	 *                     <span class="zh-CN">扩展数据超出头部限额或写入失败时抛出</span>
	 */
	private void writeExtension(final byte[] bytes) throws IOException {
		if (bytes.length > this.remainingHeaderBytes) {
			throw new IOException("TAR extension metadata exceeds header budget");
		}
		this.remainingHeaderBytes -= bytes.length;
		this.write(bytes);
	}

	/**
	 * <h3 class="en-US">Write the padding data bytes</h3>
	 * <h3 class="zh-CN">写入填充数据</h3>
	 *
	 * @param size <span class="en-US">Stored payload bytes, zero for directories and links.</span>
	 *             <span class="zh-CN">实际正文的字节数，目录和链接取零。</span>
	 * @throws IOException <span class="en-US">If an error occurs when write padding data</span>
	 *                     <span class="zh-CN">写入数据出错</span>
	 */
	private void writePadding(final long size) throws IOException {
		int padding = (int) ((TarGlobals.LENGTH - size % TarGlobals.LENGTH) % TarGlobals.LENGTH);
		this.write(END, 0, padding);
	}

	/**
	 * <h3 class="en-US">Write the member header and any required PAX extension, and record the logical body offset.</h3>
	 * <h3 class="zh-CN">写入条目头与所需的 PAX 扩展，并记录逻辑正文偏移。</h3>
	 *
	 * @param type       <span class="en-US">Regular file, directory, symbolic link or hard link.</span>
	 *                   <span class="zh-CN">普通文件、目录、符号链接或硬链接。</span>
	 * @param path       <span class="en-US">Archive member path.</span>
	 *                   <span class="zh-CN">归档内的条目路径。</span>
	 * @param linkPath   <span class="en-US">Link destination for a link member.</span>
	 *                   <span class="zh-CN">链接条目的目标路径。</span>
	 * @param modified   <span class="en-US">Last modification time.</span>
	 *                   <span class="zh-CN">最后修改时间。</span>
	 * @param lastAccess <span class="en-US">Optional access time for the PAX header.</span>
	 *                   <span class="zh-CN">可选的 PAX 访问时间。</span>
	 * @param creation   <span class="en-US">Optional creation time for the PAX header.</span>
	 *                   <span class="zh-CN">可选的 PAX 创建时间。</span>
	 * @param unixMode   <span class="en-US">Unix mode, or -1 for the member type's default.</span>
	 *                   <span class="zh-CN">Unix 模式；-1 表示使用该类型的默认值。</span>
	 * @param size       <span class="en-US">Stored payload bytes, zero for directories and links.</span>
	 *                   <span class="zh-CN">实际正文的字节数，目录和链接取零。</span>
	 * @throws IOException <span class="en-US">If the member cannot be represented, the header limit is exceeded or writing fails.</span>
	 *                     <span class="zh-CN">条目无法表示、超出头部限制或写入失败时抛出。</span>
	 */
	public void writeHeader(@Nonnull final EntryType type, final String path, final String linkPath, final long size,
	                        final Instant modified, final Instant lastAccess, final Instant creation,
	                        final int unixMode) throws IOException {
		if (size < 0 || size > this.storedSizeBudget(path)) {
			throw new IOException("TAR write limit exceeded: " + path);
		}
		int dataLength = writeMemberHeader(this, type, path, linkPath, this.options.getCharset(), size,
				modified, lastAccess, creation, unixMode, this.remainingHeaderBytes);
		this.entryCount++;
		this.storedBodyBytes += size;
		this.remainingHeaderBytes -= dataLength;
		this.bodyOffset = this.bytesWritten;

		if (this.volumeWriter != null && type == EntryType.FILE && size > 0) {
			this.volumeWriter.recordFile(path, this.bodyOffset, size);
		}
	}

	/**
	 * <h3 class="en-US">Write a TAR member header, emitting a local PAX extension when needed.</h3>
	 * <h3 class="zh-CN">写入 TAR 条目头，并按需输出局部 PAX 扩展。</h3>
	 *
	 * @param outputStream         <span class="en-US">Destination TAR stream.</span>
	 *                             <span class="zh-CN">目标 TAR 流。</span>
	 * @param charset              <span class="en-US">Charset for legacy header names.</span>
	 *                             <span class="zh-CN">传统头名称字段的字符集。</span>
	 * @param remainingHeaderBytes <span class="en-US">Remaining budget for extension metadata.</span>
	 *                             <span class="zh-CN">剩余可用扩展元数据字节数。</span>
	 * @param type                 <span class="en-US">Regular file, directory, symbolic link or hard link.</span>
	 *                             <span class="zh-CN">普通文件、目录、符号链接或硬链接。</span>
	 * @param path                 <span class="en-US">Archive member path.</span>
	 *                             <span class="zh-CN">归档内的条目路径。</span>
	 * @param linkPath             <span class="en-US">Link destination for a link member.</span>
	 *                             <span class="zh-CN">链接条目的目标路径。</span>
	 * @param modified             <span class="en-US">Last modification time.</span>
	 *                             <span class="zh-CN">最后修改时间。</span>
	 * @param lastAccess           <span class="en-US">Optional access time for the PAX header.</span>
	 *                             <span class="zh-CN">可选的 PAX 访问时间。</span>
	 * @param creation             <span class="en-US">Optional creation time for the PAX header.</span>
	 *                             <span class="zh-CN">可选的 PAX 创建时间。</span>
	 * @param unixMode             <span class="en-US">Unix mode, or -1 for the member type's default.</span>
	 *                             <span class="zh-CN">Unix 模式；-1 表示使用该类型的默认值。</span>
	 * @param size                 <span class="en-US">Stored payload bytes, zero for directories and links.</span>
	 *                             <span class="zh-CN">实际正文的字节数，目录和链接取零。</span>
	 * @return <span class="en-US">Number of extension bytes written before the member header.</span>
	 * <span class="zh-CN">在条目头之前写入的扩展字节数。</span>
	 * @throws IOException <span class="en-US">If the member cannot be represented, the header limit is exceeded or writing fails.</span>
	 *                     <span class="zh-CN">条目无法表示、超出头部限制或写入失败时抛出。</span>
	 */
	static int writeMemberHeader(final OutputStream outputStream, @Nonnull final EntryType type, final String path,
	                             final String linkPath, final Charset charset, final long size, final Instant modified,
	                             final Instant lastAccess, final Instant creation, final int unixMode,
	                             final long remainingHeaderBytes) throws IOException {
		MemberType memberType = switch (type) {
			case FILE -> MemberType.FILE;
			case DIRECTORY -> MemberType.DIRECTORY;
			case HARD_LINK -> MemberType.HARD_LINK;
			case SYMBOLIC_LINK -> MemberType.SYMBOLIC_LINK;
			default -> throw new IOException("Unsupported TAR member type: " + type);
		};
		if (size != 0 && type != EntryType.FILE) {
			throw new IOException("Unexpected TAR payload for " + type + ": " + path);
		}

		byte[] header = new byte[TarGlobals.LENGTH];
		boolean fitsPath;
		try {
			fitsPath = writePath(header, path, charset);
		} catch (UnmappableCharacterException unavailable) {
			fitsPath = false;
		}
		if (!fitsPath) {
			writePath(header, "PaxEntry", StandardCharsets.US_ASCII);
		}

		String paxLink = null;
		byte[] target = null;
		if (type == EntryType.SYMBOLIC_LINK || type == EntryType.HARD_LINK) {
			try {
				target = linkField(linkPath, charset);
			} catch (UnmappableCharacterException unavailable) {
				// Store the UTF-8 target in the PAX record.
			}
			if (target == null) {
				paxLink = linkPath;
				target = "PaxTarget".getBytes(StandardCharsets.US_ASCII);
			}
		}
		String paxSize = size > TarGlobals.MAX_OCT_11 ? Long.toString(size) : null;
		long seconds = modified.getEpochSecond();
		boolean fitsSeconds = seconds >= 0 && seconds <= TarGlobals.MAX_OCT_11;

		Instant paxTime = fitsSeconds && modified.getNano() == 0 ? null : modified;
		finishHeader(header, paxSize == null ? size : 0L, fitsSeconds ? modified : Instant.EPOCH, unixMode, memberType, target);
		int extensionBytes = 0;
		if (!fitsPath || paxLink != null || paxSize != null || paxTime != null || lastAccess != null || creation != null) {
			byte[] extension = encodePaxHeader(fitsPath ? null : path, paxLink, paxSize, paxTime, lastAccess, creation);
			if (extension.length > remainingHeaderBytes) {
				throw new IOException("TAR extension metadata exceeds limit");
			}
			outputStream.write(extension);
			extensionBytes = extension.length;
		}
		outputStream.write(header);
		return extensionBytes;
	}

	/**
	 * <h3 class="en-US">Open the archive staging stream.</h3>
	 * <h3 class="zh-CN">打开归档暂存流。</h3>
	 *
	 * @param framing <span class="en-US">Framing applied to the staging file.</span>
	 *                <span class="zh-CN">暂存文件采用的压缩格式。</span>
	 * @throws IOException <span class="en-US">If the staging file or encoder cannot be opened.</span>
	 *                     <span class="zh-CN">无法打开暂存文件或编码器时抛出。</span>
	 */
	private void openStream(final CompressionFraming framing) throws IOException {
		this.outputStream = framedStream(Path.of(this.filePath), framing, this.tarOptions.getCompressionLevel());
	}

	/**
	 * <h3 class="en-US">Open the target output stream</h3>
	 * <h3 class="zh-CN">打开目标输出流</h3>
	 *
	 * @param path    <span class="en-US">Output file path</span>
	 *                <span class="zh-CN">输出文件路径</span>
	 * @param framing <span class="en-US">Enumeration value of the compression framing</span>
	 *                <span class="zh-CN">压缩架构枚举值</span>
	 * @param level   <span class="en-US">Compression level</span>
	 *                <span class="zh-CN">压缩等级</span>
	 * @return <span class="en-US">Output stream instance object</span>
	 * <span class="zh-CN">输出流实例对象</span>
	 * @throws IOException <span class="en-US">Invalid enumeration value of the compression framing</span>
	 *                     <span class="zh-CN">错误的压缩架构枚举值</span>
	 */
	private static OutputStream framedStream(final Path path, final CompressionFraming framing, final int level)
			throws IOException {
		OutputStream raw = new BufferedOutputStream(Files.newOutputStream(path));
		try {
			return outputStream(raw, framing, level);
		} catch (IOException | RuntimeException e) {
			try {
				raw.close();
			} catch (IOException ex) {
				e.addSuppressed(ex);
			}
			throw e;
		}
	}

	/**
	 * <h3 class="en-US">Select an encoder for the destination stream.</h3>
	 * <h3 class="zh-CN">为目标流选择编码器。</h3>
	 *
	 * @param outputStream <span class="en-US">Destination for encoded bytes.</span>
	 *                     <span class="zh-CN">编码后字节的输出流。</span>
	 * @param framing      <span class="en-US">Encoding format, or RAW for direct output.</span>
	 *                     <span class="zh-CN">编码格式；RAW 表示直接输出。</span>
	 * @param level        <span class="en-US">Compression level for encoders that accept it.</span>
	 *                     <span class="zh-CN">支持级别设置的编码器所用的压缩级别。</span>
	 * @return <span class="en-US">The stream to receive uncompressed input.</span>
	 * <span class="zh-CN">用于接收未压缩数据的流。</span>
	 * @throws IOException <span class="en-US">If the encoder cannot be created or the format is unsupported.</span>
	 *                     <span class="zh-CN">无法创建编码器或格式不受支持时抛出。</span>
	 */
	private static OutputStream outputStream(@Nonnull final OutputStream outputStream,
	                                         @Nonnull final CompressionFraming framing,
	                                         final int level) throws IOException {
		return switch (framing) {
			case RAW -> outputStream;
			case GZIP -> new GZIPOutputStream(outputStream);
			case BZIP2_STREAM -> new BZip2OutputStream(outputStream, level);
			case XZ -> new XZOutputStream(outputStream, level);
			default -> throw new IOException("Unsupported TAR compression framing: " + framing);
		};
	}

	/**
	 * <h3 class="en-US">Write member header information</h3>
	 * <h3 class="zh-CN">写入路径信息</h3>
	 *
	 * @param header  <span class="en-US">Header data bytes</span>
	 *                <span class="zh-CN">数据头字节数组</span>
	 * @param path    <span class="en-US">Entry path</span>
	 *                <span class="zh-CN">条目路劲</span>
	 * @param charset <span class="en-US">Charset</span>
	 *                <span class="zh-CN">字符集</span>
	 * @return <span class="en-US">Process result</span>
	 * <span class="zh-CN">操作结果</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	private static boolean writePath(final byte[] header, @Nonnull final String path, final Charset charset)
			throws IOException {
		if (path.isEmpty() || path.startsWith("/") || path.endsWith("/") || path.indexOf('\0') >= 0) {
			throw new IOException("Expected a normalized relative entry path: " + path);
		}
		byte[] full = encode(path, charset);
		if (full.length <= TarGlobals.NAME_BYTES) {
			System.arraycopy(full, 0, header, 0, full.length);
			return true;
		}
		for (int slash = path.lastIndexOf('/'); slash > 0; slash = path.lastIndexOf('/', slash - 1)) {
			byte[] name = encode(path.substring(slash + 1), charset);
			if (name.length > TarGlobals.NAME_BYTES) {
				break;
			}
			byte[] prefix = encode(path.substring(0, slash), charset);
			if (prefix.length <= TarGlobals.PREFIX_BYTES) {
				System.arraycopy(prefix, 0, header, TarGlobals.PREFIX_OFFSET, prefix.length);
				System.arraycopy(name, 0, header, 0, name.length);
				return true;
			}
		}
		return false;
	}

	/**
	 * <h3 class="en-US">Encode a link target for the fixed-width TAR field.</h3>
	 * <h3 class="zh-CN">编码固定宽度 TAR 字段中的链接目标。</h3>
	 *
	 * @param linkTarget <span class="en-US">Nonempty link destination.</span>
	 *                   <span class="zh-CN">非空的链接目标。</span>
	 * @param charset    <span class="en-US">Header charset.</span>
	 *                   <span class="zh-CN">条目头字符集。</span>
	 * @return <span class="en-US">Encoded bytes, or null if the target needs a PAX linkpath record.</span>
	 * <span class="zh-CN">编码字节，超过字段宽度而需要 PAX linkpath 记录时为 null。</span>
	 * @throws IOException <span class="en-US">If the name is missing or cannot be encoded.</span>
	 *                     <span class="zh-CN">名称缺失或无法编码时抛出。</span>
	 */
	static byte[] linkField(final String linkTarget, final Charset charset) throws IOException {
		if (StringUtils.isEmpty(linkTarget)) {
			throw new IOException("Missing TAR link target");
		}
		byte[] target = encode(linkTarget, charset);
		return target.length <= TarGlobals.LINK_NAME_BYTES ? target : null;
	}

	/**
	 * <h3 class="en-US">Encode value</h3>
	 * <h3 class="zh-CN">编码数据</h3>
	 *
	 * @param value   <span class="en-US">Encoding value</span>
	 *                <span class="zh-CN">要编码的数据</span>
	 * @param charset <span class="en-US">Charset</span>
	 *                <span class="zh-CN">字符集</span>
	 * @return <span class="en-US">Encoded data bytes</span>
	 * <span class="zh-CN">编码后的数据</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	private static byte[] encode(final String value, final Charset charset) throws IOException {
		ByteBuffer encoded = charset.newEncoder().encode(CharBuffer.wrap(value));
		byte[] bytes = new byte[encoded.remaining()];
		encoded.get(bytes);
		for (byte b : bytes) {
			if (b == 0) {
				throw new IOException("Encoded TAR path contains a NUL byte");
			}
		}
		return bytes;
	}

	/**
	 * <h3 class="en-US">Encode PAX header data</h3>
	 * <h3 class="zh-CN">编码 PAX 头数据</h3>
	 *
	 * @param path         <span class="en-US">Entry path</span>
	 *                     <span class="zh-CN">条目路劲</span>
	 * @param linkPath     <span class="en-US">Link path</span>
	 *                     <span class="zh-CN">链接路径</span>
	 * @param size         <span class="en-US">Entry size</span>
	 *                     <span class="zh-CN">条目大小</span>
	 * @param lastModified <span class="en-US">Last modified</span>
	 *                     <span class="zh-CN">最后修改时间</span>
	 * @param lastAccess   <span class="en-US">Last access timestamp</span>
	 *                     <span class="zh-CN">最后访问时间</span>
	 * @param creation     <span class="en-US">Creation timestamp</span>
	 *                     <span class="zh-CN">创建时间</span>
	 * @return <span class="en-US">Encoded data bytes</span>
	 * <span class="zh-CN">编码后的数据</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	static byte[] encodePaxHeader(final String path, final String linkPath, final String size,
	                              final Instant lastModified, final Instant lastAccess, final Instant creation)
			throws IOException {
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		if (path != null) {
			writePaxRecord(body, "path", path);
		}
		if (linkPath != null) {
			writePaxRecord(body, "linkpath", linkPath);
		}
		if (size != null) {
			writePaxRecord(body, "size", size);
		}
		writePaxTime(body, "mtime", lastModified);
		writePaxTime(body, "atime", lastAccess);
		writePaxTime(body, "LIBARCHIVE.creationtime", creation);
		byte[] header = encodeHeader("PaxHeaders/entry", StandardCharsets.US_ASCII, body.size(),
				Instant.EPOCH, TarGlobals.UNIX_MODE_0644, MemberType.PAX_LOCAL, null);
		int padding = (TarGlobals.LENGTH - body.size() % TarGlobals.LENGTH) % TarGlobals.LENGTH;
		byte[] blocks = Arrays.copyOf(header, header.length + body.size() + padding);
		System.arraycopy(body.toByteArray(), 0, blocks, header.length, body.size());
		return blocks;
	}

	/**
	 * <h3 class="en-US">Write PAX time</h3>
	 * <h3 class="zh-CN">写 PAX 时间</h3>
	 *
	 * @param body    <span class="en-US">Output stream</span>
	 *                <span class="zh-CN">输出流</span>
	 * @param key     <span class="en-US">PAX key</span>
	 *                <span class="zh-CN">键值</span>
	 * @param instant <span class="en-US">Instant timestamp</span>
	 *                <span class="zh-CN">时间戳</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	private static void writePaxTime(final ByteArrayOutputStream body, final String key, final Instant instant)
			throws IOException {
		if (instant != null) {
			String text = BigDecimal.valueOf(instant.getEpochSecond())
					.add(BigDecimal.valueOf(instant.getNano(), 9))
					.stripTrailingZeros()
					.toPlainString();
			writePaxRecord(body, key, text);
		}
	}

	/**
	 * <h3 class="en-US">Write PAX record</h3>
	 * <h3 class="zh-CN">写 PAX 记录</h3>
	 *
	 * @param body  <span class="en-US">Output stream</span>
	 *              <span class="zh-CN">输出流</span>
	 * @param key   <span class="en-US">PAX key</span>
	 *              <span class="zh-CN">键值</span>
	 * @param value <span class="en-US">PAX value</span>
	 *              <span class="zh-CN">数据值</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	static void writePaxRecord(@Nonnull final ByteArrayOutputStream body,
	                           final String key, @Nonnull final String value) throws IOException {
		int available = TarGlobals.MAX_PAX_BODY - body.size();
		if (value.isEmpty()) {
			throw new IOException("Empty PAX " + key);
		}
		if (value.length() > available) {
			throw new IOException("PAX extension body exceeds limit");
		}
		byte[] bytes = encode(value, StandardCharsets.UTF_8);
		// Space, equals sign, and newline each occupy one byte. The keys are ASCII.
		int fixed = 3 + key.length() + bytes.length;
		int length = fixed + 1;
		while (length != fixed + Integer.toString(length).length()) {
			length = fixed + Integer.toString(length).length();
		}
		if (length > available) {
			throw new IOException("PAX extension body exceeds limit");
		}
		body.writeBytes((length + " " + key + "=").getBytes(StandardCharsets.US_ASCII));
		body.writeBytes(bytes);
		body.write('\n');
	}

	/**
	 * <h3 class="en-US">Encode header</h3>
	 * <h3 class="zh-CN">编码数据头</h3>
	 *
	 * @param entryPath    <span class="en-US">Entry path</span>
	 *                     <span class="zh-CN">条目路劲</span>
	 * @param charset      <span class="en-US">Charset</span>
	 *                     <span class="zh-CN">字符集</span>
	 * @param size         <span class="en-US">Entry size</span>
	 *                     <span class="zh-CN">条目大小</span>
	 * @param lastModified <span class="en-US">Last modified</span>
	 *                     <span class="zh-CN">最后修改时间</span>
	 * @param unixMode     <span class="en-US">Unix mode</span>
	 *                     <span class="zh-CN">权限信息</span>
	 * @param memberType   <span class="en-US">Member type</span>
	 *                     <span class="zh-CN">成员类型</span>
	 * @param target       <span class="en-US">Target buffer</span>
	 *                     <span class="zh-CN">目标缓冲区</span>
	 * @return <span class="en-US">Encoded data bytes</span>
	 * <span class="zh-CN">编码后的数据</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	static byte[] encodeHeader(final String entryPath, final Charset charset, final long size,
	                           final Instant lastModified, final int unixMode, final MemberType memberType,
	                           final byte[] target) throws IOException {
		byte[] header = new byte[TarGlobals.LENGTH];
		if (!writePath(header, entryPath, charset)) {
			throw new IOException("Path exceeds ustar name and prefix fields: " + entryPath);
		}
		finishHeader(header, size, lastModified, unixMode, memberType, target);
		return header;
	}

	/**
	 * <h3 class="en-US">Finish header</h3>
	 * <h3 class="zh-CN">完成数据头</h3>
	 *
	 * @param header       <span class="en-US">Header data bytes</span>
	 *                     <span class="zh-CN">数据头</span>
	 * @param size         <span class="en-US">Data size</span>
	 *                     <span class="zh-CN">数据大小</span>
	 * @param lastModified <span class="en-US">Last modified</span>
	 *                     <span class="zh-CN">最后修改时间</span>
	 * @param unixMode     <span class="en-US">Unix mode</span>
	 *                     <span class="zh-CN">权限信息</span>
	 * @param memberType   <span class="en-US">Member type</span>
	 *                     <span class="zh-CN">成员类型</span>
	 * @param target       <span class="en-US">Target buffer</span>
	 *                     <span class="zh-CN">目标缓冲区</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	private static void finishHeader(final byte[] header, final long size, final Instant lastModified,
	                                 final int unixMode, final MemberType memberType, final byte[] target)
			throws IOException {
		int type = unixMode & TarGlobals.UNIX_TYPE_BIT_MASK;
		if (unixMode != -1 && (unixMode < 0 || unixMode > 0xFFFF || (type != 0 && type != memberType.unixType))) {
			throw new IOException("Mode does not match TAR entry type: " + unixMode);
		}

		writeOctal(header, 100, 8, unixMode == -1 ? memberType.defaultMode : unixMode & TarGlobals.UNIX_MODE_BIT_MASK);
		writeOctal(header, 108, 8, 0); // uid
		writeOctal(header, 116, 8, 0); // gid
		writeOctal(header, 124, 12, size);
		writeOctal(header, 136, 12, lastModified.getEpochSecond());
		header[156] = memberType.flag;
		if (target != null) {
			System.arraycopy(target, 0, header, 157, target.length);
		}
		byte[] magic = "ustar".getBytes(StandardCharsets.US_ASCII);
		System.arraycopy(magic, 0, header, 257, magic.length);
		header[263] = '0';
		header[264] = '0';
		writeOctal(header, 329, 8, 0); // device major
		writeOctal(header, 337, 8, 0); // device minor

		checksum(header);
	}

	/**
	 * <h3 class="en-US">Static method for check sum</h3>
	 * <h3 class="zh-CN">静态方法用于检查文件头数据</h3>
	 *
	 * @param header <span class="en-US">Header data bytes</span>
	 *               <span class="zh-CN">数据头</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	static void checksum(final byte[] header) throws IOException {
		Arrays.fill(header, TarGlobals.CHECKSUM_OFFSET, TarGlobals.CHECKSUM_OFFSET + 8, (byte) ' ');
		int sum = 0;
		for (byte value : header) {
			sum += Byte.toUnsignedInt(value);
		}
		// Six octal digits and NUL. The eighth byte stays a space.
		writeOctal(header, TarGlobals.CHECKSUM_OFFSET, 7, sum);
	}

	/**
	 * <h3 class="en-US">Write octal data</h3>
	 * <h3 class="zh-CN">写八进制数据</h3>
	 *
	 * @param block  <span class="en-US">Block data bytes</span>
	 *               <span class="zh-CN">数据块</span>
	 * @param offset <span class="en-US">Offset value</span>
	 *               <span class="zh-CN">偏移值</span>
	 * @param width  <span class="en-US">Data width</span>
	 *               <span class="zh-CN">数据宽度</span>
	 * @param value  <span class="en-US">Data value</span>
	 *               <span class="zh-CN">数据值</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	static void writeOctal(final byte[] block, final int offset, final int width, final long value)
			throws IOException {
		String digits = Long.toOctalString(value);
		if (value < 0 || digits.length() >= width) {
			throw new IOException("Value does not fit ustar field at offset " + offset + ": " + value);
		}
		int end = offset + width - 1;
		int start = end - digits.length();
		Arrays.fill(block, offset, start, (byte) '0');
		byte[] ascii = digits.getBytes(StandardCharsets.US_ASCII);
		System.arraycopy(ascii, 0, block, start, ascii.length);
		block[end] = 0;
	}

	/**
	 * <h2 class="en-US">Enumeration value of the member type</h2>
	 * <h2 class="zh-CN">成员类型枚举值</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	enum MemberType {
		/**
		 * <span class="en-US">Regular file member.</span>
		 * <span class="zh-CN">普通文件成员。</span>
		 */
		FILE('0', TarGlobals.UNIX_TYPE_REGULAR_FILE, TarGlobals.UNIX_MODE_0644),
		/**
		 * <span class="en-US">Directory member.</span>
		 * <span class="zh-CN">目录成员。</span>
		 */
		DIRECTORY('5', TarGlobals.UNIX_TYPE_DIRECTORY, TarGlobals.UNIX_MODE_0755),
		/**
		 * <span class="en-US">Global PAX metadata.</span>
		 * <span class="zh-CN">全局 PAX 元数据。</span>
		 */
		PAX_GLOBAL('g', TarGlobals.UNIX_TYPE_REGULAR_FILE, TarGlobals.UNIX_MODE_0644),
		/**
		 * <span class="en-US">Per-member PAX metadata.</span>
		 * <span class="zh-CN">条目专用 PAX 元数据。</span>
		 */
		PAX_LOCAL('x', TarGlobals.UNIX_TYPE_REGULAR_FILE, TarGlobals.UNIX_MODE_0644),
		/**
		 * <span class="en-US">Hard link to another archive member.</span>
		 * <span class="zh-CN">指向另一归档成员的硬链接。</span>
		 */
		HARD_LINK('1', TarGlobals.UNIX_TYPE_REGULAR_FILE, TarGlobals.UNIX_MODE_0644),
		/**
		 * <span class="en-US">Symbolic link member.</span>
		 * <span class="zh-CN">符号链接成员。</span>
		 */
		SYMBOLIC_LINK('2', TarGlobals.UNIX_TYPE_SYMBOLIC_LINK, TarGlobals.UNIX_MODE_0777);

		/**
		 * <span class="en-US">Type flags</span>
		 * <span class="zh-CN">类型标记</span>
		 */
		final byte flag;
		/**
		 * <span class="en-US">Unix type</span>
		 * <span class="zh-CN">文件类型</span>
		 */
		final int unixType;
		/**
		 * <span class="en-US">Default unix mode</span>
		 * <span class="zh-CN">默认权限</span>
		 */
		final int defaultMode;

		/**
		 * <h3 class="en-US">Constructor method for the enumeration value of the member type</h3>
		 * <h3 class="zh-CN">成员类型枚举值的构造方法</h3>
		 *
		 * @param flag        <span class="en-US">Type flags</span>
		 *                    <span class="zh-CN">类型标记</span>
		 * @param unixType    <span class="en-US">Unix type</span>
		 *                    <span class="zh-CN">文件类型</span>
		 * @param defaultMode <span class="en-US">Default unix mode</span>
		 *                    <span class="zh-CN">默认权限</span>
		 */
		MemberType(final char flag, final int unixType, final int defaultMode) {
			this.flag = (byte) flag;
			this.unixType = unixType;
			this.defaultMode = defaultMode;
		}
	}

	/**
	 * <h2 class="en-US">Tar split volume writer</h2>
	 * <h2 class="zh-CN">Tar 分卷写入工具</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	private static final class TarVolumeWriter {

		/**
		 * <span class="en-US">Tar options</span>
		 * <span class="zh-CN">Tar 选项</span>
		 */
		private final TarOptions options;
		/**
		 * <span class="en-US">Enumeration value of the archive compression framing</span>
		 * <span class="zh-CN">归档压缩架构枚举值</span>
		 */
		private final CompressionFraming framing;
		/**
		 * <span class="en-US">Charset of the entry name</span>
		 * <span class="zh-CN">条目名使用的字符集</span>
		 */
		private final Charset charset;
		/**
		 * <span class="en-US">Registered file bodies</span>
		 * <span class="zh-CN">注册的文件内容</span>
		 */
		private final NavigableMap<Long, FileBody> bodies = new TreeMap<>();
		/**
		 * <span class="en-US">Split volume number</span>
		 * <span class="zh-CN">分卷编号</span>
		 */
		private int number;
		/**
		 * <span class="en-US">Buffer</span>
		 * <span class="zh-CN">缓冲区</span>
		 */
		private final byte[] buffer = new byte[65536];

		/**
		 * <h3 class="en-US">Tar split volume writer</h3>
		 * <h3 class="zh-CN">Tar 分卷写入工具</h3>
		 *
		 * @param options        <span class="en-US">Tar options</span>
		 *                       <span class="zh-CN">Tar 选项</span>
		 * @param charset        <span class="en-US">Charset of the entry name</span>
		 *                       <span class="zh-CN">条目名使用的字符集</span>
		 * @param archiveFraming <span class="en-US">Enumeration value of the archive compression framing</span>
		 *                       <span class="zh-CN">归档压缩架构枚举值</span>
		 * @throws IOException <span class="en-US">Invalid options value</span>
		 *                     <span class="zh-CN">选项参数错误</span>
		 */
		private TarVolumeWriter(@Nonnull final TarOptions options, final Charset charset,
		                        final CompressionFraming archiveFraming) throws IOException {
			if (options.getSplitLength() <= 0) {
				throw new IOException("Missing TAR volume output configuration");
			}
			if (options.getSplitType() != TarOptions.SplitType.STREAM && !options.isSplitFirst()
					&& archiveFraming != CompressionFraming.RAW) {
				throw new IOException("Compressed GNU and PAX volumes require splitFirst");
			}
			this.charset = charset;
			this.options = options;
			this.framing = options.isSplitFirst() ? archiveFraming : CompressionFraming.RAW;
		}

		/**
		 * <h3 class="en-US">Record file</h3>
		 * <h3 class="zh-CN">记录文件</h3>
		 *
		 * @param path  <span class="en-US">File path</span>
		 *              <span class="zh-CN">文件路径</span>
		 * @param start <span class="en-US">Start offset value</span>
		 *              <span class="zh-CN">起始偏移值</span>
		 * @param size  <span class="en-US">Data size</span>
		 *              <span class="zh-CN">数据长度</span>
		 */
		public void recordFile(final String path, final long start, final long size) {
			if (this.options.getSplitType() != TarOptions.SplitType.STREAM) {
				this.bodies.put(start, new FileBody(path, start + size));
			}
		}

		/**
		 * <h3 class="en-US">Build the physical volumes and atomically publish their directory.</h3>
		 * <h3 class="zh-CN">生成物理卷并原子发布卷目录。</h3>
		 *
		 * @param archive  <span class="en-US">Completed staging file containing the source byte stream.</span>
		 *                 <span class="zh-CN">存放完整源字节流的暂存文件。</span>
		 * @param target   <span class="en-US">New directory path for the final volume set.</span>
		 *                 <span class="zh-CN">整组卷的目标目录路径。</span>
		 * @param dataFile <span class="en-US">Data file</span>
		 *                 <span class="zh-CN">数据文件</span>
		 * @return <span class="en-US">Published paths in volume-number order.</span>
		 * <span class="zh-CN">按卷号排列的已发布路径。</span>
		 * @throws IOException <span class="en-US">If the set cannot be written within the limit or published.</span>
		 *                     <span class="zh-CN">无法按大小限制写卷或发布失败时抛出。</span>
		 */
		@Nonnull
		public List<String> publish(@Nonnull final Path archive, final Path target, final DataFile dataFile)
				throws IOException {
			this.number = 0;
			Path parts = Files.createTempDirectory(archive.getParent(), "volumes-");
			try {
				try (RandomAccessFile input = new RandomAccessFile(archive.toFile(), "r")) {
					long position = 0;
					while (position < input.length()) {
						position += this.writeVolume(input, position, parts);
					}
				}
				List<String> publishedVolumes = new ArrayList<>(this.number);
				for (int i = 1; i <= this.number; i++) {
					publishedVolumes.add(target.resolve(this.options.volumeName(i)).toString());
				}
				dataFile.publishArchive(parts, target.toString(), false);
				return publishedVolumes;
			} catch (IOException | RuntimeException failure) {
				try (DirectoryStream<Path> files = Files.newDirectoryStream(parts)) {
					for (Path file : files) {
						Files.delete(file);
					}
				} catch (IOException cleanup) {
					failure.addSuppressed(cleanup);
				}
				try {
					Files.deleteIfExists(parts);
				} catch (IOException cleanup) {
					failure.addSuppressed(cleanup);
				}
				throw failure;
			}
		}

		/**
		 * <h3 class="en-US">Write one span of staged bytes, emitting extra physical volumes when a continuation prefix spans volumes.</h3>
		 * <h3 class="zh-CN">写出一段暂存数据，续卷前缀跨卷时可额外生成物理卷。</h3>
		 *
		 * @param input    <span class="en-US">Staged archive.</span>
		 *                 <span class="zh-CN">暂存归档。</span>
		 * @param position <span class="en-US">First unread byte in the staged file.</span>
		 *                 <span class="zh-CN">暂存文件中首个未读取字节的偏移。</span>
		 * @param parts    <span class="en-US">Directory for unpublished volumes.</span>
		 *                 <span class="zh-CN">存放待发布卷的目录。</span>
		 * @return <span class="en-US">Number of staged bytes consumed, excluding generated headers.</span>
		 * <span class="zh-CN">消耗的暂存字节数，不含生成的卷头。</span>
		 * @throws IOException <span class="en-US">If the volume limit cannot be met or volume I/O fails.</span>
		 *                     <span class="zh-CN">无法满足卷大小限制或卷读写失败时抛出。</span>
		 */
		private long writeVolume(@Nonnull final RandomAccessFile input, final long position, @Nonnull final Path parts)
				throws IOException {
			long limit = this.options.getSplitLength();
			byte[] prefix = this.prefix(position);
			int prefixStart = 0;
			while (true) {
				Path part = parts.resolve(this.options.volumeName(++this.number));
				int prefixLength = prefix.length - prefixStart;
				long capacity = this.framing == CompressionFraming.RAW ? limit - prefixLength : limit;
				long count = Math.min(capacity, input.length() - position);
				while (count > 0) {
					count = this.safeCut(position, count);
					input.seek(position);
					if (this.writeFrame(part, prefix, prefixStart, prefixLength, input, count)) {
						return count;
					}
					// Retrying with fewer input bytes also accounts for codec headers and trailers.
					count /= 2;
				}
				// The reader can finish a control block across physical volumes. Keep its last
				// byte with some logical data so the next switch advances the continuation offset.
				int fragment = (int) Math.min(limit, prefixLength - 1L);
				while (fragment > 0 && !this.writeFrame(part, prefix, prefixStart, fragment, input, 0)) {
					fragment /= 2;
				}
				if (fragment <= 0) {
					throw new IOException("TAR volume size is too small for " + this.framing + ": " + limit);
				}
				prefixStart += fragment;
			}
		}

		/**
		 * <h3 class="en-US">Write a candidate volume and measure its size after closing the encoder.</h3>
		 * <h3 class="zh-CN">写出候选卷，并在关闭编码器后测量其大小。</h3>
		 *
		 * @param part   <span class="en-US">Candidate volume path.</span>
		 *               <span class="zh-CN">候选卷路径。</span>
		 * @param prefix <span class="en-US">Volume control data.</span>
		 *               <span class="zh-CN">卷控制数据。</span>
		 * @param start  <span class="en-US">Offset within the prefix.</span>
		 *               <span class="zh-CN">前缀中的起始偏移。</span>
		 * @param length <span class="en-US">Prefix bytes to include.</span>
		 *               <span class="zh-CN">要写入的前缀字节数。</span>
		 * @param input  <span class="en-US">Staging file positioned at the payload.</span>
		 *               <span class="zh-CN">已定位到待写数据的暂存文件。</span>
		 * @param count  <span class="en-US">Bytes to copy from the staging file.</span>
		 *               <span class="zh-CN">从暂存文件复制的字节数。</span>
		 * @return <span class="en-US">True if the physical file fits the limit.</span>
		 * <span class="zh-CN">物理文件大小未超限时返回 true。</span>
		 * @throws IOException <span class="en-US">If the source is truncated or the volume cannot be written.</span>
		 *                     <span class="zh-CN">源数据截断或卷无法写入时抛出。</span>
		 */
		private boolean writeFrame(final Path part, final byte[] prefix, final int start, final int length,
		                           final RandomAccessFile input, final long count) throws IOException {
			try (OutputStream raw = new BufferedOutputStream(Files.newOutputStream(part));
			     OutputStream output = outputStream(raw, this.framing, this.options.getCompressionLevel())) {
				output.write(prefix, start, length);
				long remaining = count;
				while (remaining > 0) {
					int chunk = (int) Math.min(remaining, this.buffer.length);
					input.readFully(this.buffer, 0, chunk);
					output.write(this.buffer, 0, chunk);
					remaining -= chunk;
				}
			}
			return Files.size(part) <= this.options.getSplitLength();
		}

		/**
		 * <h3 class="en-US">Choose a split point while preserving native header boundaries when possible.</h3>
		 * <h3 class="zh-CN">选择切分位置，尽可能保留原生卷头边界。</h3>
		 *
		 * @param start <span class="en-US">Current staging offset.</span>
		 *              <span class="zh-CN">当前暂存数据偏移。</span>
		 * @param count <span class="en-US">Candidate byte count.</span>
		 *              <span class="zh-CN">候选字节数。</span>
		 * @return <span class="en-US">Number of bytes to try in this volume.</span>
		 * <span class="zh-CN">本卷尝试写入的字节数。</span>
		 */
		private long safeCut(final long start, final long count) {
			if (this.options.getSplitType() == TarOptions.SplitType.STREAM) {
				return count;
			}
			long end = start + count;
			long block = end - end % TarGlobals.LENGTH;
			Map.Entry<Long, FileBody> body = this.bodies.floorEntry(block);
			if (block <= start || (body != null && block < body.getValue().end)) {
				return count;
			}
			return block - start;
		}

		/**
		 * <h3 class="en-US">Build control data for the first volume or a file continuation.</h3>
		 * <h3 class="zh-CN">为首卷或文件续卷构造控制数据。</h3>
		 *
		 * @param position <span class="en-US">Logical start offset of the volume.</span>
		 *                 <span class="zh-CN">卷的逻辑起始偏移。</span>
		 * @return <span class="en-US">Encoded prefix, empty when no control header is needed.</span>
		 * <span class="zh-CN">编码后的前缀，无需控制头时为空。</span>
		 * @throws IOException <span class="en-US">If the control data cannot be encoded.</span>
		 *                     <span class="zh-CN">控制数据无法编码时抛出。</span>
		 */
		private byte[] prefix(final long position) throws IOException {
			TarOptions.SplitType type = this.options.getSplitType();
			if (type == TarOptions.SplitType.STREAM) {
				return new byte[0];
			}
			boolean first = position == 0;
			Map.Entry<Long, FileBody> entry = this.bodies.floorEntry(position);
			if (!first && (entry == null || position >= entry.getValue().end)) {
				return new byte[0];
			}
			String name = first ? "Volume 1" : entry.getValue().name;
			long offset = first ? 0 : position - entry.getKey();
			long remaining = first ? 0 : entry.getValue().end - position;
			if (type == TarOptions.SplitType.GNU) {
				return this.gnuHeader(first, name, offset, remaining);
			}
			return paxHeader(first, name, offset, remaining);
		}

		/**
		 * <h3 class="en-US">Encode GNU volume control data.</h3>
		 * <h3 class="zh-CN">编码 GNU 卷控制数据。</h3>
		 *
		 * @param first     <span class="en-US">True for the initial volume label, false for a continuation.</span>
		 *                  <span class="zh-CN">首卷卷标时为 true，续卷时为 false。</span>
		 * @param name      <span class="en-US">Label or name of the continued file.</span>
		 *                  <span class="zh-CN">卷标或续卷文件名。</span>
		 * @param offset    <span class="en-US">File bytes present in previous volumes.</span>
		 *                  <span class="zh-CN">此前各卷中已存储的该文件字节数。</span>
		 * @param remaining <span class="en-US">File bytes still to come.</span>
		 *                  <span class="zh-CN">该文件尚待存储的字节数。</span>
		 * @return <span class="en-US">Encoded control bytes.</span>
		 * <span class="zh-CN">编码后的控制字节。</span>
		 * @throws IOException <span class="en-US">If encoding fails.</span>
		 *                     <span class="zh-CN">编码失败时抛出。</span>
		 */
		@Nonnull
		private byte[] gnuHeader(final boolean first, final String name, final long offset, final long remaining)
				throws IOException {
			byte[] header = new byte[TarGlobals.LENGTH];
			ByteBuffer encoded = this.charset.newEncoder().encode(CharBuffer.wrap(name));
			encoded.get(header, 0, Math.min(encoded.remaining(), TarGlobals.NAME_BYTES));
			header[156] = (byte) (first ? 'V' : 'M');
			byte[] magic = "ustar  ".getBytes(StandardCharsets.US_ASCII);
			System.arraycopy(magic, 0, header, 257, magic.length);
			writeNumber(header, 124, remaining);
			writeNumber(header, 369, offset);
			TarArchiveOutputStream.checksum(header);
			return header;
		}

		/**
		 * <h3 class="en-US">Encode PAX volume control data.</h3>
		 * <h3 class="zh-CN">编码 PAX 卷控制数据。</h3>
		 *
		 * @param first     <span class="en-US">True for the initial volume label, false for a continuation.</span>
		 *                  <span class="zh-CN">首卷卷标时为 true，续卷时为 false。</span>
		 * @param name      <span class="en-US">Label or name of the continued file.</span>
		 *                  <span class="zh-CN">卷标或续卷文件名。</span>
		 * @param offset    <span class="en-US">File bytes present in previous volumes.</span>
		 *                  <span class="zh-CN">此前各卷中已存储的该文件字节数。</span>
		 * @param remaining <span class="en-US">File bytes still to come.</span>
		 *                  <span class="zh-CN">该文件尚待存储的字节数。</span>
		 * @return <span class="en-US">Encoded control bytes.</span>
		 * <span class="zh-CN">编码后的控制字节。</span>
		 * @throws IOException <span class="en-US">If encoding fails.</span>
		 *                     <span class="zh-CN">编码失败时抛出。</span>
		 */
		@Nonnull
		private static byte[] paxHeader(final boolean first, final String name, final long offset, final long remaining)
				throws IOException {
			ByteArrayOutputStream body = new ByteArrayOutputStream();
			if (first) {
				TarArchiveOutputStream.writePaxRecord(body, "GNU.volume.label", name);
			} else {
				TarArchiveOutputStream.writePaxRecord(body, "GNU.volume.filename", name);
				TarArchiveOutputStream.writePaxRecord(body, "GNU.volume.offset", Long.toString(offset));
				TarArchiveOutputStream.writePaxRecord(body, "GNU.volume.size", Long.toString(remaining));
			}
			byte[] global = TarArchiveOutputStream.encodeHeader("GlobalHead", StandardCharsets.US_ASCII, body.size(), Instant.EPOCH,
					-1, TarArchiveOutputStream.MemberType.PAX_GLOBAL, null);
			int padding = (TarGlobals.LENGTH - body.size() % TarGlobals.LENGTH) % TarGlobals.LENGTH;
			int partOffset = global.length + body.size() + padding;
			byte[] prefix = Arrays.copyOf(global, partOffset + (first ? 0 : TarGlobals.LENGTH));
			System.arraycopy(body.toByteArray(), 0, prefix, global.length, body.size());
			if (!first) {
				byte[] part = TarArchiveOutputStream.encodeHeader("GNUFileParts/part", StandardCharsets.US_ASCII, 0, Instant.EPOCH,
						-1, TarArchiveOutputStream.MemberType.FILE, null);
				writeNumber(part, 124, remaining);
				TarArchiveOutputStream.checksum(part);
				System.arraycopy(part, 0, prefix, partOffset, part.length);
			}
			return prefix;
		}

		/**
		 * <h3 class="en-US">Encode a nonnegative number in a twelve-byte TAR field, using binary encoding beyond the octal limit.</h3>
		 * <h3 class="zh-CN">将非负数编码到十二个字节的 TAR 字段，超过八进制上限时采用二进制。</h3>
		 *
		 * @param header <span class="en-US">Destination header block.</span>
		 *               <span class="zh-CN">目标头块。</span>
		 * @param offset <span class="en-US">Field offset in the header.</span>
		 *               <span class="zh-CN">字段在头块中的偏移。</span>
		 * @param value  <span class="en-US">Number to encode.</span>
		 *               <span class="zh-CN">待编码的数值。</span>
		 * @throws IOException <span class="en-US">If the octal representation cannot be written.</span>
		 *                     <span class="zh-CN">无法写入八进制表示时抛出。</span>
		 */
		private static void writeNumber(final byte[] header, final int offset, final long value) throws IOException {
			if (value <= TarGlobals.MAX_OCT_11) {
				TarArchiveOutputStream.writeOctal(header, offset, 12, value);
			} else {
				Arrays.fill(header, offset, offset + 12, (byte) 0);
				header[offset] = (byte) 0x80;
				ByteBuffer.wrap(header).putLong(offset + 4, value);
			}
		}
	}

	/**
	 * <h2 class="en-US">Logical extent of a regular file body for constructing volume continuations.</h2>
	 * <h2 class="zh-CN">用于构造续卷信息的普通文件正文逻辑范围。</h2>
	 *
	 * @param name <span class="en-US">Member path in the logical archive.</span>
	 *             <span class="zh-CN">逻辑归档中的条目路径。</span>
	 * @param end  <span class="en-US">Exclusive logical end offset of the payload.</span>
	 *             <span class="zh-CN">正文末尾的排他逻辑偏移。</span>
	 */
	private record FileBody(String name, long end) {
		/**
		 * <h3 class="en-US">Record the member name and exclusive end of its body.</h3>
		 * <h3 class="zh-CN">记录条目名称及正文末尾的排他偏移。</h3>
		 *
		 * @param name <span class="en-US">Member path.</span>
		 *             <span class="zh-CN">条目路径。</span>
		 * @param end  <span class="en-US">First logical byte after the body.</span>
		 *             <span class="zh-CN">正文之后的首个逻辑字节偏移。</span>
		 */
		private FileBody {
		}
	}
}
