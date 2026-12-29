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

package org.nervousync.zip.utils;

import jakarta.annotation.Nonnull;
import org.nervousync.commons.Globals;
import org.nervousync.commons.zip.ZipGlobals;
import org.nervousync.exceptions.utils.DataInvalidException;
import org.nervousync.exceptions.zip.ZipException;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.zip.models.header.LocalFileHeader;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;

/**
 * The type Header operator.
 *
 * @author Steven Wee   <a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Dec 2, 2017 18:07:27 $
 */
public final class HeaderOperator {

	/**
	 * Retrieve salt length int.
	 *
	 * @param aesStrength the aes strength
	 * @return the int
	 * @throws ZipException the zip exception
	 */
	public static int saltLength(final int aesStrength) throws ZipException {
		int saltLength;
		switch (aesStrength) {
			case ZipGlobals.AES_STRENGTH_128:
				saltLength = 8;
				break;
			case ZipGlobals.AES_STRENGTH_192:
				saltLength = 12;
				break;
			case ZipGlobals.AES_STRENGTH_256:
				saltLength = 16;
				break;
			default:
				throw new ZipException(0x0000001B0005L);
		}
		return saltLength;
	}

	/**
	 * Write extended local header int.
	 *
	 * @param localFileHeader the local file header
	 * @param outputStream    the output stream
	 * @return the int
	 * @throws ZipException the zip exception
	 * @throws IOException  the io exception
	 */
	public static int writeExtendedLocalHeader(final LocalFileHeader localFileHeader, final OutputStream outputStream)
			throws ZipException, DataInvalidException, IOException {
		if (localFileHeader == null) {
			throw new ZipException(0x0000001B000EL);
		}
		if (outputStream == null) {
			throw new ZipException(0x0000001B002EL);
		}

		ByteArrayOutputStream headerBytes =
				new ByteArrayOutputStream(localFileHeader.isWriteCompressSizeInZip64ExtraRecord() ? 24 : 16);
		writeInt((int) ZipGlobals.EXTSIG, headerBytes);
		writeInt((int) localFileHeader.getCrc32(), headerBytes);

		if (localFileHeader.isWriteCompressSizeInZip64ExtraRecord()) {
			// Compressed size
			writeLong(localFileHeader.getCompressedSize(), headerBytes);
			// Original size
			writeLong(localFileHeader.getOriginalSize(), headerBytes);
		} else {
			if (localFileHeader.getCompressedSize() >= ZipGlobals.ZIP_64_LIMIT
					|| localFileHeader.getOriginalSize() >= ZipGlobals.ZIP_64_LIMIT) {
				throw new ZipException(0x0000001B005CL);
			}

			// Compressed size
			writeInt((int) localFileHeader.getCompressedSize(), headerBytes);
			// Original size
			writeInt((int) localFileHeader.getOriginalSize(), headerBytes);
		}

		int expectSize = localFileHeader.isWriteCompressSizeInZip64ExtraRecord() ? 24 : 16;
		if (headerBytes.size() != expectSize) {
			throw new ZipException(0x0000001B005BL);
		}

		headerBytes.writeTo(outputStream);
		return headerBytes.size();
	}

	/**
	 * <h3 class="en-US">Write a two-byte ZIP integer</h3>
	 *
	 * <h3 class="zh-CN">写出双字节 ZIP 整数</h3>
	 *
	 * @param value <span class="en-US">Value</span>
	 *              <span class="zh-CN">待处理值</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static void writeShort(final short value, @Nonnull final ByteArrayOutputStream outputStream)
			throws ZipException {
		outputStream.write(value & 0xFF);
		outputStream.write((value >>> 8) & 0xFF);
	}

	/**
	 * <h3 class="en-US">Write a four-byte ZIP integer</h3>
	 *
	 * <h3 class="zh-CN">写出四字节 ZIP 整数</h3>
	 *
	 * @param value <span class="en-US">Value</span>
	 *              <span class="zh-CN">待处理值</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static void writeInt(final int value, @Nonnull final ByteArrayOutputStream outputStream)
			throws ZipException {
		outputStream.write(value & 0xFF);
		outputStream.write((value >>> 8) & 0xFF);
		outputStream.write((value >>> 16) & 0xFF);
		outputStream.write((value >>> 24) & 0xFF);
	}

	/**
	 * <h3 class="en-US">Write an eight-byte ZIP integer</h3>
	 *
	 * <h3 class="zh-CN">写出八字节 ZIP 整数</h3>
	 *
	 * @param value <span class="en-US">Value</span>
	 *              <span class="zh-CN">待处理值</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static void writeLong(final long value, @Nonnull final ByteArrayOutputStream outputStream)
			throws ZipException {
		outputStream.write((int) value & 0xFF);
		outputStream.write((int) (value >>> 8) & 0xFF);
		outputStream.write((int) (value >>> 16) & 0xFF);
		outputStream.write((int) (value >>> 24) & 0xFF);
		outputStream.write((int) (value >>> 32) & 0xFF);
		outputStream.write((int) (value >>> 40) & 0xFF);
		outputStream.write((int) (value >>> 48) & 0xFF);
		outputStream.write((int) (value >>> 56) & 0xFF);
	}

	/**
	 * <h3 class="en-US">Write the supplied bytes to the ZIP output</h3>
	 *
	 * <h3 class="zh-CN">将给定字节写入 ZIP 输出流</h3>
	 *
	 * @param dataBytes <span class="en-US">Data bytes</span>
	 *                  <span class="zh-CN">输入字节数组</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static void writeBytes(@Nonnull final byte[] dataBytes, @Nonnull final ByteArrayOutputStream outputStream)
			throws ZipException {
		outputStream.write(dataBytes, 0, dataBytes.length);
	}

	/**
	 * <h3 class="en-US">Write the encoded ZIP entry path</h3>
	 *
	 * <h3 class="zh-CN">写出编码后的 ZIP 条目路径</h3>
	 *
	 * @param entryPath <span class="en-US">Entry path</span>
	 *                  <span class="zh-CN">归档内的条目路径</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	public static void writeEntryPath(final String entryPath, @Nonnull final ByteArrayOutputStream outputStream)
			throws ZipException {
		writeBytes(convertCharset(entryPath), outputStream);
	}

	/**
	 * Convert charset byte [ ].
	 *
	 * @param string the string
	 * @return the byte [ ]
	 * @throws ZipException the zip exception
	 */
	private static byte[] convertCharset(final String string) throws ZipException {
		try {
			byte[] converted;
			String charSet = StringUtils.detectCharset(string);
			switch (charSet) {
				case Globals.CHARSET_CP850:
					converted = string.getBytes(Globals.CHARSET_CP850);
					break;
				case Globals.CHARSET_GBK:
					converted = string.getBytes(Globals.CHARSET_GBK);
					break;
				case Globals.DEFAULT_ENCODING:
					converted = string.getBytes(Globals.DEFAULT_ENCODING);
					break;
				default:
					converted = string.getBytes(Globals.DEFAULT_SYSTEM_CHARSET);
					break;
			}
			return converted;
		} catch (UnsupportedEncodingException err) {
			return string.getBytes(Charset.defaultCharset());
		} catch (Exception e) {
			throw new ZipException(0x000000FF0002L, e);
		}
	}
}
