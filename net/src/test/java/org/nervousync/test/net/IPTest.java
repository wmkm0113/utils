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

package org.nervousync.test.net;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.nervousync.test.BaseTest;
import org.nervousync.utils.net.IPUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class IPTest extends BaseTest {

	@Test
	@Order(0)
	public void netmask() {
		//  IPv4
		assertEquals(8, IPUtils.netmaskToCIDR("255.0.0.0"));
		assertEquals(16, IPUtils.netmaskToCIDR("255.255.0.0"));
		assertEquals(20, IPUtils.netmaskToCIDR("255.255.240.0"));
		assertEquals(21, IPUtils.netmaskToCIDR("255.255.248.0"));
		assertEquals(22, IPUtils.netmaskToCIDR("255.255.252.0"));
		assertEquals(23, IPUtils.netmaskToCIDR("255.255.254.0"));
		assertEquals(24, IPUtils.netmaskToCIDR("255.255.255.0"));
		assertEquals(25, IPUtils.netmaskToCIDR("255.255.255.128"));
		assertEquals(26, IPUtils.netmaskToCIDR("255.255.255.192"));
		assertEquals(27, IPUtils.netmaskToCIDR("255.255.255.224"));
		assertEquals(28, IPUtils.netmaskToCIDR("255.255.255.240"));
		assertEquals(29, IPUtils.netmaskToCIDR("255.255.255.248"));
		assertEquals(30, IPUtils.netmaskToCIDR("255.255.255.252"));
		assertEquals(31, IPUtils.netmaskToCIDR("255.255.255.254"));
		assertEquals(32, IPUtils.netmaskToCIDR("255.255.255.255"));
		//  IPv6
		assertEquals(32, IPUtils.netmaskToCIDR("ffff:ffff::"));
		assertEquals(48, IPUtils.netmaskToCIDR("ffff:ffff:ffff::"));
		assertEquals(56, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ff00::"));
		assertEquals(60, IPUtils.netmaskToCIDR("ffff:ffff:ffff:fff0::"));
		assertEquals(64, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ffff::"));
		assertEquals(112, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ffff:ffff:ffff:ffff:0000"));
		assertEquals(126, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ffff:ffff:ffff:ffff:fffc"));
		assertEquals(127, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ffff:ffff:ffff:ffff:fffe"));
		assertEquals(128, IPUtils.netmaskToCIDR("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff"));
	}

	@Test
	@Order(10)
	public void cidr() {
		//  IPv4
		assertEquals("255.0.0.0", IPUtils.CIDRToNetmask(8));
		assertEquals("255.255.0.0", IPUtils.CIDRToNetmask(16));
		assertEquals("255.255.240.0", IPUtils.CIDRToNetmask(20));
		assertEquals("255.255.248.0", IPUtils.CIDRToNetmask(21));
		assertEquals("255.255.252.0", IPUtils.CIDRToNetmask(22));
		assertEquals("255.255.254.0", IPUtils.CIDRToNetmask(23));
		assertEquals("255.255.255.0", IPUtils.CIDRToNetmask(24));
		assertEquals("255.255.255.128", IPUtils.CIDRToNetmask(25));
		assertEquals("255.255.255.192", IPUtils.CIDRToNetmask(26));
		assertEquals("255.255.255.224", IPUtils.CIDRToNetmask(27));
		assertEquals("255.255.255.240", IPUtils.CIDRToNetmask(28));
		assertEquals("255.255.255.248", IPUtils.CIDRToNetmask(29));
		assertEquals("255.255.255.252", IPUtils.CIDRToNetmask(30));
		assertEquals("255.255.255.254", IPUtils.CIDRToNetmask(31));
		assertEquals("255.255.255.255", IPUtils.CIDRToNetmask(32));
		//  IPv4
		assertEquals("ffff:ffff:ffff::", IPUtils.CIDRToNetmask(48));
		assertEquals("ffff:ffff:ffff:ff00::", IPUtils.CIDRToNetmask(56));
		assertEquals("ffff:ffff:ffff:fff0::", IPUtils.CIDRToNetmask(60));
		assertEquals("ffff:ffff:ffff:ffff::", IPUtils.CIDRToNetmask(64));
		assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff::", IPUtils.CIDRToNetmask(112));
		assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff:fffc", IPUtils.CIDRToNetmask(126));
		assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff:fffe", IPUtils.CIDRToNetmask(127));
		assertEquals("ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff", IPUtils.CIDRToNetmask(128));
	}
}
