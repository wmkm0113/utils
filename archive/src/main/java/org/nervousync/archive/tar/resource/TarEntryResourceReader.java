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

package org.nervousync.archive.tar.resource;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.enumerations.OverrideMode;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.tar.io.TarSplitInputStream;
import org.nervousync.archive.zip.io.BoundedInputStream;
import org.nervousync.commons.Globals;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.Charset;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * <h2 class="en-US">Tar entry resource reader implement class</h2>
 * <h2 class="zh-CN">Tar 条目资源读取器实现类</h2>
 *
 * <p class="en-US">Reads one indexed regular member. Use each reader from one thread at a time.</p>
 * <p class="zh-CN">读取一个已建立索引的普通文件条目。同一读取器一次由一个线程使用。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarEntryResourceReader implements ResourceReader {

	/**
	 * <span class="en-US">Data file</span>
	 * <span class="zh-CN">数据文件</span>
	 */
	private final DataFile dataFile;
	/**
	 * <span class="en-US">Enumeration value of the compression framing</span>
	 * <span class="zh-CN">压缩架构枚举值</span>
	 */
	private final CompressionFraming framing;
	/**
	 * <span class="en-US">Tar options</span>
	 * <span class="zh-CN">Tar 选项</span>
	 */
	private final TarOptions options;
	/**
	 * <span class="en-US">Charset</span>
	 * <span class="zh-CN">字符集</span>
	 */
	private final Charset charset;
	/**
	 * <span class="en-US">Split archive file paths list</span>
	 * <span class="zh-CN">分卷文件路径列表</span>
	 */
	private final List<String> volumePaths;
	/**
	 * <span class="en-US">Archive entry metadata</span>
	 * <span class="zh-CN">条目元数据</span>
	 */
	private final ArchiveEntry metadata;
	/**
	 * <span class="en-US">Entry offset</span>
	 * <span class="zh-CN">条目偏移值</span>
	 */
	private final long offset;
	/**
	 * <span class="en-US">Opened input stream</span>
	 * <span class="zh-CN">打开的输入流</span>
	 */
	private InputStream openedStream = null;
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed = false;

	/**
	 * <h3 class="en-US">Constructor method for the tar entry resource reader implement class</h3>
	 * <h3 class="zh-CN">Tar 条目资源读取器实现类的构造方法</h3>
	 *
	 * @param dataFile    <span class="en-US">Data file</span>
	 *                    <span class="zh-CN">数据文件</span>
	 * @param framing     <span class="en-US">Enumeration value of the compression framing</span>
	 *                    <span class="zh-CN">压缩架构枚举值</span>
	 * @param options     <span class="en-US">Tar options</span>
	 *                    <span class="zh-CN">Tar 选项</span>
	 * @param metadata    <span class="en-US">Archive entry metadata</span>
	 *                    <span class="zh-CN">条目元数据</span>
	 * @param offset      <span class="en-US">Entry offset</span>
	 *                    <span class="zh-CN">条目偏移值</span>
	 * @param charset     <span class="en-US">Charset</span>
	 *                    <span class="zh-CN">字符集</span>
	 * @param volumePaths <span class="en-US">Split archive file paths list</span>
	 *                    <span class="zh-CN">分卷文件路径列表</span>
	 */
	public TarEntryResourceReader(@Nonnull final DataFile dataFile, @Nonnull final CompressionFraming framing,
	                              @Nonnull final TarOptions options, final ArchiveEntry metadata, final long offset,
	                              final Charset charset, final List<String> volumePaths) {
		this.dataFile = Objects.requireNonNull(dataFile, "dataFile");
		this.framing = Objects.requireNonNull(framing, "framing");
		this.options = Objects.requireNonNull(options, "options");
		this.charset = charset;
		this.volumePaths = volumePaths == null ? List.of() : List.copyOf(volumePaths);
		this.metadata = metadata;
		this.offset = offset;
	}

	/**
	 * <h3 class="en-US">Open the indexed regular member's stored payload, bounded by its indexed size.</h3>
	 * <h3 class="zh-CN">打开索引中普通文件条目的正文，并将读取限制在索引记录的长度内。</h3>
	 *
	 * @return <span class="en-US">A stream starting at the member body. Only one stream may be opened per reader.</span>
	 *         <span class="zh-CN">从条目正文起点开始的流。每个读取器只允许打开一次。</span>
	 * @throws IOException <span class="en-US">If the reader is closed or used, or the member cannot be located.</span>
	 *                     <span class="zh-CN">读取器已关闭、已打开过流或无法定位条目时抛出。</span>
	 */
	@Override
	public InputStream openStream() throws IOException {
		if (this.closed) {
			throw new IOException("Current reader was closed! ");
		}
		if (this.openedStream != null) {
			throw new IOException("TAR entry stream is already open");
		}
		try {
			FileInputStream fileStream =
					(this.framing == CompressionFraming.RAW && !this.options.isSplitArchive())
							? this.dataFile.inputStream()
							: null;
			if (fileStream != null) {
				this.openedStream = new TarSplitInputStream(this.dataFile.filePath(), fileStream);
				FileChannel channel = fileStream.getChannel();
				if (this.offset > channel.size()) {
					throw new EOFException("TAR entry offset is past end of file");
				}
				channel.position(this.offset);
			} else {
				List<String> volumePaths;
				if (this.volumePaths.isEmpty()) {
					volumePaths = TarAdaptor.volumePaths(this.dataFile, this.options);
				} else {
					volumePaths = this.volumePaths;
				}
				this.openedStream = new TarSplitInputStream(this.dataFile, this.framing, this.options, this.charset, volumePaths);
				TarAdaptor.discardFully(this.openedStream, this.offset, new byte[Globals.DEFAULT_BUFFER_SIZE]);
			}
			return new BoundedInputStream(this.openedStream, this.metadata.getUncompressedSize(), true);
		} catch (IOException e) {
			if (this.openedStream != null) {
				try {
					this.close();
				} catch (IOException ex) {
					e.addSuppressed(ex);
				}
			}
			throw e;
		}
	}

	/**
	 * <h3 class="en-US">Extract this regular member using the destination and overwrite policy.</h3>
	 * <h3 class="zh-CN">按目标路径和覆盖策略解压当前普通文件条目。</h3>
	 *
	 * @param destination <span class="en-US">Destination file path.</span>
	 *                    <span class="zh-CN">目标文件路径。</span>
	 * @param options <span class="en-US">Extraction and metadata policies.</span>
	 *                <span class="zh-CN">解压与元数据策略。</span>
	 * @throws IOException <span class="en-US">If the member cannot be read or the destination cannot be prepared or written.</span>
	 *                     <span class="zh-CN">条目不可读或目标无法准备或写入时抛出。</span>
	 */
	@Override
	public void extract(final Path destination, final ExtractOptions options) throws IOException {
		this.extract(destination, options, null);
	}

	/**
	 * <h3 class="en-US">Extract a regular member, optionally using a stream already positioned at its body.</h3>
	 * <h3 class="zh-CN">解压普通文件条目，可使用已定位到正文的输入流。</h3>
	 *
	 * @param destination <span class="en-US">Destination file path.</span>
	 *                    <span class="zh-CN">目标文件路径。</span>
	 * @param options <span class="en-US">Directory, overwrite and metadata policies.</span>
	 *                <span class="zh-CN">目录创建、覆盖和元数据策略。</span>
	 * @param inputStream <span class="en-US">Bounded stream covering exactly this member, or null to open it from the archive. A stream used for copying is closed.</span>
	 *                    <span class="zh-CN">恰好覆盖此条目的限长流，传入 null 时从归档打开。用于复制正文的流在复制结束时关闭。</span>
	 * @return <span class="en-US">True if the destination was published, false if the overwrite policy skipped it.</span>
	 *         <span class="zh-CN">已写入目标文件时返回 true，覆盖策略跳过该文件时返回 false。</span>
	 * @throws IOException <span class="en-US">If the reader or metadata is invalid, the input size differs, or extraction fails.</span>
	 *                     <span class="zh-CN">读取器状态或元数据无效、输入长度不匹配或解压失败时抛出。</span>
	 */
	public boolean extract(final Path destination, final ExtractOptions options, final BoundedInputStream inputStream)
			throws IOException {
		Objects.requireNonNull(destination, "destination");
		Objects.requireNonNull(options, "options");
		if (this.closed || this.openedStream != null) {
			throw new IOException("TAR reader is closed or already opened");
		}
		if (this.metadata == null || this.metadata.getEntryType() != EntryType.FILE) {
			throw new IOException("Regular TAR entry metadata is required for extraction");
		}
		if (inputStream != null && inputStream.remaining() != this.metadata.getUncompressedSize()) {
			throw new IOException("TAR entry stream and index size differ");
		}

		Path target = destination.toAbsolutePath().normalize();
		Path parent = target.getParent();
		if (parent == null) {
			throw new IOException("Destination must name a file");
		}
		ArchiveFile.validateParentComponents(target.getRoot(), target);
		if (options.isCreateDirectories()) {
			Files.createDirectories(parent);
		}
		if (!Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Missing target directory");
		}

		if (skipTarget(target, options)) {
			return false;
		}

		Path temporary = Files.createTempFile(parent, ".nervousync-tar-", ".tmp");
		try {
			try (InputStream input = (inputStream == null) ? this.openStream() : inputStream;
			     OutputStream output = Files.newOutputStream(temporary)) {
				input.transferTo(output);
			}
			applyMetadata(temporary, this.metadata, options);
			ArchiveFile.validateParentComponents(target.getRoot(), target);
			if (skipTarget(target, options)) {
				return false;
			}
			if (options.getOverrideMode() == OverrideMode.NEVER) {
				try {
					Files.move(temporary, target);
				} catch (FileAlreadyExistsException ignore) {
					return false;
				}
			} else {
				try {
					Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} catch (AtomicMoveNotSupportedException exception) {
					Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
				}
			}
			return true;
		} finally {
			Files.deleteIfExists(temporary);
		}
	}

	/**
	 * <h3 class="en-US">Get the indexed member path.</h3>
	 * <h3 class="zh-CN">获取索引记录的条目路径。</h3>
	 *
	 * @return <span class="en-US">Path recorded in the entry metadata.</span>
	 *         <span class="zh-CN">条目元数据中记录的路径。</span>
	 */
	@Override
	public String path() {
		return this.metadata.getEntryPath();
	}

	/**
	 * <h3 class="en-US">Close the underlying member stream if it was opened.</h3>
	 * <h3 class="zh-CN">关闭已打开的条目输入流。</h3>
	 *
	 * @throws IOException <span class="en-US">If closing the underlying stream fails.</span>
	 *                     <span class="zh-CN">关闭底层流失败时抛出。</span>
	 */
	@Override
	public void close() throws IOException {
		if (this.closed) {
			return;
		}
		this.closed = true;
		if (this.openedStream != null) {
			this.openedStream.close();
		}
	}

	/**
	 * <h3 class="en-US">Apply metadata</h3>
	 * <h3 class="zh-CN">处理元数据</h3>
	 *
	 * @param target  <span class="en-US">Target file</span>
	 *                <span class="zh-CN">目标文件</span>
	 * @param entry   <span class="en-US">Entry information</span>
	 *                <span class="zh-CN">条目信息</span>
	 * @param options <span class="en-US">Extract options</span>
	 *                <span class="zh-CN">释放选项</span>
	 * @throws IOException <span class="en-US">If an error occurs when apply metadata</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public static void applyMetadata(@Nonnull final Path target, @Nonnull final ArchiveEntry entry,
	                                 @Nonnull final ExtractOptions options) throws IOException {
		if (options.isPreserveTimestamp()) {
			applyTimestamps(target, entry);
		}

		if (options.isPreservePermissions() && entry.getUnixMode() >= 0) {
			PosixFileAttributeView view =
					Files.getFileAttributeView(target, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
			if (view != null) {
				EnumSet<PosixFilePermission> permissions = EnumSet.noneOf(PosixFilePermission.class);
				for (PosixFilePermission permission : PosixFilePermission.values()) {
					if ((entry.getUnixMode() & (0x100 >> permission.ordinal())) != 0) {
						permissions.add(permission);
					}
				}
				view.setPermissions(permissions);
			}
		}
	}

	/**
	 * <h3 class="en-US">Apply timestamps</h3>
	 * <h3 class="zh-CN">处理时间戳</h3>
	 *
	 * @param target <span class="en-US">Target file</span>
	 *               <span class="zh-CN">目标文件</span>
	 * @param entry  <span class="en-US">Entry information</span>
	 *               <span class="zh-CN">条目信息</span>
	 * @throws IOException <span class="en-US">If an error occurs when apply timestamps</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public static void applyTimestamps(@Nonnull final Path target, @Nonnull final ArchiveEntry entry)
			throws IOException {
		BasicFileAttributeView fileAttributeView =
				Files.getFileAttributeView(target, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
		if (fileAttributeView != null) {
			fileAttributeView.setTimes(FileTime.from(entry.getLastModified()),
					Optional.ofNullable(entry.getLastAccessTime()).map(FileTime::from).orElse(null),
					Optional.ofNullable(entry.getCreationTime()).map(FileTime::from).orElse(null));
		}
	}

	/**
	 * <h3 class="en-US">Check whether the target should be skipped</h3>
	 * <h3 class="zh-CN">检查是否需要跳过目标</h3>
	 *
	 * @param target  <span class="en-US">Target file</span>
	 *                <span class="zh-CN">目标文件</span>
	 * @param options <span class="en-US">Extract options</span>
	 *                <span class="zh-CN">释放选项</span>
	 * @return <span class="en-US">Check result</span>
	 * <span class="zh-CN">检查结果</span>
	 * @throws IOException <span class="en-US">If an error occurs when check</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private boolean skipTarget(final Path target, final ExtractOptions options) throws IOException {
		if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Destination is not a regular file: " + target);
		}
		return ArchiveFile.existsTarget(target, options.getOverrideMode(), this.metadata.getLastModified());
	}
}
