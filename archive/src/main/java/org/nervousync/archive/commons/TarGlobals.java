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

package org.nervousync.archive.commons;

/**
 * <h2 class="en-US">Tar globals constant define</h2>
 * <h2 class="zh-CN">Tar 全局常量定义</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 26, 2026 09:37:28 $
 */
public final class TarGlobals {

	/**
	 * <span class="en-US">Header block size</span>
	 * <span class="zh-CN">数据块大小</span>
	 */
	public static final int LENGTH = 512;
	/**
	 * <span class="en-US">Maximum Pax body</span>
	 * <span class="zh-CN">PAX最大长度</span>
	 */
	public static final int MAX_PAX_BODY = 1024 * 1024;

	/**
	 * <span class="en-US">Unix directory type code</span>
	 * <span class="zh-CN">Unix 目录类型</span>
	 */
	public static final int UNIX_TYPE_DIRECTORY = 0x4000;
	/**
	 * <span class="en-US">Unix regular file type code</span>
	 * <span class="zh-CN">Unix 文件类型</span>
	 */
	public static final int UNIX_TYPE_REGULAR_FILE = 0x8000;
	/**
	 * <span class="en-US">Unix symbolic link type code</span>
	 * <span class="zh-CN">Unix 软连接类型</span>
	 */
	public static final int UNIX_TYPE_SYMBOLIC_LINK = 0xA000;
	/**
	 * <span class="en-US">Unix type bit mask</span>
	 * <span class="zh-CN">Unix 类型掩码</span>
	 */
	public static final int UNIX_TYPE_BIT_MASK = 0xF000;

	/**
	 * <span class="en-US">Unix default mode 0644</span>
	 * <span class="zh-CN">Unix 默认权限 0644</span>
	 */
	public static final int UNIX_MODE_0644 = 0x1A4;
	/**
	 * <span class="en-US">Unix default mode 0755</span>
	 * <span class="zh-CN">Unix 默认权限 0755</span>
	 */
	public static final int UNIX_MODE_0755 = 0x1ED;
	/**
	 * <span class="en-US">Unix default mode 0777</span>
	 * <span class="zh-CN">Unix 默认权限 0777</span>
	 */
	public static final int UNIX_MODE_0777 = 0x1FF;
	/**
	 * <span class="en-US">Unix mode bit mask</span>
	 * <span class="zh-CN">Unix 权限掩码</span>
	 */
	public static final int UNIX_MODE_BIT_MASK = 0x0FFF;

	/**
	 * <span class="en-US">Width in bytes of the link target field.</span>
	 * <span class="zh-CN">链接目标字段的字节宽度。</span>
	 */
	public static final int LINK_NAME_BYTES = 100;
	/**
	 * <span class="en-US">Width in bytes of the member name field.</span>
	 * <span class="zh-CN">条目名称字段的字节宽度。</span>
	 */
	public static final int NAME_BYTES = 100;
	/**
	 * <span class="en-US">Width in bytes of the USTAR path prefix field.</span>
	 * <span class="zh-CN">USTAR 路径前缀字段的字节宽度。</span>
	 */
	public static final int PREFIX_BYTES = 155;
	/**
	 * <span class="en-US">Byte offset of the USTAR path prefix field.</span>
	 * <span class="zh-CN">USTAR 路径前缀字段的字节偏移。</span>
	 */
	public static final int PREFIX_OFFSET = 345;
	/**
	 * <span class="en-US">Byte offset of the header checksum field.</span>
	 * <span class="zh-CN">头校验和字段的字节偏移。</span>
	 */
	public static final int CHECKSUM_OFFSET = 148;
	/**
	 * <span class="en-US">Largest unsigned value representable by eleven octal digits.</span>
	 * <span class="zh-CN">十一位八进制数可表示的最大无符号值。</span>
	 */
	public static final long MAX_OCT_11 = (1L << 33) - 1;

}
