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

package org.nervousync.archive.zip.resource;

import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.enumerations.EntryType;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.options.ArchiveLimit;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.archive.zip.ZipAdaptor;
import org.nervousync.archive.zip.ZipOptions;
import org.nervousync.archive.zip.io.BoundedInputStream;
import org.nervousync.archive.zip.io.ZipSplitInputStream;
import org.nervousync.archive.zip.models.EntryMetaData;
import org.nervousync.archive.zip.models.header.FileHeader;
import org.nervousync.archive.zip.models.header.LocalFileHeader;

import java.io.*;
import java.nio.file.*;
import java.util.Objects;

/**
 * <h2 class="en-US">ZIP entry resource reader implement class</h2>
 * <h2 class="zh-CN">ZIP 条目资源读取器实现类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class ZipEntryResourceReader implements ResourceReader {

	/**
	 * <span class="en-US">Current archive file input stream</span>
	 * <span class="zh-CN">当前压缩文件输入流</span>
	 */
	private final ZipSplitInputStream inputStream;
	/**
	 * <span class="en-US">Zip adaptor</span>
	 * <span class="zh-CN">Zip 适配器</span>
	 */
	private final ZipAdaptor zipAdaptor;
	/**
	 * <span class="en-US">Archive options</span>
	 * <span class="zh-CN">归档选项</span>
	 */
	private final ArchiveOptions options;
	/**
	 * <span class="en-US">Zip options</span>
	 * <span class="zh-CN">Zip 选项</span>
	 */
	private final ZipOptions zipOptions;
	/**
	 * <span class="en-US">Archive entry</span>
	 * <span class="zh-CN">归档条目</span>
	 */
	private final LocalFileHeader fileHeader;
	/**
	 * <span class="en-US">Current entry input stream</span>
	 * <span class="zh-CN">当前条目的输入流</span>
	 */
	private InputStream entryStream = null;
	/**
	 * <span class="en-US">Input stream closed flag</span>
	 * <span class="zh-CN">输入流关闭标记</span>
	 */
	private boolean closed = false;
	/**
	 * <span class="en-US">Full Item Attributes</span>
	 * <span class="zh-CN">完整条目属性</span>
	 */
	private final FileHeader metadataHeader;

	/**
	 * <h3 class="en-US">Constructor method for the ZIP entry resource reader implement class</h3>
	 * <h3 class="zh-CN">ZIP 条目资源读取器实现类的构造方法</h3>
	 *
	 * @param inputStream      <span class="en-US">Zip archive file input stream</span>
	 *                         <span class="zh-CN">Zip 归档文件输入流</span>
	 * @param zipAdaptor       <span class="en-US">Zip adaptor</span>
	 *                         <span class="zh-CN">Zip 适配器</span>
	 * @param options          <span class="en-US">Archive options</span>
	 *                         <span class="zh-CN">归档选项</span>
	 * @param zipOptions       <span class="en-US">Zip options</span>
	 *                         <span class="zh-CN">Zip 选项</span>
	 * @param fileHeader       <span class="en-US">Local file header</span>
	 *                         <span class="zh-CN">本地文件头</span>
	 * @param metadataHeader   <span class="en-US">Full Item Attributes</span>
	 *                         <span class="zh-CN">完整条目属性</span>
	 */
	public ZipEntryResourceReader(final ZipSplitInputStream inputStream, final ZipAdaptor zipAdaptor,
	                              final ArchiveOptions options, final ZipOptions zipOptions,
	                              final LocalFileHeader fileHeader, final FileHeader metadataHeader) {
		this.inputStream = inputStream;
		this.zipAdaptor = zipAdaptor;
		this.options = options;
		this.zipOptions = zipOptions;
		this.fileHeader = fileHeader;
		this.metadataHeader = Objects.requireNonNull(metadataHeader, "metadataHeader");
	}

	/**
	 * <h3 class="en-US">Open a stream for the entry data</h3>
	 *
	 * <h3 class="zh-CN">打开条目数据的输入流</h3>
	 *
	 * @return <span class="en-US">Stream supplying the entry data</span>
	 *         <span class="zh-CN">提供条目数据的输入流</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	public InputStream sourceStream() throws IOException {
		this.inputStream.seek(this.fileHeader.getDiskNumberStart(), this.fileHeader.getOffsetStartOfData());
		return new BoundedInputStream(this.inputStream, this.fileHeader.getCompressedSize());
	}

	@Override
	public InputStream openStream() throws IOException {
		this.entryStream =
				ZipAdaptor.openStream(this.sourceStream(), this.inputStream.archivePath(), this.fileHeader, this.options);
		return this.entryStream;
	}

	@Override
	public void extract(final Path destination, final ExtractOptions options) throws IOException {
		Objects.requireNonNull(destination, "destination");
		Objects.requireNonNull(options, "options");

		final Path target = destination.toAbsolutePath().normalize();
		final Path parent = target.getParent();

		if (parent == null) {
			throw new ArchiveException(0x0000001A002BL);
		}

		if (this.metadataHeader.entryType() != EntryType.FILE) {
			this.zipAdaptor.extractLinkTo(target, this.metadataHeader, this, options);
			return;
		}

		if (options.isCreateDirectories()) {
			Files.createDirectories(parent);
		} else if (!Files.isDirectory(parent)) {
			throw new ArchiveException(0x0000001A002CL);
		}

		if (ArchiveFile.existsTarget(target, options.getOverrideMode(),
				this.metadataHeader.modifiedInstant(this.zipOptions.getTimeZone(), this.options.isStrict()))) {
			return;
		}

		this.validateDeclaredLimits();

		final Path temporary = Files.createTempFile(parent, ".nervousync-", ".tmp");
		boolean succeed = false;
		try {
			try (InputStream input = this.openStream();
			     OutputStream output =
					     Files.newOutputStream(temporary, StandardOpenOption.WRITE,
							     StandardOpenOption.TRUNCATE_EXISTING)) {
				input.transferTo(output);
			}

			if (ArchiveFile.existsTarget(target, options.getOverrideMode(),
					this.metadataHeader.modifiedInstant(this.zipOptions.getTimeZone(), this.options.isStrict()))) {
				return;
			}

			EntryMetaData.applyBeforePublish(temporary, this.metadataHeader, options, this.options, this.zipOptions);
			ZipAdaptor.temporaryToTarget(temporary, target, options);
			succeed = true;
			EntryMetaData.applyDosAttributes(target, this.metadataHeader, options);
		} finally {
			if (!succeed) {
				Files.deleteIfExists(temporary);
			}
		}
	}

	@Override
	public String path() {
		return this.metadataHeader.getEntryPath();
	}

	@Override
	public synchronized void close() throws Exception {
		if (this.closed) {
			return;
		}

		Exception failure = null;

		try {
			if (this.entryStream != null) {
				this.entryStream.close();
			}
		} catch (Exception e) {
			failure = e;
		}

		try {
			this.inputStream.close();
		} catch (Exception e) {
			if (failure == null) {
				failure = e;
			} else {
				failure.addSuppressed(e);
			}
		} finally {
			this.closed = true;
		}

		if (failure != null) {
			throw ArchiveException.propagate(0x0000001A03AAL, failure);
		}
	}

	/**
	 * <h3 class="en-US">Check declared entry sizes against archive limits</h3>
	 *
	 * <h3 class="zh-CN">按归档限额检查条目声明的大小</h3>
	 *
	 * @throws IOException <span class="en-US">If the declared entry sizes exceed the configured limits</span>
	 *                     <span class="zh-CN">条目声明的大小超过配置限额时抛出</span>
	 */
	private void validateDeclaredLimits() throws IOException {
		ArchiveLimit archiveLimit = this.options.getArchiveLimit();

		long compressedSize = this.fileHeader.getCompressedSize();
		long uncompressedSize = this.fileHeader.getUncompressedSize();

		if (compressedSize < 0L || uncompressedSize < 0L) {
			throw new ArchiveException(0x0000001A0011L);
		}
		if (compressedSize > archiveLimit.getMaxCompressedBytes()) {
			throw new ArchiveException(0x0000001A0033L, compressedSize, archiveLimit.getMaxCompressedBytes());
		}
		if (uncompressedSize > archiveLimit.getMaxEntryBytes()) {
			throw new ArchiveException(0x0000001A001BL);
		}

		if (uncompressedSize == 0L) {
			return;
		}

		if (compressedSize == 0L) {
			throw new ArchiveException(0x0000001A001BL);
		}

		double compressionRatio =
				(double) uncompressedSize / (double) compressedSize;

		if (compressionRatio > archiveLimit.getMaxCompressionRatio()) {
			throw new ArchiveException(0x0000001A001BL);
		}
	}
}
