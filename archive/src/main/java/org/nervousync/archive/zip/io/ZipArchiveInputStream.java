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
		if (this.currentHeader == null) return -1;
		try {
			int n = this.inflater == null ? this.decodeStream.read(bytes, offset, length) : inflate(bytes, offset, length);
			if (n < 0) {
				if (this.inflater == null) {
					this.decodeStream.close();
					this.decodeStream = null;
					if (this.boundedStream.remaining() != 0) {
						throw new IOException("Unread ZIP payload");
					}
					this.position = Math.addExact(this.position, this.currentHeader.getCompressedSize());
					this.boundedStream = null;
				} else {
					finishDescriptor();
				}
				this.currentHeader = null;
				return -1;
			}
			ArchiveLimit limit = this.archiveOptions.getArchiveLimit();
			if (n > limit.getMaxTotalBytes() - this.total || n > limit.getMaxEntryBytes() - this.written) {
				throw new IOException("ZIP output exceeds limit");
			}
			this.written += n;
			this.total += n;
			if (this.inflater != null) {
				this.crc.update(bytes, offset, n);
			}
			return n;
		} catch (IOException | RuntimeException e) {
			this.failed = true;
			throw e;
		}
	}

	@Override
	protected void ensureOpen() throws IOException {
		if (this.closed || this.failed) {
			throw new IOException("ZIP stream is closed or has failed");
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
				throw new IOException("Expected ZIP local header");
			}
			this.sourceStream.unread(signature);
			ArchiveLimit limit = this.archiveOptions.getArchiveLimit();
			if (++this.count > limit.getMaxEntries()) {
				throw new IOException("ZIP entry count exceeds limit");
			}
			this.currentHeader = ZipAdaptor.readHeader(this.sourceStream, this.archiveOptions);
			if (this.currentHeader.getEntryPath() == null
					|| this.currentHeader.getEntryPath().length() > limit.getMaxNameCharacters()) {
				throw new IOException("Invalid ZIP entry name length");
			}
			long size = 30L + this.currentHeader.getNameLength() + this.currentHeader.getExtraFieldLength();
			this.headerBytes = Math.addExact(this.headerBytes, size);
			if (this.headerBytes > limit.getMaxHeaderBytes()) {
				throw new IOException("ZIP header budget exceeded");
			}
			this.currentHeader.setDiskNumberStart(0);
			this.currentHeader.setOffsetLocalHeader(this.position);
			this.position = Math.addExact(this.position, size);
			this.currentHeader.setOffsetStartOfData(this.position);
			this.written = 0;
			this.crc.reset();
			if ((this.currentHeader.getGeneralPurpose() & 0x2000) != 0) {
				throw new IOException("ZIP entry requires central-directory metadata");
			}
			if (this.currentHeader.hasDataDescriptor()) {
				if (this.currentHeader.getCompressionMethod() != ZipGlobals.COMP_DEFLATE) {
					throw new IOException("Streaming ZIP entries with a data descriptor require DEFLATE compression");
				}
				this.zip64 = this.currentHeader.getExtraDataRecords().stream()
						.anyMatch(extra -> extra.headerId() == ZipGlobals.ZIP64_EXTRA_HEADER_ID);
				this.lastInput = 0;
				if (this.currentHeader.encryptionMethod() == ZipGlobals.ENC_METHOD_STRONG) {
					openStrongDescriptor();
				} else if (this.currentHeader.encrypted()) {
					openDescriptorCipher();
				}
				this.inflater = new Inflater(true);
				this.currentHeader.setCompressedSize(Globals.DEFAULT_VALUE_LONG);
				this.currentHeader.setUncompressedSize(Globals.DEFAULT_VALUE_LONG);
				this.currentHeader.setCrc32(Globals.DEFAULT_VALUE_LONG);
			} else {
				long stored = this.currentHeader.getCompressedSize();
				long plain = this.currentHeader.getUncompressedSize();
				if (stored < 0 || plain < 0 || stored > limit.getMaxCompressedBytes()
						|| plain > limit.getMaxEntryBytes() || plain > limit.getMaxTotalBytes() - this.total
						|| (plain > 0 && (stored == 0 || (double) plain / stored > limit.getMaxCompressionRatio()))) {
					throw new IOException("Invalid ZIP entry sizes");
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
			throw e;
		}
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
				.orElseThrow(() -> new IOException("Missing ZIP entry password"))) {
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
					throw new IOException("Unsupported ZIP descriptor encryption");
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
	 * <p class="en-US">Refills the inflater from the source as needed. The last input block
	 * is retained so that {@link #finishDescriptor()} can push back any bytes read past
	 * the end of the compressed payload.</p>
	 *
	 * <h3 class="zh-CN">解压当前 DEFLATE 条目的下一段数据。</h3>
	 *
	 * <p class="zh-CN">解压器需要输入时，从源流补充压缩数据。保留最后读入的数据块，
	 * 以便 {@link #finishDescriptor()} 将越过压缩正文末尾的预读字节推回源流。</p>
	 *
	 * @param bytes  <span class="en-US">Destination for the uncompressed bytes.</span>
	 *               <span class="zh-CN">接收解压数据的缓冲区。</span>
	 * @param offset <span class="en-US">Offset in the destination at which to start writing.</span>
	 *               <span class="zh-CN">解压数据在目标缓冲区中的起始写入位置。</span>
	 * @param length <span class="en-US">Maximum number of uncompressed bytes to write.</span>
	 *               <span class="zh-CN">本次最多写入的解压字节数。</span>
	 * @return <span class="en-US">The number of bytes written, or {@code -1} at the end
	 * of the DEFLATE payload.</span>
	 * <span class="zh-CN">本次写入的字节数；到达 DEFLATE 正文末尾时返回 {@code -1}。</span>
	 * @throws IOException <span class="en-US">If reading fails, the compressed data is invalid
	 *                     or truncated, the inflater cannot proceed, or the compressed-byte
	 *                     limit is exceeded.</span>
	 *                     <span class="zh-CN">读取失败、压缩数据无效或截断、解压器无法继续，
	 *                     或已消耗的压缩字节数超过限额时抛出。</span>
	 */
	private int inflate(final byte[] bytes, final int offset, final int length) throws IOException {
		while (true) {
			int n;
			try {
				n = this.inflater.inflate(bytes, offset, length);
			} catch (DataFormatException e) {
				throw new IOException("Invalid ZIP DEFLATE payload", e);
			}
			if (this.inflater.getBytesRead() + this.encryptionOverhead > this.archiveOptions.getArchiveLimit().getMaxCompressedBytes()) {
				throw new IOException("Compressed ZIP entry exceeds limit");
			}
			if (n > 0) {
				return n;
			}
			if (this.inflater.finished()) {
				return -1;
			}
			if (!this.inflater.needsInput() || this.inflater.needsDictionary()) {
				throw new IOException("Invalid ZIP inflater state");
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
	 * <h3 class="en-US">Read and validate the data descriptor after a DEFLATE payload.</h3>
	 *
	 * <p class="en-US">Pushes back bytes left unused by the inflater and releases the inflater.
	 * The local ZIP64 extra field and the actual compressed and uncompressed sizes determine
	 * the width of the descriptor's size fields. The descriptor signature is optional.</p>
	 * <p class="en-US">Checks both sizes and the final compression ratio, and verifies the CRC
	 * when enabled. On success, fills in the sizes and CRC in the header previously returned
	 * by {@link #getNextEntry()} and advances the logical position past the descriptor.</p>
	 *
	 * <h3 class="zh-CN">在 DEFLATE 正文结束后读取并校验数据描述符。</h3>
	 *
	 * <p class="zh-CN">将解压器未消耗的预读字节推回源流，并释放解压器。根据本地 ZIP64
	 * 扩展字段及实际压缩、解压大小确定描述符中大小字段的宽度。描述符可以带签名或省略签名。</p>
	 * <p class="zh-CN">核对压缩大小、解压大小和条目的最终压缩比，并在启用校验时核对 CRC。
	 * 校验成功后，将大小和 CRC 回填到 {@link #getNextEntry()} 先前返回的文件头中，
	 * 并将归档逻辑位置推进到描述符之后。</p>
	 *
	 * @throws IOException <span class="en-US">If pushback or reading fails, the descriptor
	 *                     is truncated, a size or CRC check fails, or the final compression
	 *                     ratio exceeds the configured limit.</span>
	 *                     <span class="zh-CN">字节回推或读取失败、描述符截断、大小或 CRC 校验失败，
	 *                     或最终压缩比超过配置限额时抛出。</span>
	 */
	private void finishDescriptor() throws IOException {
		int tail = this.inflater.getRemaining();
		if (this.paddedBlockSize > 0) {
			// A block-aligned DEFLATE stream has a separate, full padding block.
			if (tail == 0) {
				this.dataStream.readFully(this.compressed, 0, this.paddedBlockSize);
				RawUtils.clear(this.decryptedBlock);
				this.decryptedBlock = this.strong.decryptDescriptorChunk(this.compressed, this.paddedBlockSize);
				tail = this.paddedBlockSize;
			}
			for (int i = this.paddedBlockSize - tail; i < this.paddedBlockSize; i++) {
				if (Byte.toUnsignedInt(this.decryptedBlock[i]) != tail) {
					throw new IOException("Invalid Strong ZIP payload padding");
				}
			}
			this.encryptionOverhead = Math.addExact(this.encryptionOverhead, tail);
		} else if (tail > 0) {
			this.sourceStream.unread(this.compressed, this.lastInput - tail, tail);
		}
		long stored = Math.addExact(this.inflater.getBytesRead(), this.encryptionOverhead);
		if (stored > this.archiveOptions.getArchiveLimit().getMaxCompressedBytes()) {
			throw new IOException("Compressed ZIP entry exceeds limit");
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
				throw new IOException("Invalid ZIP AES authentication code");
			}
		}
		releaseCipher();
		this.zip64 = this.zip64 || stored >= ZipGlobals.ZIP_64_LIMIT || this.written >= ZipGlobals.ZIP_64_LIMIT;
		this.inflater.end();
		this.inflater = null;
		long checksum = Integer.toUnsignedLong(Integer.reverseBytes(this.dataStream.readInt()));
		boolean signed = false;
		long compressedSize;
		long plain;
		if (checksum == ZipGlobals.DATA_DESCRIPTOR_SIGNATURE) {
			// An unsigned descriptor can have a CRC equal to the optional signature.
			int bytes = this.zip64 ? 16 : 8;
			byte[] lookahead = new byte[bytes];
			this.dataStream.readFully(lookahead);
			java.nio.ByteBuffer fields = java.nio.ByteBuffer.wrap(lookahead).order(java.nio.ByteOrder.LITTLE_ENDIAN);
			compressedSize = this.zip64 ? fields.getLong() : Integer.toUnsignedLong(fields.getInt());
			plain = this.zip64 ? fields.getLong() : Integer.toUnsignedLong(fields.getInt());
			if (checksum != crc.getValue() || compressedSize != stored || plain != this.written) {
				this.sourceStream.unread(lookahead);
				signed = true;
				checksum = Integer.toUnsignedLong(Integer.reverseBytes(this.dataStream.readInt()));
				compressedSize = descriptorSize();
				plain = descriptorSize();
			}
		} else {
			compressedSize = descriptorSize();
			plain = descriptorSize();
		}
		if (compressedSize != stored || plain != this.written
				|| (this.archiveOptions.isVerify() && ZipAdaptor.verifyCRC(this.currentHeader) && checksum != crc.getValue())) {
			throw new IOException("Invalid ZIP data descriptor");
		}
		if ((double) this.written / Math.max(1L, stored) > this.archiveOptions.getArchiveLimit().getMaxCompressionRatio()) {
			throw new IOException("ZIP compression ratio exceeds limit");
		}
		this.reported.setCompressedSize(stored);
		this.reported.setUncompressedSize(plain);
		this.reported.setCrc32(checksum);
		this.position = Math.addExact(this.position, Math.addExact(stored, (signed ? 8L : 4L) + (zip64 ? 16L : 8L)));
	}
}
