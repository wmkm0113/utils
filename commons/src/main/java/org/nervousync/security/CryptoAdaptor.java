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

package org.nervousync.security;

import jakarta.annotation.Nonnull;
import org.nervousync.commons.Globals;
import org.nervousync.exceptions.crypto.CryptoException;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.logger.LoggerUtils;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * <h2 class="en-US">Interface class of encrypt/decrypt data provider</h2>
 * <h2 class="zh-CN">加密解密数据适配器的接口</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Jan 13, 2012 11:23:38 $
 */
public abstract class CryptoAdaptor {

	/**
	 * <span class="en-US">Multilingual supported logger instance</span>
	 * <span class="zh-CN">多语言支持的日志对象</span>
	 */
	protected static final LoggerUtils.Logger LOGGER = LoggerUtils.getLogger(CryptoAdaptor.class);

	/**
	 * <h3 class="en-US">Append given string to current adapter</h3>
	 * <h3 class="zh-CN">追加给定的字符串到当前适配器</h3>
	 *
	 * @param strIn <span class="en-US">Input string</span>
	 *              <span class="zh-CN">输入的字符串</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public final void append(final String strIn) throws CryptoException {
		if (StringUtils.notBlank(strIn)) {
			this.append(strIn.getBytes(StandardCharsets.UTF_8));
		}
	}

	/**
	 * <h3 class="en-US">Append given binary data array to current adapter</h3>
	 * <h3 class="zh-CN">追加给定的二进制字节数组到当前适配器</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public final void append(final byte[] dataBytes) throws CryptoException {
		this.append(dataBytes, 0, dataBytes.length);
	}

	/**
	 * <h3 class="en-US">Append given byte buffer data to current adapter</h3>
	 * <h3 class="zh-CN">追加给定的二进制缓冲器中的数据到当前适配器</h3>
	 *
	 * @param inBuffer <span class="en-US">byte buffer instance</span>
	 *                 <span class="zh-CN">二进制缓冲器实例对象</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public final void append(final ByteBuffer inBuffer) throws CryptoException {
		if (inBuffer != null) {
			this.append(inBuffer.array());
		}
	}

	/**
	 * <h3 class="en-US">Update given binary data array to current adapter</h3>
	 * <h3 class="zh-CN">更新给定的二进制字节数组到当前适配器</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public final byte[] update(final byte[] dataBytes) throws CryptoException {
		return this.update(dataBytes, 0, dataBytes.length);
	}

	/**
	 * <h3 class="en-US">Update given binary data array to current adapter</h3>
	 * <h3 class="zh-CN">更新给定的二进制字节数组到当前适配器</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @param position  <span class="en-US">Data begin position</span>
	 *                  <span class="zh-CN">数据起始坐标</span>
	 * @param length    <span class="en-US">Length of data append</span>
	 *                  <span class="zh-CN">追加的数据长度</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public byte[] update(final byte[] dataBytes, final int position, final int length) throws CryptoException {
		throw new CryptoException(0x00000015000EL);
	}

	/**
	 * <h3 class="en-US">Calculate final result</h3>
	 * <h3 class="zh-CN">计算最终结果</h3>
	 *
	 * @return <span class="en-US">Calculate result data byte array</span>
	 * <span class="zh-CN">计算的二进制字节数组结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public final byte[] finish() throws CryptoException {
		return this.finish(new byte[0], 0, 0);
	}

	/**
	 * <h3 class="en-US">Append given string to current adapter and calculate the final result</h3>
	 * <h3 class="zh-CN">追加给定的字符串到当前适配器并计算最终结果</h3>
	 *
	 * @param strIn <span class="en-US">Input string</span>
	 *              <span class="zh-CN">输入的字符串</span>
	 * @return <span class="en-US">Calculate result data byte array</span>
	 * <span class="zh-CN">计算的二进制字节数组结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	@Nonnull
	public final byte[] finish(final String strIn) throws CryptoException {
		return StringUtils.isEmpty(strIn) ? this.finish() : this.finish(strIn.getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * <h3 class="en-US">Append given binary data array to the current adapter and calculate the final result</h3>
	 * <h3 class="zh-CN">追加给定的二进制字节数组到当前适配器并计算最终结果</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @return <span class="en-US">Calculate result data byte array</span>
	 * <span class="zh-CN">计算的二进制字节数组结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	@Nonnull
	public final byte[] finish(final byte[] dataBytes) throws CryptoException {
		return this.finish(dataBytes, 0, dataBytes.length);
	}

	/**
	 * <h3 class="en-US">Append given byte buffer data to the current adapter and calculate the final result</h3>
	 * <h3 class="zh-CN">追加给定的二进制缓冲器中的数据到当前适配器并计算最终结果</h3>
	 *
	 * @param inBuffer <span class="en-US">byte buffer instance</span>
	 *                 <span class="zh-CN">二进制缓冲器实例对象</span>
	 * @return <span class="en-US">Calculate result data byte array</span>
	 * <span class="zh-CN">计算的二进制字节数组结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	@Nonnull
	public final byte[] finish(final ByteBuffer inBuffer) throws CryptoException {
		return (inBuffer == null) ? this.finish() : this.finish(inBuffer.array());
	}

	public int macLength() {
		return Globals.INITIALIZE_INT_VALUE;
	}

	/**
	 * <h3 class="en-US">Append parts of the given binary data array to the current adapter</h3>
	 * <h3 class="zh-CN">追加给定的二进制字节数组到当前适配器</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @param position  <span class="en-US">Data begin position</span>
	 *                  <span class="zh-CN">数据起始坐标</span>
	 * @param length    <span class="en-US">Length of data append</span>
	 *                  <span class="zh-CN">追加的数据长度</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public abstract void append(final byte[] dataBytes, final int position, final int length) throws CryptoException;

	/**
	 * <h3 class="en-US">Append parts of the given binary data array to the current adapter and calculate the final result</h3>
	 * <h3 class="zh-CN">追加给定的二进制字节数组到当前适配器并计算最终结果</h3>
	 *
	 * @param dataBytes <span class="en-US">binary data array</span>
	 *                  <span class="zh-CN">二进制字节数组</span>
	 * @param position  <span class="en-US">Data begin position</span>
	 *                  <span class="zh-CN">数据起始坐标</span>
	 * @param length    <span class="en-US">Length of data append</span>
	 *                  <span class="zh-CN">追加的数据长度</span>
	 * @return <span class="en-US">Calculate result data byte array</span>
	 * <span class="zh-CN">计算的二进制字节数组结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	@Nonnull
	public abstract byte[] finish(final byte[] dataBytes, final int position, final int length) throws CryptoException;

	/**
	 * <h3 class="en-US">Verify given signature data bytes is valid</h3>
	 * <h3 class="zh-CN">验证给定的签名二进制数据是合法的</h3>
	 *
	 * @param signature <span class="en-US">signature data bytes</span>
	 *                  <span class="zh-CN">签名二进制数据</span>
	 * @return <span class="en-US">Verify result</span>
	 * <span class="zh-CN">验证结果</span>
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public abstract boolean verify(final byte[] signature) throws CryptoException;

	/**
	 * <h3 class="en-US">Reset current adapter</h3>
	 * <h3 class="zh-CN">重置当前适配器</h3>
	 *
	 * @throws CryptoException <span class="en-US">If an error occurs when process data</span>
	 *                         <span class="zh-CN">当处理数据时出现异常</span>
	 */
	public abstract void reset() throws CryptoException;
}
