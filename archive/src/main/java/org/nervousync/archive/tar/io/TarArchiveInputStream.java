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
import org.nervousync.archive.commons.TarGlobals;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.io.ArchiveInputStream;
import org.nervousync.archive.options.ArchiveLimit;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.tar.TarAdaptor;
import org.nervousync.archive.tar.models.header.HeaderBlock;
import org.nervousync.commons.Globals;
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.utils.commons.StringUtils;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * <h2 class="en-US">Tar archive file sequential read input stream</h2>
 *
 * <p class="en-US">Reads logical TAR bytes across any configured volume and compression boundaries. Instances are not thread-safe.</p>
 *
 * <h2 class="zh-CN">Tar 归档文件顺序读取输入流</h2>
 *
 * <p class="zh-CN">按配置处理卷边界和压缩格式，读取连续的逻辑 TAR 字节。实例不是线程安全的。</p>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarArchiveInputStream extends ArchiveInputStream {
	/**
	 * <span class="en-US">Input stream</span>
	 * <span class="zh-CN">输入数据流</span>
	 */
	private final InputStream inputStream;
	/**
	 * <span class="en-US">Options controlling this operation</span>
	 * <span class="zh-CN">操作使用的配置</span>
	 */
	private final ArchiveOptions options;
	/**
	 * <span class="en-US">Configured archive resource limits</span>
	 * <span class="zh-CN">归档资源限额</span>
	 */
	private final ArchiveLimit limit;
	/**
	 * <span class="en-US">Optional file channel for seekable index scans</span>
	 * <span class="zh-CN">为索引扫描提供定位能力的文件通道</span>
	 */
	private final FileChannel indexChannel;
	/**
	 * <span class="en-US">Buffer for one TAR header block</span>
	 * <span class="zh-CN">文件头读取缓冲区</span>
	 */
	private final byte[] headerBuffer = new byte[TarGlobals.LENGTH];
	/**
	 * <span class="en-US">Buffer used to drain unread payload and padding</span>
	 * <span class="zh-CN">跳过未读正文和填充时使用的缓冲区</span>
	 */
	private final byte[] discardBuffer = new byte[Globals.DEFAULT_BUFFER_SIZE];
	/**
	 * <span class="en-US">
	 * {@code localMapping} — PAX attributes for the next member;
	 * {@code globalMapping} — Persistent PAX attributes
	 * </span>
	 * <span class="zh-CN">
	 * {@code localMapping} — 应用于下一成员的本地 PAX 属性；
	 * {@code globalMapping} — 作用于后续成员的全局 PAX 属性
	 * </span>
	 */
	private final Map<String, String> localMapping = new HashMap<>(), globalMapping = new HashMap<>();
	/**
	 * <span class="en-US">
	 * {@code position} — Position;
	 * {@code dataOffset} — Logical offset of the current member payload;
	 * {@code remaining} — Remaining byte allowance;
	 * {@code padding} — Bytes of alignment padding following the member;
	 * {@code metadataBytes} — Cumulative size of extension metadata in bytes;
	 * {@code entryCount} — Number of processed members;
	 * {@code totalBytes} — Cumulative member payload size in bytes
	 * </span>
	 * <span class="zh-CN">
	 * {@code position} — 逻辑字节位置；
	 * {@code dataOffset} — 当前成员正文的起始偏移量；
	 * {@code remaining} — 剩余字节数；
	 * {@code padding} — 成员正文后的对齐填充长度；
	 * {@code metadataBytes} — 已读取的扩展元数据字节数；
	 * {@code entryCount} — 已处理的条目数；
	 * {@code totalBytes} — 条目正文累计字节数
	 * </span>
	 */
	private long position, dataOffset, remaining, padding, metadataBytes, entryCount, totalBytes;
	/**
	 * <span class="en-US">
	 * {@code closed} — Whether the stream has been closed;
	 * {@code ended} — Whether the archive end marker has been reached;
	 * {@code failed} — Whether the reader has encountered a terminal failure;
	 * {@code pending} — Whether local metadata still requires a following member
	 * </span>
	 * <span class="zh-CN">
	 * {@code closed} — 流是否已关闭；
	 * {@code ended} — 是否已到达归档末尾；
	 * {@code failed} — 读取器是否因错误而失效；
	 * {@code pending} — 是否存在等待下一成员的本地元数据
	 * </span>
	 */
	private boolean closed, ended, failed, pending;

	/**
	 * <h3 class="en-US">Open a reader on a decompressed TAR stream</h3>
	 *
	 * <h3 class="zh-CN">从已解压的 TAR 字节流创建成员读取器</h3>
	 *
	 * @param input   <span class="en-US">Source of the input data</span>
	 *                <span class="zh-CN">输入数据源</span>
	 * @param options <span class="en-US">Options controlling this operation</span>
	 *                <span class="zh-CN">操作使用的配置</span>
	 */
	public TarArchiveInputStream(@Nonnull final InputStream input, @Nonnull final ArchiveOptions options) {
		this(input, options, null);
	}

	/**
	 * <h3 class="en-US">Open a reader on a decompressed TAR stream</h3>
	 *
	 * <h3 class="zh-CN">从已解压的 TAR 字节流创建成员读取器</h3>
	 *
	 * @param input        <span class="en-US">Source of the input data</span>
	 *                     <span class="zh-CN">输入数据源</span>
	 * @param options      <span class="en-US">Options controlling this operation</span>
	 *                     <span class="zh-CN">操作使用的配置</span>
	 * @param indexChannel <span class="en-US">Optional file channel for seekable index scans</span>
	 *                     <span class="zh-CN">为索引扫描提供定位能力的文件通道</span>
	 */
	public TarArchiveInputStream(@Nonnull final InputStream input, @Nonnull final ArchiveOptions options,
	                             final FileChannel indexChannel) {
		this.inputStream = Objects.requireNonNull(input, "input");
		this.options = Objects.requireNonNull(options, "options");
		this.limit = options.getArchiveLimit();
		this.indexChannel = indexChannel;
	}

	/**
	 * <h3 class="en-US">Get the start of the current TAR payload</h3>
	 *
	 * <h3 class="zh-CN">取得当前 TAR 成员正文的起始偏移量</h3>
	 *
	 * @return <span class="en-US">Logical byte offset of the current member data</span>
	 * <span class="zh-CN">当前成员正文在 TAR 流中的逻辑字节偏移量</span>
	 */
	public long dataOffset() {
		return this.dataOffset;
	}

	/**
	 * <h3 class="en-US">Drain any unread member data and read the next TAR header</h3>
	 *
	 * <p class="en-US">Unread member data and its block padding are consumed before the next header is returned.</p>
	 *
	 * <h3 class="zh-CN">跳过当前成员未读的正文和填充，再读取下一成员头部</h3>
	 *
	 * <p class="zh-CN">返回下一成员前会读过当前成员剩余的正文及其对齐填充。</p>
	 *
	 * @return <span class="en-US">Next member, or null at the end of the archive</span>
	 * <span class="zh-CN">下一成员，到达归档末尾时为 null</span>
	 * @throws IOException <span class="en-US">If the previous member is truncated or the next header cannot be read or validated</span>
	 *                     <span class="zh-CN">当前成员被截断或下一文件头无法读取、未通过校验时抛出</span>
	 */
	public ArchiveEntry getNextEntry() throws IOException {
		this.ensureOpen();
		if (this.ended) {
			return null;
		}
		try {
			long skip = this.remaining + this.padding;
			if (skip > 0) {
				if (this.indexChannel == null) {
					TarAdaptor.discardFully(this.inputStream, skip, this.discardBuffer);
				} else {
					long target = this.position + skip;
					if (target > this.indexChannel.size()) {
						throw new EOFException("Truncated TAR entry data or padding");
					}
					this.indexChannel.position(target);
				}
				this.position += skip;
				this.remaining = this.padding = 0;
			}
			ArchiveEntry entry = nextHeader();
			this.ended = entry == null;
			return entry;
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw e;
		}
	}

	@Override
	protected int readData(@Nonnull final byte[] buffer, final int offset, final int length) throws IOException {
		if (this.remaining == 0) {
			return -1;
		}
		try {
			int n = this.inputStream.read(buffer, offset, (int) Math.min(length, this.remaining));
			if (n <= 0) {
				throw new EOFException("Truncated TAR entry data");
			}
			this.remaining -= n;
			this.position += n;
			return n;
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw e;
		}
	}

	@Override
	protected void ensureOpen() throws IOException {
		if (this.closed || this.failed) {
			throw new IOException("TAR entry stream closed or failed");
		}
	}

	@Override
	public void close() throws IOException {
		if (!this.closed) {
			this.closed = true;
			this.inputStream.close();
		}
	}

	/**
	 * <h3 class="en-US">Read extension records and resolve the next TAR member</h3>
	 *
	 * <h3 class="zh-CN">读取扩展记录并解析下一个 TAR 成员</h3>
	 *
	 * @return <span class="en-US">Next member, or null at the end of the archive</span>
	 * <span class="zh-CN">下一成员，到达归档末尾时为 null</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private ArchiveEntry nextHeader() throws IOException {
		while (true) {
			int count = this.inputStream.readNBytes(this.headerBuffer, 0, this.headerBuffer.length);
			if (count == 0 && !this.options.isStrict()) {
				if (this.pending) {
					throw new EOFException("Missing TAR entry after local metadata");
				}
				return null;
			}
			if (count != this.headerBuffer.length) {
				throw new EOFException("Missing or truncated TAR header at " + this.position);
			}

			HeaderBlock block = new HeaderBlock(this.headerBuffer);
			if (TarGlobals.LENGTH > Long.MAX_VALUE - this.position) {
				throw new IOException("TAR logical offset overflow");
			}
			this.position += TarGlobals.LENGTH;
			if (block.getKind() == HeaderBlock.Kind.ZERO_BLOCK) {
				if (this.pending) {
					throw new EOFException("Missing TAR entry after local metadata");
				}
				if (this.options.isStrict()) {
					count = this.inputStream.readNBytes(this.headerBuffer, 0, this.headerBuffer.length);
					if (count != this.headerBuffer.length
							|| new HeaderBlock(this.headerBuffer).getKind() != HeaderBlock.Kind.ZERO_BLOCK) {
						throw new IOException("Missing second TAR end block");
					}
				}
				return null;
			}

			if (block.getKind() == HeaderBlock.Kind.VOLUME_LABEL) {
				continue;
			}

			EntryType type;
			switch (block.getKind()) {
				case LONG_NAME:
				case LONG_LINK:
				case PAX_LOCAL:
				case PAX_GLOBAL:
					long bodySize = block.getSize();
					if (bodySize > TarGlobals.MAX_PAX_BODY) {
						throw new IOException("TAR extension body exceeds limit");
					}
					long paddedLength = bodySize + ((TarGlobals.LENGTH - bodySize % TarGlobals.LENGTH) % TarGlobals.LENGTH);
					if (paddedLength > Long.MAX_VALUE - this.position
							|| TarGlobals.LENGTH + paddedLength > limit.getMaxHeaderBytes() - this.metadataBytes) {
						throw new IOException("TAR extension metadata exceeds limit");
					}
					byte[] body = this.inputStream.readNBytes((int) bodySize);
					if (body.length != bodySize) {
						throw new EOFException("Truncated TAR extension body");
					}
					TarAdaptor.discardFully(this.inputStream, paddedLength - bodySize, this.discardBuffer);
					this.metadataBytes += TarGlobals.LENGTH + paddedLength;
					position += paddedLength;

					boolean globalHeader = block.getKind() == HeaderBlock.Kind.PAX_GLOBAL;
					if (block.getKind() == HeaderBlock.Kind.LONG_NAME || block.getKind() == HeaderBlock.Kind.LONG_LINK) {
						int end = body.length;
						while (end > 0 && body[end - 1] == 0) {
							end--;
						}
						if (end == 0) {
							throw new IOException("Empty GNU long name or link");
						}
						String value = this.options.getCharset().newDecoder().decode(ByteBuffer.wrap(body, 0, end)).toString();
						if (value.indexOf('\0') >= 0) {
							throw new IOException("Embedded NUL in GNU long name or link");
						}
						this.localMapping.put(block.getKind() == HeaderBlock.Kind.LONG_NAME ? "path" : "linkpath", value);
					} else {
						Map<String, String> fields = TarAdaptor.parseEntryPaxRecords(body, body.length);
						Map<String, String> targetMapping = globalHeader ? this.globalMapping : this.localMapping;
						for (String key : new String[]{"path", "linkpath", "size", "mtime", "atime", "LIBARCHIVE.creationtime"}) {
							String value = fields.get(key);
							if (value == null) {
								continue;
							}
							if (value.indexOf('\0') >= 0) {
								throw new IOException("Embedded NUL in PAX " + key);
							}
							if (globalHeader && StringUtils.isEmpty(value)) {
								targetMapping.remove(key);
							} else {
								targetMapping.put(key, value);
							}
						}
					}
					if (!globalHeader) {
						this.pending = true;
					}
					continue;
				case FILE:
				case CONTIGUOUS_FILE:
					type = EntryType.FILE;
					break;
				case DIRECTORY:
					type = EntryType.DIRECTORY;
					break;
				case SYMBOLIC_LINK:
					type = EntryType.SYMBOLIC_LINK;
					break;
				case HARD_LINK:
					type = EntryType.HARD_LINK;
					break;
				default:
					throw new IOException("Unsupported TAR header: " + block.getKind());
			}

			String path = this.localMapping.getOrDefault("path", this.globalMapping.get("path"));
			if (StringUtils.isEmpty(path)) {
				path = block.path(this.options.getCharset());
			}
			if (type == EntryType.FILE && path.endsWith("/")) {
				type = EntryType.DIRECTORY;
			}
			String sizeText = this.localMapping.getOrDefault("size", this.globalMapping.get("size"));
			long declaredSize = StringUtils.isEmpty(sizeText) ? block.getSize() : TarAdaptor.parsePaxNumber(sizeText);
			long size = (type == EntryType.DIRECTORY) ? 0L : declaredSize;

			String linkTarget = null;
			if (type == EntryType.SYMBOLIC_LINK || type == EntryType.HARD_LINK) {
				linkTarget = this.localMapping.getOrDefault("linkpath", this.globalMapping.get("linkpath"));
				if (StringUtils.isEmpty(linkTarget)) {
					linkTarget = block.linkName(this.options.getCharset());
				}
				if (linkTarget.length() > limit.getMaxNameCharacters() || size != 0) {
					throw new IOException("Unsupported TAR link metadata: " + path);
				}
			}

			Instant lastModified = this.paxTime("mtime", block.getLastModified());
			Instant lastAccess =
					"".equalsIgnoreCase(this.localMapping.get("atime"))
							? null
							: this.paxTime("atime", block.getLastAccess());
			Instant creationTime = this.paxTime("LIBARCHIVE.creationtime", null);

			this.pending = false;
			this.localMapping.clear();

			if (++this.entryCount > this.limit.getMaxEntries() || path.length() > this.limit.getMaxNameCharacters()
					|| size > this.limit.getMaxEntryBytes() || size > this.limit.getMaxTotalBytes() - this.totalBytes) {
				throw new IOException("TAR entry limit exceeded at " + path);
			}

			this.dataOffset = this.position;
			this.padding = (TarGlobals.LENGTH - size % TarGlobals.LENGTH) % TarGlobals.LENGTH;
			if (this.padding > Long.MAX_VALUE - size) {
				throw new IOException("TAR logical offset overflow");
			}
			long discardLength = size + this.padding;
			if (discardLength > Long.MAX_VALUE - this.position) {
				throw new IOException("TAR logical offset overflow");
			}
			this.remaining = size;
			this.totalBytes += size;

			try {
				return ArchiveEntry.newBuilder()
						.entryPath(path).entryType(type)
						.uncompressedSize(size)
						.lastModified(lastModified)
						.lastAccess(lastAccess)
						.createTimestamp(creationTime)
						.unixMode(ArchiveEntry.entryTypeCode(type) | (int) (block.getMode() & 0x0FFF))
						.linkTarget(linkTarget)
						.build();
			} catch (BuilderException e) {
				throw new IOException("Invalid TAR entry: " + path, e);
			}
		}
	}

	/**
	 * <h3 class="en-US">Resolve a timestamp from PAX metadata or its fallback</h3>
	 *
	 * <h3 class="zh-CN">从 PAX 元数据或备用时间值解析时间戳</h3>
	 *
	 * @param key      <span class="en-US">PAX timestamp key</span>
	 *                 <span class="zh-CN">PAX 时间戳键名</span>
	 * @param fallback <span class="en-US">Fallback timestamp in seconds</span>
	 *                 <span class="zh-CN">未设置 PAX 时间时使用的备用秒数</span>
	 * @return <span class="en-US">Resolved instant, or null if no timestamp is available</span>
	 * <span class="zh-CN">解析的时间点；无可用时间时为 null</span>
	 * @throws IOException <span class="en-US">If the timestamp is malformed or out of range</span>
	 *                     <span class="zh-CN">时间戳格式无效或超出范围时抛出</span>
	 */
	private Instant paxTime(final String key, final Long fallback) throws IOException {
		String text = this.localMapping.getOrDefault(key, this.globalMapping.get(key));
		try {
			if (StringUtils.isEmpty(text)) {
				return fallback == null ? null : Instant.ofEpochSecond(fallback);
			}
			if (!StringUtils.matches(text, "[+-]?[0-9]+(?:\\.[0-9]+)?")) {
				throw new IOException("Invalid PAX " + key);
			}
			int point = text.indexOf('.');
			long seconds = Long.parseLong(point < 0 ? text : text.substring(0, point));
			int nanos = 0;
			if (point >= 0) {
				for (int digit = 1; digit <= 9; digit++) {
					nanos = nanos * 10 + (point + digit < text.length() ? text.charAt(point + digit) - '0' : 0);
				}
				if (text.charAt(0) == '-') {
					for (int i = point + 10; i < text.length(); i++) {
						if (text.charAt(i) != '0') {
							nanos++;
							break;
						}
					}
				}
			}
			return Instant.ofEpochSecond(seconds, text.charAt(0) == '-' ? -nanos : nanos);
		} catch (DateTimeException | ArithmeticException | NumberFormatException exception) {
			throw new IOException("TAR modification time out of range", exception);
		}
	}
}
