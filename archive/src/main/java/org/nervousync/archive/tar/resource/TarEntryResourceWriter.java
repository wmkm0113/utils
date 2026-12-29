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
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.core.ResourceWriter;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.io.bzip2.BZip2OutputStream;
import org.nervousync.archive.io.xz.XZOutputStream;
import org.nervousync.archive.tar.TarOptions;
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.utils.commons.DateTimeUtils;
import org.nervousync.utils.commons.RawUtils;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Objects;
import java.util.zip.GZIPOutputStream;

/**
 * <h2 class="en-US">Tar entry resource writer implement class</h2>
 * <h2 class="zh-CN">Tar 条目资源写入器实现类</h2>
 *
 * <p class="en-US">Stages one member for commit. Use each writer from one thread at a time.</p>
 * <p class="zh-CN">暂存单个条目以供提交。同一写入器一次由一个线程使用。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarEntryResourceWriter implements ResourceWriter {

	/**
	 * <span class="en-US">Entry path</span>
	 * <span class="zh-CN">条目路径</span>
	 */
	private final String entryPath;
	/**
	 * <span class="en-US">Temporary file containing the stored member payload</span>
	 * <span class="zh-CN">保存条目实际正文的暂存文件</span>
	 */
	private final Path payload;
	/**
	 * <span class="en-US">Member's link target, or null for a member without a link.</span>
	 * <span class="zh-CN">条目的链接目标；无链接时为 null。</span>
	 */
	private String linkTarget = null;
	/**
	 * <span class="en-US">Lifecycle state of the staging file.</span>
	 * <span class="zh-CN">暂存文件的生命周期状态。</span>
	 */
	private State state = State.NEW;
	/**
	 * <span class="en-US">Tar options</span>
	 * <span class="zh-CN">Tar 选项</span>
	 */
	private final TarOptions tarOptions;
	/**
	 * <span class="en-US">Entry output stream</span>
	 * <span class="zh-CN">条目输出流</span>
	 */
	private OutputStream output;
	/**
	 * <span class="en-US">Entry metadata</span>
	 * <span class="zh-CN">条目元数据</span>
	 */
	private ArchiveEntry metadata;
	/**
	 * <span class="en-US">Last modified timestamp</span>
	 * <span class="zh-CN">最后修改时间</span>
	 */
	private Instant modified;
	/**
	 * <span class="en-US">Input size</span>
	 * <span class="zh-CN">输入长度</span>
	 */
	private long inputSize = 0L;

	/**
	 * <h3 class="en-US">Create a staging file for one TAR member.</h3>
	 * <h3 class="zh-CN">为一个 TAR 条目创建暂存文件。</h3>
	 *
	 * @param tarOptions <span class="en-US">Member compression and split-order settings.</span>
	 *                   <span class="zh-CN">条目正文压缩与分卷顺序设置。</span>
	 * @param entryPath <span class="en-US">Member name inside the archive.</span>
	 *                  <span class="zh-CN">归档中的条目名。</span>
	 * @param tempDirectory <span class="en-US">Existing directory in which to create the staging file.</span>
	 *                      <span class="zh-CN">用于创建暂存文件的现有目录。</span>
	 * @throws IOException <span class="en-US">If the staging file cannot be created.</span>
	 *                     <span class="zh-CN">无法创建暂存文件时抛出。</span>
	 */
	public TarEntryResourceWriter(final TarOptions tarOptions, final String entryPath, final Path tempDirectory)
			throws IOException {
		this.tarOptions = tarOptions;
		this.entryPath = entryPath;
		this.payload = Files.createTempFile(tempDirectory, "tar-entry-", ".tmp");
	}

	/**
	 * <h3 class="en-US">Get the member's archive path.</h3>
	 * <h3 class="zh-CN">获取条目的归档路径。</h3>
	 *
	 * @return <span class="en-US">The name registered for this entry.</span>
	 *         <span class="zh-CN">登记此条目时使用的名称。</span>
	 */
	@Override
	public String path() {
		return this.entryPath;
	}

	/**
	 * <h3 class="en-US">Stage the source file or record metadata for a directory or symbolic link.</h3>
	 * <h3 class="zh-CN">暂存源文件，或记录目录、符号链接的元数据。</h3>
	 *
	 * @param file <span class="en-US">Source path on disk.</span>
	 *             <span class="zh-CN">磁盘上的源路径。</span>
	 * @throws IOException <span class="en-US">If the source cannot be read or the member cannot be staged.</span>
	 *                     <span class="zh-CN">无法读取源文件或暂存条目时抛出。</span>
	 */
	@Override
	public void write(final Path file) throws IOException {
		ArchiveEntry entry = ArchiveEntry.fromPath(file, this.entryPath);
		if (entry.getEntryType() == EntryType.DIRECTORY || entry.getEntryType() == EntryType.SYMBOLIC_LINK) {
			this.begin(entry.getLastModified(), false);
			this.metadata = entry;
			if (entry.getEntryType() == EntryType.SYMBOLIC_LINK) {
				this.linkTarget = entry.getLinkTarget().replace(file.getFileSystem().getSeparator(), "/");
			}
			return;
		}
		OutputStream stream = this.openStream(entry);
		try (stream; var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
			input.transferTo(stream);
		} catch (IOException failure) {
			this.discardAfterFailure(failure);
			throw ArchiveException.propagate(0x0000001A03A7L, failure);
		}
	}

	/**
	 * <h3 class="en-US">Stage a hard link to a regular member without copying its payload.</h3>
	 * <h3 class="zh-CN">暂存指向普通文件条目的硬链接，无需复制正文。</h3>
	 *
	 * @param target <span class="en-US">Regular-file entry supplying the target archive path and metadata.</span>
	 *               <span class="zh-CN">提供链接目标路径及元数据的普通文件条目。</span>
	 * @throws IOException <span class="en-US">If the target is invalid or the member cannot be staged.</span>
	 *                     <span class="zh-CN">目标无效或条目无法暂存时抛出。</span>
	 */
	public void writeHardLink(final ArchiveEntry target) throws IOException {
		if (target == null || target.getEntryType() != EntryType.FILE) {
			throw new ArchiveException(0x0000001A0242L, this.entryPath);
		}

		ArchiveEntry entry;
		try {
			entry = ArchiveEntry.newBuilder()
					.entryPath(this.entryPath)
					.entryType(EntryType.HARD_LINK)
					.lastModified(target.getLastModified())
					.lastAccess(target.getLastAccessTime())
					.createTimestamp(target.getCreationTime())
					.unixMode(target.getUnixMode())
					.linkTarget(target.getEntryPath())
					.uncompressedSize(0L)
					.build();
		} catch (BuilderException e) {
			throw new ArchiveException(0x0000001A027EL, e, this.entryPath);
		}

		this.begin(entry.getLastModified(), false);
		this.metadata = entry;
		this.linkTarget = entry.getLinkTarget();
	}

	/**
	 * <h3 class="en-US">Open the staging stream for a regular file and retain its metadata.</h3>
	 * <h3 class="zh-CN">打开普通文件的暂存流并保存其元数据。</h3>
	 *
	 * @param entry <span class="en-US">Regular-file metadata.</span>
	 *              <span class="zh-CN">普通文件元数据。</span>
	 * @return <span class="en-US">The member payload stream.</span>
	 *         <span class="zh-CN">条目正文输出流。</span>
	 * @throws IOException <span class="en-US">If the entry is not a regular file or staging cannot start.</span>
	 *                     <span class="zh-CN">条目不是普通文件或无法开始暂存时抛出。</span>
	 */
	@Override
	public OutputStream openStream(@Nonnull final ArchiveEntry entry) throws IOException {
		if (entry.getEntryType() != EntryType.FILE) {
			throw new ArchiveException(0x0000001A0241L, this.entryPath);
		}
		OutputStream stream = this.begin(entry.getLastModified(), true);
		this.metadata = entry;
		return stream;
	}

	/**
	 * <h3 class="en-US">Open the staging stream using the supplied DOS modification time.</h3>
	 * <h3 class="zh-CN">使用指定的 DOS 修改时间打开暂存流。</h3>
	 *
	 * @param dosTime <span class="en-US">Packed DOS date and time.</span>
	 *                <span class="zh-CN">DOS 格式的日期和时间值。</span>
	 * @return <span class="en-US">The member payload stream.</span>
	 *         <span class="zh-CN">条目正文输出流。</span>
	 * @throws IOException <span class="en-US">If the stream was already opened or staging fails.</span>
	 *                     <span class="zh-CN">流已打开过或暂存失败时抛出。</span>
	 */
	@Override
	public OutputStream openStream(final long dosTime) throws IOException {
		return this.begin(Instant.ofEpochMilli(DateTimeUtils.dosToJavaTime(dosTime)), true);
	}

	/**
	 * <h3 class="en-US">Get the input byte count for this member.</h3>
	 * <h3 class="zh-CN">获取条目的输入字节数。</h3>
	 *
	 * @return <span class="en-US">Bytes written before any member compression.</span>
	 *         <span class="zh-CN">进行条目正文压缩之前写入的字节数。</span>
	 */
	public long getInputSize() {
		return this.inputSize;
	}

	/**
	 * <h3 class="en-US">Open a staging stream for the member, applying member compression only to eligible regular files.</h3>
	 * <h3 class="zh-CN">打开条目暂存流，仅对符合条件的普通文件应用正文压缩。</h3>
	 *
	 * @param timestamp <span class="en-US">Member modification time.</span>
	 *                  <span class="zh-CN">条目修改时间。</span>
	 * @param regularFile <span class="en-US">Whether this member has a regular-file payload.</span>
	 *                    <span class="zh-CN">是否为普通文件正文。</span>
	 * @return <span class="en-US">Staging stream that counts input bytes.</span>
	 *         <span class="zh-CN">记录输入字节数的暂存流。</span>
	 * @throws IOException <span class="en-US">If already opened or the payload stream cannot be initialized.</span>
	 *                     <span class="zh-CN">已打开过或无法初始化正文流时抛出。</span>
	 */
	private OutputStream begin(final Instant timestamp, final boolean regularFile) throws IOException {
		if (this.state != State.NEW) {
			throw new ArchiveException(0x0000001A0302L, this.entryPath);
		}
		OutputStream destination = Files.newOutputStream(this.payload);
		CompressionFraming framing =
				(regularFile && !this.tarOptions.isSplitFirst()) ? this.tarOptions.getFraming() : CompressionFraming.RAW;
		try {
			OutputStream stored;
			switch (framing) {
				case RAW:
					stored = destination;
					break;
				case BZIP2_STREAM:
					stored = new BZip2OutputStream(destination, this.tarOptions.getCompressionLevel());
					break;
				case GZIP:
					stored = new GZIPOutputStream(destination);
					break;
				case XZ:
					stored = new XZOutputStream(destination, this.tarOptions.getCompressionLevel());
					break;
				default:
					throw new ArchiveException(0x0000001A033AL, framing);
			}

			this.output = new FilterOutputStream(stored) {
				/** {@inheritDoc} */
				@Override
				public void write(int value) throws IOException {
					long next = RawUtils.add(inputSize, 1);
					this.out.write(value);
					inputSize = next;
				}

				/** {@inheritDoc} */
				public void write(@Nonnull final byte[] dataBytes, final int offset, final int length) throws IOException {
					Objects.checkFromIndexSize(offset, length, dataBytes.length);
					long next = RawUtils.add(inputSize, length);
					this.out.write(dataBytes, offset, length);
					inputSize = next;
				}
			};
		} catch (IOException | RuntimeException e) {
			try {
				destination.close();
			} catch (IOException ex) {
				e.addSuppressed(ex);
			}
			throw ArchiveException.propagate(0x0000001A03AFL, e);
		}
		this.modified = timestamp;
		this.state = State.OPEN;
		return this.output;
	}

	/**
	 * <h3 class="en-US">Finish the staged payload so it can be consumed at commit.</h3>
	 * <h3 class="zh-CN">完成暂存正文，供提交时读取。</h3>
	 *
	 * @throws IOException <span class="en-US">If no payload is open or finalizing it fails.</span>
	 *                     <span class="zh-CN">未打开正文或结束写入失败时抛出。</span>
	 */
	@Override
	public void finish() throws IOException {
		if (this.state == State.FINISHED) {
			return;
		}
		if (this.state != State.OPEN) {
			throw new ArchiveException(0x0000001A02FDL, this.entryPath);
		}
		try {
			this.output.close();
			this.state = State.FINISHED;
		} catch (IOException failure) {
			this.discardAfterFailure(failure);
			throw ArchiveException.propagate(0x0000001A03A8L, failure);
		}
	}

	/**
	 * <h3 class="en-US">Discard an unfinished member. A finished member stays available to commit.</h3>
	 * <h3 class="zh-CN">丢弃尚未完成的条目。已完成的条目仍可提交。</h3>
	 *
	 * @throws IOException <span class="en-US">If the staging file cannot be closed or removed.</span>
	 *                     <span class="zh-CN">关闭或删除暂存文件失败时抛出。</span>
	 */
	@Override
	public void abort() throws IOException {
		if (this.state != State.FINISHED) {
			this.discard();
		}
	}

	/**
	 * <h3 class="en-US">Check whether the staging file was discarded.</h3>
	 * <h3 class="zh-CN">检查暂存文件是否已丢弃。</h3>
	 *
	 * @return <span class="en-US">True after successful discard.</span>
	 *         <span class="zh-CN">成功丢弃后返回 true。</span>
	 */
	public boolean isAborted() {
		return this.state == State.ABORTED;
	}

	/**
	 * <h3 class="en-US">Close and delete the staged payload, including a finished payload.</h3>
	 * <h3 class="zh-CN">关闭并删除暂存正文，也可用于已完成的正文。</h3>
	 *
	 * @throws IOException <span class="en-US">If the stream cannot be closed or the file removed.</span>
	 *                     <span class="zh-CN">关闭流或删除文件失败时抛出。</span>
	 */
	public void discard() throws IOException {
		if (this.isAborted()) {
			return;
		}
		this.state = State.DISCARDING;
		try {
			if (this.output != null) {
				this.output.close();
			}
		} finally {
			Files.deleteIfExists(this.payload);
		}
		this.state = State.ABORTED;
	}

	/**
	 * <h3 class="en-US">Abort staging and attach any cleanup failure to the original exception.</h3>
	 * <h3 class="zh-CN">中止暂存，将清理异常附加到原异常。</h3>
	 *
	 * @param failure <span class="en-US">Original write error.</span>
	 *                <span class="zh-CN">原始写入异常。</span>
	 */
	private void discardAfterFailure(final IOException failure) {
		try {
			this.abort();
		} catch (IOException cleanupFailure) {
			failure.addSuppressed(cleanupFailure);
		}
	}

	/**
	 * <h3 class="en-US">Release this writer, discarding any unfinished member.</h3>
	 * <h3 class="zh-CN">释放写入器并丢弃尚未完成的条目。</h3>
	 *
	 * @throws IOException <span class="en-US">If discarding the staged payload fails.</span>
	 *                     <span class="zh-CN">丢弃暂存正文失败时抛出。</span>
	 */
	@Override
	public void close() throws IOException {
		if (this.state != State.FINISHED) {
			this.abort();
		}
	}

	/**
	 * <h3 class="en-US">Get the completed file used as the stored member payload.</h3>
	 * <h3 class="zh-CN">获取用作归档条目正文的已完成暂存文件。</h3>
	 *
	 * @return <span class="en-US">Path of the finished payload.</span>
	 *         <span class="zh-CN">已完成正文的路径。</span>
	 * @throws IOException <span class="en-US">If the member has not finished successfully.</span>
	 *                     <span class="zh-CN">条目尚未成功完成时抛出。</span>
	 */
	public Path finishedPayload() throws IOException {
		if (this.state != State.FINISHED) {
			throw new ArchiveException(0x0000001A02FEL, this.entryPath);
		}
		return this.payload;
	}

	/**
	 * <h3 class="en-US">Get the link destination recorded for this member.</h3>
	 * <h3 class="zh-CN">获取此条目记录的链接目标。</h3>
	 *
	 * @return <span class="en-US">Target path, or null for a member without a link.</span>
	 *         <span class="zh-CN">链接目标路径；无链接时为 null。</span>
	 */
	public String linkTarget() {
		return this.linkTarget;
	}

	/**
	 * <h3 class="en-US">Get the staged member's modification time.</h3>
	 * <h3 class="zh-CN">获取暂存条目的修改时间。</h3>
	 *
	 * @return <span class="en-US">Recorded timestamp, or null when unavailable.</span>
	 *         <span class="zh-CN">已记录的时间；无可用值时为 null。</span>
	 */
	public Instant lastModified() {
		return this.modified;
	}

	/**
	 * <h3 class="en-US">Get the metadata captured while staging the member.</h3>
	 * <h3 class="zh-CN">获取暂存条目时保存的元数据。</h3>
	 *
	 * @return <span class="en-US">Source metadata, or null when only a timestamp was supplied or no member was opened.</span>
	 *         <span class="zh-CN">源元数据；仅提供时间戳或尚未打开条目时为 null。</span>
	 */
	public ArchiveEntry sourceMetadata() {
		return this.metadata;
	}

	/**
	 * <h2 class="en-US">Enumeration value of the archive entry status</h2>
	 * <h2 class="zh-CN">归档条目状态枚举值</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	private enum State {
		/**
		 * <span class="en-US">No payload stream has been opened.</span>
		 * <span class="zh-CN">尚未打开正文流。</span>
		 */
		NEW,
		/**
		 * <span class="en-US">Member is being staged.</span>
		 * <span class="zh-CN">正在暂存条目。</span>
		 */
		OPEN,
		/**
		 * <span class="en-US">Payload is ready for commit.</span>
		 * <span class="zh-CN">正文已完成，可供提交。</span>
		 */
		FINISHED,
		/**
		 * <span class="en-US">Cleanup has started.</span>
		 * <span class="zh-CN">已开始清理暂存文件。</span>
		 */
		DISCARDING,
		/**
		 * <span class="en-US">Staged payload has been discarded.</span>
		 * <span class="zh-CN">暂存正文已丢弃。</span>
		 */
		ABORTED
	}
}
