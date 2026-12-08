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

package org.nervousync.archive.adaptor;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.ArchiveEntry;
import org.nervousync.archive.core.CommitListener;
import org.nervousync.archive.core.ResourceReader;
import org.nervousync.archive.core.ResourceWriter;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.options.ExtractOptions;
import org.nervousync.enumerations.archive.OpenMode;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Optional;

/**
 * <h2 class="en-US">Abstract class of the archive adaptor</h2>
 * <h2 class="zh-CN">归档适配器抽象类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public abstract class ArchiveAdaptor implements AutoCloseable {

	/**
	 * <span class="en-US">Current zip file path</span>
	 * <span class="zh-CN">当前压缩文件路径</span>
	 */
	protected final String filePath;
	/**
	 * <span class="en-US">Enumeration value of the open mode</span>
	 * <span class="zh-CN">打开模式枚举值</span>
	 */
	protected final OpenMode openMode;
	/**
	 * <span class="en-US">Archive entry mapping table</span>
	 * <span class="zh-CN">归档条目映射表</span>
	 */
	protected final Hashtable<String, ArchiveEntry> entries = new Hashtable<>();

	/**
	 * <h3 class="en-US">Constructor method for the abstract class of the archive adaptor</h3>
	 * <h3 class="zh-CN">归档适配器抽象类的构造方法</h3>
	 *
	 * @param filePath <span class="en-US">Current zip file path</span>
	 *                 <span class="zh-CN">当前压缩文件路径</span>
	 * @param openMode <span class="en-US">Enumeration value of the open mode</span>
	 *                 <span class="zh-CN">打开模式枚举值</span>
	 */
	protected ArchiveAdaptor(final String filePath, final OpenMode openMode) {
		this.filePath = filePath;
		this.openMode = openMode;
	}

	/**
	 * <h3 class="en-US">Getter method for the current zip file path</h3>
	 * <h3 class="zh-CN">当前压缩文件路径的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Current zip file path</span>
	 * <span class="zh-CN">当前压缩文件路径</span>
	 */
	public String getFilePath() {
		return this.filePath;
	}

	/**
	 * <h3 class="en-US">Get the open mode of current adaptor</h3>
	 * <h3 class="zh-CN">获取当前的打开模式</h3>
	 *
	 * @return <span class="en-US">Enumeration value of the open mode</span>
	 * <span class="zh-CN">打开模式枚举值</span>
	 */
	public final OpenMode openMode() {
		return this.openMode;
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
	public final Optional<ArchiveEntry> entry(final String entryPath) {
		this.prepareIndex();
		return Optional.ofNullable(this.entries.get(entryPath));
	}

	/**
	 * <h3 class="en-US">List indexed paths. Format adaptors can preserve member order and duplicates.</h3>
	 * <h3 class="zh-CN">列出索引路径。格式适配器可以保留条目顺序及重复路径。</h3>
	 *
	 * @return <span class="en-US">An independent path list.</span>
	 * <span class="zh-CN">独立的路径列表。</span>
	 */
	@Nonnull
	public List<String> entryList() {
		return new ArrayList<>(this.entries.keySet());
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
		throw new ArchiveException(0x0000001A004BL);
	}

	/**
	 * <h3 class="en-US">Merge the source volumes into a single archive on a caller-owned stream.</h3>
	 * <h3 class="zh-CN">将源分卷合并为单个归档并写入调用方持有的输出流。</h3>
	 *
	 * @param destination <span class="en-US">Destination positioned at the start of the archive. Flushed on success and left open.</span>
	 *                    <span class="zh-CN">位于归档起点的目标输出流。成功时刷新，由调用方关闭。</span>
	 * @throws IOException <span class="en-US">If merging is unsupported or reading or writing fails. The destination may contain partial output.</span>
	 *                     <span class="zh-CN">不支持合并或读写失败时抛出。目标流中可能已有部分数据。</span>
	 */
	public void merge(@Nonnull final OutputStream destination) throws IOException {
		throw new ArchiveException(0x0000001A004BL);
	}

	/**
	 * <h3 class="en-US">Stage a rename of an indexed regular ZIP entry in an EDIT session.</h3>
	 * <h3 class="zh-CN">在 EDIT 会话中暂存已索引的 ZIP 普通文件条目重命名。</h3>
	 *
	 * @param sourcePath <span class="en-US">Current indexed path.</span>
	 *                   <span class="zh-CN">当前索引路径。</span>
	 * @param targetPath <span class="en-US">New archive path.</span>
	 *                   <span class="zh-CN">新的归档内路径。</span>
	 * @throws IOException <span class="en-US">If the format, entry type, or pending changes prevent renaming.</span>
	 *                     <span class="zh-CN">归档格式、条目类型或待提交修改阻止重命名时抛出。</span>
	 */
	public void renameEntry(final String sourcePath, final String targetPath) throws IOException {
		throw new IOException("Entry renaming is unsupported for this archive format");
	}

	/**
	 * <h3 class="en-US">Get the resource reader of the given archive entry</h3>
	 * <h3 class="zh-CN">获取指定条目的资源读取器</h3>
	 *
	 * @param archiveEntry <span class="en-US">The given archive entry</span>
	 *                     <span class="zh-CN">指定归档条目</span>
	 * @return <span class="en-US">Resource reader instance object</span>
	 * <span class="zh-CN">资源读取器实例对象</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public abstract Optional<ResourceReader> openReader(final ArchiveEntry archiveEntry) throws IOException;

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
	public abstract Optional<ResourceWriter> openWriter(final String entryPath, final String comment) throws IOException;

	/**
	 * <h3 class="en-US">Add folder to current archive file</h3>
	 * <h3 class="zh-CN">添加文件夹到当前压缩包</h3>
	 *
	 * @param rootPath   <span class="en-US">Entry root path</span>
	 *                   <span class="zh-CN">条目根路径</span>
	 * @param folderPath <span class="en-US">Folder path</span>
	 *                   <span class="zh-CN">文件夹路径</span>
	 * @throws IOException <span class="en-US">If an error occurs when add folder to archive file</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public abstract void addDirectory(final String rootPath, final String folderPath) throws IOException;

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
	public abstract void extract(final Path path, final ExtractOptions options) throws IOException;

	/**
	 * <h3 class="en-US">Remove the given archive entry</h3>
	 * <h3 class="zh-CN">删除指定条目</h3>
	 *
	 * @param archiveEntry <span class="en-US">The given archive entry</span>
	 *                     <span class="zh-CN">指定归档条目</span>
	 * @throws IOException <span class="en-US">If an error occurs when open resource reader</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public abstract void remove(final ArchiveEntry archiveEntry) throws IOException;

	/**
	 * <h3 class="en-US">Commit the modify</h3>
	 * <h3 class="zh-CN">提交修改</h3>
	 *
	 * @param listener <span class="en-US">Commit listener</span>
	 *                 <span class="zh-CN">提交监听器</span>
	 * @throws IOException <span class="en-US">If an error occurs when commit modify</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public abstract void commit(final CommitListener listener) throws IOException;

	/**
	 * <h3 class="en-US">Rollback the modify</h3>
	 * <h3 class="zh-CN">回滚修改</h3>
	 *
	 * @throws IOException <span class="en-US">If an error occurs when rollback modify</span>
	 *                     <span class="zh-CN">执行中出错</span>
	 */
	public abstract void rollback() throws IOException;

	/**
	 * <h3 class="en-US">Prepare the entry index for lookup</h3>
	 *
	 * <p class="en-US">Subclasses may override this hook to build an index lazily.</p>
	 *
	 * <h3 class="zh-CN">准备条目索引以供查询</h3>
	 *
	 * <p class="zh-CN">子类可重写此方法以按需构建索引。</p>
	 */
	protected void prepareIndex() {
	}
}
