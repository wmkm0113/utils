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

package org.nervousync.test;

import org.junit.jupiter.api.Test;
import org.nervousync.archive.exceptions.ArchiveException;
import org.nervousync.beans.converter.impl.EnhanceBeanConverterImpl;
import org.nervousync.commons.i18n.InternationalizationGlobals;
import org.nervousync.exceptions.builder.BuilderException;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.MessageProvider;
import org.nervousync.i18n.impl.DefaultMessageProviderImpl;
import org.nervousync.i18n.impl.EnhanceMessageProviderImpl;
import org.nervousync.utils.i18n.MultilingualUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BundleAccessTest {
	private static final boolean SHADED = Boolean.getBoolean("utils.shaded");

	@Test
	void classBoundLookupsUseBothDirections() throws IOException {
		ClassLoader loader = getClass().getClassLoader();
		for (String file : List.of("META-INF/i18n.xml", "META-INF/i18n/Resources.json")) {
			int count = Collections.list(loader.getResources(file)).size();
			assertTrue(SHADED ? count == 1 : count > 1, file + " count " + count);
		}
		assertEquals(SHADED, BuilderException.class.getProtectionDomain().getCodeSource().getLocation()
				.equals(ArchiveException.class.getProtectionDomain().getCodeSource().getLocation()));
		MessageAgent builder = MultilingualUtils.newAgent(BuilderException.class);
		MessageAgent archive = MultilingualUtils.newAgent(ArchiveException.class);
		assertEquals("归档条目路径不能为空。", builder.errorMessage(0x0000001A0101L, "zh-CN"));
		assertEquals("密码错误", archive.errorMessage(0x0000001B000DL, "zh-CN"));
		assertEquals("错误堆栈信息：", archive.findMessage("Stack_Message_Error", "zh-CN"));
		MessageAgent beans = MultilingualUtils.newAgent(EnhanceBeanConverterImpl.class);
		String key = "Convert_List_Error";
		assertEquals("转换字符串为实例对象列表时出现错误", beans.findMessage(key, "zh-CN"));
		assertEquals("转换实例对象为字符串时出现错误", beans.findMessage("Convert_String_Error", "zh-CN"));
	}

	@Test
	void everyPublishedKeyAndCodeResolvesInBothProviders() throws IOException {
		Path cwd = Path.of("").toAbsolutePath();
		Path root = Files.isDirectory(cwd.resolve("commons")) ? cwd : cwd.getParent();
		List<MessageProvider> providers = List.of(new DefaultMessageProviderImpl(), new EnhanceMessageProviderImpl());
		try (Stream<Path> modules = Files.list(root)) {
			for (Path module : (Iterable<Path>) modules::iterator) {
				Path folder = module.resolve("src/main/resources/META-INF");
				if (!Files.isRegularFile(folder.resolve("Resources.xml"))) {
					continue;
				}
				Properties metadata = load(folder.resolve("i18n.xml"));
				assertEquals("org.nervousync", metadata.getProperty("groupId"));
				assertEquals("utils-" + module.getFileName(), metadata.getProperty("bundle"));
				assertEquals(Set.of("en-US", "zh-CN"), Set.of(metadata.getProperty("languages").split(",")));
				try (var input = Files.newInputStream(folder.resolve("i18n/Resources.json"))) {
					var json = InternationalizationGlobals.readResource(input);
					assertEquals(metadata.getProperty("groupId"), json.getGroupId());
					assertEquals(metadata.getProperty("bundle"), json.getBundle());
					assertEquals(Map.of("en", "en-US", "zh", "zh-CN"), json.getAliasLocale());
				}
				String bundle = SHADED ? "utils" : metadata.getProperty("bundle");
				Path errors = folder.resolve("ErrorCode.xml");
				Properties codes = Files.isRegularFile(errors) ? load(errors) : new Properties();
				for (String locale : List.of("en-US", "zh-CN")) {
					Properties messages = load(folder.resolve("Resources-" + locale + ".xml"));
					for (MessageProvider provider : providers) {
						MessageAgent local = provider.newAgent("org.nervousync", bundle);
						MessageAgent other = provider.newAgent(module.endsWith("commons")
								? ArchiveException.class : BuilderException.class);
						for (String key : messages.stringPropertyNames()) {
							assertEquals(messages.getProperty(key), local.findMessage(key, locale, new Object[0]), key);
							if (module.endsWith("commons")) {
								assertEquals(messages.getProperty(key), other.findMessage(key, locale, new Object[0]), key);
							}
						}
						for (String code : codes.stringPropertyNames()) {
							String expected = messages.getProperty(codes.getProperty(code));
							assertNotNull(expected, code);
							assertEquals(expected, local.errorMessage(Long.decode(code), locale, new Object[0]), code);
							assertEquals(expected, other.errorMessage(Long.decode(code), locale, new Object[0]), code);
						}
					}
				}
			}
		}
	}

	private static Properties load(Path path) throws IOException {
		Properties properties = new Properties();
		try (var input = Files.newInputStream(path)) {
			properties.loadFromXML(input);
		}
		return properties;
	}
}
