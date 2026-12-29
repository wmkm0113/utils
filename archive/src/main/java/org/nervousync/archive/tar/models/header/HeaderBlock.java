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

package org.nervousync.archive.tar.models.header;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.commons.TarGlobals;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.Arrays;

/**
 * <h2 class="en-US">Tar header block</h2>
 * <h2 class="zh-CN">Tar 头数据块</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class HeaderBlock {

	/**
	 * <span class="en-US">Enumeration value of the kind</span>
	 * <span class="zh-CN">数据类型枚举值</span>
	 */
	private final Kind kind;
	/**
	 * <span class="en-US">Data size value</span>
	 * <span class="zh-CN">数据长度大小</span>
	 */
	private final long size;
	/**
	 * <span class="en-US">File-relative GNU continuation offset, or -1 for other header kinds.</span>
	 * <span class="zh-CN">GNU 续卷在原文件内的偏移，其他头类型为 -1。</span>
	 */
	private final long entryOffset;
	/**
	 * <span class="en-US">File mode flag</span>
	 * <span class="zh-CN">文件模式位</span>
	 */
	private final long mode;
	/**
	 * <span class="en-US">Last modified timestamp</span>
	 * <span class="zh-CN">最后修改时间戳</span>
	 */
	private final long lastModified;
	/**
	 * <span class="en-US">Last access timestamp</span>
	 * <span class="zh-CN">最后访问时间戳</span>
	 */
	private final Long lastAccess;
	/**
	 * <span class="en-US">Name data bytes</span>
	 * <span class="zh-CN">名称字节数组</span>
	 */
	private final byte[] name;
	/**
	 * <span class="en-US">Prefix data bytes</span>
	 * <span class="zh-CN">前缀字节数组</span>
	 */
	private final byte[] prefix;
	/**
	 * <span class="en-US">Link target name</span>
	 * <span class="zh-CN">链接的目标名称</span>
	 */
	private final byte[] link;

	/**
	 * <h3 class="en-US">Constructor method for the tar header block</h3>
	 * <h3 class="zh-CN">Tar 头数据块的构造方法</h3>
	 *
	 * @param headerBlock <span class="en-US">Header data block</span>
	 *                    <span class="zh-CN">头数据块</span>
	 * @throws IOException <span class="en-US">If an error occurs when parse data block</span>
	 *                     <span class="zh-CN">解析数据出错</span>
	 */
	public HeaderBlock(@Nonnull final byte[] headerBlock) throws IOException {
		if (headerBlock.length != TarGlobals.LENGTH) {
			throw new ArchiveException(0x0000001A030AL);
		}

		this.name = copyRange(headerBlock, 0, 100);
		Format format;
		Long lastAccess = null;
		if (zero(headerBlock, 0, TarGlobals.LENGTH)) {
			format = Format.ZERO;
			this.kind = Kind.ZERO_BLOCK;
			this.size = 0L;
			this.entryOffset = -1L;
			this.mode = 0L;
			this.lastModified = 0L;
		} else {
			long unsigned = 0L, signed = 0L;
			for (int i = 0; i < TarGlobals.LENGTH; i++) {
				byte value = (i >= 148 && i < 156) ? (byte) ' ' : headerBlock[i];
				unsigned += Byte.toUnsignedInt(value);
				signed += value;
			}
			long stored = octalToLong(headerBlock, 148, 8);
			if (stored != unsigned && stored != signed) {
				throw new ArchiveException(0x0000001A0309L);
			}
			int type = headerBlock[156] & 0xFF;
			boolean control = type == 'M' || type == 'V';
			if (matches(headerBlock, "ustar  \0")) {
				format = Format.GNU;
			} else if (matches(headerBlock, "ustar\00000")) {
				format = Format.USTAR;
			} else if (zero(headerBlock, 257, 8)) {
				format = control ? Format.GNU : Format.V7;
			} else {
				throw new ArchiveException(0x0000001A0339L);
			}

			if (control && format != Format.GNU) {
				throw new ArchiveException(0x0000001A024BL);
			}

			this.kind = Kind.of(type);
			this.size = this.kind == Kind.VOLUME_LABEL && zero(headerBlock, 124, 12) ? 0 : number(headerBlock, 124, 12);
			if (this.size < 0 || (kind == Kind.VOLUME_LABEL && this.size != 0)) {
				throw new ArchiveException(0x0000001A0281L);
			}
			this.entryOffset = this.kind == Kind.CONTINUATION ? number(headerBlock, 369, 12) : -1;
			if (this.kind == Kind.CONTINUATION && this.entryOffset < 0) {
				throw new ArchiveException(0x0000001A02C9L);
			}
			this.mode = control ? 0 : number(headerBlock, 100, 8);
			this.lastModified = control && zero(headerBlock, 136, 12) ? 0 : number(headerBlock, 136, 12);
			if (format == Format.GNU) {
				switch (this.kind) {
					case FILE:
					case CONTIGUOUS_FILE:
					case DIRECTORY:
					case HARD_LINK:
					case SYMBOLIC_LINK:
						for (int i = 345; i < 357; i++) {
							if (headerBlock[i] != 0 && headerBlock[i] != ' ') {
								lastAccess = number(headerBlock, 345, 12);
								break;
							}
						}
						break;
					default:
						break;
				}
			}
		}
		this.lastAccess = lastAccess;
		this.prefix = (format == Format.USTAR) ? copyRange(headerBlock, 345, 155) : new byte[0];
		this.link = copyRange(headerBlock, 157, 100);
	}

	/**
	 * <h3 class="en-US">Getter method for the enumeration value of the kind</h3>
	 * <h3 class="zh-CN">数据类型枚举值的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Enumeration value of the kind</span>
	 * <span class="zh-CN">数据类型枚举值</span>
	 */
	public Kind getKind() {
		return this.kind;
	}

	/**
	 * <h3 class="en-US">Getter method for the data size value</h3>
	 * <h3 class="zh-CN">数据长度大小的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Data size value</span>
	 * <span class="zh-CN">数据长度大小</span>
	 */
	public long getSize() {
		return this.size;
	}

	/**
	 * <h3 class="en-US">Getter method for the file mode flag</h3>
	 * <h3 class="zh-CN">文件模式位的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">File mode flag</span>
	 * <span class="zh-CN">文件模式位</span>
	 */
	public long getMode() {
		return this.mode;
	}

	/**
	 * <h3 class="en-US">Get the modification time encoded in the header.</h3>
	 * <h3 class="zh-CN">获取条目头中的修改时间。</h3>
	 *
	 * @return <span class="en-US">Seconds since the Unix epoch.</span>
	 *         <span class="zh-CN">自 Unix 纪元以来的秒数。</span>
	 */
	public long getLastModified() {
		return this.lastModified;
	}

	/**
	 * <h3 class="en-US">Get the access time when present in a GNU member header.</h3>
	 * <h3 class="zh-CN">获取 GNU 条目头中的可选访问时间。</h3>
	 *
	 * @return <span class="en-US">Seconds since the Unix epoch, or null if absent.</span>
	 *         <span class="zh-CN">自 Unix 纪元以来的秒数，未提供时为 null。</span>
	 */
	public Long getLastAccess() {
		return this.lastAccess;
	}

	/**
	 * <h3 class="en-US">Get the offset encoded in a GNU continuation header.</h3>
	 * <h3 class="zh-CN">获取 GNU 续卷头中记录的偏移。</h3>
	 *
	 * @return <span class="en-US">Bytes already stored for this member in earlier volumes, or -1 for other header kinds.</span>
	 *         <span class="zh-CN">该条目在此前各卷中已存储的字节数，其他类型的头返回 -1。</span>
	 */
	public long getEntryOffset() {
		return this.entryOffset;
	}

	/**
	 * <h3 class="en-US">Getter method for the name data bytes</h3>
	 * <h3 class="zh-CN">名称字节数组的 Getter 方法</h3>
	 *
	 * @return <span class="en-US">Name data bytes</span>
	 * <span class="zh-CN">名称字节数组</span>
	 */
	public byte[] getName() {
		return this.name.clone();
	}

	/**
	 * <h3 class="en-US">Get name</h3>
	 * <h3 class="zh-CN">获取名称</h3>
	 *
	 * @param charset <span class="en-US">Charset</span>
	 *                <span class="zh-CN">字符集</span>
	 * @return <span class="en-US">Name</span>
	 * <span class="zh-CN">名称</span>
	 * @throws IOException <span class="en-US">If an error occurs when convert data bytes to string</span>
	 *                     <span class="zh-CN">转换字节数组为字符串时出错</span>
	 */
	public String path(@Nonnull final Charset charset) throws IOException {
		StringBuilder stringBuilder = new StringBuilder();
		if (this.prefix.length > 0) {
			stringBuilder.append(charset.newDecoder().decode(ByteBuffer.wrap(this.prefix))).append("/");
		}
		stringBuilder.append(charset.newDecoder().decode(ByteBuffer.wrap(this.name)));
		return stringBuilder.toString();
	}

	/**
	 * <h3 class="en-US">Get link target name</h3>
	 * <h3 class="zh-CN">获取链接目标名称</h3>
	 *
	 * @param charset <span class="en-US">Charset</span>
	 *                <span class="zh-CN">字符集</span>
	 * @return <span class="en-US">Link target name</span>
	 * <span class="zh-CN">链接目标名称</span>
	 * @throws IOException <span class="en-US">If an error occurs when convert data bytes to string</span>
	 *                     <span class="zh-CN">转换字节数组为字符串时出错</span>
	 */
	public String linkName(@Nonnull final Charset charset) throws IOException {
		return charset.newDecoder().decode(ByteBuffer.wrap(this.link)).toString();
	}

	/**
	 * <h3 class="en-US">Match the GNU continuation name against the full encoded member name.</h3>
	 * <h3 class="zh-CN">校验 GNU 续卷名与完整编码条目名是否匹配。</h3>
	 *
	 * @param fullName <span class="en-US">Complete encoded member name.</span>
	 *                 <span class="zh-CN">已编码的完整条目名。</span>
	 * @return <span class="en-US">True for a continuation with the same leading name bytes, up to the 100-byte field width.</span>
	 *         <span class="zh-CN">当前头为续卷头且名称字段与完整名称的前至多 100 个字节一致时返回 true。</span>
	 */
	public boolean continuesName(final byte[] fullName) {
		if (this.kind != Kind.CONTINUATION || this.name.length != Math.min(100, fullName.length)) {
			return false;
		}
		return Arrays.equals(this.name, 0, this.name.length, fullName, 0, this.name.length);
	}

	/**
	 * <h3 class="en-US">Copy non-zero data</h3>
	 * <h3 class="zh-CN">复制非零数据</h3>
	 *
	 * @param dataBytes <span class="en-US">Will be checked data bytes</span>
	 *                  <span class="zh-CN">要检查的字节数组</span>
	 * @param offset    <span class="en-US">Start offset</span>
	 *                  <span class="zh-CN">起始偏移值</span>
	 * @param length    <span class="en-US">Check length</span>
	 *                  <span class="zh-CN">检查长度</span>
	 * @return <span class="en-US">Copied data bytes</span>
	 * <span class="zh-CN">复制的数据</span>
	 */
	private static byte[] copyRange(final byte[] dataBytes, final int offset, final int length) {
		int end = offset;
		while (end < offset + length && dataBytes[end] != 0) {
			end++;
		}
		return Arrays.copyOfRange(dataBytes, offset, end);
	}

	/**
	 * <h3 class="en-US">Compare the magic and version bytes starting at TAR header offset 257.</h3>
	 * <h3 class="zh-CN">从 TAR 头偏移 257 处比较格式标识与版本字节。</h3>
	 *
	 * @param dataBytes <span class="en-US">Header bytes.</span>
	 *                  <span class="zh-CN">条目头字节。</span>
	 * @param ascii <span class="en-US">Expected ASCII sequence.</span>
	 *              <span class="zh-CN">预期的 ASCII 序列。</span>
	 * @return <span class="en-US">True if all expected bytes match.</span>
	 *         <span class="zh-CN">所有预期字节均匹配时返回 true。</span>
	 */
	private static boolean matches(final byte[] dataBytes, @Nonnull final String ascii) {
		for (int i = 0; i < ascii.length(); i++) {
			if (dataBytes[i + 257] != ascii.charAt(i)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * <h3 class="en-US">Convert data to long</h3>
	 * <h3 class="zh-CN">转换数据为 long</h3>
	 *
	 * @param dataBytes <span class="en-US">Will be checked data bytes</span>
	 *                  <span class="zh-CN">要检查的字节数组</span>
	 * @param offset    <span class="en-US">Start offset</span>
	 *                  <span class="zh-CN">起始偏移值</span>
	 * @param length    <span class="en-US">Check length</span>
	 *                  <span class="zh-CN">检查长度</span>
	 * @return <span class="en-US">Converted result</span>
	 * <span class="zh-CN">转换后的数据</span>
	 * @throws IOException <span class="en-US">If an error occurs when convert data</span>
	 *                     <span class="zh-CN">转换数据过程中出错</span>
	 */
	private static long number(@Nonnull final byte[] dataBytes, final int offset, final int length) throws IOException {
		if ((dataBytes[offset] & 128) == 0) {
			return octalToLong(dataBytes, offset, length);
		}
		byte[] bytes = Arrays.copyOfRange(dataBytes, offset, offset + length);
		if ((bytes[0] & 64) == 0) {
			bytes[0] &= 127;
		}
		try {
			return new BigInteger(bytes).longValueExact();
		} catch (ArithmeticException exception) {
			throw new ArchiveException(0x0000001A02F9L, exception, offset);
		}
	}

	/**
	 * <h3 class="en-US">Convert octal data to long</h3>
	 * <h3 class="zh-CN">转换八进制数据为 long</h3>
	 *
	 * @param dataBytes <span class="en-US">Will be checked data bytes</span>
	 *                  <span class="zh-CN">要检查的字节数组</span>
	 * @param offset    <span class="en-US">Start offset</span>
	 *                  <span class="zh-CN">起始偏移值</span>
	 * @param length    <span class="en-US">Check length</span>
	 *                  <span class="zh-CN">检查长度</span>
	 * @return <span class="en-US">Converted result</span>
	 * <span class="zh-CN">转换后的数据</span>
	 * @throws IOException <span class="en-US">If an error occurs when convert data</span>
	 *                     <span class="zh-CN">转换数据过程中出错</span>
	 */
	private static long octalToLong(final byte[] dataBytes, final int offset, final int length) throws IOException {
		int end = offset + length, pos = offset;
		while (pos < end && dataBytes[pos] == ' ') {
			pos++;
		}
		int digits = pos;
		long result = 0L;
		while (pos < end && dataBytes[pos] >= '0' && dataBytes[pos] <= '7') {
			result = result * 8 + dataBytes[pos++] - '0';
		}
		if (pos == digits) {
			throw new ArchiveException(0x0000001A02BAL, offset);
		}
		while (pos < end) {
			byte value = dataBytes[pos++];
			if (value != 0 && value != ' ') {
				throw new ArchiveException(0x0000001A027FL, offset);
			}
		}
		return result;
	}

	/**
	 * <h3 class="en-US">Test whether every byte in the range is zero.</h3>
	 * <h3 class="zh-CN">检查指定范围内的每个字节是否均为零。</h3>
	 *
	 * @param dataBytes <span class="en-US">Header bytes.</span>
	 *                  <span class="zh-CN">条目头字节。</span>
	 * @param offset <span class="en-US">First byte to test.</span>
	 *               <span class="zh-CN">起始字节偏移。</span>
	 * @param length <span class="en-US">Number of bytes to test.</span>
	 *               <span class="zh-CN">待检查的字节数。</span>
	 * @return <span class="en-US">True if all bytes in the range are zero.</span>
	 *         <span class="zh-CN">范围内全部字节为零时返回 true。</span>
	 */
	private static boolean zero(final byte[] dataBytes, final int offset, final int length) {
		for (int i = offset; i < offset + length; i++) {
			if (dataBytes[i] != 0) {
				return false;
			}
		}
		return true;
	}

	/**
	 * <h2 class="en-US">Enumeration value of the header block format</h2>
	 * <h2 class="zh-CN">头块布局枚举值</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	public enum Format {
		/**
		 * <span class="en-US">All-zero block.</span>
		 * <span class="zh-CN">全零块。</span>
		 */
		ZERO,
		/**
		 * <span class="en-US">Traditional Unix V7 header.</span>
		 * <span class="zh-CN">传统 Unix V7 头。</span>
		 */
		V7,
		/**
		 * <span class="en-US">USTAR header.</span>
		 * <span class="zh-CN">USTAR 头。</span>
		 */
		USTAR,
		/**
		 * <span class="en-US">GNU header layout.</span>
		 * <span class="zh-CN">GNU 头布局。</span>
		 */
		GNU
	}

	/**
	 * <h2 class="en-US">Enumeration value of the kind</h2>
	 * <h2 class="zh-CN">数据类型枚举值</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
	 */
	public enum Kind {
		/**
		 * <span class="en-US">Zero-filled TAR block.</span>
		 * <span class="zh-CN">TAR 全零块。</span>
		 */
		ZERO_BLOCK,
		/**
		 * <span class="en-US">Regular file.</span>
		 * <span class="zh-CN">普通文件。</span>
		 */
		FILE,
		/**
		 * <span class="en-US">Directory.</span>
		 * <span class="zh-CN">目录。</span>
		 */
		DIRECTORY,
		/**
		 * <span class="en-US">Hard link to an archive member.</span>
		 * <span class="zh-CN">指向归档成员的硬链接。</span>
		 */
		HARD_LINK,
		/**
		 * <span class="en-US">Symbolic link.</span>
		 * <span class="zh-CN">符号链接。</span>
		 */
		SYMBOLIC_LINK,
		/**
		 * <span class="en-US">Character device.</span>
		 * <span class="zh-CN">字符设备。</span>
		 */
		CHARACTER_DEVICE,
		/**
		 * <span class="en-US">Block device.</span>
		 * <span class="zh-CN">块设备。</span>
		 */
		BLOCK_DEVICE,
		/**
		 * <span class="en-US">Named pipe.</span>
		 * <span class="zh-CN">命名管道。</span>
		 */
		FIFO,
		/**
		 * <span class="en-US">Contiguous file.</span>
		 * <span class="zh-CN">连续文件。</span>
		 */
		CONTIGUOUS_FILE,
		/**
		 * <span class="en-US">GNU volume label.</span>
		 * <span class="zh-CN">GNU 卷标。</span>
		 */
		VOLUME_LABEL,
		/**
		 * <span class="en-US">GNU file continuation.</span>
		 * <span class="zh-CN">GNU 文件续卷。</span>
		 */
		CONTINUATION,
		/**
		 * <span class="en-US">GNU long member name.</span>
		 * <span class="zh-CN">GNU 长条目名。</span>
		 */
		LONG_NAME,
		/**
		 * <span class="en-US">GNU long link target.</span>
		 * <span class="zh-CN">GNU 长链接目标。</span>
		 */
		LONG_LINK,
		/**
		 * <span class="en-US">PAX attributes for the following member.</span>
		 * <span class="zh-CN">用于下一个成员的 PAX 属性。</span>
		 */
		PAX_LOCAL,
		/**
		 * <span class="en-US">Global PAX attributes.</span>
		 * <span class="zh-CN">全局 PAX 属性。</span>
		 */
		PAX_GLOBAL,
		/**
		 * <span class="en-US">GNU sparse-file header.</span>
		 * <span class="zh-CN">GNU 稀疏文件头。</span>
		 */
		GNU_SPARSE,
		/**
		 * <span class="en-US">Unrecognized type flag.</span>
		 * <span class="zh-CN">未识别的类型标记。</span>
		 */
		UNKNOWN;

		/**
		 * <h3 class="en-US">Decode the TAR type flag.</h3>
		 * <h3 class="zh-CN">解析 TAR 类型标记。</h3>
		 *
		 * @param type <span class="en-US">Unsigned type byte from the header.</span>
		 *             <span class="zh-CN">头中的无符号类型字节。</span>
		 * @return <span class="en-US">Member kind, or UNKNOWN for an unrecognized flag.</span>
		 *         <span class="zh-CN">成员种类，无法识别时为 UNKNOWN。</span>
		 */
		static Kind of(final int type) {
			switch (type) {
				case 0:
				case '0':
					return Kind.FILE;
				case '1':
					return Kind.HARD_LINK;
				case '2':
					return Kind.SYMBOLIC_LINK;
				case '3':
					return Kind.CHARACTER_DEVICE;
				case '4':
					return Kind.BLOCK_DEVICE;
				case '5':
					return Kind.DIRECTORY;
				case '6':
					return Kind.FIFO;
				case '7':
					return Kind.CONTIGUOUS_FILE;
				case 'V':
					return Kind.VOLUME_LABEL;
				case 'M':
					return Kind.CONTINUATION;
				case 'L':
					return Kind.LONG_NAME;
				case 'K':
					return Kind.LONG_LINK;
				case 'x':
					return Kind.PAX_LOCAL;
				case 'g':
					return Kind.PAX_GLOBAL;
				case 'S':
					return Kind.GNU_SPARSE;
				default:
					return Kind.UNKNOWN;
			}
		}
	}
}
