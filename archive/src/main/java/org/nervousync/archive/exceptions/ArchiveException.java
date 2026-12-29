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

package org.nervousync.archive.exceptions;

import jakarta.annotation.Nonnull;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.ObjectUtils;
import org.nervousync.utils.i18n.MultilingualUtils;

import java.io.IOException;

/**
 * <h2 class="en-US">Archive Exception</h2>
 * <h2 class="zh-CN">归档异常</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Apr 25, 2017 18:30:42 $
 */
public class ArchiveException extends IOException {

	/**
	 * <span class="en-US">Serial version UID</span>
	 * <span class="zh-CN">序列化UID</span>
	 */
	private static final long serialVersionUID = -599205832694468991L;

	/**
	 * <span class="en-US">Error identified code</span>
	 * <span class="zh-CN">错误识别代码</span>
	 */
	private final long errorCode;
	/**
	 * <span class="en-US">Details message of error</span>
	 * <span class="zh-CN">错误详细信息</span>
	 */
	private final String detailMessage;

	/**
	 * <h3 class="en-US">Constructor method for ArchiveException</h3>
	 * <span class="en-US">Create a new ArchiveException with the specified message.</span>
	 * <h3 class="zh-CN">ArchiveException 构造方法</h3>
	 * <span class="zh-CN">使用特定的信息创建 ArchiveException 实例对象。</span>
	 *
	 * @param errorCode   <span class="en-US">Error identified code</span>
	 *                    <span class="zh-CN">错误识别代码</span>
	 * @param collections <span class="en-US">given parameters of information formatter</span>
	 *                    <span class="zh-CN">用于资源信息格式化的参数</span>
	 */
	public ArchiveException(final long errorCode, final Object... collections) {
		super(Globals.DEFAULT_VALUE_STRING);
		this.errorCode = errorCode;
		this.detailMessage = MultilingualUtils.newAgent(this.getClass()).errorMessage(errorCode, collections);
	}

	/**
	 * <h3 class="en-US">Constructor method for ArchiveException</h3>
	 * <span class="en-US">Create a new ArchiveException with the specified message.</span>
	 * <h3 class="zh-CN">ArchiveException 构造方法</h3>
	 * <span class="zh-CN">使用特定的信息创建 ArchiveException 实例对象。</span>
	 *
	 * @param errorCode   <span class="en-US">Error identified code</span>
	 *                    <span class="zh-CN">错误识别代码</span>
	 * @param cause       <span class="en-US">The root cause</span>
	 *                    <span class="zh-CN">异常信息对象实例</span>
	 * @param collections <span class="en-US">given parameters of information formatter</span>
	 *                    <span class="zh-CN">用于资源信息格式化的参数</span>
	 */
	public ArchiveException(final long errorCode, final Throwable cause, final Object... collections) {
		super(Globals.DEFAULT_VALUE_STRING, cause);
		this.errorCode = errorCode;
		this.detailMessage = MultilingualUtils.newAgent(this.getClass()).errorMessage(errorCode, collections);
	}

	/**
	 * <h3 class="en-US">Getter method for error identified code</h3>
	 * <h3 class="zh-CN">错误识别代码的Getter方法</h3>
	 *
	 * @return <span class="en-US">Error identified code</span>
	 * <span class="zh-CN">错误识别代码</span>
	 */
	public long getErrorCode() {
		return this.errorCode;
	}

	@Override
	public final String getMessage() {
		return detailMessage;
	}

	@Override
	public final boolean equals(final Object other) {
		if (other == null) {
			return Boolean.FALSE;
		}
		if (this == other) {
			return Boolean.TRUE;
		}
		if (ObjectUtils.nullSafeEquals(other.getClass(), this.getClass())) {
			ArchiveException otherBe = (ArchiveException) other;
			return (this.errorCode == otherBe.getErrorCode()
					&& ObjectUtils.nullSafeEquals(this.getMessage(), otherBe.getMessage())
					&& ObjectUtils.nullSafeEquals(this.getCause(), otherBe.getCause()));
		}
		return Boolean.FALSE;
	}

	@Override
	public final int hashCode() {
		return this.getMessage().hashCode();
	}

	/**
	 * <span class="en-US">Attach an operation code to an I/O failure without replacing an existing archive code.</span>
	 * <span class="zh-CN">为输入输出故障附加操作错误码，保留已有归档异常及其错误码。</span>
	 *
	 * @param errorCode <span class="en-US">Error identified code</span>
	 *                  <span class="zh-CN">错误识别代码</span>
	 * @param cause     <span class="en-US">The root cause</span>
	 *                  <span class="zh-CN">异常信息对象实例</span>
	 * @return <span class="en-US">Archive Exception instance object</span>
	 * <span class="zh-CN">归档异常实例对象</span>
	 */
	@Nonnull
	public static ArchiveException wrap(final long errorCode, final Throwable cause) {
		if (cause instanceof ArchiveException) {
			return (ArchiveException) cause;
		}
		ArchiveException exception = new ArchiveException(errorCode, cause);
		for (Throwable suppressed : cause.getSuppressed()) {
			exception.addSuppressed(suppressed);
		}
		return exception;
	}

	/**
	 * <span class="en-US">Translate a checked failure after cleanup and rethrow unchecked failures unchanged.</span>
	 * <span class="zh-CN">清理后转换受检异常，保留原有运行时异常和错误。</span>
	 *
	 * @param errorCode <span class="en-US">Error identified code</span>
	 *                  <span class="zh-CN">错误识别代码</span>
	 * @param cause     <span class="en-US">The root cause</span>
	 *                  <span class="zh-CN">异常信息对象实例</span>
	 * @return <span class="en-US">Archive Exception instance object</span>
	 * <span class="zh-CN">归档异常实例对象</span>
	 */
	@Nonnull
	public static IOException propagate(final long errorCode, final Throwable cause) {
		if (cause instanceof RuntimeException) {
			throw (RuntimeException) cause;
		}
		if (cause instanceof Error) {
			throw (Error) cause;
		}
		// EOF, cancellation and codec-specific signals are part of the stream contract.
		if (cause instanceof IOException && cause.getClass() != IOException.class) {
			return (IOException) cause;
		}
		return wrap(errorCode, cause);
	}
}
