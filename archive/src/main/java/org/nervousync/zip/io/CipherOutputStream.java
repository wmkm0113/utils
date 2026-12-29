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
package org.nervousync.zip.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.commons.Globals;
import org.nervousync.commons.zip.ZipGlobals;
import org.nervousync.enumerations.zip.CompressionType;
import org.nervousync.enumerations.zip.Zip64Mode;
import org.nervousync.exceptions.utils.DataInvalidException;
import org.nervousync.exceptions.zip.ZipException;
import org.nervousync.utils.commons.DateTimeUtils;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.RawUtils;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.zip.ZipFile;
import org.nervousync.zip.crypto.Cryptor;
import org.nervousync.zip.crypto.impl.aes.AESEncryptor;
import org.nervousync.zip.crypto.impl.aes.AESEngine;
import org.nervousync.zip.crypto.impl.standard.StandardEncryptor;
import org.nervousync.zip.models.AESExtraDataRecord;
import org.nervousync.zip.models.central.CentralDirectory;
import org.nervousync.zip.models.central.EndCentralDirectoryRecord;
import org.nervousync.zip.models.header.GeneralFileHeader;
import org.nervousync.zip.models.header.LocalFileHeader;
import org.nervousync.zip.utils.HeaderOperator;
import org.nervousync.zip.options.ZipOptions;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.zip.CRC32;

/**
 * The type Cipher output stream.
 *
 * @author Steven Wee <a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Nov 29, 2017 14:39:25 $
 */
public class CipherOutputStream extends OutputStream {

	/**
	 * Target output stream
	 */
	private final OutputStream outputStream;
	/**
	 * One byte buffer
	 */
	private final byte[] oneByteBuffer = new byte[1];
	/**
	 * Source file
	 */
	private File sourceFile;
	/**
	 * <span class="en-US">General file header</span>
	 * <span class="zh-CN">中央目录文件头</span>
	 */
	private GeneralFileHeader generalFileHeader;
	/**
	 * <span class="en-US">Local file header</span>
	 * <span class="zh-CN">本地文件头</span>
	 */
	private LocalFileHeader localFileHeader;
	/**
	 * <span class="en-US">Encryptor</span>
	 * <span class="zh-CN">条目加密器</span>
	 */
	private Cryptor encryptor;
	/**
	 * The Zip options.
	 */
	ZipOptions zipOptions;
	/**
	 * Target zip file object
	 */
	private final ZipFile zipFile;
	/**
	 * CRC
	 */
	final CRC32 crc;
	/**
	 * <span class="en-US">Cumulative bytes written</span>
	 * <span class="zh-CN">累计写出字节数</span>
	 */
	private long totalWriteBytes;
	/**
	 * <span class="en-US">Cumulative bytes read</span>
	 * <span class="zh-CN">累计读入字节数</span>
	 */
	private long totalReadBytes;
	/**
	 * The Bytes written for this file.
	 */
	long bytesWrittenForThisFile;
	/**
	 * <span class="en-US">Pending buffer</span>
	 * <span class="zh-CN">等待处理的字节缓冲区</span>
	 */
	private final byte[] pendingBuffer;
	/**
	 * <span class="en-US">Pending buffer length</span>
	 * <span class="zh-CN">待处理缓冲区中的有效字节数</span>
	 */
	private int pendingBufferLength;

	/**
	 * Instantiates a new Cipher output stream.
	 *
	 * @param outputStream the output stream
	 * @param zipFile      the zip file
	 */
	CipherOutputStream(final OutputStream outputStream, final ZipFile zipFile) {
		this.outputStream = outputStream;
		this.zipFile = zipFile;
		this.initZipFile();
		this.crc = new CRC32();
		this.totalWriteBytes = 0L;
		this.bytesWrittenForThisFile = 0L;
		this.totalReadBytes = 0L;
		this.pendingBuffer = new byte[ZipGlobals.AES_BLOCK_SIZE];
		this.pendingBufferLength = 0;
	}

	/**
	 * Put the next entry.
	 *
	 * @param file       the file
	 * @param zipOptions the zip options
	 * @throws ZipException the zip exception
	 */
	public void putNextEntry(final File file, final ZipOptions zipOptions) throws ZipException {
		if (zipOptions == null) {
			throw new ZipException(0x0000001B0021L);
		}
		if (!zipOptions.isSourceExternalStream() && file == null) {
			throw new ZipException(0x0000001B0013L);
		}

		if (!zipOptions.isSourceExternalStream() && !FileUtils.isExists(file.getAbsolutePath())) {
			throw new ZipException(0x0000001B0013L);
		}

		try {
			this.sourceFile = file;
			this.zipOptions = zipOptions;

			if (this.zipOptions.isSourceExternalStream()) {
				if (StringUtils.notBlank(this.zipOptions.getFileNameInZip())) {
					if (this.zipOptions.getFileNameInZip().endsWith(ZipGlobals.DEFAULT_ZIP_PAGE_SEPARATOR)
							|| this.zipOptions.getFileNameInZip().endsWith(Globals.DEFAULT_PAGE_SEPARATOR)) {
						this.zipOptions =
								zipOptions.cloneBuilder().compressionType(CompressionType.NONE).noCrypto().build();
						this.zipOptions.setSourceFileCRC(zipOptions.getSourceFileCRC());
						this.zipOptions.setDefaultFolderPath(zipOptions.getDefaultFolderPath());
						this.zipOptions.setSourceExternalStream(zipOptions.isSourceExternalStream());
					}
				}
			} else {
				if (this.sourceFile.isDirectory()) {
					this.zipOptions =
							zipOptions.cloneBuilder().compressionType(CompressionType.NONE).noCrypto().build();
					this.zipOptions.setSourceFileCRC(zipOptions.getSourceFileCRC());
					this.zipOptions.setDefaultFolderPath(zipOptions.getDefaultFolderPath());
					this.zipOptions.setSourceExternalStream(zipOptions.isSourceExternalStream());
				}
			}

			this.createGeneralFileHeaders();
			this.createLocalFileHeaders();

			if (this.zipFile.isSplitArchive()) {
				if (this.zipFile.getCentralDirectory() == null
						|| this.zipFile.getCentralDirectory().getFileHeaders() == null
						|| this.zipFile.getCentralDirectory().getFileHeaders().isEmpty()) {
					byte[] intBuffer = new byte[4];
					RawUtils.writeInt(intBuffer, ByteOrder.LITTLE_ENDIAN, (int) ZipGlobals.EXTSIG);
					this.outputStream.write(intBuffer);
					this.totalWriteBytes += 4L;
				}
			}

			if (this.outputStream instanceof SplitOutputStream) {
				if (this.totalWriteBytes == 4) {
					this.generalFileHeader.setOffsetLocalHeader(4L);
				} else {
					this.generalFileHeader
							.setOffsetLocalHeader(((SplitOutputStream) this.outputStream).getFilePointer());
				}
			} else {
				if (this.totalWriteBytes == 4) {
					this.generalFileHeader.setOffsetLocalHeader(4L);
				} else {
					this.generalFileHeader.setOffsetLocalHeader(this.totalWriteBytes);
				}
			}

			this.totalWriteBytes += this.writeLocalFileHeader(this.localFileHeader, this.outputStream);

			if (this.zipOptions.isEncryptFiles()) {
				this.initEncryptor();
				if (this.encryptor != null) {
					if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_STANDARD) {
						byte[] headerBytes = ((StandardEncryptor) this.encryptor).getHeaderBytes();
						this.outputStream.write(headerBytes);
						this.totalWriteBytes += headerBytes.length;
						this.bytesWrittenForThisFile += headerBytes.length;
					} else if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
						byte[] saltBytes = ((AESEncryptor) this.encryptor).getSaltBytes();
						byte[] passwordVerifier = ((AESEncryptor) this.encryptor).getDerivedPasswordVerifier();
						this.outputStream.write(saltBytes);
						this.outputStream.write(passwordVerifier);
						this.totalWriteBytes += saltBytes.length + passwordVerifier.length;
						this.bytesWrittenForThisFile += saltBytes.length + passwordVerifier.length;
					}
				}
			}

			this.crc.reset();
		} catch (ZipException e) {
			throw e;
		} catch (Exception e) {
			throw new ZipException(0x0000001B0015L, e);
		}
	}

	@Override
	public void write(final int b) throws IOException {
		this.oneByteBuffer[0] =  (byte) b;
		this.write(this.oneByteBuffer, 0, 1);
	}

	@Override
	public void write(@Nonnull final byte[] b) throws IOException {
		if (b.length == 0) {
			return;
		}
		this.write(b, 0, b.length);
	}

	@Override
	public void write(@Nonnull final byte[] b, final int off, final int len) throws IOException {
		if (len == 0) {
			return;
		}
		int offset = off, length = len;
		if (this.zipOptions.isEncryptFiles() && this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
			if (this.pendingBufferLength != 0) {
				if (len >= (ZipGlobals.AES_BLOCK_SIZE - this.pendingBufferLength)) {
					System.arraycopy(b, off, this.pendingBuffer, this.pendingBufferLength,
							(ZipGlobals.AES_BLOCK_SIZE - this.pendingBufferLength));
					this.encryptAndWrite(this.pendingBuffer, 0, this.pendingBuffer.length);
					offset = (ZipGlobals.AES_BLOCK_SIZE - this.pendingBufferLength);
					length -= offset;
					this.pendingBufferLength = 0;
				} else {
					System.arraycopy(b, offset, this.pendingBuffer, this.pendingBufferLength, length);
					this.pendingBufferLength += length;
					return;
				}
			}

			if (length % 16 != 0) {
				System.arraycopy(b, (length + offset) - (length % 16), this.pendingBuffer, 0, length % 16);
				this.pendingBufferLength = length % 16;
				length -= this.pendingBufferLength;
			}
		}
		if (length != 0) {
			this.encryptAndWrite(b, offset, length);
		}
	}

	/**
	 * Close entry.
	 *
	 * @throws IOException  the io exception
	 * @throws ZipException the zip exception
	 */
	public void closeEntry() throws IOException, ZipException {
		if (this.pendingBufferLength != 0) {
			this.encryptAndWrite(this.pendingBuffer, 0, this.pendingBufferLength);
			this.pendingBufferLength = 0;
		}

		if (this.zipOptions.isEncryptFiles() && this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
			if (this.encryptor instanceof AESEncryptor) {
				this.outputStream.write(((AESEncryptor) this.encryptor).getFinalMac());
				this.bytesWrittenForThisFile += 10;
				this.totalWriteBytes += 10;
			} else {
				throw new ZipException(0x0000001B0014L);
			}
		}

		this.generalFileHeader.setCompressedSize(this.bytesWrittenForThisFile);
		this.localFileHeader.setCompressedSize(this.bytesWrittenForThisFile);

		if (this.zipOptions.isSourceExternalStream()) {
			this.generalFileHeader.setOriginalSize(this.totalReadBytes);
			if (this.localFileHeader.getOriginalSize() != this.totalReadBytes) {
				this.localFileHeader.setOriginalSize(this.totalReadBytes);
			}
		}

		long crc32 = this.crc.getValue();

		if (this.generalFileHeader.isEncrypted()
				&& this.generalFileHeader.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
			crc32 = 0L;
		}

		this.generalFileHeader.setCrc32(crc32);
		this.localFileHeader.setCrc32(crc32);

		this.zipFile.getLocalFileHeaderList().add(this.localFileHeader);
		this.zipFile.getCentralDirectory().getFileHeaders().add(this.generalFileHeader);

		try {
			this.totalWriteBytes += HeaderOperator.writeExtendedLocalHeader(this.localFileHeader, this.outputStream);
		} catch (DataInvalidException e) {
			throw ArchiveException.wrap(0x0000001A039FL, e);
		}

		this.crc.reset();
		this.bytesWrittenForThisFile = 0L;
		this.encryptor = null;
		this.totalReadBytes = 0L;
	}

	/**
	 * Finish.
	 *
	 * @throws ZipException the zip exception
	 */
	public void finish() throws ZipException {
		this.zipFile.getEndCentralDirectoryRecord().setOffsetOfStartOfCentralDirectory(this.totalWriteBytes);
		this.zipFile.finalizeZipFile(this.outputStream);
	}

	@Override
	public void close() throws IOException {
		if (this.outputStream != null) {
			this.outputStream.close();
		}
	}

	/**
	 * Update total bytes read.
	 *
	 * @param readCount the read count
	 */
	void updateTotalBytesRead(int readCount) {
		if (readCount > 0) {
			this.totalReadBytes += readCount;
		}
	}

	/**
	 * <h3 class="en-US">Encrypt the selected bytes and write them to the archive</h3>
	 *
	 * <h3 class="zh-CN">加密指定字节并写入归档</h3>
	 *
	 * @param b <span class="en-US">Buffer containing the bytes to encrypt</span>
	 *          <span class="zh-CN">存放待加密字节的缓冲区</span>
	 * @param off <span class="en-US">Starting buffer offset</span>
	 *            <span class="zh-CN">起始偏移量</span>
	 * @param len <span class="en-US">Number of bytes</span>
	 *            <span class="zh-CN">处理长度（字节）</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void encryptAndWrite(final byte[] b, final int off, final int len) throws IOException {
		if (this.encryptor != null) {
			try {
				this.encryptor.process(b, off, len);
			} catch (ZipException e) {
				throw ArchiveException.wrap(0x0000001A03A0L, e);
			}
		}

		this.outputStream.write(b, off, len);
		this.totalWriteBytes += len;
		this.bytesWrittenForThisFile += len;
	}

	/**
	 * <h3 class="en-US">Initialize the ZIP file structures for writing</h3>
	 *
	 * <h3 class="zh-CN">初始化待写入的 ZIP 文件结构</h3>
	 */
	private void initZipFile() {
		if (this.zipFile.getEndCentralDirectoryRecord() == null) {
			this.zipFile.setEndCentralDirectoryRecord(new EndCentralDirectoryRecord());
		}

		if (this.zipFile.getCentralDirectory() == null) {
			this.zipFile.setCentralDirectory(new CentralDirectory());
		}

		if (this.zipFile.getCentralDirectory().getFileHeaders() == null) {
			this.zipFile.getCentralDirectory().setFileHeaders(new ArrayList<>());
		}

		if (this.zipFile.getLocalFileHeaderList() == null) {
			this.zipFile.setLocalFileHeaderList(new ArrayList<>());
		}

		if (this.outputStream instanceof SplitOutputStream) {
			if (((SplitOutputStream) this.outputStream).isSplitZipFile()) {
				this.zipFile.setSplitArchive(true);
				this.zipFile.setSplitLength(((SplitOutputStream) this.outputStream).getSplitLength());
			}
		}

		this.zipFile.getEndCentralDirectoryRecord().setSignature(ZipGlobals.ENDSIG);
	}

	/**
	 * <h3 class="en-US">Build the central directory header for the entry</h3>
	 *
	 * <h3 class="zh-CN">构建条目的中央目录文件头</h3>
	 *
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private void createGeneralFileHeaders() throws ZipException {
		boolean zip64Entry = this.zip64Entry();
		this.generalFileHeader = new GeneralFileHeader();

		this.generalFileHeader.setZip64Entry(zip64Entry);

		this.generalFileHeader.setSignature((int) ZipGlobals.CENSIG);
		this.generalFileHeader.setMadeVersion(zip64Entry ? ZipGlobals.ZIP_64_VERSION : 20);
		this.generalFileHeader.setExtractNeeded(zip64Entry ? ZipGlobals.ZIP_64_VERSION : 20);

		if (this.zipOptions.isEncryptFiles() && this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
			this.generalFileHeader.setCompressionMethod(ZipGlobals.ENC_METHOD_AES);
			this.generateAESExtraDataRecord();
		} else {
			this.generalFileHeader.setCompressionMethod(this.zipOptions.getCompressionMethod());
		}

		if (this.zipOptions.isEncryptFiles()) {
			this.generalFileHeader.setEncrypted(Boolean.TRUE);
			this.generalFileHeader.setEncryptionMethod(this.zipOptions.getEncryptionMethod());
		}

		String entryPath;
		if (this.zipOptions.isSourceExternalStream()) {
			this.generalFileHeader.setLastModFileTime((int) DateTimeUtils.toDosTime(System.currentTimeMillis()));
			if (this.zipOptions.getFileNameInZip() == null || this.zipOptions.getFileNameInZip().isEmpty()) {
				throw new ZipException(0x0000001B0016L);
			}
			entryPath = this.zipOptions.getFileNameInZip();
		} else {
			this.generalFileHeader.setLastModFileTime(
					(int) DateTimeUtils.toDosTime(FileUtils.lastModify(this.sourceFile.getAbsolutePath())));
			this.generalFileHeader.setOriginalSize(this.sourceFile.length());
			entryPath = ZipFile.getRelativeFileName(this.sourceFile.getAbsolutePath(),
					this.zipOptions.getRootFolderInZip(), this.zipOptions.getDefaultFolderPath());
		}

		if (entryPath == null || entryPath.isEmpty()) {
			throw new ZipException(0x0000001B0016L);
		}
		this.generalFileHeader.setEntryPath(entryPath);

		if (StringUtils.notBlank(this.zipFile.getCharsetEncoding())) {
			this.generalFileHeader.setFileNameLength(
					StringUtils.encodedStringLength(entryPath, this.zipFile.getCharsetEncoding()));
		} else {
			this.generalFileHeader.setFileNameLength(StringUtils.encodedStringLength(entryPath));
		}

		if (this.outputStream instanceof SplitOutputStream) {
			this.generalFileHeader
					.setDiskNumberStart(((SplitOutputStream) this.outputStream).getCurrentSplitFileIndex());
		} else {
			this.generalFileHeader.setDiskNumberStart(0);
		}

		int fileAttrs = 0;

		if (!this.zipOptions.isSourceExternalStream()) {
			fileAttrs = this.getFileAttributes(this.sourceFile);
		}

		byte[] externalFileAttrs = {(byte) fileAttrs, 0, 0, 0};
		this.generalFileHeader.setExternalFileAttr(externalFileAttrs);

		boolean isDirectory;
		if (this.zipOptions.isSourceExternalStream()) {
			isDirectory = entryPath.endsWith(ZipGlobals.DEFAULT_ZIP_PAGE_SEPARATOR)
					|| entryPath.endsWith(Globals.DEFAULT_PAGE_SEPARATOR);
		} else {
			isDirectory = this.sourceFile.isDirectory();
		}
		this.generalFileHeader.setDirectory(isDirectory);

		if (this.generalFileHeader.isDirectory()) {
			this.generalFileHeader.setCompressedSize(0L);
			this.generalFileHeader.setOriginalSize(0L);
		} else {
			if (!this.zipOptions.isSourceExternalStream()) {
				long fileSize = FileUtils.fileSize(this.sourceFile);
				if (this.zipOptions.getCompressionMethod() == ZipGlobals.COMP_STORE) {
					if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_STANDARD) {
						this.generalFileHeader.setCompressedSize(fileSize + ZipGlobals.STD_DEC_HDR_SIZE);
					} else if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
						int saltLength;
						switch (this.zipOptions.getAesKeyStrength()) {
							case ZipGlobals.AES_STRENGTH_128:
								saltLength = 8;
								break;
							case ZipGlobals.AES_STRENGTH_256:
								saltLength = 16;
								break;
							default:
								throw new ZipException(0x0000001B0005L);
						}
						this.generalFileHeader
								.setCompressedSize(fileSize + saltLength + ZipGlobals.AES_AUTH_LENGTH + 2);
					} else {
						this.generalFileHeader.setCompressedSize(0L);
					}
				} else {
					this.generalFileHeader.setCompressedSize(0L);
				}
				this.generalFileHeader.setOriginalSize(fileSize);
			}
		}

		if (this.zipOptions.isEncryptFiles()
				&& this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_STANDARD) {
			this.generalFileHeader.setCrc32(this.zipOptions.getSourceFileCRC());
		}

		byte[] generalPurposeFlag = new byte[2];
		int[] bitArray = this.generateGeneralPurposeBitArray(this.generalFileHeader.isEncrypted(),
				this.zipOptions.getCompressionMethod());
		generalPurposeFlag[0] = bitArrayToByte(bitArray);

		boolean isFileNameCharset = StringUtils.notBlank(this.zipFile.getCharsetEncoding());

		if ((isFileNameCharset && this.zipFile.getCharsetEncoding().equalsIgnoreCase(Globals.DEFAULT_ENCODING))
				|| (!isFileNameCharset && StringUtils.detectCharset(this.generalFileHeader.getEntryPath())
				.equalsIgnoreCase(Globals.DEFAULT_ENCODING))) {
			generalPurposeFlag[1] = 8;
		}

		this.generalFileHeader.setGeneralPurposeFlag(generalPurposeFlag);
	}

	/**
	 * <h3 class="en-US">Build the WinZip AES extra record</h3>
	 *
	 * <h3 class="zh-CN">构建 WinZip AES 扩展记录</h3>
	 *
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private void generateAESExtraDataRecord() throws ZipException {
		if (this.zipOptions == null) {
			throw new ZipException(0x000000FF0001L);
		}

		AESExtraDataRecord aesExtraDataRecord = new AESExtraDataRecord();
		aesExtraDataRecord.setSignature(ZipGlobals.AESSIG);
		aesExtraDataRecord.setDataSize(7);
		aesExtraDataRecord.setVendorID("AE");

		aesExtraDataRecord.setVersionNumber(2);

		if (this.zipOptions.getAesKeyStrength() == ZipGlobals.AES_STRENGTH_128) {
			aesExtraDataRecord.setAesStrength(ZipGlobals.AES_STRENGTH_128);
		} else if (this.zipOptions.getAesKeyStrength() == ZipGlobals.AES_STRENGTH_256) {
			aesExtraDataRecord.setAesStrength(ZipGlobals.AES_STRENGTH_256);
		} else {
			throw new ZipException(0x0000001B0005L);
		}

		aesExtraDataRecord.setCompressionMethod(this.zipOptions.getCompressionMethod());

		this.generalFileHeader.setAesExtraDataRecord(aesExtraDataRecord);
	}

	/**
	 * <h3 class="en-US">Encode file attributes for the ZIP entry</h3>
	 *
	 * <h3 class="zh-CN">将文件属性编码为 ZIP 条目属性</h3>
	 *
	 * @param file <span class="en-US">File</span>
	 *             <span class="zh-CN">待处理文件</span>
	 * @return <span class="en-US">Encoded file attributes</span>
	 *         <span class="zh-CN">编码后的文件属性</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private int getFileAttributes(final File file) throws ZipException {
		if (file == null) {
			throw new ZipException(0x000000FF0001L);
		}

		if (!file.exists()) {
			return 0;
		}

		if (file.isDirectory()) {
			return ZipGlobals.FOLDER_MODE_NONE;
		} else {
			if (!file.canWrite()) {
				return ZipGlobals.FILE_MODE_READ_ONLY;
			} else {
				return ZipGlobals.FILE_MODE_NONE;
			}
		}
	}

	/**
	 * <h3 class="en-US">Build the ZIP general-purpose flag bits</h3>
	 *
	 * <h3 class="zh-CN">生成 ZIP 通用标志位</h3>
	 *
	 * @param isEncrypted <span class="en-US">Is encrypted</span>
	 *                    <span class="zh-CN">条目是否已加密</span>
	 * @param compressionMethod <span class="en-US">Compression method</span>
	 *                          <span class="zh-CN">ZIP 压缩方法</span>
	 * @return <span class="en-US">General-purpose bit flags</span>
	 *         <span class="zh-CN">通用标志位数组</span>
	 */
	private int[] generateGeneralPurposeBitArray(final boolean isEncrypted, final int compressionMethod) {
		int[] generalPurposeFlag = new int[8];

		if (isEncrypted) {
			generalPurposeFlag[0] = 1;
		} else {
			generalPurposeFlag[0] = 0;
		}

		if (compressionMethod != ZipGlobals.COMP_DEFLATE) {
			generalPurposeFlag[1] = 0;
			generalPurposeFlag[2] = 0;
		}

		generalPurposeFlag[3] = 1;

		return generalPurposeFlag;
	}

	/**
	 * <h3 class="en-US">Build the local file header for the current entry</h3>
	 *
	 * <h3 class="zh-CN">构建当前条目的本地文件头</h3>
	 *
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private void createLocalFileHeaders() throws ZipException {
		if (this.generalFileHeader == null) {
			throw new ZipException(0x0000001B000FL);
		}

		this.localFileHeader = new LocalFileHeader();

		this.localFileHeader.setSignature((int) ZipGlobals.LOCSIG);
		this.localFileHeader.setExtractNeeded(this.generalFileHeader.getExtractNeeded());
		this.localFileHeader.setCompressionMethod(this.generalFileHeader.getCompressionMethod());
		this.localFileHeader.setLastModFileTime(this.generalFileHeader.getLastModFileTime());
		this.localFileHeader.setOriginalSize(this.generalFileHeader.getOriginalSize());
		this.localFileHeader.setFileNameLength(this.generalFileHeader.getFileNameLength());
		this.localFileHeader.setEntryPath(this.generalFileHeader.getEntryPath());
		this.localFileHeader.setEncrypted(this.generalFileHeader.isEncrypted());
		this.localFileHeader.setEncryptionMethod(this.generalFileHeader.getEncryptionMethod());
		this.localFileHeader.setAesExtraDataRecord(this.generalFileHeader.getAesExtraDataRecord());
		this.localFileHeader.setCrc32(this.generalFileHeader.getCrc32());
		this.localFileHeader.setCompressedSize(this.generalFileHeader.getCompressedSize());
		this.localFileHeader.setZip64Entry(this.generalFileHeader.isZip64Entry());
		this.localFileHeader.setWriteCompressSizeInZip64ExtraRecord(this.generalFileHeader.isZip64Entry());
		this.localFileHeader.setGeneralPurposeFlag(this.generalFileHeader.getGeneralPurposeFlag().clone());
	}

	/**
	 * <h3 class="en-US">Initialize the entry encryptor</h3>
	 *
	 * <h3 class="zh-CN">初始化条目加密器</h3>
	 *
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private void initEncryptor() throws ZipException {
		if (this.zipOptions.isEncryptFiles()) {
			switch (this.zipOptions.getEncryptionMethod()) {
				case ZipGlobals.ENC_METHOD_STANDARD:
					this.encryptor = new StandardEncryptor(this.zipOptions.getPassword(),
							(this.localFileHeader.getLastModFileTime() & 0x0000FFFF) << 16);
					break;
				case ZipGlobals.ENC_METHOD_AES:
					this.encryptor = new AESEncryptor(this.zipOptions.getPassword(), this.zipOptions.getAesKeyStrength());
					break;
				default:
					throw new ZipException(0x0000001B0001L);
			}
		} else {
			this.encryptor = null;
		}
	}

	/**
	 * <h3 class="en-US">Serialize the local file header to the output</h3>
	 *
	 * <h3 class="zh-CN">将本地文件头序列化到输出流</h3>
	 *
	 * @param localFileHeader <span class="en-US">Local file header</span>
	 *                        <span class="zh-CN">本地文件头</span>
	 * @param outputStream <span class="en-US">Output stream</span>
	 *                     <span class="zh-CN">输出数据流</span>
	 * @return <span class="en-US">Number of header bytes written</span>
	 *         <span class="zh-CN">实际写出的头部字节数</span>
	 * @throws ZipException <span class="en-US">If the ZIP data or archive operation is invalid</span>
	 *                      <span class="zh-CN">ZIP 数据无效或归档操作失败时抛出</span>
	 */
	private int writeLocalFileHeader(final LocalFileHeader localFileHeader, final OutputStream outputStream)
			throws ZipException {
		if (localFileHeader == null) {
			throw new ZipException(0x0000001B000EL);
		}
		try {
			ByteArrayOutputStream headerBytes =
					new ByteArrayOutputStream(30 + localFileHeader.getFileNameLength() + 32);

			HeaderOperator.writeInt(localFileHeader.getSignature(), headerBytes);
			HeaderOperator.writeShort((short) localFileHeader.getExtractNeeded(), headerBytes);
			HeaderOperator.writeBytes(localFileHeader.getGeneralPurposeFlag(), headerBytes);
			HeaderOperator.writeShort((short) localFileHeader.getCompressionMethod(), headerBytes);
			HeaderOperator.writeInt(localFileHeader.getLastModFileTime(), headerBytes);
			HeaderOperator.writeInt((int) localFileHeader.getCrc32(), headerBytes);

			boolean writingZip64Record = localFileHeader.isWriteCompressSizeInZip64ExtraRecord();
			if (writingZip64Record) {
				localFileHeader.setExtractNeeded(ZipGlobals.ZIP_64_VERSION);
				localFileHeader.setWriteCompressSizeInZip64ExtraRecord(Boolean.TRUE);

				HeaderOperator.writeInt((int) ZipGlobals.ZIP_64_LIMIT, headerBytes);
				HeaderOperator.writeInt((int) ZipGlobals.ZIP_64_LIMIT, headerBytes);
			} else {
				HeaderOperator.writeInt((int) localFileHeader.getCompressedSize(), headerBytes);
				HeaderOperator.writeInt((int) localFileHeader.getOriginalSize(), headerBytes);
			}

			HeaderOperator.writeShort((short) localFileHeader.getFileNameLength(), headerBytes);

			int extraFieldLength = 0;
			if (writingZip64Record) {
				extraFieldLength += 20;
			}

			if (localFileHeader.getAesExtraDataRecord() != null) {
				extraFieldLength += 11;
			}

			HeaderOperator.writeShort((short) extraFieldLength, headerBytes);

			if (StringUtils.notBlank(this.zipFile.getCharsetEncoding())) {
				HeaderOperator.writeBytes(localFileHeader.getEntryPath().getBytes(this.zipFile.getCharsetEncoding()), headerBytes);
			} else {
				HeaderOperator.writeEntryPath(localFileHeader.getEntryPath(), headerBytes);
			}

			if (writingZip64Record) {
				HeaderOperator.writeShort((short) ZipGlobals.EXTRAFIELDZIP64LENGTH, headerBytes);
				HeaderOperator.writeShort((short) 16, headerBytes);
				HeaderOperator.writeLong(this.zipOptions.isSourceExternalStream() ? 0L : localFileHeader.getOriginalSize(),
						headerBytes);
				HeaderOperator.writeLong(0L, headerBytes);
			}

			if (localFileHeader.getAesExtraDataRecord() != null) {
				AESEngine.processHeader(localFileHeader.getAesExtraDataRecord(), headerBytes);
			}

			int expectSize = 30 + localFileHeader.getFileNameLength() + extraFieldLength;
			if (headerBytes.size() != expectSize) {
				throw new ZipException(0x0000001B005BL);
			}

			headerBytes.writeTo(outputStream);
			return headerBytes.size();
		} catch (Exception e) {
			throw new ZipException(0x0000001B0017L, e);
		}
	}

	/**
	 * <h3 class="en-US">Test whether the current entry requires ZIP64</h3>
	 *
	 * <h3 class="zh-CN">判断当前条目是否需要 ZIP64</h3>
	 *
	 * @return <span class="en-US">Whether ZIP64 encoding is needed</span>
	 *         <span class="zh-CN">是否需要 ZIP64 编码</span>
	 */
	private boolean zip64Entry() {
		if (Zip64Mode.ALWAYS.equals(this.zipOptions.getZip64Mode())) {
			return Boolean.TRUE;
		}
		if (this.zipOptions.isSourceExternalStream()) {
			return this.zipOptions.getZip64Mode() != Zip64Mode.NEVER;
		}

		if (this.sourceFile == null) {
			throw new ZipException(0x0000001B0013L);
		}

		long originalSize = this.sourceFile.length();
		long maximumCompressedSize = this.maximumCompressedSize(originalSize);
		boolean required = originalSize >= ZipGlobals.ZIP_64_LIMIT || maximumCompressedSize >= ZipGlobals.ZIP_64_LIMIT;

		if (required && Zip64Mode.NEVER.equals(this.zipOptions.getZip64Mode())) {
			throw new ZipException(0x0000001B005CL);
		}
		return required;
	}

	/**
	 * <h3 class="en-US">Calculate an upper bound for the compressed size</h3>
	 *
	 * <h3 class="zh-CN">计算压缩后长度的上界</h3>
	 *
	 * @param originalSize <span class="en-US">Original size</span>
	 *                     <span class="zh-CN">未压缩长度（字节）</span>
	 * @return <span class="en-US">Upper bound in bytes</span>
	 *         <span class="zh-CN">字节数上界</span>
	 */
	private long maximumCompressedSize(final long originalSize) {
		long result = originalSize;
		if (this.zipOptions.getCompressionMethod() == ZipGlobals.COMP_DEFLATE) {
			result = saturatedAdd(result, originalSize >>> 12);
			result = saturatedAdd(result, originalSize >>> 14);
			result = saturatedAdd(result, originalSize >>> 25);
			result = saturatedAdd(result, 13L);
		}

		if (this.zipOptions.isEncryptFiles()) {
			if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_STANDARD) {
				result = saturatedAdd(result, ZipGlobals.STD_DEC_HDR_SIZE);
			} else if (this.zipOptions.getEncryptionMethod() == ZipGlobals.ENC_METHOD_AES) {
				try {
					result = saturatedAdd(result,
							HeaderOperator.saltLength(this.zipOptions.getAesKeyStrength()) + ZipGlobals.AES_AUTH_LENGTH + 2L);
				} catch (ZipException ignore) {
					return Long.MAX_VALUE;
				}
			}
		}
		return result;
	}

	/**
	 * <h3 class="en-US">Add size estimates with saturation on overflow</h3>
	 *
	 * <h3 class="zh-CN">相加长度估计值并在溢出时取上限</h3>
	 *
	 * @param left <span class="en-US">Left</span>
	 *             <span class="zh-CN">第一个加数</span>
	 * @param right <span class="en-US">Right</span>
	 *              <span class="zh-CN">第二个加数</span>
	 * @return <span class="en-US">Sum capped at the maximum representable value</span>
	 *         <span class="zh-CN">计算结果，溢出时取可表示的最大值</span>
	 */
	private static long saturatedAdd(final long left, final long right) {
		if (right > 0L && left > Long.MAX_VALUE - right) {
			return Long.MAX_VALUE;
		}
		return left + right;
	}

	/**
	 * <h3 class="en-US">Convert the bit array to byte</h3>
	 * <h3 class="zh-CN">转换位数组为字节</h3>
	 *
	 * @param bitArray <span class="en-US">bit array</span>
	 *                 <span class="zh-CN">位数组</span>
	 * @return <span class="en-US">Converted byte value</span>
	 * <span class="zh-CN">转换后的字节值</span>
	 * @throws ZipException <span class="en-US">If bitArray is null or invalid</span>
	 *                      <span class="zh-CN">如果位数组为null或者长度非法</span>
	 */
	private static byte bitArrayToByte(final int[] bitArray) throws ZipException {
		if (bitArray == null) {
			throw new ZipException(0x000000FF0001L);
		}

		if (bitArray.length != 8) {
			throw new ZipException(0x000000130003L);
		}

		if (Arrays.stream(bitArray).anyMatch(bit -> (bit != 0 && bit != 1))) {
			throw new ZipException(0x000000130004L);
		}

		int calValue = 0;
		for (int i = 0; i < bitArray.length; i++) {
			calValue += (int) (Math.pow(2, i) * bitArray[i]);
		}
		return (byte) calValue;
	}
}
