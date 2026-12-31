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

package org.nervousync.archive.data;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.DataFile;
import org.nervousync.enumerations.archive.OpenMode;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.StringUtils;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * <h2 class="en-US">Local data file implement class</h2>
 * <h2 class="zh-CN">本地数据文件实现类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class LocalDataFile extends RandomAccessFile implements DataFile {

	/**
	 * <span class="en-US">Current file path</span>
	 * <span class="zh-CN">当前文件地址</span>
	 */
	private final String filePath;
	/**
	 * <span class="en-US">Enumeration value of the open mode</span>
	 * <span class="zh-CN">打开模式枚举值</span>
	 */
	private final OpenMode openMode;

	/**
	 * <h3 class="en-US">Constructor method for the local data file implement class</h3>
	 * <h3 class="zh-CN">本地数据文件实现类的构造方法</h3>
	 *
	 * @param filePath <span class="en-US">Local file path</span>
	 *                 <span class="zh-CN">本地文件地址</span>
	 * @param mode     <span class="en-US">Data file open mode</span>
	 *                 <span class="zh-CN">文件打开模式</span>
	 * @throws FileNotFoundException <span class="en-US">Not found the target file</span>
	 *                               <span class="zh-CN">文件未找到</span>
	 */
	public LocalDataFile(final String filePath, final String mode) throws FileNotFoundException {
		this(filePath, mode, openMode(filePath, mode));
	}

	/**
	 * <h3 class="en-US">Constructor method for the local data file implement class</h3>
	 * <h3 class="zh-CN">本地数据文件实现类的构造方法</h3>
	 *
	 * @param filePath <span class="en-US">Local file path</span>
	 *                 <span class="zh-CN">本地文件地址</span>
	 * @param mode     <span class="en-US">Data file open mode</span>
	 *                 <span class="zh-CN">文件打开模式</span>
	 * @param openMode <span class="en-US">Enumeration value of the open mode</span>
	 *                 <span class="zh-CN">打开模式枚举值</span>
	 * @throws FileNotFoundException <span class="en-US">Not found the target file</span>
	 *                               <span class="zh-CN">文件未找到</span>
	 */
	private LocalDataFile(final String filePath, final String mode, final OpenMode openMode)
			throws FileNotFoundException {
		super(filePath, mode);
		this.filePath = filePath;
		this.openMode = openMode;
	}

	@Override
	public String filePath() {
		return this.filePath;
	}

	@Override
	public OpenMode openMode() {
		return this.openMode;
	}

	@Override
	@Nonnull
	public FileInputStream inputStream() throws IOException {
		return new FileInputStream(this.filePath);
	}

	@Override
	@Nonnull
	public List<String> splitFiles() throws IOException {
		String filePath = StringUtils.replace(this.filePath, "/", Globals.DEFAULT_PAGE_SEPARATOR);
		filePath = StringUtils.replace(filePath, "\\", Globals.DEFAULT_PAGE_SEPARATOR);
		String fileName = StringUtils.getFilename(filePath);
		String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
		int index = filePath.lastIndexOf(Globals.DEFAULT_PAGE_SEPARATOR);
		String folderPath = index == Globals.DEFAULT_VALUE_INT ? "." : filePath.substring(0, index);
		return FileUtils.listFiles(FileUtils.getFile(folderPath), (dir, name) -> {
			if (dir != null && dir.isDirectory() && dir.exists() && name != null) {
				if (FileUtils.isDirectory(dir.getAbsolutePath() + Globals.DEFAULT_PAGE_SEPARATOR + name)) {
					return false;
				}
				return name.startsWith(baseName);
			}
			return Boolean.FALSE;
		}, true, false, false);
	}

	@Override
	@Nonnull
	public List<String> splitFiles(final String regex) throws IOException {
		Path directory = Path.of(this.filePath).toAbsolutePath().getParent();
		List<String> volumePaths = new ArrayList<>();
		try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
			Pattern pattern = Pattern.compile(regex);
			for (Path entry : entries) {
				if (pattern.matcher(entry.getFileName().toString()).matches() && Files.isRegularFile(entry)) {
					volumePaths.add(entry.toString());
				}
			}
		} catch (DirectoryIteratorException e) {
			throw ArchiveException.wrap(0x0000001A03A4L, e.getCause());
		}
		return volumePaths;
	}

	@Override
	@Nonnull
	public DataFile newFile(final String filePath, final String mode) throws IOException {
		return new LocalDataFile(filePath, StringUtils.isEmpty(mode) ? this.currentMode() : mode);
	}

	@Override
	public void publishArchive(final Path staged, final String destination, final boolean replace) throws IOException {
		Path target = Path.of(destination);
		if (replace) {
			Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} else {
			if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
				throw new FileAlreadyExistsException(target.toString());
			}
			Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE);
		}
	}

	@Override
	public void publishArchiveSet(final Map<Path, String> stagedVolumes, final List<String> originalVolumes,
	                              final Path backupDirectory) throws IOException {
		Files.createDirectories(backupDirectory);

		Set<Path> originals = new HashSet<>();
		for (String original : originalVolumes) {
			originals.add(Path.of(original).toAbsolutePath().normalize());
		}

		for (String destination : stagedVolumes.values()) {
			Path target = Path.of(destination).toAbsolutePath().normalize();
			if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !originals.contains(target)) {
				throw new FileAlreadyExistsException(target.toString());
			}
		}

		Map<Path, Path> backups = new LinkedHashMap<>();
		List<Path> installed = new ArrayList<>();

		try {
			for (Path original : originals) {
				if (!Files.exists(original, LinkOption.NOFOLLOW_LINKS)) {
					continue;
				}

				Path backup = backupDirectory.resolve(original.getFileName());
				Files.move(original, backup);
				backups.put(original, backup);
			}

			for (Map.Entry<Path, String> file : stagedVolumes.entrySet()) {
				Path destination = Path.of(file.getValue()).toAbsolutePath().normalize();
				Files.move(file.getKey(), destination);
				installed.add(destination);
			}
		} catch (IOException | RuntimeException failure) {
			for (int index = installed.size() - 1; index >= 0; index--) {
				try {
					Files.deleteIfExists(installed.get(index));
				} catch (IOException | RuntimeException cleanupFailure) {
					failure.addSuppressed(cleanupFailure);
				}
			}

			for (Map.Entry<Path, Path> backup : backups.entrySet()) {
				try {
					Files.move(backup.getValue(), backup.getKey(), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException | RuntimeException restoreFailure) {
					failure.addSuppressed(restoreFailure);
				}
			}

			throw ArchiveException.propagate(0x0000001A03A5L, failure);
		}
	}

	/**
	 * <h3 class="en-US">Confirm open mode</h3>
	 * <h3 class="zh-CN">判断打开模式</h3>
	 *
	 * @param filePath <span class="en-US">Local file path</span>
	 *                 <span class="zh-CN">本地文件地址</span>
	 * @param mode     <span class="en-US">Data file open mode</span>
	 *                 <span class="zh-CN">文件打开模式</span>
	 */
	private static OpenMode openMode(final String filePath, @Nonnull final String mode) {
		if (mode.equalsIgnoreCase("r")) {
			return OpenMode.READ;
		} else {
			return FileUtils.isExists(filePath) ? OpenMode.EDIT : OpenMode.CREATE;
		}
	}
}
