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
import jcifs.CIFSContext;
import jcifs.CIFSException;
import jcifs.smb.NtlmPasswordAuthenticator;
import jcifs.smb.SmbException;
import jcifs.smb.SmbFile;
import jcifs.smb.SmbRandomAccessFile;
import org.nervousync.archive.DataFile;
import org.nervousync.enumerations.archive.OpenMode;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.logger.LoggerUtils;
import org.nervousync.utils.net.EnhanceFileUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * <h2 class="en-US">Samba data file implement class</h2>
 * <h2 class="zh-CN">Samba数据文件实现类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class SambaDataFile extends SmbRandomAccessFile implements DataFile {

	/**
	 * <span class="en-US">Multilingual supported logger instance</span>
	 * <span class="zh-CN">多语言支持的日志对象</span>
	 */
	private static final LoggerUtils.Logger LOGGER = LoggerUtils.getLogger(SambaDataFile.class);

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
	 * <span class="en-US">Context</span>
	 * <span class="zh-CN">上下文</span>
	 */
	private final CIFSContext context;

	/**
	 * <h3 class="en-US">Constructor method for the samba data file implement class</h3>
	 * <h3 class="zh-CN">Samba数据文件实现类的构造方法</h3>
	 *
	 * @param smbLocation   <span class="en-US">File path</span>
	 *                      <span class="zh-CN">文件地址</span>
	 * @param mode          <span class="en-US">The open mode</span>
	 *                      <span class="zh-CN">打开模式</span>
	 * @param properties    <span class="en-US">Properties information</span>
	 *                      <span class="zh-CN">参数信息</span>
	 * @param authenticator <span class="en-US">The authenticator information</span>
	 *                      <span class="zh-CN">身份认证信息</span>
	 * @throws CIFSException         <span class="en-US">If CIFS properties has error</span>
	 *                               <span class="zh-CN">如果CIFS属性信息出现错误</span>
	 * @throws MalformedURLException <span class="en-US">If the samba location is invalid</span>
	 *                               <span class="zh-CN">如果文件地址错误</span>
	 */
	public SambaDataFile(final String smbLocation, final String mode, final Properties properties,
	                     final NtlmPasswordAuthenticator authenticator) throws CIFSException, MalformedURLException {
		this(smbLocation, mode, EnhanceFileUtils.generateContext(properties, authenticator));
	}

	/**
	 * <h3 class="en-US">Constructor method for the samba data file implement class</h3>
	 * <h3 class="zh-CN">Samba数据文件实现类的构造方法</h3>
	 *
	 * @param smbLocation <span class="en-US">File path</span>
	 *                    <span class="zh-CN">文件地址</span>
	 * @param mode        <span class="en-US">The open mode</span>
	 *                    <span class="zh-CN">打开模式</span>
	 * @param context     <span class="en-US">Context information</span>
	 *                    <span class="zh-CN">环境上下文</span>
	 * @throws CIFSException         <span class="en-US">If CIFS properties has error</span>
	 *                               <span class="zh-CN">如果CIFS属性信息出现错误</span>
	 * @throws MalformedURLException <span class="en-US">If the samba location is invalid</span>
	 *                               <span class="zh-CN">如果文件地址错误</span>
	 */
	public SambaDataFile(final String smbLocation, final String mode, final CIFSContext context)
			throws CIFSException, MalformedURLException {
		this(new SmbFile(smbLocation, context), mode, context);
	}

	/**
	 * <h3 class="en-US">Constructor method for the samba data file implement class</h3>
	 * <h3 class="zh-CN">Samba数据文件实现类的构造方法</h3>
	 *
	 * @param smbFile <span class="en-US">Samba file instance object</span>
	 *                <span class="zh-CN">Samba 文件对象</span>
	 * @param mode    <span class="en-US">The open mode</span>
	 *                <span class="zh-CN">打开模式</span>
	 * @param context <span class="en-US">Context information</span>
	 *                <span class="zh-CN">环境上下文</span>
	 * @throws SmbException <span class="en-US">If an error occurs when open samba file</span>
	 *                      <span class="zh-CN">打开文件出现错误</span>
	 */
	private SambaDataFile(final SmbFile smbFile, final String mode, final CIFSContext context) throws SmbException {
		this(smbFile, mode, context,
				"r".equalsIgnoreCase(mode) ? OpenMode.READ : (smbFile.exists() ? OpenMode.EDIT : OpenMode.CREATE));
	}

	/**
	 * <h3 class="en-US">Constructor method for the samba data file implement class</h3>
	 * <h3 class="zh-CN">Samba数据文件实现类的构造方法</h3>
	 *
	 * @param smbFile  <span class="en-US">Samba file instance object</span>
	 *                 <span class="zh-CN">Samba 文件对象</span>
	 * @param mode     <span class="en-US">The open mode</span>
	 *                 <span class="zh-CN">打开模式</span>
	 * @param context  <span class="en-US">Context information</span>
	 *                 <span class="zh-CN">环境上下文</span>
	 * @param openMode <span class="en-US">Enumeration value of the open mode</span>
	 *                 <span class="zh-CN">打开模式枚举值</span>
	 * @throws SmbException <span class="en-US">If an error occurs when open samba file</span>
	 *                      <span class="zh-CN">打开文件出现错误</span>
	 */
	private SambaDataFile(final SmbFile smbFile, final String mode, final CIFSContext context, final OpenMode openMode)
			throws SmbException {
		super(smbFile, mode);
		this.filePath = smbFile.getCanonicalPath();
		this.openMode = openMode;
		this.context = context;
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
	public List<String> splitFiles() throws IOException {
		try (SmbFile source = this.resource(this.filePath)) {
			String name = source.getName();
			int extension = name.lastIndexOf('.');
			String prefix = extension < 0 ? name : name.substring(0, extension);
			return this.splitFiles(Pattern.quote(prefix) + ".*");
		}
	}

	@Override
	@Nonnull
	public List<String> splitFiles(final String regex) throws IOException {
		Pattern pattern = Pattern.compile(regex);
		List<String> volumes = new ArrayList<>();
		try (SmbFile source = this.resource(this.filePath);
		     SmbFile parent = this.resource(source.getParent())) {
			for (SmbFile child : parent.listFiles()) {
				try (child) {
					if (pattern.matcher(child.getName()).matches() && child.isFile()) {
						volumes.add(child.getCanonicalPath());
					}
				}
			}
		}
		return volumes;
	}

	@Override
	@Nonnull
	public DataFile newFile(final String filePath, final String mode) throws IOException {
		return new SambaDataFile(filePath, StringUtils.isEmpty(mode) ? this.currentMode() : mode, this.context);
	}

	@Override
	public void publishArchive(final Path staged, final String destination, final boolean replace) throws IOException {
		boolean directory = Files.isDirectory(staged, LinkOption.NOFOLLOW_LINKS);
		String target = this.canonical(withDirectorySuffix(destination, directory));
		boolean targetExists = this.exists(target);
		if (!replace && targetExists) {
			throw new FileAlreadyExistsException(target);
		}
		String workspace = this.createWorkspace(this.parentOf(target));
		Throwable failure = null;
		try {
			String uploaded = withDirectorySuffix(workspace + "archive", directory);
			this.upload(staged, uploaded);
			this.rename(uploaded, target, targetExists);
		} catch (IOException | RuntimeException e) {
			failure = e;
			throw e;
		} finally {
			this.removeWorkspace(workspace, failure);
		}
	}

	/**
	 * Publishes volumes within one SMB directory. If restoration fails, the suppressed exception identifies
	 * the remote workspace containing the backups.
	 *
	 * @param stagedVolumes   Local staging files and their SMB destinations.
	 * @param originalVolumes Original SMB volumes that may be replaced or retired.
	 * @param backupDirectory Local workspace used to record the location of remote recovery files.
	 * @throws IOException If validation, upload, installation or rollback fails.
	 */
	@Override
	public void publishArchiveSet(final Map<Path, String> stagedVolumes, final List<String> originalVolumes,
	                              final Path backupDirectory) throws IOException {
		Map<String, Path> destinations = new LinkedHashMap<>();
		for (Map.Entry<Path, String> entry : stagedVolumes.entrySet()) {
			if (!Files.isRegularFile(entry.getKey(), LinkOption.NOFOLLOW_LINKS)) {
				throw new IOException("Expected a regular staged archive volume: " + entry.getKey());
			}
			String destination = this.volumeLocation(entry.getValue());
			if (destinations.putIfAbsent(destination, entry.getKey()) != null) {
				throw new IOException("Duplicate SMB archive destination: " + destination);
			}
		}
		Set<String> originals = new LinkedHashSet<>();
		for (String original : originalVolumes) {
			originals.add(this.volumeLocation(original));
		}
		if (destinations.isEmpty() && originals.isEmpty()) {
			return;
		}
		String anchor = destinations.isEmpty() ? originals.iterator().next() : destinations.keySet().iterator().next();
		String parent = this.parentOf(anchor);
		for (String original : originals) {
			this.requireParent(original, parent);
		}
		for (String destination : destinations.keySet()) {
			this.requireParent(destination, parent);
			if (!originals.contains(destination) && this.exists(destination)) {
				throw new FileAlreadyExistsException(destination);
			}
		}

		String workspace = this.createWorkspace(parent);
		Map<String, String> uploaded = new LinkedHashMap<>();
		Map<String, String> backups = new LinkedHashMap<>();
		List<String> installed = new ArrayList<>();
		boolean preserveWorkspace = false;
		Throwable failure = null;
		try {
			for (Map.Entry<String, Path> entry : destinations.entrySet()) {
				String temporary = workspace + "new-" + uploaded.size();
				this.upload(entry.getValue(), temporary);
				uploaded.put(entry.getKey(), temporary);
			}
			for (String original : originals) {
				if (this.exists(original)) {
					try (SmbFile file = this.resource(original)) {
						if (!file.isFile()) {
							throw new IOException("Expected a regular original SMB volume: " + original);
						}
					}
					String backup = workspace + "backup-" + backups.size();
					this.rename(original, backup, false);
					backups.put(original, backup);
				}
			}
			for (Map.Entry<String, String> entry : uploaded.entrySet()) {
				this.rename(entry.getValue(), entry.getKey(), false);
				installed.add(entry.getKey());
			}
		} catch (IOException | RuntimeException e) {
			failure = e;
			preserveWorkspace = !this.restore(installed, backups, e);
			if (preserveWorkspace) {
				e.addSuppressed(new IOException("SMB recovery files remain at " + workspace));
				try {
					Files.createDirectories(backupDirectory);
					List<String> recovery = new ArrayList<>();
					recovery.add(workspace);
					backups.forEach((original, backup) -> recovery.add(backup + " -> " + original));
					Files.write(backupDirectory.resolve("smb-recovery.txt"), recovery);
				} catch (IOException | RuntimeException recordFailure) {
					e.addSuppressed(recordFailure);
				}
			}
			throw e;
		} finally {
			if (!preserveWorkspace) {
				this.removeWorkspace(workspace, failure);
			}
		}
	}

	private boolean restore(@Nonnull final List<String> installed, final Map<String, String> backups,
	                        final Throwable failure) {
		boolean restored = true;
		for (int index = installed.size() - 1; index >= 0; index--) {
			try (SmbFile file = this.resource(installed.get(index))) {
				file.delete();
			} catch (IOException | RuntimeException e) {
				failure.addSuppressed(e);
				restored = false;
			}
		}
		for (Map.Entry<String, String> backup : backups.entrySet()) {
			try {
				this.rename(backup.getValue(), backup.getKey(), false);
			} catch (IOException | RuntimeException e) {
				failure.addSuppressed(e);
				restored = false;
			}
		}
		return restored;
	}

	@Nonnull
	private SmbFile resource(@Nonnull final String location) throws IOException {
		if (!location.regionMatches(true, 0, "smb://", 0, 6)) {
			throw new IOException("Expected an SMB URL");
		}
		return new SmbFile(location, this.context);
	}

	private String canonical(final String location) throws IOException {
		try (SmbFile file = this.resource(location)) {
			if (file.getLocator().getURL().getUserInfo() != null) {
				throw new IOException("Supply SMB publication credentials through the CIFS context");
			}
			if (file.getShare() == null || "\\".equals(file.getLocator().getUNCPath())) {
				throw new IOException("Expected an archive destination within an SMB share");
			}
			return file.getCanonicalPath();
		}
	}

	@Nonnull
	private String volumeLocation(final String location) throws IOException {
		String volume = this.canonical(location);
		if (volume.endsWith("/")) {
			throw new IOException("Expected an SMB volume file");
		}
		return volume;
	}

	private String parentOf(final String location) throws IOException {
		try (SmbFile file = this.resource(location)) {
			return file.getParent();
		}
	}

	private void requireParent(final String location, final String parent) throws IOException {
		if (!parent.equals(this.parentOf(location))) {
			throw new IOException("SMB archive volumes must be in the same directory");
		}
	}

	private boolean exists(final String location) throws IOException {
		try (SmbFile file = this.resource(location)) {
			return file.exists();
		}
	}

	@Nonnull
	private String createWorkspace(final String parent) throws IOException {
		String location = parent + ".nervousync-archive-" + UUID.randomUUID() + "/";
		try (SmbFile workspace = this.resource(location)) {
			workspace.mkdir();
		}
		return location;
	}

	private void removeWorkspace(final String location, final Throwable failure) {
		try (SmbFile workspace = this.resource(location)) {
			workspace.delete();
		} catch (IOException | RuntimeException e) {
			if (failure != null) {
				failure.addSuppressed(e);
			} else {
				LOGGER.warn("Archive_SMB_Staging_Cleanup_Error", e);
			}
		}
	}

	private void rename(final String source, final String target, final boolean replace) throws IOException {
		try (SmbFile from = this.resource(source); SmbFile to = this.resource(target)) {
			from.renameTo(to, replace);
		}
	}

	private void upload(final Path source, final String target) throws IOException {
		if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
			try (SmbFile directory = this.resource(target); Stream<Path> children = Files.list(source)) {
				directory.mkdir();
				for (Path child : (Iterable<Path>) children::iterator) {
					String name =
							new URI(null, null, "/" + child.getFileName(), null)
									.toASCIIString()
									.substring(1);
					String location = target + name;
					this.upload(child,
							withDirectorySuffix(location, Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS)));
				}
			} catch (URISyntaxException e) {
				throw new IOException("Invalid staged SMB member name", e);
			}
		} else if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
			try (SmbFile file = this.resource(target); OutputStream out = file.openOutputStream()) {
				Files.copy(source, out);
			}
		} else {
			throw new IOException("Expected a regular staged archive file or directory: " + source);
		}
	}

	private static String withDirectorySuffix(final String location, final boolean directory) {
		return directory && !location.endsWith("/") ? location + "/" : location;
	}
}
