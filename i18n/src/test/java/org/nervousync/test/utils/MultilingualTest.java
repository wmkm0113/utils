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

package org.nervousync.test.utils;

import org.junit.jupiter.api.Test;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.MessageProvider;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;
import org.nervousync.i18n.impl.EnhanceMessageProviderImpl;
import org.nervousync.utils.i18n.MultilingualUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultilingualTest {
	@Test
	void moduleCanReadCommonMessagesInBothLanguages() {
		for (MessageAgent agent : List.of(MultilingualUtils.newAgent(getClass()),
				new DefaultMessageProviderImpl().newAgent(getClass()), new EnhanceMessageProviderImpl().newAgent(getClass()))) {
			assertEquals("Unknown location type: UNKNOWN",
					agent.findMessage("Not_Support_Type_Location_Error", "en-US", "UNKNOWN"));
			assertEquals("未知的坐标类型：UNKNOWN",
					agent.findMessage("Not_Support_Type_Location_Error", "zh-CN", "UNKNOWN"));
			assertEquals("数组下标越界。数组长度：10，起始下标：8，数据长度: 3",
					agent.findMessage("Out_Of_Index_Raw_Error", "zh-CN", 10, 8, 3));
			assertEquals("Array index out of bound. Array length: 10, position: 8, data length: 3",
					agent.findMessage("Out_Of_Index_Raw_Error", "en-US", 10, 8, 3));
		}
	}

	@Test
	void missingOrUnrelatedBundlesDoNotInheritModuleResources() {
		for (MessageProvider provider : List.of(new DefaultMessageProviderImpl(), new EnhanceMessageProviderImpl())) {
			for (MessageAgent agent : List.of(provider.newAgent("org.nervousync", "utils-missing"),
					provider.newAgent("another.group", "utils-i18n"))) {
				assertTrue(agent.findMessage("Stack_Message_Error", "zh-CN").startsWith("Stack_Message_Error"));
				assertTrue(agent.errorMessage(0x0000001A0001L).contains("0x0000001A0001"));
			}
		}
	}
}
