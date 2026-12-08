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

package org.nervousync.archive.core;

/**
 * <h2 class="en-US">Archive file commit listener interface</h2>
 * <h2 class="zh-CN">归档文件提交监听接口</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
@FunctionalInterface
public interface CommitListener {

	/**
	 * <h3 class="en-US">Called before the member body and after each copied chunk.</h3>
	 * <h3 class="zh-CN">在条目正文开始前和每一块复制完成后调用。</h3>
	 *
	 * @param entryPath         <span class="en-US">published member name</span>
	 *                          <span class="zh-CN"></span>
	 * @param storedBytesCopied <span class="en-US">stored payload bytes copied for this member, before whole-archive compression</span>
	 *                          <span class="zh-CN"></span>
	 * @return <span class="en-US"><code>true</code> to continue, <code>false</code> to cancel before publication</span>
	 * <span class="zh-CN"></span>
	 */
	boolean onProgress(final String entryPath, long storedBytesCopied);
}
