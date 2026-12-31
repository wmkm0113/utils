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
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.enumerations.CompressionFraming;
import org.nervousync.commons.Globals;
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.utils.commons.StringUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * <h2 class="en-US">Tar options</h2>
 * <h2 class="zh-CN">Tar 选项</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Nov 29, 2017 15:51:12 $
 */
public final class TarOptions {

	/**
	 * <span class="en-US">Placeholder for a six-digit split volume number.</span>
	 * <span class="zh-CN">六位分卷编号的占位符。</span>
	 */
	private static final String VOLUME_COUNT = "{count}";

	/**
	 * <span class="en-US">Archive is split file status</span>
	 * <span class="zh-CN">分卷压缩包标记</span>
	 */
	private final boolean splitArchive;
	/**
	 * <span class="en-US">Archive split length</span>
	 * <span class="zh-CN">分卷长度</span>
	 */
	private final long splitLength;
	/**
	 * <span class="en-US">Archive split volume file name template</span>
	 * <span class="zh-CN">分卷文件名模板</span>
	 */
	private final String volumeTemplate;
	/**
	 * <span class="en-US">Split type</span>
	 * <span class="zh-CN">分卷类型</span>
	 */
	private final SplitType splitType;
	/**
	 * <span class="en-US">Regular expression for split-volume filenames</span>
	 * <span class="zh-CN">分卷文件名正则表达式</span>
	 */
	private final String splitPattern;
	/**
	 * <span class="en-US">Sort comparator</span>
	 * <span class="zh-CN">排序比较器</span>
	 */
	private final Comparator<String> sortComparator;
	/**
	 * <span class="en-US">Split first compression last flag</span>
	 * <span class="zh-CN">先分卷再压缩标记</span>
	 */
	private final boolean splitFirst;
	/**
	 * <span class="en-US">Enumeration value of the compression framing</span>
	 * <span class="zh-CN">压缩架构枚举值</span>
	 */
	private final CompressionFraming framing;
	/**
	 * <span class="en-US">Compression level</span>
	 * <span class="zh-CN">压缩等级</span>
	 */
	private final int compressionLevel;

	/**
	 * <h3 class="en-US">Constructor method for the tar options</h3>
	 * <h3 class="zh-CN">Tar 选项的构造方法</h3>
	 *
	 * @param builder <span class="en-US">Tar options builder</span>
	 *                <span class="zh-CN">Tar 选项构建器</span>
	 */
	private TarOptions(final Builder builder) {
		this.splitArchive = builder.splitArchive;
		this.splitLength = builder.splitLength;
		this.volumeTemplate = builder.volumeTemplate;
		this.splitType = builder.splitType;
		this.splitPattern = builder.splitPattern.pattern();
		this.sortComparator = builder.sortComparator;
		this.splitFirst = builder.splitFirst;
		this.framing = builder.framing;
		this.compressionLevel = builder.compressionLevel;
	}

	/**
	 * <h3 class="en-US">Read the configured physical volume limit.</h3>
	 * <h3 class="zh-CN">获取配置的物理卷大小上限。</h3>
	 *
	 * @return <span class="en-US">Maximum bytes per output file, or zero for single-volume or discovery-only options.</span>
	 *         <span class="zh-CN">每个分卷文件最多占用的字节数。单卷和仅用于发现卷的配置返回零。</span>
	 */
	public long getSplitLength() {
		return this.splitLength;
	}

	/**
	 * <h3 class="en-US">Generate the filename for a volume or a single output file.</h3>
	 * <h3 class="zh-CN">生成分卷或单卷输出文件名。</h3>
	 *
	 * @param number <span class="en-US">One-based volume number (1–999999) for split output. Ignored for single output.</span>
	 *               <span class="zh-CN">分卷编号，范围为 1 至 999999。单卷忽略此参数。</span>
	 * @return <span class="en-US">The template with a six-digit number for split output, or the configured name with the compression suffix for single output.</span>
	 *         <span class="zh-CN">分卷返回填入六位编号的模板名；单卷返回按压缩格式添加后缀的文件名。</span>
	 * @throws IllegalStateException <span class="en-US">If no name template is configured.</span>
	 *                               <span class="zh-CN">未配置文件名模板时抛出。</span>
	 * @throws IllegalArgumentException <span class="en-US">If the split volume number is out of range.</span>
	 *                                  <span class="zh-CN">分卷编号超出范围时抛出。</span>
	 * @throws IOException <span class="en-US">If the compression framing is unsupported.</span>
	 *                     <span class="zh-CN">压缩格式不受支持时抛出。</span>
	 */
	@Nonnull
	public String volumeName(final int number) throws IOException {
		if (StringUtils.isEmpty(this.volumeTemplate)) {
			throw new IllegalStateException("Missing TAR volume output configuration");
		}
		String volumeName = this.volumeTemplate;
		switch (this.framing) {
			case RAW:
				break;
			case XZ:
				volumeName += ".xz";
				break;
			case GZIP:
				volumeName += ".gz";
				break;
			case BZIP2_STREAM:
				volumeName += ".bz2";
				break;
			default:
				throw new ArchiveException(0x0000001A0335L, this.framing);
		}
		if (this.splitArchive) {
			if (number < 1 || number > 999999) {
				throw new IllegalArgumentException("TAR volume number out of range: " + number);
			}
			String digits = String.format(Locale.ROOT, "%06d", number);
			return this.volumeTemplate.replace(VOLUME_COUNT, digits);
		}
		return volumeName;
	}

	/**
	 * <h3 class="en-US">Create a builder for a single uncompressed TAR by default.</h3>
	 * <h3 class="zh-CN">创建选项构建器，默认使用单卷、无压缩 TAR。</h3>
	 *
	 * @return <span class="en-US">A new builder.</span>
	 *         <span class="zh-CN">新的构建器。</span>
	 */
	@Nonnull
	public static Builder newBuilder() {
		return newBuilder(null);
	}

	/**
	 * <h3 class="en-US">Create a builder for a single uncompressed TAR by default.</h3>
	 * <h3 class="zh-CN">创建选项构建器，默认使用单卷、无压缩 TAR。</h3>
	 *
	 * @return <span class="en-US">A new builder.</span>
	 *         <span class="zh-CN">新的构建器。</span>
	 */
	@Nonnull
	public static Builder newBuilder(final TarOptions options) {
		return new Builder(options);
	}

	/**
	 * <h3 class="en-US">Getter method for the archive is split file status</h3>
	 * <h3 class="zh-CN">分卷压缩包标记的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Archive is split file status</span>
	 * <span class="zh-CN">分卷压缩包标记</span>
	 */
	public boolean isSplitArchive() {
		return this.splitArchive;
	}

	/**
	 * <h3 class="en-US">Getter method for the split type</h3>
	 * <h3 class="zh-CN">分卷类型的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Split type</span>
	 * <span class="zh-CN">分卷类型</span>
	 */
	public SplitType getSplitType() {
		return this.splitType;
	}

	/**
	 * <h3 class="en-US">Getter method for the regular expression for split-volume filenames</h3>
	 * <h3 class="zh-CN">分卷文件名正则表达式的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Regular expression for split-volume filenames</span>
	 * <span class="zh-CN">分卷文件名正则表达式</span>
	 */
	public String getSplitPattern() {
		return this.splitPattern;
	}

	/**
	 * <h3 class="en-US">Get the ordering used during volume discovery.</h3>
	 * <h3 class="zh-CN">获取卷发现时使用的排序规则。</h3>
	 *
	 * @return <span class="en-US">Comparator for discovered paths, or null to retain the provider's order.</span>
	 *         <span class="zh-CN">卷路径比较器；为 null 时保留数据提供方返回的顺序。</span>
	 */
	public Comparator<String> getSortComparator() {
		return this.sortComparator;
	}

	/**
	 * <h3 class="en-US">Get the order of volume splitting and archive compression.</h3>
	 * <h3 class="zh-CN">获取分卷与归档压缩的先后顺序。</h3>
	 *
	 * @return <span class="en-US">True for independently compressed volumes, false for splitting one archive stream after compression.</span>
	 *         <span class="zh-CN">true 表示先分卷再逐卷压缩，false 表示先压缩整条归档流再分卷。</span>
	 */
	public boolean isSplitFirst() {
		return this.splitFirst;
	}

	/**
	 * <h3 class="en-US">Get the compression framing for staged regular-file payloads.</h3>
	 * <h3 class="zh-CN">获取暂存普通文件正文时使用的压缩格式。</h3>
	 *
	 * @return <span class="en-US">Member framing, applied when splitFirst is false. Archive framing is supplied separately when opening the archive.</span>
	 *         <span class="zh-CN">条目正文压缩格式，在 splitFirst 为 false 时使用。归档压缩格式在打开归档时单独指定。</span>
	 */
	public CompressionFraming getFraming() {
		return this.framing;
	}

	/**
	 * <h3 class="en-US">Getter method for the compress level</h3>
	 * <h3 class="zh-CN">压缩等级的Getter方法</h3>
	 *
	 * @return <span class="en-US">Compress level</span>
	 * <span class="zh-CN">压缩等级</span>
	 */
	public int getCompressionLevel() {
		return this.compressionLevel;
	}

	/**
	 * <h2 class="en-US">Enumeration value of the archive split type</h2>
	 * <h2 class="zh-CN">分卷类型枚举值</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	public enum SplitType {
		/**
		 * <span class="en-US">GNU volume labels and file continuation headers.</span>
		 * <span class="zh-CN">采用 GNU 卷标与文件续卷头。</span>
		 */
		GNU,
		/**
		 * <span class="en-US">PAX records describing volume labels and file continuations.</span>
		 * <span class="zh-CN">采用 PAX 记录描述卷标和文件续卷信息。</span>
		 */
		PAX,
		/**
		 * <span class="en-US">Consecutive segments of a single byte stream.</span>
		 * <span class="zh-CN">同一字节流的连续分段。</span>
		 */
		STREAM,
		/**
		 * <span class="en-US">Single archive without volume discovery.</span>
		 * <span class="zh-CN">单卷归档，无需发现其他卷。</span>
		 */
		NONE
	}

	/**
	 * <h2 class="en-US">Tar options builder</h2>
	 * <h2 class="zh-CN">Tar 选项构建器</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Nov 29, 2017 15:51:12 $
	 */
	public static final class Builder implements org.nervousync.builder.Builder<TarOptions> {

		/**
		 * <span class="en-US">Archive is split file status</span>
		 * <span class="zh-CN">分卷压缩包标记</span>
		 */
		private boolean splitArchive = false;
		/**
		 * <span class="en-US">Archive split length</span>
		 * <span class="zh-CN">分卷长度</span>
		 */
		private long splitLength;
		/**
		 * <span class="en-US">Archive split volume file name template</span>
		 * <span class="zh-CN">分卷文件名模板</span>
		 */
		private String volumeTemplate;
		/**
		 * <span class="en-US">Split type</span>
		 * <span class="zh-CN">分卷类型</span>
		 */
		private SplitType splitType = SplitType.NONE;
		/**
		 * <span class="en-US">Regular expression for split-volume filenames</span>
		 * <span class="zh-CN">分卷文件名正则表达式</span>
		 */
		private Pattern splitPattern = Pattern.compile(Globals.DEFAULT_VALUE_STRING);
		/**
		 * <span class="en-US">Sort comparator</span>
		 * <span class="zh-CN">排序比较器</span>
		 */
		private Comparator<String> sortComparator = null;
		/**
		 * <span class="en-US">Split first compression last flag</span>
		 * <span class="zh-CN">先分卷再压缩标记</span>
		 */
		private boolean splitFirst = false;
		/**
		 * <span class="en-US">Enumeration value of the compression framing</span>
		 * <span class="zh-CN">压缩架构枚举值</span>
		 */
		private CompressionFraming framing = CompressionFraming.RAW;
		/**
		 * <span class="en-US">Compression level</span>
		 * <span class="zh-CN">压缩等级</span>
		 */
		private int compressionLevel = 6;

		/**
		 * <h3 class="en-US">Private constructor method for the tar options builder</h3>
		 * <h3 class="zh-CN">Tar 选项构建器的私有构造方法</h3>
		 *
		 * @param options <span class="en-US">Tar options</span>
		 *                <span class="zh-CN">Tar 选项</span>
		 */
		private Builder(final TarOptions options) {
			if (options != null) {
				this.splitArchive = options.splitArchive;
				this.splitLength = options.splitLength;
				this.volumeTemplate = options.volumeTemplate;
				this.splitType = options.splitType;
				if (StringUtils.notBlank(options.splitPattern)) {
					this.splitPattern = Pattern.compile(options.splitPattern);
				}
				this.sortComparator = options.sortComparator;
				this.splitFirst = options.splitFirst;
			}
		}

		/**
		 * <h3 class="en-US">Configure discovery of existing volumes and clear any output volume size and naming template.</h3>
		 * <h3 class="zh-CN">配置已有卷的发现规则，并清除写入卷大小和命名模板。</h3>
		 *
		 * @param splitType <span class="en-US">Layout of the set (STREAM, GNU or PAX).</span>
		 *                  <span class="zh-CN">卷布局（STREAM、GNU 或 PAX）。</span>
		 * @param splitFirst <span class="en-US">True to decompress each volume separately, false to decompress the combined stream.</span>
		 *                   <span class="zh-CN">true 表示逐卷解压，false 表示拼接后统一解压。</span>
		 * @param splitPattern <span class="en-US">Regular expression matching physical volume filenames.</span>
		 *                     <span class="zh-CN">匹配物理卷文件名的正则表达式。</span>
		 * @param sortComparator <span class="en-US">Comparator for discovered paths, or null to keep their discovery order.</span>
		 *                       <span class="zh-CN">卷路径比较器；为 null 时保留发现顺序。</span>
		 * @return <span class="en-US">This builder.</span>
		 *         <span class="zh-CN">当前构建器。</span>
		 * @throws IllegalArgumentException <span class="en-US">If the type is NONE or the expression is empty or invalid.</span>
		 *                                  <span class="zh-CN">卷类型为 NONE，或正则表达式为空、语法无效时抛出。</span>
		 */
		public Builder splitArchive(@Nonnull final SplitType splitType, final boolean splitFirst,
		                            @Nonnull final String splitPattern, final Comparator<String> sortComparator) {
			Objects.requireNonNull(splitType, "splitType");
			if (splitType == SplitType.NONE) {
				throw new IllegalArgumentException("A split archive requires a volume type");
			}
			if (StringUtils.isEmpty(splitPattern)) {
				throw new IllegalArgumentException("Missing volume filename pattern");
			}
			this.splitPattern = Pattern.compile(splitPattern);
			this.splitLength = 0;
			this.volumeTemplate = null;
			this.splitArchive = true;
			this.splitType = splitType;
			this.splitFirst = splitFirst;
			this.sortComparator = sortComparator;
			return this;
		}

		/**
		 * <h3 class="en-US">Configure regular-file payload compression and the level used by BZip2 and XZ encoders.</h3>
		 * <h3 class="zh-CN">配置普通文件正文的压缩格式，以及 BZip2 和 XZ 编码器使用的压缩级别。</h3>
		 *
		 * @param framing <span class="en-US">Member framing when splitFirst is false. Use RAW when requesting archive compression.</span>
		 *                <span class="zh-CN">splitFirst 为 false 时的条目正文格式。启用归档压缩时使用 RAW。</span>
		 * @param compressionLevel <span class="en-US">Encoder level (default 6). GZIP uses its encoder default.</span>
		 *                         <span class="zh-CN">编码器级别，默认为 6。GZIP 使用其编码器默认级别。</span>
		 * @return <span class="en-US">This builder.</span>
		 *         <span class="zh-CN">当前构建器。</span>
		 */
		public Builder compression(final CompressionFraming framing, final int compressionLevel) {
			this.framing = framing;
			this.compressionLevel = compressionLevel;
			return this;
		}

		/**
		 * <h3 class="en-US">Set the output name. For a writable volume set, also rebuild its discovery expression.</h3>
		 * <h3 class="zh-CN">设置输出名称。若已配置分卷写入，则同时更新卷发现正则。</h3>
		 *
		 * @param volumeTemplate <span class="en-US">Single output name, or a split-volume prefix or template containing one {@code {count}} marker.</span>
		 *                       <span class="zh-CN">单卷输出名，或分卷前缀、含一个 {@code {count}} 标记的分卷模板。</span>
		 * @return <span class="en-US">This builder.</span>
		 *         <span class="zh-CN">当前构建器。</span>
		 * @throws IllegalArgumentException <span class="en-US">If the name is invalid for a configured writable volume set.</span>
		 *                                  <span class="zh-CN">已启用分卷写入且名称无效时抛出。</span>
		 * @throws NullPointerException <span class="en-US">If a writable volume set is configured and the template is null.</span>
		 *                              <span class="zh-CN">已启用分卷写入且模板为 null 时抛出。</span>
		 */
		public Builder volumeTemplate(final String volumeTemplate) {
			if (this.splitArchive && this.splitLength > 0) {
				return this.splitArchive(this.splitType, this.splitFirst,
						this.splitLength, volumeTemplate);
			}
			this.volumeTemplate = volumeTemplate;
			return this;
		}

		/**
		 * <h3 class="en-US">Configure a numbered volume set for creation and discovery. Commit atomically publishes the set as a new directory. Open a volume with the same options to read the set.</h3>
		 * <h3 class="zh-CN">配置编号分卷的创建与发现。提交时将整组卷作为新目录原子发布，读取时使用相同配置打开其中一个卷。</h3>
		 *
		 * @param type <span class="en-US">STREAM, GNU or PAX layout.</span>
		 *             <span class="zh-CN">STREAM、GNU 或 PAX 布局。</span>
		 * @param splitFirst <span class="en-US">True to split before compressing each volume, false to split a compressed stream. Compressed GNU and PAX output requires true.</span>
		 *                   <span class="zh-CN">true 表示先分卷再逐卷压缩，false 表示先压缩再分卷。压缩的 GNU 和 PAX 分卷要求为 true。</span>
		 * @param splitLength <span class="en-US">Maximum physical bytes per volume, including compression overhead and continuation headers. A limit too small to hold a frame can cause commit to fail.</span>
		 *                    <span class="zh-CN">每个物理卷的最大字节数，含压缩开销和续卷头。上限不足以容纳一个压缩帧时，提交可能失败。</span>
		 * @param volumeTemplate <span class="en-US">Filename with one {@code {count}} marker, or a literal prefix to which a dot and six-digit number are appended. Numbering starts at 000001.</span>
		 *                       <span class="zh-CN">含一个 {@code {count}} 标记的文件名，或按字面使用的前缀。前缀后追加点和六位卷号，卷号从 000001 开始。</span>
		 * @return <span class="en-US">This builder.</span>
		 *         <span class="zh-CN">当前构建器。</span>
		 * @throws IllegalArgumentException <span class="en-US">If the size is nonpositive, type is NONE, or the template is not a single filename or repeats the marker.</span>
		 *                                  <span class="zh-CN">卷大小非正、类型为 NONE、模板不是单个文件名或标记重复时抛出。</span>
		 * @throws NullPointerException <span class="en-US">If type or volumeTemplate is null.</span>
		 *                              <span class="zh-CN">卷类型或模板为 null 时抛出。</span>
		 */
		public Builder splitArchive(@Nonnull final SplitType type, final boolean splitFirst,
		                            final long splitLength, @Nonnull final String volumeTemplate) {
			Objects.requireNonNull(volumeTemplate, "volumeTemplate");
			if (splitLength <= 0) {
				throw new IllegalArgumentException("TAR volume size must be positive");
			}
			if (volumeTemplate.isEmpty() || volumeTemplate.indexOf('/') >= 0
					|| volumeTemplate.indexOf('\\') >= 0 || Path.of(volumeTemplate).getRoot() != null) {
				throw new IllegalArgumentException("Expected a TAR volume filename template");
			}

			String template = volumeTemplate.contains(VOLUME_COUNT)
					? volumeTemplate
					: volumeTemplate + "." + VOLUME_COUNT;

			int index = template.indexOf(VOLUME_COUNT);
			if (index != template.lastIndexOf(VOLUME_COUNT)) {
				throw new IllegalArgumentException("Only one {count} is allowed in a TAR volume template");
			}

			String prefix = template.substring(0, index);
			String suffix = template.substring(index + VOLUME_COUNT.length());
			String pattern = Pattern.quote(prefix) + "(?!000000)[0-9]{6}" + Pattern.quote(suffix);

			this.splitArchive(type, splitFirst, pattern, Comparator.naturalOrder());
			this.splitLength = splitLength;
			this.volumeTemplate = template;
			return this;
		}

		/**
		 * <h3 class="en-US">Build a snapshot of the current TAR options.</h3>
		 * <h3 class="zh-CN">根据当前配置构建 TAR 选项快照。</h3>
		 *
		 * @return <span class="en-US">The configured options.</span>
		 *         <span class="zh-CN">构建的 TAR 选项。</span>
		 * @throws BuilderException <span class="en-US">Declared by the builder interface for construction failures.</span>
		 *                          <span class="zh-CN">构建器接口为构建失败声明的异常。</span>
		 */
		@Override
		@Nonnull
		public TarOptions build() throws BuilderException {
			return new TarOptions(this);
		}
	}
}
