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

package org.nervousync.archive.zip;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.zip.io.ZipArchiveOutputStream;
import org.nervousync.archive.zip.models.central.EndCentralDirectoryRecord;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.Objects;

/**
 * <h2 class="en-US">Single-volume ZIP writer for a caller-owned output stream.</h2>
 * <h2 class="zh-CN">向调用方持有的输出流写入单卷 ZIP。</h2>
 */
public final class ZipStreamWriter implements Closeable {
	private final ZipArchiveOutputStream output;
	private final ArchiveOptions options;
	private final ZipOptions zipOptions;
	private boolean finished;
	private boolean failed;

	/**
	 * @param destination Caller-owned stream. 调用方持有的目标流。
	 * @param options     Archive charset and credential providers. 归档字符集及凭据提供器。
	 * @param zipOptions  ZIP encoding options. ZIP 编码配置。
	 * @throws IOException If the output configuration is invalid. 输出配置无效时抛出。
	 */
	public ZipStreamWriter(@Nonnull final OutputStream destination, @Nonnull final ArchiveOptions options,
	                       @Nonnull final ZipOptions zipOptions) throws IOException {
		this.options = Objects.requireNonNull(options, "options");
		this.zipOptions = Objects.requireNonNull(zipOptions, "zipOptions");
		this.output = new ZipArchiveOutputStream(destination, zipOptions);
	}

	/**
	 * Completes the archive and flushes the destination once. 完成归档并刷新目标流，允许重复调用。
	 *
	 * @throws IOException If writing or flushing failed. 写入或刷新失败时抛出。
	 */
	public void finish() throws IOException {
		if (this.finished) {
			return;
		}
		if (this.failed) {
			throw new IOException("ZIP output has failed");
		}
		try {
			ZipAdaptor.writeCentralDirectory(this.output, new ArrayDeque<>(), this.options,
					this.zipOptions, new EndCentralDirectoryRecord());
			this.output.finish();
			this.finished = true;
		} catch (IOException | RuntimeException failure) {
			this.failed = true;
			throw failure;
		}
	}

	/**
	 * Completes a healthy archive. The caller owns the destination. 完成正常归档，目标流由调用方关闭。
	 */
	@Override
	public void close() throws IOException {
		if (!this.failed) {
			this.finish();
		}
	}
}