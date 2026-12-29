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

package org.nervousync.archive;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.adaptor.ArchiveAdaptor;
import org.nervousync.archive.core.CommitListener;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.core.ResourceWriter;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.ContainerFormat;
import org.nervousync.archive.enumerations.OverrideMode;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.io.TarArchiveInputStream;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.archive.zip.ZipAdaptor;
import org.nervousync.archive.zip.ZipOptions;
import org.nervousync.archive.zip.io.ZipArchiveInputStream;
import org.nervousync.enumerations.archive.OpenMode;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * <h2 class="en-US">Archive file</h2>
 * <h2 class="zh-CN">归档文件</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class ArchiveFile implements AutoCloseable {

	/**
	 * <span class="en-US">Archive adaptor</span>
	 * <span class="zh-CN">归档适配器</span>
	 */
	private final ArchiveAdaptor adaptor;
	/**
	 * <span class="en-US">Rollback requested flag</span>
	 * <span class="zh-CN">请求回滚标记</span>
	 */
	private boolean rollbackRequested = false;
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed = false;
	/**
	 * <span class="en-US">Whether an archive commit is in progress</span>
	 * <span class="zh-CN">正在执行归档提交</span>
	 */
	private boolean committing;

	/**
	 * <h3 class="en-US">Private constructor method for the archive file</h3>
	 * <h3 class="zh-CN">归档文件的私有构造方法</h3>
	 *
	 * @param adaptor <span class="en-US">Archive adaptor</span>
	 *                <span class="zh-CN">归档适配器</span>
	 */
	private ArchiveFile(@Nonnull final ArchiveAdaptor adaptor) {
		this.adaptor = Objects.requireNonNull(adaptor);
	}

	/**
	 * <h3 class="en-US">Static method for initialize Zip archive file</h3>
	 * <h3 class="zh-CN">静态方法用于初始化 Zip 文件</h3>
	 *
	 * @param dataFile   <span class="en-US">Data file</span>
	 *                   <span class="zh-CN">数据文件</span>
	 * @param zipOptions <span class="en-US">ZIP options</span>
	 *                   <span class="zh-CN">ZIP 选项</span>
	 * @return <span class="en-US">Archive file instance object</span>
	 * <span class="zh-CN">归档文件实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when open archive file</span>
	 *                     <span class="zh-CN">打开归档文件出错</span>
	 */
	@Nonnull
	public static ArchiveFile zipFile(final DataFile dataFile, final ZipOptions zipOptions)
			throws IOException {
		return zipFile(dataFile, ArchiveOptions.newBuilder().build(), zipOptions);
	}

	/**
	 * <h3 class="en-US">Static method for initialize Zip archive file</h3>
	 * <h3 class="zh-CN">静态方法用于初始化 Zip 文件</h3>
	 *
	 * @param dataFile   <span class="en-US">Data file</span>
	 *                   <span class="zh-CN">数据文件</span>
	 * @param options    <span class="en-US">Archive options</span>
	 *                   <span class="zh-CN">归档选项</span>
	 * @param zipOptions <span class="en-US">ZIP options</span>
	 *                   <span class="zh-CN">ZIP 选项</span>
	 * @return <span class="en-US">Archive file instance object</span>
	 * <span class="zh-CN">归档文件实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when open archive file</span>
	 *                     <span class="zh-CN">打开归档文件出错</span>
	 */
	@Nonnull
	public static ArchiveFile zipFile(@Nonnull final DataFile dataFile, @Nonnull final ArchiveOptions options,
	                                  @Nonnull final ZipOptions zipOptions) throws IOException {
		return new ArchiveFile(new ZipAdaptor(dataFile, options, zipOptions));
	}

	/**
	 * <h3 class="en-US">Open a forward-only ZIP entry reader</h3>
	 *
	 * <p class="en-US">The reader takes ownership of the source. Call getNextEntry() before reading each entry.</p>
	 *
	 * <h3 class="zh-CN">打开顺序读取 ZIP 条目的输入流</h3>
	 *
	 * <p class="zh-CN">读取器接管输入流。读取每个条目的正文前应调用 getNextEntry()。</p>
	 *
	 * @param source <span class="en-US">ZIP source, closed when the reader is closed</span>
	 *               <span class="zh-CN">ZIP 输入流，随读取器一同关闭</span>
	 * @return <span class="en-US">Reader positioned before the first ZIP entry</span>
	 *         <span class="zh-CN">位于首个 ZIP 条目前的顺序读取器</span>
	 */
	@Nonnull
	public static ZipArchiveInputStream zipStream(final InputStream source) {
		return zipStream(source, ArchiveOptions.newBuilder().build());
	}

	/**
	 * <h3 class="en-US">Open a forward-only ZIP entry reader</h3>
	 *
	 * <p class="en-US">The reader takes ownership of the source. Call getNextEntry() before reading each entry.</p>
	 *
	 * <h3 class="zh-CN">打开顺序读取 ZIP 条目的输入流</h3>
	 *
	 * <p class="zh-CN">读取器接管输入流。读取每个条目的正文前应调用 getNextEntry()。</p>
	 *
	 * @param source <span class="en-US">ZIP source, closed when the reader is closed</span>
	 *               <span class="zh-CN">ZIP 输入流，随读取器一同关闭</span>
	 * @param options <span class="en-US">Options controlling this operation</span>
	 *                <span class="zh-CN">操作使用的配置</span>
	 * @return <span class="en-US">Reader positioned before the first ZIP entry</span>
	 *         <span class="zh-CN">位于首个 ZIP 条目前的顺序读取器</span>
	 */
	@Nonnull
	public static ZipArchiveInputStream zipStream(final InputStream source, final ArchiveOptions options) {
		return new ZipArchiveInputStream(source, options);
	}

	/** Opens a forward-only reader on an uncompressed TAR byte stream. */
	@Nonnull
	public static TarArchiveInputStream tarStream(final InputStream source) {
		return tarStream(source, ArchiveOptions.newBuilder().build());
	}

	/** Opens a TAR entry reader with the supplied charset, limits and strictness. */
	@Nonnull
	public static TarArchiveInputStream tarStream(final InputStream source, final ArchiveOptions options) {
		return new TarArchiveInputStream(source, options);
	}

	/**
	 * <h3 class="en-US">Open a TAR archive using the data file's mode. READ indexes the entries. CREATE stages new entries and publishes a split set as a directory on commit.</h3>
	 * <h3 class="zh-CN">按数据文件的模式打开 TAR。READ 建立条目索引；CREATE 暂存新条目，分卷归档在提交时作为目录发布。</h3>
	 *
	 * @param dataFile   <span class="en-US">Archive file, a volume for reading, or the destination for creation.</span>
	 *                   <span class="zh-CN">归档文件、用于读取的卷文件或新建目标。</span>
	 * @param options    <span class="en-US">Indexing, extraction and resource-limit settings.</span>
	 *                   <span class="zh-CN">归档索引、解压和资源限制选项。</span>
	 * @param tarOptions <span class="en-US">TAR layout, volume discovery or creation settings, and member compression.</span>
	 *                   <span class="zh-CN">TAR 布局、分卷发现或创建配置，以及条目正文压缩选项。</span>
	 * @param framing    <span class="en-US">Archive compression: RAW, GZIP, BZIP2_STREAM or XZ. With splitFirst enabled it applies to each volume.</span>
	 *                   <span class="zh-CN">归档压缩格式，可选 RAW、GZIP、BZIP2_STREAM 或 XZ。启用 splitFirst 时逐卷应用。</span>
	 * @return <span class="en-US">The opened TAR archive.</span>
	 * <span class="zh-CN">已打开的 TAR 归档。</span>
	 * @throws IllegalArgumentException <span class="en-US">If the archive framing is unsupported.</span>
	 *                                  <span class="zh-CN">归档压缩格式不受支持时抛出。</span>
	 * @throws IOException              <span class="en-US">If opening the data file, discovering volumes or indexing the archive fails.</span>
	 *                                  <span class="zh-CN">打开数据文件、发现卷或建立索引失败时抛出。</span>
	 */
	@Nonnull
	public static ArchiveFile tarFile(final DataFile dataFile, final ArchiveOptions options,
	                                  final TarOptions tarOptions, @Nonnull final CompressionFraming framing)
			throws IOException {
		ArchiveDescriptor descriptor;
		switch (Objects.requireNonNull(framing, "framing")) {
			case GZIP:
				descriptor = new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_GZ);
				break;
			case BZIP2_STREAM:
				descriptor = new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_BZ2);
				break;
			case XZ:
				descriptor = new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR_XZ);
				break;
			case RAW:
				descriptor = new ArchiveDescriptor(ContainerFormat.TAR, CompressionDescriptor.TAR);
				break;
			default:
				throw new IllegalArgumentException("Unknown framing: " + framing);
		}
		return new ArchiveFile(new TarAdaptor(dataFile, options, tarOptions, descriptor));
	}

	/**
	 * <h3 class="en-US">Get the archive entry</h3>
	 * <h3 class="zh-CN">获取归档条目</h3>
	 *
	 * @param entryPath <span class="en-US">Entry path</span>
	 *                  <span class="zh-CN">条目路径</span>
	 * @return <span class="en-US">Archive entry</span>
	 * <span class="zh-CN">归档条目</span>
	 */
	@Nonnull
	public Optional<ArchiveEntry> entry(final String entryPath) {
		return this.adaptor.entry(entryPath);
	}

	/**
	 * <h3 class="en-US">List the indexed ZIP or TAR member paths in archive order.</h3>
	 * <h3 class="zh-CN">按归档顺序列出已建立索引的 ZIP 或 TAR 条目路径。</h3>
	 *
	 * @return <span class="en-US">An independent list including explicit directories and repeated paths.</span>
	 * <span class="zh-CN">独立的路径列表，包含显式目录并保留重复路径。</span>
	 */
	@Nonnull
	public List<String> entryList() {
		return this.adaptor.entryList();
	}

	/**
	 * <h3 class="en-US">Add file to current archive file</h3>
	 * <h3 class="zh-CN">添加文件到当前压缩包</h3>
	 *
	 * @param entryPath <span class="en-US">Entry path</span>
	 *                  <span class="zh-CN">条目路径</span>
	 * @param filePath  <span class="en-US">The target path</span>
	 *                  <span class="zh-CN">目标地址</span>
	 * @param comment   <span class="en-US">Comment string</span>
	 *                  <span class="zh-CN">批注信息</span>
	 * @return <span class="en-US">Current archive file instance object</span>
	 * <span class="zh-CN">当前归档文件实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when add file to archive file</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public ArchiveFile addFile(final String entryPath, final String filePath, final String comment) throws IOException {
		try (ResourceWriter writer = this.openWriter(entryPath, comment).orElseThrow()) {
			writer.write(filePath);
			writer.finish();
		} catch (Exception e) {
			throw ArchiveException.wrap(0x0000001A0390L, e);
		}
		return this;
	}

	/**
	 * <h3 class="en-US">Add folder to current archive file</h3>
	 * <h3 class="zh-CN">添加文件夹到当前压缩包</h3>
	 *
	 * @param rootPath   <span class="en-US">Entry root path</span>
	 *                   <span class="zh-CN">条目根路径</span>
	 * @param folderPath <span class="en-US">Folder path</span>
	 *                   <span class="zh-CN">文件夹路径</span>
	 * @return <span class="en-US">Current archive file instance object</span>
	 * <span class="zh-CN">当前归档文件实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when add folder to archive file</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public ArchiveFile addDirectory(final String rootPath, final String folderPath) throws IOException {
		this.ensureWritable();
		this.adaptor.addDirectory(rootPath, folderPath);
		return this;
	}

	/**
	 * <h3 class="en-US">Extract to the target path</h3>
	 * <h3 class="zh-CN">释放到目标地址</h3>
	 *
	 * @param path    <span class="en-US">The target path</span>
	 *                <span class="zh-CN">目标地址</span>
	 * @param options <span class="en-US">Extract options</span>
	 *                <span class="zh-CN">解压选项</span>
	 * @throws IOException <span class="en-US">If an error occurs when extract files</span>
	 *                     <span class="zh-CN">释放文件执行中出错</span>
	 */
	public void extract(final Path path, final ExtractOptions options) throws IOException {
		this.adaptor.extract(path, options);
	}

	/**
	 * <h3 class="en-US">Get the resource reader of the given archive entry</h3>
	 * <h3 class="zh-CN">获取指定条目的资源读取器</h3>
	 *
	 * @param entry <span class="en-US">The given archive entry</span>
	 *              <span class="zh-CN">指定归档条目</span>
	 * @return <span class="en-US">Resource reader instance object</span>
	 * <span class="zh-CN">资源读取器实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public Optional<ResourceReader> openReader(final ArchiveEntry entry) throws IOException {
		return this.adaptor.openReader(entry);
	}

	/**
	 * <h3 class="en-US">Get the resource writer of the given archive entry</h3>
	 * <h3 class="zh-CN">获取指定条目的资源写入器</h3>
	 *
	 * @param entryPath <span class="en-US">The entry path</span>
	 *                  <span class="zh-CN">条目路径</span>
	 * @param comment   <span class="en-US">Comment string</span>
	 *                  <span class="zh-CN">批注信息</span>
	 * @return <span class="en-US">Resource writer instance object</span>
	 * <span class="zh-CN">资源写入器实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public Optional<ResourceWriter> openWriter(final String entryPath, final String comment) throws IOException {
		this.ensureWritable();
		return this.adaptor.openWriter(entryPath, comment);
	}

	/**
	 * <h3 class="en-US">Remove the given archive entry</h3>
	 * <h3 class="zh-CN">删除指定条目</h3>
	 *
	 * @param archiveEntry <span class="en-US">The given archive entry</span>
	 *                     <span class="zh-CN">指定归档条目</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public ArchiveFile remove(final ArchiveEntry archiveEntry) throws IOException {
		this.ensureWritable();
		this.adaptor.remove(archiveEntry);
		return this;
	}

	/**
	 * <h3 class="en-US">Stage a rename of an indexed ZIP or TAR file or directory tree in an EDIT session.</h3>
	 * <h3 class="zh-CN">在 EDIT 会话中暂存已索引的 ZIP 或 TAR 文件或目录树重命名。</h3>
	 *
	 * @param sourcePath <span class="en-US">Current indexed path.</span>
	 *                   <span class="zh-CN">当前索引路径。</span>
	 * @param targetPath <span class="en-US">New archive path.</span>
	 *                   <span class="zh-CN">新的归档内路径。</span>
	 * @throws IOException <span class="en-US">If the format, entry type, or pending changes prevent renaming.</span>
	 *                     <span class="zh-CN">归档格式、条目类型或待提交修改阻止重命名时抛出。</span>
	 */
	public ArchiveFile renameEntry(final String sourcePath, final String targetPath) throws IOException {
		this.ensureWritable();
		this.adaptor.renameEntry(sourcePath, targetPath);
		return this;
	}

	/**
	 * <h3 class="en-US">Merge the split archive file</h3>
	 * <h3 class="zh-CN">合并分卷文件</h3>
	 *
	 * @param target <span class="en-US">The target path</span>
	 *               <span class="zh-CN">目标地址</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public void merge(@Nonnull final Path target) throws IOException {
		this.adaptor.merge(target);
	}

	/**
	 * <h3 class="en-US">Merge the source volumes into a single archive on a caller-owned stream.</h3>
	 * <h3 class="zh-CN">将源分卷合并为单个归档并写入调用方持有的输出流。</h3>
	 *
	 * @param outputStream <span class="en-US">Destination positioned at the start of the archive. Flushed on success and left open.</span>
	 *                     <span class="zh-CN">位于归档起点的目标输出流。成功时刷新，由调用方关闭。</span>
	 * @throws IOException <span class="en-US">If merging is unsupported or reading or writing fails. The destination may contain partial output.</span>
	 *                     <span class="zh-CN">不支持合并或读写失败时抛出。目标流中可能已有部分数据。</span>
	 */
	public void merge(@Nonnull final OutputStream outputStream) throws IOException {
		this.adaptor.merge(outputStream);
	}

	@Override
	public void close() throws Exception {
		this.ensureOutsideCommit();
		if (this.closed) {
			return;
		}

		this.closed = true;

		try (ArchiveAdaptor adaptor = this.adaptor) {
			if (adaptor.openMode() == OpenMode.READ || this.rollbackRequested) {
				return;
			}
			try {
				adaptor.commit(null);
			} catch (IOException | RuntimeException e) {
				this.rollbackRequested = true;
				try {
					adaptor.rollback();
				} catch (Exception rollbackFailure) {
					if (rollbackFailure != e) {
						e.addSuppressed(rollbackFailure);
					}
				}
				throw ArchiveException.propagate(0x0000001A0398L, e);
			}
		}
	}

	/**
	 * <h3 class="en-US">Commit the modify</h3>
	 * <h3 class="zh-CN">提交修改</h3>
	 *
	 * @param listener <span class="en-US">Commit listener</span>
	 *                 <span class="zh-CN">提交监听器</span>
	 * @throws IOException <span class="en-US">If an error occurs when commit modify</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public void commit(final CommitListener listener) throws IOException {
		this.ensureWritable();
		Objects.requireNonNull(listener, "listener");
		if (this.adaptor.openMode() == OpenMode.READ) {
			throw new ArchiveException(0x0000001A0244L);
		}
		this.committing = true;
		try {
			this.adaptor.commit(listener);
		} catch (IOException | RuntimeException failure) {
			this.rollbackRequested = true;
			try {
				this.adaptor.rollback();
			} catch (Exception cleanup) {
				failure.addSuppressed(cleanup);
			}
			throw ArchiveException.propagate(0x0000001A03A3L, failure);
		} finally {
			this.committing = false;
		}
	}

	/**
	 * <h3 class="en-US">Rollback the modify</h3>
	 * <h3 class="zh-CN">回滚修改</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when rollback modify</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public void rollback() throws IOException {
		this.ensureOutsideCommit();
		if (this.closed) {
			throw new ArchiveException(0x0000001A0046L);
		}
		this.rollbackRequested = true;
		this.adaptor.rollback();
	}

	/**
	 * <h3 class="en-US">Check weather the target path was existed</h3>
	 * <h3 class="zh-CN">检查目标路径是否已经存在</h3>
	 *
	 * @param target       <span class="en-US">Target path</span>
	 *                     <span class="zh-CN">目标路径</span>
	 * @param mode         <span class="en-US">Override mode</span>
	 *                     <span class="zh-CN">覆盖模式</span>
	 * @param lastModified <span class="en-US">Last modified</span>
	 *                     <span class="zh-CN">最后修改时间</span>
	 * @return <span class="en-US">Check result</span>
	 * <span class="zh-CN">检查结果</span>
	 * @throws IOException <span class="en-US">If an error occurs when check target existed</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public static boolean existsTarget(final Path target, final OverrideMode mode, final Instant lastModified)
			throws IOException {
		if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
			switch (mode) {
				case NEVER:
					return true;
				case ALWAYS:
					return false;
				case NEWER:
					return !Files.getLastModifiedTime(target, LinkOption.NOFOLLOW_LINKS).toInstant().isBefore(lastModified);
				default:
					throw new ArchiveException(0x0000001A002EL, mode);
			}
		}
		return false;
	}

	/**
	 * <h3 class="en-US">Validate parent component</h3>
	 * <h3 class="zh-CN">验证父目录</h3>
	 *
	 * @param root   <span class="en-US">Root path</span>
	 *               <span class="zh-CN">根路径</span>
	 * @param target <span class="en-US">Target path</span>
	 *               <span class="zh-CN">目标路径</span>
	 * @throws IOException <span class="en-US">If an error occurs when validate parent component</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public static void validateParentComponents(final Path root, final Path target) throws IOException {
		Path normalizedRoot = root.toAbsolutePath().normalize();
		Path normalizedTarget = target.toAbsolutePath().normalize();

		if (!normalizedTarget.startsWith(normalizedRoot)) {
			throw new ArchiveException(0x0000001A003AL, normalizedRoot);
		}

		if (Files.isSymbolicLink(normalizedRoot) || !Files.isDirectory(normalizedRoot, LinkOption.NOFOLLOW_LINKS)) {
			throw new ArchiveException(0x0000001A003BL, normalizedRoot);
		}

		Path parent = normalizedTarget.getParent();
		if (parent == null) {
			throw new ArchiveException(0x0000001A003CL, normalizedTarget);
		}

		Path current = normalizedRoot;
		for (Path component : normalizedRoot.relativize(parent)) {
			current = current.resolve(component);
			if (!Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
				continue;
			}
			if (Files.isSymbolicLink(current) || !Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
				throw new ArchiveException(0x0000001A003DL, current);
			}
		}
	}

	/**
	 * <h3 class="en-US">Reject changes during a commit</h3>
	 *
	 * <h3 class="zh-CN">提交期间拒绝修改归档</h3>
	 *
	 * @throws IOException <span class="en-US">If a commit is already in progress</span>
	 *                     <span class="zh-CN">已有提交正在进行时抛出</span>
	 */
	private void ensureOutsideCommit() throws IOException {
		if (this.committing) {
			throw new ArchiveException(0x0000001A0207L);
		}
	}

	/**
	 * <h3 class="en-US">Ensure current file is writable</h3>
	 * <h3 class="zh-CN">确认文件可写</h3>
	 *
	 * @throws IOException <span class="en-US">File is not writable</span>
	 *                     <span class="zh-CN">文件不可写</span>
	 */
	private void ensureWritable() throws IOException {
		this.ensureOutsideCommit();
		if (this.closed) {
			throw new ArchiveException(0x0000001A0046L);
		}
		if (this.rollbackRequested) {
			throw new ArchiveException(0x0000001A0049L, "ROLLBACK_REQUESTED");
		}
	}
}
