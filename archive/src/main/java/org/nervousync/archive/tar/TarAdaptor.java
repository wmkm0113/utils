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

package org.nervousync.archive.tar;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.ArchiveDescriptor;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.DataFile;
import org.nervousync.archive.adaptor.ArchiveAdaptor;
import org.nervousync.archive.core.CommitListener;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.core.ResourceWriter;
import org.nervousync.archive.enumerations.*;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.options.ArchiveLimit;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.tar.io.TarArchiveInputStream;
import org.nervousync.archive.tar.io.TarSplitInputStream;
import org.nervousync.archive.tar.io.TarArchiveOutputStream;
import org.nervousync.archive.tar.resource.TarEntryResourceReader;
import org.nervousync.archive.tar.resource.TarEntryResourceWriter;
import org.nervousync.archive.zip.io.BoundedInputStream;
import org.nervousync.commons.Globals;
import org.nervousync.enumerations.archive.OpenMode;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.StringUtils;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/**
 * <h2 class="en-US">TAR adaptor</h2>
 * <h2 class="zh-CN">TAR 适配器</h2>
 *
 * <p class="en-US">Indexes readable TAR members and stages new archives for publication. Access to a shared adaptor must be coordinated by the caller.</p>
 * <p class="zh-CN">为可读 TAR 成员建立索引，并暂存待发布的新归档。多线程共享同一适配器时由调用方协调访问。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarAdaptor extends ArchiveAdaptor {

	/**
	 * <span class="en-US">Data file</span>
	 * <span class="zh-CN">数据文件</span>
	 */
	private final DataFile dataFile;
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
	 * <span class="en-US">Enumeration value of the compression framing</span>
	 * <span class="zh-CN">压缩架构枚举值</span>
	 */
	private final ArchiveDescriptor descriptor;
	/**
	 * <span class="en-US">Entry data offset mapping table</span>
	 * <span class="zh-CN">条目数据偏移映射表</span>
	 */
	private final Map<String, Long> dataOffsets = new HashMap<>();
	/**
	 * <span class="en-US">Resolved TAR member names in header order, including duplicates.</span>
	 * <span class="zh-CN">按文件头顺序保存解析后的 TAR 条目名，保留重复项。</span>
	 */
	private final List<String> memberPaths = new ArrayList<>();
	/**
	 * <span class="en-US">Split archive file paths list</span>
	 * <span class="zh-CN">分卷文件路径列表</span>
	 */
	private final List<String> volumePaths;
	/**
	 * <span class="en-US">Registered entry resource writer</span>
	 * <span class="zh-CN">注册的条目写入器</span>
	 */
	private final Map<String, TarEntryResourceWriter> writers = new LinkedHashMap<>();
	/**
	 * <span class="en-US">Queued entry path replacements</span>
	 * <span class="zh-CN">暂存的条目重命名映射</span>
	 */
	private final Map<String, String> renames = new LinkedHashMap<>();
	/**
	 * <span class="en-US">Whether the TAR member index is available</span>
	 * <span class="zh-CN">条目索引是否已建立</span>
	 */
	private boolean indexed = false;
	/**
	 * <span class="en-US">Failure recorded while building the member index</span>
	 * <span class="zh-CN">建立索引时记录的异常</span>
	 */
	private IOException indexFailure;
	/**
	 * <span class="en-US">Output temporary directory</span>
	 * <span class="zh-CN">输出临时目录</span>
	 */
	private Path tempDirectory = null;
	/**
	 * <span class="en-US">Committed flag</span>
	 * <span class="zh-CN">提交标记</span>
	 */
	private boolean committed = false;
	/**
	 * <span class="en-US">Whether an archive commit is in progress</span>
	 * <span class="zh-CN">正在执行归档提交</span>
	 */
	private boolean committing;
	/**
	 * <span class="en-US">Rolled back flag</span>
	 * <span class="zh-CN">回滚标记</span>
	 */
	private boolean rolledBack = false;
	/**
	 * <span class="en-US">Closed flag</span>
	 * <span class="zh-CN">关闭标记</span>
	 */
	private boolean closed = false;

	/**
	 * <h3 class="en-US">Constructor method for the TAR adaptor</h3>
	 * <h3 class="zh-CN">TAR 适配器的构造方法</h3>
	 *
	 * @param dataFile   <span class="en-US">Data file</span>
	 *                   <span class="zh-CN">数据文件</span>
	 * @param options    <span class="en-US">Archive options</span>
	 *                   <span class="zh-CN">归档选项</span>
	 * @param tarOptions <span class="en-US">Tar options</span>
	 *                   <span class="zh-CN">Tar 选项</span>
	 * @param descriptor <span class="en-US">Archive descriptor</span>
	 *                   <span class="zh-CN">归档描述器</span>
	 * @throws IOException <span class="en-US">If an error occurs when open archive file</span>
	 *                     <span class="zh-CN">打开归档文件出错</span>
	 */
	public TarAdaptor(@Nonnull final DataFile dataFile, @Nonnull final ArchiveOptions options,
	                  @Nonnull final TarOptions tarOptions, @Nonnull final ArchiveDescriptor descriptor)
			throws IOException {
		super(dataFile.filePath(), dataFile.openMode());
		this.dataFile = dataFile;
		this.options = options;
		this.tarOptions = tarOptions;
		this.descriptor = descriptor;
		if (dataFile.openMode() == OpenMode.READ) {
			this.volumePaths = TarAdaptor.volumePaths(dataFile, tarOptions);
			this.ensureIndex();
		} else {
			this.volumePaths = List.of();
			if (dataFile.openMode() == OpenMode.CREATE && tarOptions.isSplitArchive()
					&& dataFile instanceof LocalDataFile) {
				// LocalDataFile opens a new, empty regular file. Release it before publishing a directory here.
				Path reservation = Path.of(dataFile.filePath());
				dataFile.close();
				if (!Files.isRegularFile(reservation, LinkOption.NOFOLLOW_LINKS) || Files.size(reservation) != 0) {
					throw new IOException("Expected an empty CREATE reservation: " + reservation);
				}
				Files.delete(reservation);
			}
		}
	}

	@Override
	protected void prepareIndex() {
		try {
			this.ensureIndex();
		} catch (IOException failure) {
			throw new UncheckedIOException(failure);
		}
	}

	@Override
	@Nonnull
	public List<String> entryList() {
		this.prepareIndex();
		return new ArrayList<>(this.memberPaths);
	}

	/**
	 * <h3 class="en-US">Open a bounded reader for an indexed regular file.</h3>
	 * <h3 class="zh-CN">为已建立索引的普通文件打开限长读取器。</h3>
	 *
	 * @param archiveEntry <span class="en-US">Entry whose path identifies the indexed file.</span>
	 *                     <span class="zh-CN">按路径定位索引项的条目。</span>
	 * @return <span class="en-US">A reader, or an empty result for a missing entry, a non-file entry or an unknown offset.</span>
	 * <span class="zh-CN">条目读取器；条目不存在、不是普通文件或缺少偏移时返回空。</span>
	 * @throws IOException <span class="en-US">If the adaptor is closed.</span>
	 *                     <span class="zh-CN">适配器已关闭时抛出。</span>
	 */
	@Override
	public Optional<ResourceReader> openReader(final ArchiveEntry archiveEntry) throws IOException {
		Objects.requireNonNull(archiveEntry, "archiveEntry");
		if (this.closed) {
			throw new IOException("TAR adaptor is closed");
		}
		this.ensureIndex();
		ArchiveEntry indexedEntry = this.entries.get(archiveEntry.getEntryPath());
		long offset = this.dataOffsets.getOrDefault(archiveEntry.getEntryPath(), Globals.DEFAULT_VALUE_LONG);
		if (indexedEntry == null || indexedEntry.getEntryType() != EntryType.FILE
				|| offset == Globals.DEFAULT_VALUE_LONG) {
			return Optional.empty();
		}
		return Optional.of(
				new TarEntryResourceReader(this.dataFile, this.descriptor.compression().framing(),
						this.tarOptions, indexedEntry,
						offset, this.options.getCharset(), this.volumePaths));
	}

	/**
	 * <h3 class="en-US">Register a writer that stages one member for commit.</h3>
	 * <h3 class="zh-CN">登记一个在提交前暂存条目的写入器。</h3>
	 *
	 * @param entryPath <span class="en-US">Relative path in the archive.</span>
	 *                  <span class="zh-CN">归档内相对路径。</span>
	 * @param comment   <span class="en-US">Ignored for TAR members.</span>
	 *                  <span class="zh-CN">TAR 条目忽略此参数。</span>
	 * @return <span class="en-US">A writer for the normalized path.</span>
	 * <span class="zh-CN">规范化路径对应的写入器。</span>
	 * @throws IOException <span class="en-US">If writing is unavailable, the path is invalid or staging fails.</span>
	 *                     <span class="zh-CN">当前状态不可写、路径无效或暂存失败时抛出。</span>
	 */
	@Override
	@Nonnull
	public synchronized Optional<ResourceWriter> openWriter(final String entryPath, final String comment)
			throws IOException {
		this.checkWriteMode();
		return Optional.of(this.registerWriter(this.writerName(entryPath)));
	}

	/**
	 * <h3 class="en-US">Stage a directory tree, preserving supported file and link types.</h3>
	 * <h3 class="zh-CN">暂存目录树，保留支持的文件与链接类型。</h3>
	 *
	 * @param rootPath   <span class="en-US">Archive path prefix, or an empty string for the archive root.</span>
	 *                   <span class="zh-CN">归档内路径前缀，空字符串表示归档根。</span>
	 * @param folderPath <span class="en-US">Source directory on disk.</span>
	 *                   <span class="zh-CN">磁盘上的源目录。</span>
	 * @throws IOException <span class="en-US">If writing is unavailable or the tree cannot be staged.</span>
	 *                     <span class="zh-CN">当前状态不可写或目录树无法暂存时抛出。</span>
	 */
	@Override
	public synchronized void addDirectory(final String rootPath, final String folderPath) throws IOException {
		this.checkWriteMode();
		Path folder = FileUtils.getFile(folderPath).toPath();
		if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Expected a TAR source directory: " + folder);
		}

		Path source = folder.toRealPath();
		Path prefix = StringUtils.isEmpty(rootPath)
				? Path.of("")
				: relativeTarPath(source, rootPath, false).normalize();

		Path destination = Path.of(this.getFilePath()).toAbsolutePath();
		Path parent = destination.getParent().toRealPath();
		Path target = parent.resolve(destination.getFileName());

		List<TarEntryResourceWriter> added = new ArrayList<>();
		try {
			Files.walkFileTree(source, new SimpleFileVisitor<>() {
				/**
				 * <span class="en-US">Prior regular files grouped by file key for hard-link detection.</span>
				 * <span class="zh-CN">按文件键分组的已暂存普通文件，用于识别硬链接。</span>
				 */
				private final Map<Object, Map<Path, ArchiveEntry>> firstFiles = new HashMap<>();

				/** {@inheritDoc} */
				@Override
				@Nonnull
				public FileVisitResult preVisitDirectory(@Nonnull final Path dir,
				                                         @Nonnull final BasicFileAttributes attributes)
						throws IOException {
					if (tempDirectory != null && dir.equals(parent.resolve(tempDirectory.getFileName()))) {
						return FileVisitResult.SKIP_SUBTREE;
					}
					if (!dir.equals(source) || !prefix.toString().isEmpty()) {
						stage(dir, attributes);
					}
					return FileVisitResult.CONTINUE;
				}

				/** {@inheritDoc} */
				@Override
				@Nonnull
				public FileVisitResult visitFile(@Nonnull final Path file,
				                                 @Nonnull final BasicFileAttributes attributes) throws IOException {
					if (!file.equals(target)) {
						stage(file, attributes);
					}
					return FileVisitResult.CONTINUE;
				}

				/**
				 * <h3 class="en-US">Stage one directory-tree item under its archive path.</h3>
				 * <h3 class="zh-CN">按归档路径暂存目录树中的一项。</h3>
				 *
				 * @param item <span class="en-US">Source path.</span>
				 *             <span class="zh-CN">源路径。</span>
				 * @param attributes <span class="en-US">Attributes observed during traversal.</span>
				 *                   <span class="zh-CN">遍历时读取的属性。</span>
				 * @throws IOException <span class="en-US">If the name conflicts or staging fails.</span>
				 *                     <span class="zh-CN">名称冲突或暂存失败时抛出。</span>
				 */
				private void stage(final Path item, final BasicFileAttributes attributes) throws IOException {
					String name = writerName(prefix.resolve(source.relativize(item)).toString());
					TarEntryResourceWriter existing = writers.get(name);
					if (existing != null && !existing.isAborted()) {
						throw new IOException("TAR entry already registered: " + name);
					}

					TarEntryResourceWriter writer = registerWriter(name);
					added.add(writer);
					if (attributes.isRegularFile()) {
						stageRegularFile(item, attributes, writer);
					} else {
						writer.write(item);
						writer.finish();
					}
				}

				/**
				 * <h3 class="en-US">Stage file data once and use a hard link for repeated references to the same source file.</h3>
				 * <h3 class="zh-CN">同一源文件只暂存一次正文，再次遇到时写入硬链接。</h3>
				 *
				 * @param file <span class="en-US">Source file.</span>
				 *             <span class="zh-CN">源文件。</span>
				 * @param attributes <span class="en-US">Source file attributes.</span>
				 *                   <span class="zh-CN">源文件属性。</span>
				 * @param writer <span class="en-US">Writer registered for this member.</span>
				 *               <span class="zh-CN">当前条目的写入器。</span>
				 * @throws IOException <span class="en-US">If identifying or staging the file fails.</span>
				 *                     <span class="zh-CN">识别文件或暂存失败时抛出。</span>
				 */
				private void stageRegularFile(final Path file, final BasicFileAttributes attributes,
				                              final TarEntryResourceWriter writer) throws IOException {
					Map<Path, ArchiveEntry> candidates =
							this.firstFiles.computeIfAbsent(attributes.fileKey(), ignored -> new HashMap<>());
					for (Map.Entry<Path, ArchiveEntry> candidate : candidates.entrySet()) {
						if (Files.isSameFile(candidate.getKey(), file)) {
							writer.writeHardLink(candidate.getValue());
							writer.finish();
							return;
						}
					}
					writer.write(file);
					writer.finish();

					ArchiveEntry entry = writer.sourceMetadata();
					if (entry.getEntryType() == EntryType.FILE) {
						candidates.put(file, entry);
					}
				}
			});
		} catch (IOException | RuntimeException failure) {
			for (TarEntryResourceWriter writer : added) {
				try {
					writer.discard();
					writers.remove(writer.path(), writer);
				} catch (IOException cleanup) {
					failure.addSuppressed(cleanup);
				}
			}
			throw failure;
		}
	}

	/**
	 * <h3 class="en-US">Extract indexed entries below the destination in READ mode.</h3>
	 * <h3 class="zh-CN">在 READ 模式下将索引中的条目解压到目标目录。</h3>
	 *
	 * @param path    <span class="en-US">Extraction root directory.</span>
	 *                <span class="zh-CN">解压根目录。</span>
	 * @param options <span class="en-US">Directory creation, overwrite, link and metadata policies.</span>
	 *                <span class="zh-CN">目录创建、覆盖、链接和元数据策略。</span>
	 * @throws IOException <span class="en-US">If the archive is unreadable, a destination is unsafe or extraction fails.</span>
	 *                     <span class="zh-CN">归档不可读、目标路径不安全或解压失败时抛出。</span>
	 */
	@Override
	public void extract(final Path path, final ExtractOptions options) throws IOException {
		Objects.requireNonNull(options, "options");
		if (this.closed || this.openMode() != OpenMode.READ) {
			throw new IOException("TAR is not open for reading");
		}

		Path root = path.toAbsolutePath().normalize();
		if (root.getParent() != null) {
			ArchiveFile.validateParentComponents(root.getRoot(), root);
		}
		if (options.isCreateDirectories()) {
			Files.createDirectories(root);
		}
		if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Missing or invalid extraction root: " + root);
		}

		List<ArchiveEntry> ordered = new ArrayList<>(this.entries.values());
		ordered.sort(Comparator.comparingLong(entry -> this.dataOffsets.get(entry.getEntryPath())));

		List<Map.Entry<Path, ArchiveEntry>> directories = new ArrayList<>();
		List<Map.Entry<Path, ArchiveEntry>> files = new ArrayList<>();
		Map<Path, ArchiveEntry> symbolicLinks = new LinkedHashMap<>();
		Map<Path, List<Map.Entry<Path, ArchiveEntry>>> linksBySource = new LinkedHashMap<>();
		Set<Path> claimed = new HashSet<>();
		Set<Path> sources = new HashSet<>();

		if (this.tarOptions.isSplitArchive()) {
			for (String part : this.volumePaths) {
				sources.add(Path.of(part).toRealPath());
			}
		} else {
			sources.add(Path.of(this.dataFile.filePath()).toRealPath());
		}

		for (ArchiveEntry entry : ordered) {
			try {
				Path target = extractionTarget(root, entry.getEntryPath());
				if (target.equals(root) && entry.getEntryType() == EntryType.DIRECTORY) {
					continue;
				}
				if (target.equals(root) || Files.isSymbolicLink(target)
						|| (Files.exists(target) && sources.contains(target.toRealPath()))) {
					throw new IOException("Invalid TAR destination: " + target);
				}
				Path linkSource = null;
				boolean symbolic = entry.getEntryType() == EntryType.SYMBOLIC_LINK && options.isAllowSymbolicLinks();
				if (symbolic) {
					relativeTarPath(root, entry.getLinkTarget(), true);
				} else if (entry.getEntryType() == EntryType.HARD_LINK && options.isAllowHardLinks()) {
					linkSource = extractionTarget(root, entry.getLinkTarget());
				} else if (entry.getEntryType() != EntryType.FILE && entry.getEntryType() != EntryType.DIRECTORY) {
					throw new IOException("TAR entry type is disabled: " + entry.getEntryPath());
				}
				if (!claimed.add(target)) {
					throw new IOException("Ambiguous TAR destination: " + target);
				}

				if (symbolic) {
					symbolicLinks.put(target, entry);
				} else if (linkSource != null) {
					linksBySource.computeIfAbsent(linkSource, key -> new ArrayList<>()).add(Map.entry(target, entry));
				} else if (entry.getEntryType() == EntryType.DIRECTORY) {
					directories.add(Map.entry(target, entry));
				} else {
					files.add(Map.entry(target, entry));
				}
			} catch (IOException | InvalidPathException failure) {
				if (options.getUnsafePolicy() != UnsafePolicy.SKIP) {
					throw new IOException("Invalid TAR entry: " + entry.getEntryPath(), failure);
				}
			}
		}

		directories.sort(Comparator.comparingInt(item -> item.getKey().getNameCount()));
		List<Map.Entry<Path, ArchiveEntry>> restore = new ArrayList<>();
		for (Map.Entry<Path, ArchiveEntry> item : directories) {
			Path target = item.getKey();
			try {
				if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)
						&& !Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
					throw new IOException("Directory destination is not a directory: " + target);
				}
				if (ArchiveFile.existsTarget(target, options.getOverrideMode(), item.getValue().getLastModified())) {
					continue;
				}
				if (options.isCreateDirectories()) {
					Files.createDirectories(target);
				}
				if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
					restore.add(item);
				}
			} catch (IOException failure) {
				if (!options.isContinueOnError()) {
					throw failure;
				}
			}
		}

		Deque<Path> published = new ArrayDeque<>();
		if (!files.isEmpty()) {
			try (InputStream input =
					     new TarSplitInputStream(this.dataFile, this.descriptor.compression().framing(),
							     this.tarOptions, this.options.getCharset(), this.volumePaths)) {
				byte[] buffer = new byte[Globals.DEFAULT_BUFFER_SIZE];
				long position = 0L;

				for (Map.Entry<Path, ArchiveEntry> item : files) {
					ArchiveEntry entry = item.getValue();
					long offset = this.dataOffsets.get(entry.getEntryPath());
					if (offset < position) {
						throw new IOException("Overlapping TAR index");
					}

					discardFully(input, offset - position, buffer);
					BoundedInputStream body = new BoundedInputStream(input, entry.getUncompressedSize());
					try (TarEntryResourceReader reader =
							     new TarEntryResourceReader(this.dataFile, this.descriptor.compression().framing(),
									     this.tarOptions, entry, offset, this.options.getCharset(), this.volumePaths)) {
						if (reader.extract(item.getKey(), options, body) && linksBySource.containsKey(item.getKey())) {
							published.addLast(item.getKey());
						}
					} catch (IOException failure) {
						if (!options.isContinueOnError()) {
							throw failure;
						}
					}

					discardFully(body, body.remaining(), buffer);
					position = offset + entry.getUncompressedSize();
				}
			}
		}

		while (!published.isEmpty()) {
			Path source = published.removeFirst();
			for (Map.Entry<Path, ArchiveEntry> link : linksBySource.remove(source)) {
				Path destination = link.getKey();
				try {
					if (createHardLink(root, source, destination, link.getValue(), options)
							&& linksBySource.containsKey(destination)) {
						published.addLast(destination);
					}
				} catch (IOException failure) {
					if (!options.isContinueOnError()) {
						throw failure;
					}
				}
			}
		}

		if (!linksBySource.isEmpty() && options.getUnsafePolicy() != UnsafePolicy.SKIP) {
			throw new IOException("Unresolved TAR hard link source: " + linksBySource.keySet().iterator().next());
		}

		for (Map.Entry<Path, ArchiveEntry> link : symbolicLinks.entrySet()) {
			Path destination = link.getKey();
			Path parent = destination.getParent();
			ArchiveEntry entry = link.getValue();
			Path source;

			try {
				ArchiveFile.validateParentComponents(root, destination);
				if (options.isCreateDirectories()) {
					Files.createDirectories(parent);
				}
				if (!Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS)) {
					throw new IOException("Missing symbolic link directory: " + parent);
				}

				Path relative = relativeTarPath(root, entry.getLinkTarget(), true);
				source = resolveSymbolicSource(root, destination, relative, symbolicLinks.keySet());
			} catch (IOException failure) {
				if (options.isContinueOnError()) {
					continue;
				}
				throw failure;
			}

			if (source == null) {
				if (options.getUnsafePolicy() == UnsafePolicy.SKIP) {
					continue;
				}
				throw new IOException("Invalid TAR symbolic link target: " + entry.getLinkTarget());
			}

			try {
				publishLink(root, source, destination, entry, options);
			} catch (IOException failure) {
				if (!options.isContinueOnError()) {
					throw failure;
				}
			}
		}

		for (int index = restore.size() - 1; index >= 0; index--) {
			Map.Entry<Path, ArchiveEntry> item = restore.get(index);
			try {
				ArchiveFile.validateParentComponents(root, item.getKey());
				if (!Files.isDirectory(item.getKey(), LinkOption.NOFOLLOW_LINKS)) {
					throw new IOException("Directory changed: " + item.getKey());
				}
				TarEntryResourceReader.applyMetadata(item.getKey(), item.getValue(), options);
			} catch (IOException failure) {
				if (!options.isContinueOnError()) {
					throw failure;
				}
			}
		}
	}

	/**
	 * <h3 class="en-US">Entry removal is currently a no-op for TAR.</h3>
	 * <h3 class="zh-CN">当前 TAR 实现忽略条目删除请求。</h3>
	 *
	 * @param archiveEntry <span class="en-US">Entry supplied for removal.</span>
	 *                     <span class="zh-CN">请求删除的条目。</span>
	 * @throws IOException <span class="en-US">Declared by the adaptor contract; the current TAR implementation performs no I/O.</span>
	 *                     <span class="zh-CN">适配器接口声明的异常；当前 TAR 实现不执行 I/O。</span>
	 */
	@Override
	public void remove(final ArchiveEntry archiveEntry) throws IOException {
		throw new ArchiveException(0x0000001A004FL);
	}

	/**
	 * <h3 class="en-US">Commit staged CREATE entries. A split set is published atomically as a new directory. Single-archive EDIT sessions can publish staged renames.</h3>
	 * <h3 class="zh-CN">提交 CREATE 模式下暂存的条目。分卷作为新目录原子发布。单卷 EDIT 会话可以提交已暂存的重命名。</h3>
	 *
	 * @throws IOException <span class="en-US">If the mode or state prevents commit, a limit is exceeded, or writing or publication fails.</span>
	 *                     <span class="zh-CN">模式或状态不允许提交、超出限制、写入或发布失败时抛出。</span>
	 */
	@Override
	public synchronized void commit(final CommitListener listener) throws IOException {
		this.ensureOutsideCommit();
		this.committing = true;
		try {
			this.commitStaged(listener);
		} finally {
			this.committing = false;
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
			throw new IOException("TAR commit already in progress");
		}
	}

	/**
	 * <h3 class="en-US">Publish the staged TAR changes</h3>
	 *
	 * <h3 class="zh-CN">提交已暂存的 TAR 修改</h3>
	 *
	 * @param listener <span class="en-US">Commit progress and cancellation listener</span>
	 *                 <span class="zh-CN">提交进度和取消监听器</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void commitStaged(final CommitListener listener) throws IOException {
		if (this.committed) {
			return;
		}
		if (this.closed || this.rolledBack || this.openMode == OpenMode.READ) {
			throw new IOException("TAR archive is not open for commit");
		}
		if (this.openMode == OpenMode.EDIT && this.renames.isEmpty()
				&& this.writers.values().stream().allMatch(TarEntryResourceWriter::isAborted)) {
			this.committed = true;
			return;
		}
		if (this.openMode != OpenMode.CREATE && this.renames.isEmpty()) {
			throw new IOException("TAR writing requires CREATE mode");
		}
		Path target = Path.of(this.getFilePath()).toAbsolutePath();
		if (this.tempDirectory == null) {
			this.tempDirectory = Files.createTempDirectory(target.getParent(), ".nervousync-tar-");
		}
		Path temporary = this.tempDirectory.resolve("archive.tmp");
		TarArchiveOutputStream output =
				new TarArchiveOutputStream(temporary.toString(), this.options, this.tarOptions,
						this.descriptor.compression().framing());
		try (output) {
			if (!this.renames.isEmpty()) {
				this.writeRenamedEntries(output, listener);
			}
			long storedTotal = 0;
			ArchiveLimit limit = this.options.getArchiveLimit();
			long entryCount = 0L, totalBytes = 0L;
			for (TarEntryResourceWriter writer : this.writers.values()) {
				if (writer.isAborted()) {
					continue;
				}
				Path payload = writer.finishedPayload();
				long size = writer.getInputSize();
				if (++entryCount > limit.getMaxEntries() || size > limit.getMaxEntryBytes()
						|| size > limit.getMaxTotalBytes() - totalBytes) {
					throw new IOException("TAR write limit exceeded: " + writer.path());
				}
				ArchiveEntry metadata = writer.sourceMetadata();
				EntryType type = metadata == null ? EntryType.FILE : metadata.getEntryType();
				String linkPath = writer.linkTarget();
				if (linkPath != null && linkPath.length() > limit.getMaxNameCharacters()) {
					throw new IOException("TAR link target exceeds name limit: " + writer.path());
				}
				long storedBudget = Math.min(limit.getMaxEntryBytes(), limit.getMaxTotalBytes() - storedTotal);
				long storedSize = Files.size(payload);
				if (storedSize > storedBudget) {
					throw new IOException("Stored TAR entry exceeds archive limit: " + writer.path());
				}
				output.writeEntry(type, writer.path(), linkPath, payload, storedSize, writer.lastModified(),
						metadata == null ? null : metadata.getLastAccessTime(),
						metadata == null ? null : metadata.getCreationTime(),
						metadata == null ? -1 : metadata.getUnixMode(), listener);

				totalBytes += size;
				storedTotal += storedSize;
			}
			output.finish();
		}
		this.dataFile.close();
		output.publish(target, this.dataFile);
		this.committed = true;
	}

	/**
	 * <h3 class="en-US">Cancel the pending write and remove its staging files.</h3>
	 * <h3 class="zh-CN">取消待提交的写入并清理暂存文件。</h3>
	 *
	 * @throws IOException <span class="en-US">If the archive was committed or cleanup fails.</span>
	 *                     <span class="zh-CN">归档已提交或清理失败时抛出。</span>
	 */
	@Override
	public synchronized void rollback() throws IOException {
		this.ensureOutsideCommit();
		if (this.committed) {
			throw new IOException("TAR archive has already been committed");
		}
		this.rolledBack = true;
		this.clearTempDirectory();
	}

	/**
	 * <h3 class="en-US">Close the data file and clear staging resources. Call commit first to publish pending entries.</h3>
	 * <h3 class="zh-CN">关闭数据文件并清理暂存资源。要发布待写条目，须先调用 commit。</h3>
	 *
	 * @throws Exception <span class="en-US">If cleanup or closing the data file fails.</span>
	 *                   <span class="zh-CN">清理资源或关闭数据文件失败时抛出。</span>
	 */
	@Override
	public synchronized void close() throws Exception {
		this.ensureOutsideCommit();
		this.closed = true;
		try (this.dataFile) {
			this.clearTempDirectory();
		}
	}

	/**
	 * <h3 class="en-US">Discover matching physical volumes and apply the configured path ordering.</h3>
	 * <h3 class="zh-CN">发现匹配的物理卷并按配置排序。</h3>
	 *
	 * @param dataFile <span class="en-US">Data provider used to discover sibling volumes.</span>
	 *                 <span class="zh-CN">用于发现同目录卷的数据文件。</span>
	 * @param options  <span class="en-US">Split-volume pattern and optional comparator.</span>
	 *                 <span class="zh-CN">分卷正则及可选比较器。</span>
	 * @return <span class="en-US">An immutable list in read order, empty for a single archive.</span>
	 * <span class="zh-CN">按读取顺序排列的不可变列表，单卷归档返回空列表。</span>
	 * @throws IOException <span class="en-US">If discovery fails, finds no matching volumes, or sorting fails.</span>
	 *                     <span class="zh-CN">发现卷失败、没有匹配的卷或排序失败时抛出。</span>
	 */
	public static List<String> volumePaths(final DataFile dataFile, @Nonnull final TarOptions options) throws IOException {
		if (!Objects.requireNonNull(options, "options").isSplitArchive()) {
			return Collections.emptyList();
		}
		try {
			List<String> paths = new ArrayList<>(dataFile.splitFiles(options.getSplitPattern()));
			if (options.getSortComparator() != null) {
				paths.sort(options.getSortComparator());
			}
			if (paths.isEmpty()) {
				throw new ArchiveException(0x0000001A0007L);
			}
			return List.copyOf(paths);
		} catch (Exception e) {
			throw (e instanceof IOException) ? (IOException) e : new ArchiveException(0x0000001A0007L, e);
		}
	}

	/**
	 * <h3 class="en-US">Consume an exact number of bytes from the current stream position.</h3>
	 * <h3 class="zh-CN">从当前位置跳过指定数量的字节。</h3>
	 *
	 * @param inputStream <span class="en-US">Source TAR stream.</span>
	 *                    <span class="zh-CN">TAR 源输入流。</span>
	 * @param length      <span class="en-US">Number of bytes to consume.</span>
	 *                    <span class="zh-CN">需要跳过的字节数。</span>
	 * @param buffer      <span class="en-US">Nonempty scratch buffer used for reading.</span>
	 *                    <span class="zh-CN">用于读取的非空缓冲区，长度必须大于零。</span>
	 * @throws IOException <span class="en-US">If input ends early or reading fails.</span>
	 *                     <span class="zh-CN">数据提前结束或读取失败时抛出。</span>
	 */
	public static void discardFully(final InputStream inputStream, final long length, final byte[] buffer) throws IOException {
		long remaining = length;
		while (remaining > 0) {
			int expected = (int) Math.min(remaining, buffer.length);
			int readLength = inputStream.readNBytes(buffer, 0, expected);
			if (readLength != expected) {
				throw new EOFException("Truncated TAR entry data or padding");
			}
			remaining -= readLength;
		}
	}

	/**
	 * <h3 class="en-US">Parse PAX records</h3>
	 * <h3 class="zh-CN">解析 PAX 记录</h3>
	 *
	 * @param body <span class="en-US">Data bytes</span>
	 *             <span class="zh-CN">字节数组</span>
	 * @param size <span class="en-US">Data size</span>
	 *             <span class="zh-CN">数据大小</span>
	 * @return <span class="en-US">PAX records mapping table</span>
	 * <span class="zh-CN">PAX 记录映射表</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	public static Map<String, String> parsePaxRecords(final byte[] body, final int size) throws IOException {
		if (size < 0 || size > body.length) {
			throw new ArchiveException(0x0000001A000FL);
		}
		Map<String, String> records = new HashMap<>();
		int start = 0;
		while (start < size) {
			int cursor = start;
			long length = 0;
			while (cursor < size && body[cursor] >= '0' && body[cursor] <= '9') {
				length = length * 10 + body[cursor++] - '0';
				if (length > size - start) {
					throw new IOException("PAX record exceeds header body");
				}
			}
			if (cursor == start || cursor >= size || body[cursor++] != ' ') {
				throw new IOException("Invalid PAX record length");
			}

			int end = start + (int) length;
			if (end <= cursor || body[end - 1] != '\n') {
				throw new IOException("Invalid PAX record terminator");
			}
			int equals = cursor;
			while (equals < end - 1 && body[equals] != '=') {
				equals++;
			}
			if (equals == cursor || equals == end - 1) {
				throw new IOException("Invalid PAX key/value record");
			}

			String key = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body, cursor, equals - cursor)).toString();
			int valueLength = end - equals - 2;
			String value = (key.equals("path") || key.equals("linkpath") || key.equals("GNU.volume.filename"))
					? StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body, equals + 1, valueLength)).toString()
					: new String(body, equals + 1, end - equals - 2, StandardCharsets.UTF_8);
			records.put(key, value);
			start = end;
		}
		return records;
	}

	/**
	 * <h3 class="en-US">Parse entry PAX records</h3>
	 * <h3 class="zh-CN">解析条目 PAX 记录</h3>
	 *
	 * @param dataBytes <span class="en-US">Data bytes</span>
	 *                  <span class="zh-CN">字节数组</span>
	 * @param size      <span class="en-US">Data size</span>
	 *                  <span class="zh-CN">数据大小</span>
	 * @return <span class="en-US">PAX records mapping table</span>
	 * <span class="zh-CN">PAX 记录映射表</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	public static Map<String, String> parseEntryPaxRecords(final byte[] dataBytes, final int size) throws IOException {
		Map<String, String> fields = parsePaxRecords(dataBytes, size);
		if (fields.keySet().stream().anyMatch(TarAdaptor::matchKey)
				|| "sparse".equals(fields.get("SCHILY.filetype")) || "BINARY".equals(fields.get("hdrcharset"))) {
			throw new IOException("Unsupported PAX layout or character set");
		}
		return fields;
	}

	/**
	 * <h3 class="en-US">Parse PAX number</h3>
	 * <h3 class="zh-CN">解析 PAX 数字</h3>
	 *
	 * @param text <span class="en-US">Text data</span>
	 *             <span class="zh-CN">文本记录</span>
	 * @return <span class="en-US">The number of type long</span>
	 * <span class="zh-CN">类型为 long 的数字</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	public static long parsePaxNumber(final String text) throws IOException {
		if (text.isEmpty() || !text.chars().allMatch(value -> value >= '0' && value <= '9')) {
			throw new IOException("Invalid PAX decimal number: " + text);
		}
		try {
			return Long.parseLong(text);
		} catch (NumberFormatException exception) {
			throw new IOException("PAX number exceeds long: " + text, exception);
		}
	}

	/**
	 * <h3 class="en-US">Build the TAR index on first access</h3>
	 * <h3 class="zh-CN">首次访问时建立 TAR 索引</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private synchronized void ensureIndex() throws IOException {
		if (this.indexed || this.openMode == OpenMode.CREATE
				|| (this.openMode == OpenMode.EDIT && this.tarOptions.isSplitArchive())) {
			return;
		}
		if (this.closed) {
			throw new IOException("TAR adaptor is closed");
		}
		if (this.indexFailure != null) {
			throw new IOException("Cannot read TAR index", this.indexFailure);
		}
		CompressionFraming framing = this.descriptor.compression().framing();
		try (InputStream input = framing == CompressionFraming.RAW && !this.tarOptions.isSplitArchive()
				? this.dataFile.inputStream()
				: new TarSplitInputStream(this.dataFile, framing, this.tarOptions,
				this.options.getCharset(), this.volumePaths)) {
			this.buildIndex(input);
		} catch (IOException failure) {
			this.indexFailure = failure;
			throw failure;
		}
		this.indexed = true;
	}

	/**
	 * <h3 class="en-US">Scanning and build index</h3>
	 * <h3 class="zh-CN">扫描并构建索引</h3>
	 *
	 * @param inputStream <span class="en-US">Input stream</span>
	 *                    <span class="zh-CN">输入流</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	private void buildIndex(final InputStream inputStream) throws IOException {
		FileChannel channel = inputStream instanceof FileInputStream ? ((FileInputStream) inputStream).getChannel() : null;
		TarArchiveInputStream reader = new TarArchiveInputStream(inputStream, this.options, channel);
		ArchiveEntry entry;
		while ((entry = reader.getNextEntry()) != null) {
			String path = entry.getEntryPath();
			this.memberPaths.add(path);
			this.entries.put(path, entry);
			this.dataOffsets.put(path, reader.dataOffset());
		}
	}

	/**
	 * <h3 class="en-US">Match key</h3>
	 * <h3 class="zh-CN">检查键值</h3>
	 *
	 * @param key <span class="en-US">Key string</span>
	 *            <span class="zh-CN">键值</span>
	 * @return <span class="en-US">Check result</span>
	 * <span class="zh-CN">检查结果</span>
	 */
	private static boolean matchKey(final String key) {
		return key.startsWith("GNU.sparse.") || key.equals("SCHILY.realsize") || key.equals("GNU.volume.filename")
				|| key.equals("GNU.volume.offset") || key.equals("GNU.volume.size");
	}

	@Override
	public synchronized void renameEntry(final String source, final String target) throws IOException {
		this.checkWriteMode();
		if (this.openMode != OpenMode.EDIT || this.tarOptions.isSplitArchive()) {
			throw new IOException("TAR rename requires a single-archive EDIT session");
		}
		if (this.writers.values().stream().anyMatch(writer -> !writer.isAborted())) {
			throw new IOException("Cannot mix TAR renames and staged writers");
		}
		validateRenamePath(source);
		validateRenamePath(target);
		boolean tree = source.endsWith("/");
		if (tree != target.endsWith("/") || (!source.equals(target) && tree
				&& (source.startsWith(target) || target.startsWith(source)))) {
			throw new IOException("Incompatible TAR rename paths");
		}
		this.ensureIndex();
		if (this.entries.size() != this.memberPaths.size()) {
			throw new IOException("Ambiguous duplicate TAR member names");
		}
		Map<String, String> plan = new LinkedHashMap<>();
		for (Map.Entry<String, String> prior : this.renames.entrySet()) {
			for (String reserved : List.of(prior.getKey(), prior.getValue())) {
				if (overlaps(reserved, source) || overlaps(reserved, target)) {
					throw new IOException("Path overlaps a staged TAR rename: " + reserved);
				}
			}
		}
		String sourceRoot = tree ? source.substring(0, source.length() - 1) : source;
		String targetRoot = tree ? target.substring(0, target.length() - 1) : target;
		for (String name : this.memberPaths) {
			ArchiveEntry entry = this.entries.get(name);
			boolean directory = entry.getEntryType() == EntryType.DIRECTORY;
			boolean selected = tree ? name.startsWith(source) || (directory && name.equals(sourceRoot))
					: name.equals(source) && entry.getEntryType() == EntryType.FILE;
			String current = tarPathKey(this.renames.getOrDefault(name, name));
			if (selected) {
				if (this.renames.containsKey(name)) {
					throw new IOException("Already renamed: " + name);
				}
				String next = tree ? targetRoot + name.substring(sourceRoot.length()) : target;
				validateRenamePath(next);
				if (next.length() > this.options.getArchiveLimit().getMaxNameCharacters()) {
					throw new IOException("TAR destination exceeds the name limit: " + next);
				}
				plan.put(name, next);
			} else if (current.equals(targetRoot) || current.startsWith(targetRoot + "/")
					|| (!directory && target.startsWith(current + "/"))) {
				throw new IOException("Occupied TAR destination: " + target);
			}
		}
		if (plan.isEmpty()) {
			throw new IOException("Missing TAR rename source: " + source);
		}
		if (source.equals(target)) {
			return;
		}
		for (ArchiveEntry entry : this.entries.values()) {
			if (entry.getEntryType() == EntryType.HARD_LINK && plan.containsKey(tarPathKey(entry.getLinkTarget()))) {
				throw new IOException("TAR member has a hard-link reference: " + entry.getLinkTarget());
			}
		}
		this.renames.putAll(plan);
	}

	/**
	 * <h3 class="en-US">Compute a path comparison key for TAR rename operations</h3>
	 *
	 * <h3 class="zh-CN">计算 TAR 重命名操作使用的路径比较键</h3>
	 *
	 * @param path <span class="en-US">Path</span>
	 *             <span class="zh-CN">路径</span>
	 * @return <span class="en-US">Path key used for comparisons</span>
	 *         <span class="zh-CN">用于路径比较的键</span>
	 */
	@Nonnull
	private static String tarPathKey(@Nonnull final String path) {
		Deque<String> parts = new ArrayDeque<>();
		for (String part : path.split("/")) {
			if (part.isEmpty() || part.equals(".")) {
				continue;
			}
			if (part.equals("..") && !parts.isEmpty() && !parts.peekLast().equals("..")) {
				parts.removeLast();
			} else {
				parts.addLast(part);
			}
		}
		return String.join("/", parts);
	}

	/**
	 * <h3 class="en-US">Test whether two TAR paths overlap</h3>
	 *
	 * <p class="en-US">A match includes identical roots and either root being an ancestor of the other.</p>
	 *
	 * <h3 class="zh-CN">判断两个 TAR 路径是否重叠</h3>
	 *
	 * <p class="zh-CN">路径相同，或其中一个路径是另一个路径的祖先时，均视为重叠。</p>
	 *
	 * @param first <span class="en-US">First subtree path</span>
	 *              <span class="zh-CN">第一个子树路径</span>
	 * @param second <span class="en-US">Second subtree path</span>
	 *               <span class="zh-CN">第二个子树路径</span>
	 * @return <span class="en-US">Whether the paths overlap</span>
	 *         <span class="zh-CN">路径是否重叠</span>
	 */
	private static boolean overlaps(final String first, final String second) {
		String a = first.endsWith("/") ? first : first + "/";
		String b = second.endsWith("/") ? second : second + "/";
		return a.startsWith(b) || b.startsWith(a);
	}

	/**
	 * <h3 class="en-US">Validate a TAR rename path</h3>
	 *
	 * <h3 class="zh-CN">校验 TAR 重命名路径</h3>
	 *
	 * @param path <span class="en-US">Path</span>
	 *             <span class="zh-CN">路径</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private static void validateRenamePath(final String path) throws IOException {
		if (path == null || path.isBlank() || path.startsWith("/") || path.contains("//")
				|| path.indexOf('\\') >= 0 || path.indexOf(0) >= 0 || path.matches("^[A-Za-z]:.*")) {
			throw new IOException("Invalid TAR rename path: " + path);
		}
		for (String part : path.split("/")) {
			if (part.equals(".") || part.equals("..")) {
				throw new IOException("Invalid TAR rename path: " + path);
			}
		}
	}

	/**
	 * <h3 class="en-US">Write the original members under their staged names</h3>
	 *
	 * <h3 class="zh-CN">按暂存的新名称写出原有成员</h3>
	 *
	 * @param output <span class="en-US">Destination for output data</span>
	 *               <span class="zh-CN">数据输出目标</span>
	 * @param listener <span class="en-US">Commit progress and cancellation listener</span>
	 *                 <span class="zh-CN">提交进度和取消监听器</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void writeRenamedEntries(final TarArchiveOutputStream output, final CommitListener listener)
			throws IOException {
		try (TarSplitInputStream input = new TarSplitInputStream(this.dataFile,
				this.descriptor.compression().framing(), this.tarOptions, this.options.getCharset(), this.volumePaths)) {
			byte[] buffer = new byte[65536];
			long position = 0;
			for (String name : this.memberPaths) {
				long bodyOffset = this.dataOffsets.get(name);
				long size = this.entries.get(name).getUncompressedSize();
				String renamed = this.renames.get(name);
				output.copyMemberHeaders(input, bodyOffset - position, renamed);
				output.copyPayload(input, size, renamed == null ? name : renamed, listener, buffer);
				int padding = (int) ((512 - size % 512) % 512);
				new DataInputStream(input).readFully(buffer, 0, padding);
				output.write(buffer, 0, padding);
				position = bodyOffset + size + padding;
			}
			// Preserve TAR end records and trailing padding. Reject concatenated archives.
			int count;
			while ((count = input.read(buffer)) != -1) {
				for (int i = 0; i < count; i++) {
					if (buffer[i] != 0) {
						throw new IOException("Unexpected data after the last TAR member");
					}
				}
			}
		}
	}

	/**
	 * <h3 class="en-US">Check write mode</h3>
	 * <h3 class="zh-CN">检查可写模式</h3>
	 *
	 * @throws IOException <span class="en-US">If the current archive is not writable</span>
	 *                     <span class="zh-CN">当前归档不可写时</span>
	 */
	private void checkWriteMode() throws IOException {
		this.ensureOutsideCommit();
		if (this.closed) {
			throw new ArchiveException(0x0000001A0046L);
		}
		if (this.openMode == OpenMode.READ) {
			throw new ArchiveException(0x0000001A0002L);
		}
		if (this.committed) {
			throw new IOException("TAR archive has already been committed");
		}
		if (this.rolledBack) {
			throw new ArchiveException(0x0000001A0049L, "ROLLBACK_REQUESTED");
		}
	}

	/**
	 * <h3 class="en-US">Writer name</h3>
	 * <h3 class="zh-CN">写入器名称</h3>
	 *
	 * @param entryPath <span class="en-US">The entry path</span>
	 *                  <span class="zh-CN">条目路径</span>
	 * @return <span class="en-US">Writer name</span>
	 * <span class="zh-CN">写入器名称</span>
	 * @throws IOException <span class="en-US">Data invalid</span>
	 *                     <span class="zh-CN">数据错误</span>
	 */
	@Nonnull
	private String writerName(final String entryPath) throws IOException {
		Path parent = Path.of(this.getFilePath()).toAbsolutePath().getParent();
		if (entryPath == null || entryPath.isBlank() || entryPath.endsWith("/") || entryPath.endsWith("\\")
				|| entryPath.length() > this.options.getArchiveLimit().getMaxNameCharacters()) {
			throw new IOException("Invalid regular TAR entry name: " + entryPath);
		}
		try {
			Path relative = relativeTarPath(parent, entryPath, false);
			if (".".equals(relative.getFileName().toString())) {
				throw new IOException("Expected a regular TAR entry name: " + entryPath);
			}
			return relative.normalize().toString().replace('\\', '/');
		} catch (InvalidPathException invalid) {
			throw new IOException("Invalid TAR entry name: " + entryPath, invalid);
		}
	}

	/**
	 * <h3 class="en-US">Register entry resource writer</h3>
	 * <h3 class="zh-CN">注册写入器</h3>
	 *
	 * @param writerName <span class="en-US">Writer name</span>
	 *                   <span class="zh-CN">写入器名称</span>
	 * @return <span class="en-US">Entry resource writer instance object</span>
	 * <span class="zh-CN">写入器实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when register entry resource writer</span>
	 *                     <span class="zh-CN">执行过程中出错</span>
	 */
	@Nonnull
	private TarEntryResourceWriter registerWriter(final String writerName) throws IOException {
		if (!this.renames.isEmpty()) {
			throw new IOException("Cannot mix TAR renames and staged writers");
		}
		Path parent = Path.of(this.getFilePath()).toAbsolutePath().getParent();
		TarEntryResourceWriter writer = this.writers.get(writerName);
		if (writer == null || writer.isAborted()) {
			if (this.tempDirectory == null) {
				this.tempDirectory = Files.createTempDirectory(parent, ".nervousync-tar-");
			}
			writer = new TarEntryResourceWriter(this.tarOptions, writerName, this.tempDirectory);
			TarEntryResourceWriter existWriter = this.writers.remove(writerName);
			if (existWriter != null && existWriter.isAborted()) {
				existWriter.close();
			}
			this.writers.put(writerName, writer);
		}
		return writer;
	}



	/**
	 * <h3 class="en-US">Convert entry name to extraction target path</h3>
	 * <h3 class="zh-CN">转换条目名称为输出路径</h3>
	 *
	 * @param root <span class="en-US">Root path</span>
	 *             <span class="zh-CN">根路径</span>
	 * @param name <span class="en-US">Entry name</span>
	 *             <span class="zh-CN">条目名称</span>
	 * @return <span class="en-US">Extraction target path</span>
	 * <span class="zh-CN">输出路径</span>
	 * @throws IOException <span class="en-US">Path invalid</span>
	 *                     <span class="zh-CN">路径错误</span>
	 */
	@Nonnull
	private static Path extractionTarget(final Path root, final String name) throws IOException {
		Path relative = relativeTarPath(root, name, false);
		Path target = root.resolve(relative).normalize();
		if (!target.startsWith(root)) {
			throw new IOException("TAR entry outside extraction root: " + name);
		}
		if (!target.equals(root)) {
			ArchiveFile.validateParentComponents(root, target);
		}
		return target;
	}

	/**
	 * <h3 class="en-US">Relative tar path</h3>
	 * <h3 class="zh-CN">解析相对路径</h3>
	 *
	 * @param root        <span class="en-US">Root path</span>
	 *                    <span class="zh-CN">根路径</span>
	 * @param name        <span class="en-US">Entry name</span>
	 *                    <span class="zh-CN">条目名称</span>
	 * @param allowParent <span class="en-US">Allow parent flag</span>
	 *                    <span class="zh-CN">允许上级目录标记</span>
	 * @return <span class="en-US">Relative path</span>
	 * <span class="zh-CN">相对地址</span>
	 * @throws IOException <span class="en-US">Path invalid</span>
	 *                     <span class="zh-CN">路径错误</span>
	 */
	@Nonnull
	private static Path relativeTarPath(final Path root, final String name, final boolean allowParent)
			throws IOException {
		String portable = name.replace('\\', '/');
		if (portable.isEmpty() || portable.startsWith("/") || portable.matches("^[A-Za-z]:.*")) {
			throw new IOException("Not a relative TAR path: " + name);
		}

		Path relative = root.getFileSystem().getPath(portable);
		if (relative.getRoot() != null) {
			throw new IOException("Not a relative TAR path: " + name);
		}

		boolean windows = "\\".equals(root.getFileSystem().getSeparator());
		for (Path component : relative) {
			String segment = component.toString();

			if (segment.equals("..")) {
				if (allowParent) {
					continue;
				}
				throw new IOException("Parent component in TAR path: " + name);
			}

			if (windows && !segment.equals(".")
					&& (segment.endsWith(".") || segment.endsWith(" ")
					|| segment.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9¹²³]|LPT[1-9¹²³])(?:\\..*)?"))) {
				throw new IOException("Invalid Windows path component: " + segment);
			}
		}
		return relative;
	}

	/**
	 * <h3 class="en-US">Resolve symbolic source</h3>
	 * <h3 class="zh-CN">解析目标</h3>
	 *
	 * @param root                 <span class="en-US">Root path</span>
	 *                             <span class="zh-CN">根路径</span>
	 * @param destination          <span class="en-US">Destination path</span>
	 *                             <span class="zh-CN">目标路径</span>
	 * @param relative             <span class="en-US">Relative path</span>
	 *                             <span class="zh-CN">真实路径</span>
	 * @param symbolicDestinations <span class="en-US">Symbolic destinations mapping table</span>
	 *                             <span class="zh-CN">软连接目标映射表</span>
	 * @return <span class="en-US">Destination path</span>
	 * <span class="zh-CN">目标路径</span>
	 * @throws IOException <span class="en-US">Path invalid</span>
	 *                     <span class="zh-CN">路径错误</span>
	 */
	private static Path resolveSymbolicSource(final Path root, final Path destination, final Path relative,
	                                          final Set<Path> symbolicDestinations) throws IOException {
		Path parent = destination.getParent();
		Path current = parent;
		Path realRoot = root.toRealPath();

		for (Path component : relative) {
			if (!Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS) || !current.toRealPath().startsWith(realRoot)) {
				return null;
			}

			switch (component.toString()) {
				case ".":
					continue;
				case "..":
					if (current.equals(root)) {
						return null;
					}
					current = current.getParent();
					break;
				default:
					current = current.resolve(component);
			}

			if (symbolicDestinations.contains(current) || Files.isSymbolicLink(current)) {
				return null;
			}
		}

		if (!Files.isRegularFile(current, LinkOption.NOFOLLOW_LINKS)
				&& !Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
			return null;
		}
		if (!current.toRealPath().startsWith(realRoot)) {
			return null;
		}

		Path text = parent.relativize(current);
		return text.toString().isEmpty() ? parent.getFileSystem().getPath(".") : text;
	}

	/**
	 * <h3 class="en-US">Create hard link</h3>
	 * <h3 class="zh-CN">创建硬连接</h3>
	 *
	 * @param root        <span class="en-US">Root path</span>
	 *                    <span class="zh-CN">根路径</span>
	 * @param source      <span class="en-US">Source path</span>
	 *                    <span class="zh-CN">源路径</span>
	 * @param destination <span class="en-US">Destination path</span>
	 *                    <span class="zh-CN">目标路径</span>
	 * @param entry       <span class="en-US">Entry information</span>
	 *                    <span class="zh-CN">条目信息</span>
	 * @param options     <span class="en-US">Extract options</span>
	 *                    <span class="zh-CN">释放选项</span>
	 * @return <span class="en-US">Operate result</span>
	 * <span class="zh-CN">操作结果</span>
	 * @throws IOException <span class="en-US">If an error occurs when create hard link</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private static boolean createHardLink(final Path root, final Path source, final Path destination,
	                                      final ArchiveEntry entry, final ExtractOptions options) throws IOException {
		ArchiveFile.validateParentComponents(root, source);
		if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Hard link source changed: " + source);
		}
		return publishLink(root, source, destination, entry, options);
	}

	/**
	 * <h3 class="en-US">Publish link</h3>
	 * <h3 class="zh-CN">发布连接</h3>
	 *
	 * @param root        <span class="en-US">Root path</span>
	 *                    <span class="zh-CN">根路径</span>
	 * @param source      <span class="en-US">Source path</span>
	 *                    <span class="zh-CN">源路径</span>
	 * @param destination <span class="en-US">Destination path</span>
	 *                    <span class="zh-CN">目标路径</span>
	 * @param entry       <span class="en-US">Entry information</span>
	 *                    <span class="zh-CN">条目信息</span>
	 * @param options     <span class="en-US">Extract options</span>
	 *                    <span class="zh-CN">释放选项</span>
	 * @return <span class="en-US">Operate result</span>
	 * <span class="zh-CN">操作结果</span>
	 * @throws IOException <span class="en-US">If an error occurs when publish link</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private static boolean publishLink(final Path root, final Path source, final Path destination,
	                                   final ArchiveEntry entry, final ExtractOptions options) throws IOException {
		if (skipLinkDestination(root, destination, entry, options)) {
			return false;
		}

		Path parent = destination.getParent();
		if (options.isCreateDirectories()) {
			Files.createDirectories(parent);
		}

		try {
			if (options.getOverrideMode() == OverrideMode.NEVER) {
				try {
					createLinkAt(destination, source, entry, options);
					return true;
				} catch (FileAlreadyExistsException skipped) {
					return false;
				}
			}

			Path temporary = parent.resolve(".nervousync-tar-" + UUID.randomUUID());
			createLinkAt(temporary, source, entry, options);
			try {
				if (skipLinkDestination(root, destination, entry, options)) {
					return false;
				}
				try {
					Files.move(temporary, destination,
							StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} catch (AtomicMoveNotSupportedException unsupported) {
					Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
				}
				return true;
			} finally {
				Files.deleteIfExists(temporary);
			}
		} catch (UnsupportedOperationException unsupported) {
			throw new IOException("File system does not support " + entry.getEntryType() + ": " + destination, unsupported);
		}
	}

	/**
	 * <h3 class="en-US">Create link</h3>
	 * <h3 class="zh-CN">创建连接</h3>
	 *
	 * @param destination <span class="en-US">Destination path</span>
	 *                    <span class="zh-CN">目标路径</span>
	 * @param source      <span class="en-US">Source path</span>
	 *                    <span class="zh-CN">源路径</span>
	 * @param entry       <span class="en-US">Archive entry information</span>
	 *                    <span class="zh-CN">条目信息</span>
	 * @param options     <span class="en-US">Extract options</span>
	 *                    <span class="zh-CN">解压选项</span>
	 * @throws IOException <span class="en-US">If an error occurs when create link</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private static void createLinkAt(final Path destination, final Path source, final ArchiveEntry entry,
	                                 final ExtractOptions options) throws IOException {
		if (entry.getEntryType() == EntryType.SYMBOLIC_LINK) {
			Files.createSymbolicLink(destination, source);
			if (options.isPreserveTimestamp()) {
				try {
					TarEntryResourceReader.applyTimestamps(destination, entry);
				} catch (IOException | RuntimeException e) {
					try {
						Files.deleteIfExists(destination);
					} catch (IOException | RuntimeException ex) {
						e.addSuppressed(ex);
					}
					throw e;
				}
			}
		} else {
			Files.createLink(destination, source);
		}
	}

	/**
	 * <h3 class="en-US">Skip link destination</h3>
	 * <h3 class="zh-CN">跳过连接</h3>
	 *
	 * @param root        <span class="en-US">Root path</span>
	 *                    <span class="zh-CN">根路径</span>
	 * @param destination <span class="en-US">Destination path</span>
	 *                    <span class="zh-CN">目标路径</span>
	 * @param entry       <span class="en-US">Entry information</span>
	 *                    <span class="zh-CN">条目信息</span>
	 * @param options     <span class="en-US">Extract options</span>
	 *                    <span class="zh-CN">释放选项</span>
	 * @return <span class="en-US">Check result</span>
	 * <span class="zh-CN">检查结果</span>
	 * @throws IOException <span class="en-US">If an error occurs when check skip link destination</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private static boolean skipLinkDestination(final Path root, final Path destination, final ArchiveEntry entry,
	                                           final ExtractOptions options) throws IOException {
		ArchiveFile.validateParentComponents(root, destination);
		if (Files.exists(destination, LinkOption.NOFOLLOW_LINKS)
				&& !Files.isRegularFile(destination, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("Invalid link destination: " + destination);
		}
		return ArchiveFile.existsTarget(destination, options.getOverrideMode(), entry.getLastModified());
	}

	/**
	 * <h3 class="en-US">Clear temporary directory</h3>
	 * <h3 class="zh-CN">清理临时目录</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when clear temporary directory</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	private void clearTempDirectory() throws IOException {
		IOException failure = null;
		var iterator = this.writers.values().iterator();
		while (iterator.hasNext()) {
			try {
				TarEntryResourceWriter writer = iterator.next();
				writer.discard();
				writer.close();
				iterator.remove();
			} catch (Exception e) {
				if (failure == null) {
					failure = (e instanceof IOException) ? (IOException) e : new IOException("Close resource writer error! ", e);
				} else {
					failure.addSuppressed(e);
				}
			}
		}
		if (failure != null) {
			throw failure;
		}
		if (this.tempDirectory != null) {
			Files.deleteIfExists(this.tempDirectory.resolve("archive.tmp"));
			Files.deleteIfExists(this.tempDirectory);
			this.tempDirectory = null;
		}
	}
}
