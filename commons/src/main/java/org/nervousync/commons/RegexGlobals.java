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
package org.nervousync.commons;

/**
 * <h2 class="en-US">Regular expression library</h2>
 * <h2 class="zh-CN">正则表达式库</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Dec 8, 2021 17:23:06 $
 */
public final class RegexGlobals {
	/**
	 * <span class="en-US">Regular expression to match email address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配电子邮件地址</span>
	 */
	public static final String EMAIL_ADDRESS =
			"[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+)*@(?:[a-zA-Z0-9](?:[a-zA-Z0-9-]*" +
					"[a-zA-Z0-9])?\\.)+(?:[a-zA-Z]{2}|asia|com|org|net|gov|mil|biz|info|mobi|name|aero|jobs|museum|travel)\\b";

	/**
	 * <span class="en-US">Regular expression to match Base64 encoded strings.</span>
	 * <span class="zh-CN">正则表达式，用于匹配Base64编码字符串</span>
	 */
	public static final String BASE64 = "^([A-Za-z0-9\\+\\/]{4})*([A-Za-z0-9\\+\\/]{4}|[A-Za-z0-9\\+\\/]{3}=|[A-Za-z0-9\\+\\/]{2}==)$";
	/**
	 * <span class="en-US">Regular expression to match UUID string.</span>
	 * <span class="zh-CN">正则表达式，用于匹配UUID字符串</span>
	 */
	public static final String UUID = "^([0-9a-f]{8}((-[0-9a-f]{4}){3})-[0-9a-f]{12})|([0-9a-f]{32})\\b";
	/**
	 * <span class="en-US">Regular expression to match hex string of MD5 value.</span>
	 * <span class="zh-CN">正则表达式，用于匹配MD5值的十六进制字符串</span>
	 */
	public static final String MD5_VALUE = "^[0-9a-f]{32}\\b";
	/**
	 * <span class="en-US">Regular expression to match XML string.</span>
	 * <span class="zh-CN">正则表达式，用于匹配XML字符串</span>
	 */
	public static final String XML = "<[a-zA-Z0-9]+[^>]*>(?:.|[\\r\\n])*?<\\/[a-zA-Z0-9]+>";
	/**
	 * <span class="en-US">Regular expression to match Luhn mod 10.</span>
	 * <span class="zh-CN">正则表达式，用于匹配Luhn模10字符串</span>
	 */
	public static final String LUHN = "^[\\d]+$";
	/**
	 * <span class="en-US">Regular expression to match China ID number.</span>
	 * <span class="zh-CN">正则表达式，用于匹配中国身份证号</span>
	 */
	public static final String CHN_ID_Card = "^[1-9](\\d{17}|(\\d{16}X))$";
	/**
	 * <span class="en-US">Regular expression to match China Social Credit Code.</span>
	 * <span class="zh-CN">正则表达式，用于匹配中国统一社会信用代码</span>
	 */
	public static final String CHN_Social_Credit = "^([1-9]|A|N|Y)[\\dA-Z]{17}$";
	/**
	 * <span class="en-US">Regular expression to match IPv4 address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配IPv4地址字符串</span>
	 */
	public static final String IPV4_REGEX = "^(?:(?:25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9]?[0-9])\\.){3}(?:25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9]?[0-9])$";
	/**
	 * <span class="en-US">Regular expression to match IPv6 address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配IPv6地址字符串</span>
	 */
	public static final String IPV6_REGEX = "(?ix)(?<![:.\\w])(?:[A-F0-9]{1,4}:){6}(?:[A-F0-9]{1,4}:[A-F0-9]{1,4}|(?:(?:25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9]?[0-9])\\.){3}(?:25[0-5]|2[0-4][0-9]|1[0-9][0-9]|[1-9]?[0-9]))(?![:.\\w])";
	/**
	 * <span class="en-US">Regular expression to match IPv6 compress address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配IPv6压缩地址字符串</span>
	 */
	public static final String IPV6_COMPRESS_REGEX = "(?ix)(?<![:.\\w])(?:(?:[A-F0-9]{1,4}:){7}[A-F0-9]{1,4}|(?=(?:[A-F0-9]{0,4}:){0,7}[A-F0-9]{0,4}$)(([A-F0-9]{1,4}:){1,7}|:)((:[A-F0-9]{1,4}){1,7}|:)|(?:[A-F0-9]{1,4}:){7}:|:(:[A-F0-9]{1,4}){7})(?![:.\\w])";
	/**
	 * <span class="en-US">Regular expression to match full IPv6 netmask address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配完整 IPv6 子网掩码字符串</span>
	 */
	public static final String IPV6_NETMASK_REGEX = "^(?i)(?:(ffff:){7}(ffff|fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})|(ffff:){6}(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4}):0{1,4}|(ffff:){5}(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){2}|(ffff:){4}(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){3}|(ffff:){3}(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){4}|(ffff:){2}(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){5}|(ffff:)(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){6}|(fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000|0{1,4})(:0{1,4}){7})$";
	/**
	 * <span class="en-US">Regular expression to match compress IPv6 netmask address.</span>
	 * <span class="zh-CN">正则表达式，用于匹配压缩 IPv6 子网掩码字符串</span>
	 */
	public static final String IPV6_COMPRESS_NETMASK_REGEX = "^(?i)(?:::|(?:ffff:){1,7}:|(?:ffff:){0,6}(?:fffe|fffc|fff8|fff0|ffe0|ffc0|ff80|ff00|fe00|fc00|f800|f000|e000|c000|8000)::)$";
	/**
	 * <span class="en-US">Regular expression to match phone number.</span>
	 * <span class="zh-CN">正则表达式，用于匹配电话号码字符串</span>
	 */
	public static final String PHONE_NUMBER = "^(00|\\+){0,1}(\\d){1,}$";
	/**
	 * <span class="en-US">Regular expression to match US social security number (SSN).</span>
	 * <span class="zh-CN">正则表达式，用于匹配美国社会安全号</span>
	 */
	public static final String US_Social_Security_Number = "^(?!000|666)[0-8][0-9]{2}-(?!00)[0-9]{2}-(?!0000)[0-9]{4}$";
	/**
	 * <span class="en-US">Regular expression to match US individual taxpayer identification number (ITIN).</span>
	 * <span class="zh-CN">正则表达式，用于匹配美国个人报税识别码</span>
	 */
	public static final String US_Individual_Taxpayer_Identification_Number = "^(9\\d{2})([*\\-]?)(5\\d|6[0-5]|7\\d|8[0-8]|9[0-2,4-9])([*\\-]?)(\\d{4})$";
	/**
	 * <span class="en-US">Regular expression to match US employer identification number (EIN).</span>
	 * <span class="zh-CN">正则表达式，用于匹配美国雇主身份识别码</span>
	 */
	public static final String US_Employer_Identification_Number = "^([0][1-6]|1[0-6]|(?!70)[27][0-7]|(?!31)[35][0-9]|[468][0-8]|9[0-589])?\\d{7}$";
}
