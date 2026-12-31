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

package org.nervousync.archive.zip.io;

import jakarta.annotation.Nonnull;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.archive.commons.ZipGlobals;
import org.nervousync.archive.enumerations.zip.PasswordPurpose;
import org.nervousync.archive.io.ArchiveInputStream;
import org.nervousync.archive.options.ArchiveLimit;
import org.nervousync.archive.options.ArchiveOptions;
import org.nervousync.archive.security.password.PasswordCredentials;
import org.nervousync.archive.security.password.PasswordRequest;
import org.nervousync.archive.zip.ZipAdaptor;
import org.nervousync.archive.zip.crypto.ZipCrypto;
import org.nervousync.archive.zip.crypto.aes.AesCryptoEngine;
import org.nervousync.archive.zip.crypto.standard.StandardCryptoEngine;
import org.nervousync.archive.zip.crypto.strong.StrongCryptoEngine;
import org.nervousync.archive.zip.crypto.strong.StrongInputStream;
import org.nervousync.archive.zip.models.crypto.AesEncryptionInfo;
import org.nervousync.archive.zip.models.crypto.StrongEncryptionInfo;
import org.nervousync.archive.zip.models.header.LocalFileHeader;
import org.nervousync.archive.zip.models.header.StrongDecryptionHeader;
import org.nervousync.archive.zip.security.EncryptionProvider;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.RawUtils;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.security.MessageDigest;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * <h2 class="en-US">Zip archive file sequential read input stream</h2>
 * <h2 class="zh-CN">Zip 归档文件顺序读取输入流</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class ZipArchiveInputStream extends ArchiveInputStream {

	/**
	 * <span class="en-US">Options for writing a complete archive. Raw record output leaves this unset.</span>
	 * <span class="zh-CN">写出完整归档时使用的配置。直接输出记录时此字段为空。</span>
	 */
	private final ArchiveOptions archiveOptions;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private final PushbackInputStream sourceStream;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private final DataInputStream dataStream;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private final byte[] compressed = new byte[Globals.DEFAULT_BUFFER_SIZE];
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private final byte[] discard = new byte[Globals.DEFAULT_BUFFER_SIZE];
	/**
	 * <span class="en-US">CRC calculator</span>
	 * <span class="zh-CN">CRC 计算器</span>
	 */
	private final CRC32 crc = new CRC32();
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private LocalFileHeader currentHeader;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private BoundedInputStream boundedStream;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private InputStream decodeStream;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private Inflater inflater;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private int lastInput;

	/**
	 * <span class="en-US">WinZip AES decryptor for the current entry</span>
	 * <span class="zh-CN">当前条目的 WinZip AES 解密引擎</span>
	 */
	private AesCryptoEngine aes;
	/**
	 * <span class="en-US">Traditional ZIP decryptor for the current entry</span>
	 * <span class="zh-CN">当前条目的传统 ZIP 解密引擎</span>
	 */
	private StandardCryptoEngine standard;
	/**
	 * <span class="en-US">Additional stored bytes used by encryption</span>
	 * <span class="zh-CN">加密头、填充或认证数据占用的附加字节数</span>
	 */
	private long encryptionOverhead;
	/**
	 * <span class="en-US">Strong Encryption engine for the current entry</span>
	 * <span class="zh-CN">当前条目的强加密引擎</span>
	 */
	private StrongCryptoEngine strong;
	/**
	 * <span class="en-US">Cipher block size in bytes when padding is used</span>
	 * <span class="zh-CN">使用填充时的密码分组字节数</span>
	 */
	private int paddedBlockSize;
	/**
	 * <span class="en-US">Decrypted block</span>
	 * <span class="zh-CN">当前已解密的分组</span>
	 */
	private byte[] decryptedBlock;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private long count, total, written, headerBytes, position;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private boolean zip64, ended, failed, closed;
	/**
	 * <span class="en-US"></span>
	 * <span class="zh-CN"></span>
	 */
	private LocalFileHeader reported;

	/**
	 * <h3 class="en-US">Constructor method for the zip archive file sequential read input stream</h3>
	 * <h3 class="zh-CN">Zip 归档文件顺序读取输入流的构造方法</h3>
	 *
	 * @param inputStream <span class="en-US">Source positioned at the start of the ZIP archive.
	 *                    Closed by this reader.</span>
	 *                    <span class="zh-CN">位于 ZIP 归档起始位置的源流，由本读取器关闭。</span>
	 * @param options     <span class="en-US">Options for entry-name decoding, credentials,
	 *                    verification and archive limits.</span>
	 *                    <span class="zh-CN">条目名解码、凭据获取、数据校验及归档读取限额所用的选项。</span>
	 * @throws NullPointerException <span class="en-US">If either argument is null.</span>
	 *                              <span class="zh-CN">任一参数为 null 时抛出。</span>
	 */
	public ZipArchiveInputStream(final InputStream inputStream, final ArchiveOptions options) {
		this.archiveOptions = Objects.requireNonNull(options, "options");
		this.sourceStream =
				new PushbackInputStream(Objects.requireNonNull(inputStream, "inputStream"),
						this.compressed.length);
		this.dataStream = new DataInputStream(this.sourceStream);
	}

	@Override
	protected int readData(@Nonnull final byte[] bytes, int offset, int length) throws IOException {
		if (this.currentHeader == null) {
			return -1;
		}

		try {
			int n = this.inflater == null
					? this.decodeStream.read(bytes, offset, length)
					: this.inflate(bytes, offset, length);

			if (n < 0) {
				if (this.currentHeader.hasDataDescriptor()) {
					this.finishDescriptor();
				} else {
					this.finishBoundedPayload();
					this.position = Math.addExact(this.position, this.currentHeader.getCompressedSize());
				}

				this.currentHeader = null;
				return -1;
			}

			ArchiveLimit limit = this.archiveOptions.getArchiveLimit();

			if (n > limit.getMaxTotalBytes() - this.total || n > limit.getMaxEntryBytes() - this.written) {
				throw new ArchiveException(0x0000001A036BL);
			}

			this.written += n;
			this.total += n;

			if (this.currentHeader.hasDataDescriptor()) {
				this.crc.update(bytes, offset, n);
			}

			return n;
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw ArchiveException.propagate(0x0000001A03A6L, e);
		}
	}

	@Override
	protected void ensureOpen() throws IOException {
		if (this.closed || this.failed) {
			throw new ArchiveException(0x0000001A0372L);
		}
	}

	@Override
	public void close() throws IOException {
		if (this.closed) {
			return;
		}
		this.closed = true;
		releaseCipher();
		if (this.inflater != null) {
			this.inflater.end();
		}
		try (InputStream ignore = this.sourceStream) {
			if (this.decodeStream != null) {
				this.decodeStream.close();
			}
		}
	}

	/**
	 * <h3 class="en-US">Advance to the next local file header.</h3>
	 *
	 * <p class="en-US">If the current entry has unread data, this method drains it
	 * and completes the applicable integrity checks before reading the next header.
	 * An exception raised while advancing may therefore refer to the previous entry.</p>
	 * <p class="en-US">For an entry with a data descriptor, the compressed size,
	 * uncompressed size and CRC in the returned header are initially {@code -1}.
	 * The same header object is updated after the descriptor has been read successfully.</p>
	 *
	 * <h3 class="zh-CN">前进到下一个本地文件头。</h3>
	 *
	 * <p class="zh-CN">如果当前条目还有未读数据，此方法会先读完剩余数据并完成相应的完整性校验，
	 * 再读取下一个文件头。因此，切换条目时抛出的异常可能来自上一条目。</p>
	 * <p class="zh-CN">如果条目使用数据描述符，返回的文件头中压缩大小、解压大小和 CRC
	 * 初始均为 {@code -1}。成功读取描述符后，这三个值会回填到同一个文件头对象。</p>
	 *
	 * @return <span class="en-US">The next local file header, or {@code null} when
	 * the central directory or an end-of-central-directory record is reached.</span>
	 * <span class="zh-CN">下一个本地文件头；到达中央目录或中央目录结束记录时返回
	 * {@code null}。</span>
	 * @throws IOException <span class="en-US">If the reader is closed or has failed,
	 *                     the archive is truncated or invalid, an entry cannot be decoded,
	 *                     an integrity check fails, or a configured limit is exceeded.</span>
	 *                     <span class="zh-CN">读取器已关闭或已进入失败状态、归档截断或格式无效、
	 *                     条目无法解码、完整性校验失败或超过配置限额时抛出。</span>
	 */
	public LocalFileHeader getNextEntry() throws IOException {
		ensureOpen();
		if (this.ended) {
			return null;
		}
		try {
			while (true) {
				if (this.currentHeader == null || this.read(this.discard) == -1) {
					break;
				}
			}
			byte[] signature = new byte[4];
			this.dataStream.readFully(signature);
			long value = (signature[0] & 255L) | ((signature[1] & 255L) << 8)
					| ((signature[2] & 255L) << 16) | ((signature[3] & 255L) << 24);
			if (value == ZipGlobals.GENERAL_FILE_HEADER_SIGNATURE
					|| value == ZipGlobals.END_OF_CENTRAL_DIRECTORY_SIGNATURE
					|| value == ZipGlobals.ZIP64_END_OF_CENTRAL_DIRECTORY_SIGNATURE) {
				this.ended = true;
				return null;
			}
			if (value != ZipGlobals.LOCAL_FILE_HEADER_SIGNATURE) {
				throw new ArchiveException(0x0000001A023AL);
			}
			this.sourceStream.unread(signature);
			ArchiveLimit limit = this.archiveOptions.getArchiveLimit();
			if (++this.count > limit.getMaxEntries()) {
				throw new ArchiveException(0x0000001A0360L);
			}
			this.currentHeader = ZipAdaptor.readHeader(this.sourceStream, this.archiveOptions);
			if (this.currentHeader.getEntryPath() == null
					|| this.currentHeader.getEntryPath().length() > limit.getMaxNameCharacters()) {
				throw new ArchiveException(0x0000001A028EL);
			}
			long size = 30L + this.currentHeader.getNameLength() + this.currentHeader.getExtraFieldLength();
			this.headerBytes = Math.addExact(this.headerBytes, size);
			if (this.headerBytes > limit.getMaxHeaderBytes()) {
				throw new ArchiveException(0x0000001A0368L);
			}
			this.currentHeader.setDiskNumberStart(0);
			this.currentHeader.setOffsetLocalHeader(this.position);
			this.position = Math.addExact(this.position, size);
			this.currentHeader.setOffsetStartOfData(this.position);
			this.written = 0;
			this.crc.reset();
			if ((this.currentHeader.getGeneralPurpose() & 0x2000) != 0) {
				throw new ArchiveException(0x0000001A0365L);
			}
			if (this.currentHeader.hasDataDescriptor()) {
				this.zip64 = this.currentHeader.getExtraDataRecords().stream()
						.anyMatch(extra -> extra.headerId() == ZipGlobals.ZIP64_EXTRA_HEADER_ID);
				switch (this.currentHeader.getCompressionMethod()) {
					case ZipGlobals.COMP_DEFLATE:
						this.openDeflateDescriptor();
						break;
					case ZipGlobals.COMP_STORE:
						this.openStoreDescriptor();
						break;
					default:
						throw new ArchiveException(0x0000001A0343L);
				}
				this.currentHeader.setCompressedSize(Globals.DEFAULT_VALUE_LONG);
				this.currentHeader.setUncompressedSize(Globals.DEFAULT_VALUE_LONG);
				this.currentHeader.setCrc32(Globals.DEFAULT_VALUE_LONG);
			} else {
				long stored = this.currentHeader.getCompressedSize();
				long plain = this.currentHeader.getUncompressedSize();
				if (stored < 0 || plain < 0 || stored > limit.getMaxCompressedBytes()
						|| plain > limit.getMaxEntryBytes() || plain > limit.getMaxTotalBytes() - this.total
						|| (plain > 0 && (stored == 0 || (double) plain / stored > limit.getMaxCompressionRatio()))) {
					throw new ArchiveException(0x0000001A0291L);
				}
				this.boundedStream = new BoundedInputStream(this.sourceStream, stored, false);
				if (this.currentHeader.encryptionMethod() == ZipGlobals.ENC_METHOD_STRONG) {
					StrongDecryptionHeader header = readStrongHeader(this.boundedStream, stored);
					InputStream decrypted = StrongInputStream.entry("", this.currentHeader.getEntryPath(),
							this.boundedStream, stored, this.archiveOptions.getPasswordProvider(),
							this.archiveOptions.getCertificateProvider(),
							(StrongEncryptionInfo) this.currentHeader.getEncryptionInfo(), header);
					this.decodeStream = ZipAdaptor.decodeEntry(decrypted, this.currentHeader, this.archiveOptions);
				} else {
					this.decodeStream = ZipAdaptor.openStream(this.boundedStream, "", this.currentHeader, this.archiveOptions);
				}
			}
			this.reported = this.currentHeader.duplicate();
			return this.reported;
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw ArchiveException.propagate(0x0000001A03ABL, e);
		}
	}

	/**
	 * <h3 class="en-US">Initialize the DEFLATE decoder for a ZIP entry with a data descriptor</h3>
	 * <h3 class="zh-CN">为使用数据描述符的 ZIP 条目初始化 DEFLATE 解码器</h3>
	 *
	 * @throws IOException <span class="en-US">If initialization of the decryption engine fails</span>
	 *                     <span class="zh-CN">初始化解密引擎失败</span>
	 */
	private void openDeflateDescriptor() throws IOException {
		this.lastInput = 0;

		if (this.currentHeader.encryptionMethod() == ZipGlobals.ENC_METHOD_STRONG) {
			this.openStrongDescriptor();
		} else if (this.currentHeader.encrypted()) {
			this.openDescriptorCipher();
		}

		this.inflater = new Inflater(true);
	}

	/**
	 * <h3 class="en-US">Open a bounded stream for a STORE entry with a data descriptor.</h3>
	 * <p class="en-US">
	 *     The local header's uncompressed size sets the payload boundary.
	 *     A zero value may indicate an unknown size, so it cannot reliably identify an empty entry.
	 * </p>
	 *
	 * <h3 class="zh-CN">为带数据描述符的 STORE 条目打开限长输入流。</h3>
	 * <p class="zh-CN">以本地文件头中的未压缩大小确定正文边界。大小为零也可能表示长度未知，因此无法据此可靠地识别空条目。</p>
	 *
	 * @throws IOException <span class="en-US">If the entry is encrypted, uses ZIP64, lacks a valid positive 32-bit size, has inconsistent sizes, or exceeds a size limit.</span>
	 *                     <span class="zh-CN">条目已加密、使用 ZIP64、未提供有效的非零 32 位长度、大小字段不一致或超出大小限制时抛出。</span>
	 */
	private void openStoreDescriptor() throws IOException {
		if (this.currentHeader.encrypted()) {
			throw new ArchiveException(0x0000001A0237L);
		}

		long size = this.currentHeader.getUncompressedSize();
		long stored = this.currentHeader.getCompressedSize();

		ArchiveLimit limit = this.archiveOptions.getArchiveLimit();

		if (this.zip64 || size <= 0L || size >= ZipGlobals.ZIP_64_LIMIT) {
			throw new ArchiveException(0x0000001A02EBL);
		}

		if (stored != 0L && stored != size) {
			throw new ArchiveException(0x0000001A0252L);
		}

		if (size > limit.getMaxEntryBytes() || size > limit.getMaxCompressedBytes()
				|| size > limit.getMaxTotalBytes() - this.total) {
			throw new ArchiveException(0x0000001A0362L);
		}

		this.boundedStream = new BoundedInputStream(this.sourceStream, size, false);
		this.decodeStream = this.boundedStream;
	}

	/**
	 * <h3 class="en-US">Read the local Strong Encryption metadata and account for its length</h3>
	 *
	 * <h3 class="zh-CN">读取本地强加密元数据并计入头部长度</h3>
	 *
	 * @param source <span class="en-US">Source</span>
	 *               <span class="zh-CN">输入源</span>
	 * @param maxStored <span class="en-US">Maximum available stored bytes</span>
	 *                  <span class="zh-CN">允许读取的最大存储字节数</span>
	 * @return <span class="en-US">Parsed local decryption header</span>
	 *         <span class="zh-CN">解析后的本地解密头</span>
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	@Nonnull
	private StrongDecryptionHeader readStrongHeader(final InputStream source, final long maxStored) throws IOException {
		long budget = this.archiveOptions.getArchiveLimit().getMaxHeaderBytes() - this.headerBytes;
		StrongDecryptionHeader header = ZipCrypto.readStrongDecryptionHeader(new DataInputStream(source),
				Math.min(budget, maxStored));
		this.headerBytes = Math.addExact(this.headerBytes, header.serializedSize());
		this.currentHeader.setEncryptionInfo(new StrongEncryptionInfo(header.algorithm(), header.keyBitLength(),
				header.flags(), header.recipients() == null ? new byte[0] : header.recipients().toCentralBytes()));
		return header;
	}

	/**
	 * <h3 class="en-US">Initialize Strong Encryption for a deferred-size DEFLATE member</h3>
	 *
	 * <h3 class="zh-CN">为延迟声明大小的 DEFLATE 成员初始化强加密解码器</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void openStrongDescriptor() throws IOException {
		StrongDecryptionHeader header = readStrongHeader(this.sourceStream,
				this.archiveOptions.getArchiveLimit().getMaxCompressedBytes());
		EncryptionProvider cipher = EncryptionProvider.resolve(header.algorithm());
		this.paddedBlockSize = cipher.usesPadding() ? cipher.blockSize() : 0;
		this.encryptionOverhead = header.serializedSize();
		this.strong = StrongInputStream.descriptorEngine(this.currentHeader.getEntryPath(),
				this.archiveOptions.getPasswordProvider(), this.archiveOptions.getCertificateProvider(), header);
	}

	/**
	 * <h3 class="en-US">Initialize traditional ZIP or WinZip AES decryption for streamed data</h3>
	 *
	 * <h3 class="zh-CN">为流式正文初始化传统 ZIP 或 WinZip AES 解密</h3>
	 *
	 * @throws IOException <span class="en-US">If the operation cannot complete on the underlying archive or stream</span>
	 *                     <span class="zh-CN">无法在底层归档或数据流上完成操作时抛出</span>
	 */
	private void openDescriptorCipher() throws IOException {
		PasswordRequest request = new PasswordRequest(PasswordPurpose.READ_ENTRY, "", this.currentHeader.getEntryPath(), 1);
		char[] chars = null;
		byte[] password = null;
		try (PasswordCredentials credentials = this.archiveOptions.getPasswordProvider().credentials(request)
				.orElseThrow(() -> new ArchiveException(0x0000001A02BFL))) {
			chars = credentials.copyPassword();
			password = ZipCrypto.encodePassword(chars, credentials.isUtf8Encoding());
			switch (this.currentHeader.encryptionMethod()) {
				case ZipGlobals.ENC_METHOD_STANDARD:
					byte[] header = new byte[ZipGlobals.STD_DEC_HDR_SIZE];
					this.dataStream.readFully(header);
					this.standard = new StandardCryptoEngine(password, header, (this.currentHeader.getLastModifiedTime() >>> 8) & 255);
					this.encryptionOverhead = header.length;
					break;
				case ZipGlobals.ENC_METHOD_AES:
					int strength = ((AesEncryptionInfo) this.currentHeader.getEncryptionInfo()).getStrength();
					this.aes = AesCryptoEngine.openDescriptor(this.sourceStream, strength, password);
					this.encryptionOverhead = AesCryptoEngine.descriptorOverhead(strength);
					break;
				default:
					throw new ArchiveException(0x0000001A0341L);
			}
		} finally {
			RawUtils.clear(chars);
			RawUtils.clear(password);
		}
	}

	/**
	 * <h3 class="en-US">Release the entry cipher and clear its buffers</h3>
	 *
	 * <h3 class="zh-CN">释放条目解密器并清除缓冲区</h3>
	 */
	private void releaseCipher() {
		if (this.strong != null) {
			this.strong.close();
			this.strong = null;
		}
		RawUtils.clear(this.decryptedBlock);
		this.decryptedBlock = null;
		this.paddedBlockSize = 0;
		if (this.aes != null) {
			this.aes.close();
			this.aes = null;
		}
		if (this.standard != null) {
			this.standard.close();
			this.standard = null;
		}
		this.encryptionOverhead = 0;
	}

	/**
	 * <h3 class="en-US">Inflate the next chunk of the current DEFLATE entry.</h3>
	 *
	 * <p class="en-US">
	 *     Refills the inflater from the source as needed. The last input block
	 *     is retained so that {@link #finishDeflatePayload()} can push back any bytes read past
	 *     the end of the compressed payload.
	 * </p>
	 *
	 * <h3 class="zh-CN">解压当前 DEFLATE 条目的下一段数据。</h3>
	 *
	 * <p class="zh-CN">
	 *     解压器需要输入时，从源流补充压缩数据。保留最后读入的数据块，
	 *     以便 {@link #finishDeflatePayload()} 将越过压缩正文末尾的预读字节推回源流。
	 * </p>
	 *
	 * @param bytes  <span class="en-US">Destination for the uncompressed bytes.</span>
	 *               <span class="zh-CN">接收解压数据的缓冲区。</span>
	 * @param offset <span class="en-US">Offset in the destination at which to start writing.</span>
	 *               <span class="zh-CN">解压数据在目标缓冲区中的起始写入位置。</span>
	 * @param length <span class="en-US">Maximum number of uncompressed bytes to write.</span>
	 *               <span class="zh-CN">本次最多写入的解压字节数。</span>
	 * @return <span class="en-US">The number of bytes written, or {@code -1} at the end of the DEFLATE payload.</span>
	 * <span class="zh-CN">本次写入的字节数；到达 DEFLATE 正文末尾时返回 {@code -1}。</span>
	 * @throws IOException <span class="en-US">If reading fails, the compressed data is invalid or truncated, the inflater cannot proceed, or the compressed-byte limit is exceeded.</span>
	 *                     <span class="zh-CN">读取失败、压缩数据无效或截断、解压器无法继续，或已消耗的压缩字节数超过限额时抛出。</span>
	 */
	private int inflate(final byte[] bytes, final int offset, final int length) throws IOException {
		while (true) {
			int n;
			try {
				n = this.inflater.inflate(bytes, offset, length);
			} catch (DataFormatException e) {
				throw new ArchiveException(0x0000001A0288L, e);
			}
			if (this.inflater.getBytesRead() + this.encryptionOverhead > this.archiveOptions.getArchiveLimit().getMaxCompressedBytes()) {
				throw new ArchiveException(0x0000001A021BL);
			}
			if (n > 0) {
				return n;
			}
			if (this.inflater.finished()) {
				return -1;
			}
			if (!this.inflater.needsInput() || this.inflater.needsDictionary()) {
				throw new ArchiveException(0x0000001A0292L);
			}
			if (this.aes != null) {
				this.aes.authenticateCiphertext(this.compressed, this.lastInput);
			}
			if (this.paddedBlockSize > 0) {
				this.dataStream.readFully(this.compressed, 0, this.paddedBlockSize);
				this.lastInput = this.paddedBlockSize;
			} else {
				this.lastInput = this.sourceStream.read(this.compressed);
			}
			if (lastInput <= 0) {
				throw new EOFException("Truncated ZIP DEFLATE payload");
			}
			byte[] input = this.compressed;
			if (this.aes != null) {
				input = this.aes.previewCiphertext(input, this.lastInput);
			} else if (this.standard != null) {
				input = this.standard.update(input, 0, this.lastInput);
			} else if (this.strong != null) {
				RawUtils.clear(this.decryptedBlock);
				this.decryptedBlock = this.strong.decryptDescriptorChunk(input, this.lastInput);
				input = this.decryptedBlock;
			}
			this.inflater.setInput(input, 0, this.lastInput);
		}
	}

	/**
	 * <h3 class="en-US">Read one size field from the current ZIP data descriptor.</h3>
	 * <h3 class="zh-CN">从当前 ZIP 数据描述符中读取一个大小字段。</h3>
	 *
	 * @return <span class="en-US">The little-endian field value as a {@code long}.
	 * A standard descriptor uses an unsigned 32-bit field; a ZIP64 descriptor
	 * uses a 64-bit field.</span>
	 * <span class="zh-CN">以 {@code long} 返回按小端序读取的字段值。
	 * 普通描述符使用 32 位无符号字段，ZIP64 描述符使用 64 位字段。</span>
	 * @throws IOException <span class="en-US">If the source cannot be read or ends
	 *                     before the complete field is available.</span>
	 *                     <span class="zh-CN">源流读取失败或字段尚未读完整时源流已结束。</span>
	 */
	private long descriptorSize() throws IOException {
		return this.zip64
				? Long.reverseBytes(this.dataStream.readLong())
				: Integer.toUnsignedLong(Integer.reverseBytes(this.dataStream.readInt()));
	}
	/**
	 * <h3 class="en-US">Finish a DEFLATE or STORE entry and validate its data descriptor.</h3>
	 * <p class="en-US">
	 *     After validation, update the header returned by {@link #getNextEntry()}
	 *     with both sizes and the CRC and advance the logical position past the descriptor.
	 * </p>
	 *
	 * <h3 class="zh-CN">完成 DEFLATE 或 STORE 条目的正文读取，并校验数据描述符。</h3>
	 * <p class="zh-CN">
	 *     校验通过后，将压缩大小、未压缩大小和 CRC 回填到 {@link #getNextEntry()} 返回的文件头中，并将逻辑位置推进到数据描述符之后。
	 * </p>
	 *
	 * @throws IOException <span class="en-US">If the compression method is unsupported, the payload cannot be finalized, or the descriptor cannot be read or validated.</span>
	 *                     <span class="zh-CN">不支持该压缩方法、正文收尾失败，或数据描述符读取或校验失败时抛出。</span>
	 */
	private void finishDescriptor() throws IOException {
		final long stored;
		switch (this.currentHeader.getCompressionMethod()) {
			case ZipGlobals.COMP_DEFLATE:
				try {
					stored = this.finishDeflatePayload();
				} finally {
					this.releaseCipher();
					this.inflater.end();
					this.inflater = null;
				}
				break;
			case ZipGlobals.COMP_STORE:
				this.finishBoundedPayload();
				stored = this.written;
				break;
			default:
				throw new ArchiveException(0x0000001A0347L);
		}
		this.readAndVerifyDescriptor(stored);
	}

	/**
	 * <h3 class="en-US">Handle DEFLATE read-ahead or padding and complete any decryption checks.</h3>
	 * <h3 class="zh-CN">处理 DEFLATE 正文末尾的预读数据或填充，并完成必要的解密校验。</h3>
	 *
	 * @return <span class="en-US">Stored byte count including encryption overhead and excluding the descriptor.</span>
	 *         <span class="zh-CN">实际存储字节数，包含加密开销，不含数据描述符。</span>
	 * @throws IOException <span class="en-US">If reading or pushback fails, padding or authentication is invalid, or the stored size exceeds the configured limit.</span>
	 *                     <span class="zh-CN">读取或回推失败、填充或认证校验失败，或存储大小超限时抛出。</span>
	 */
	private long finishDeflatePayload() throws IOException {
		int tail = this.inflater.getRemaining();
		if (this.paddedBlockSize > 0) {
			if (tail == 0) {
				this.dataStream.readFully(this.compressed, 0, this.paddedBlockSize);
				RawUtils.clear(this.decryptedBlock);
				this.decryptedBlock = this.strong.decryptDescriptorChunk(this.compressed, this.paddedBlockSize);
				tail = this.paddedBlockSize;
			}

			for (int i = this.paddedBlockSize - tail; i < this.paddedBlockSize; i++) {
				if (Byte.toUnsignedInt(this.decryptedBlock[i]) != tail) {
					throw new ArchiveException(0x0000001A0273L);
				}
			}

			this.encryptionOverhead = Math.addExact(this.encryptionOverhead, tail);
		} else if (tail > 0) {
			this.sourceStream.unread(this.compressed, this.lastInput - tail, tail);
		}

		long stored = Math.addExact(this.inflater.getBytesRead(), this.encryptionOverhead);

		if (stored > this.archiveOptions.getArchiveLimit().getMaxCompressedBytes()) {
			throw new ArchiveException(0x0000001A021BL);
		}

		if (this.strong != null) {
			this.strong.finishDescriptorCipher();
		}

		if (this.aes != null) {
			this.aes.authenticateCiphertext(this.compressed, this.lastInput - tail);
			this.aes.finish();

			byte[] tag = new byte[ZipGlobals.AES_AUTH_LENGTH];
			this.dataStream.readFully(tag);

			if (!MessageDigest.isEqual(tag, this.aes.calculateAuthentication())) {
				throw new ArchiveException(0x0000001A0287L);
			}
		}

		return stored;
	}

	/**
	 * <h3 class="en-US">Close the entry stream and verify that the bounded payload was fully consumed.</h3>
	 * <h3 class="zh-CN">关闭条目输入流，并确认限长流中的正文已全部读完。</h3>
	 *
	 * @throws IOException <span class="en-US">If closing fails or payload bytes remain unread.</span>
	 *                     <span class="zh-CN">关闭失败或正文仍有未读字节时抛出。</span>
	 */
	private void finishBoundedPayload() throws IOException {
		this.decodeStream.close();
		this.decodeStream = null;

		if (this.boundedStream.remaining() != 0L) {
			throw new ArchiveException(0x0000001A0331L);
		}

		this.boundedStream = null;
	}

	/**
	 * <h3 class="en-US">Read a data descriptor with or without a signature.</h3>
	 * <p class="en-US">
	 *     Check both sizes and the compression ratio. Verify the CRC when enabled
	 *     and applicable to the entry's encryption format.
	 * </p>
	 *
	 * <h3 class="zh-CN">读取带签名或无签名的数据描述符。</h3>
	 * <p class="zh-CN">核对压缩大小、未压缩大小和压缩比。仅当启用校验且条目格式要求校验 CRC 时核对 CRC。</p>
	 *
	 * @param stored <span class="en-US">Actual stored byte count, excluding the descriptor.</span>
	 *               <span class="zh-CN">条目实际存储字节数，不含数据描述符。</span>
	 * @throws IOException <span class="en-US">If the descriptor is truncated, I/O fails, or a check fails.</span>
	 *                     <span class="zh-CN">描述符截断、输入输出失败或校验失败时抛出。</span>
	 */
	private void readAndVerifyDescriptor(final long stored)
			throws IOException {
		this.zip64 = this.zip64 || stored >= ZipGlobals.ZIP_64_LIMIT || this.written >= ZipGlobals.ZIP_64_LIMIT;

		long checksum = Integer.toUnsignedLong(Integer.reverseBytes(this.dataStream.readInt()));

		boolean signed = false;
		long compressedSize;
		long plain;

		if (checksum == ZipGlobals.DATA_DESCRIPTOR_SIGNATURE) {
			/* An unsigned descriptor's CRC may equal EXTSIG. Check both sizes before treating it as a signature.
			 * 无签名描述符的 CRC 也可能等于 EXTSIG。先核对两个大小字段，再判断首字段是否为签名。 */
			int bytes = this.zip64 ? 16 : 8;
			byte[] lookahead = new byte[bytes];

			this.dataStream.readFully(lookahead);

			ByteBuffer fields = ByteBuffer.wrap(lookahead).order(ByteOrder.LITTLE_ENDIAN);

			compressedSize = this.zip64 ? fields.getLong() : Integer.toUnsignedLong(fields.getInt());
			plain = this.zip64 ? fields.getLong() : Integer.toUnsignedLong(fields.getInt());

			if (checksum != this.crc.getValue() || compressedSize != stored || plain != this.written) {
				this.sourceStream.unread(lookahead);
				signed = true;
				checksum = Integer.toUnsignedLong(Integer.reverseBytes(this.dataStream.readInt()));
				compressedSize = this.descriptorSize();
				plain = this.descriptorSize();
			}
		} else {
			compressedSize = this.descriptorSize();
			plain = this.descriptorSize();
		}

		if (compressedSize != stored || plain != this.written
				|| (this.archiveOptions.isVerify() && ZipAdaptor.verifyCRC(this.currentHeader) && checksum != this.crc.getValue())) {
			throw new ArchiveException(0x0000001A028BL);
		}

		if ((double) this.written / Math.max(1L, stored) > this.archiveOptions.getArchiveLimit().getMaxCompressionRatio()) {
			throw new ArchiveException(0x0000001A035DL);
		}

		this.reported.setCompressedSize(stored);
		this.reported.setUncompressedSize(plain);
		this.reported.setCrc32(checksum);

		this.position = Math.addExact(this.position, Math.addExact(stored, (signed ? 8L : 4L) + (this.zip64 ? 16L : 8L)));
	}
}
