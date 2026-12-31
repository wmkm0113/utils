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

package org.nervousync.shade.resource;

import org.apache.maven.plugins.shade.relocation.Relocator;
import org.apache.maven.plugins.shade.resource.ReproducibleResourceTransformer;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.DateTimeUtils;
import org.nervousync.utils.commons.FileUtils;
import org.nervousync.utils.commons.StringUtils;
import org.nervousync.utils.i18n.LocaleUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

/**
 * <h2 class="en-US">An implementation of a properties file transfer mechanism for merging XML-formatted files.</h2>
 * <h2 class="zh-CN">用于合并 XML 格式的 Properties 文件传送器实现</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Oct 21, 2023 09:05:28 $
 */
public final class I18nPropertiesTransformer implements ReproducibleResourceTransformer {

	private static final String MULTI_RESOURCES_PREFIX = "META-INF/Resources-";
	private static final List<String> PREFIXES = Arrays.asList(
			"META-INF/ErrorCode", "META-INF/Resources"
	);

	/**
	 * <span class="en-US">Organization identification code</span>
	 * <span class="zh-CN">组织识别代码</span>
	 */
	private String groupId = Globals.DEFAULT_VALUE_STRING;
	/**
	 * <span class="en-US">Project identification code</span>
	 * <span class="zh-CN">项目识别代码</span>
	 */
	private String bundle = Globals.DEFAULT_VALUE_STRING;

	/**
	 * <span class="en-US">List of file paths that need to be processed</span>
	 * <span class="zh-CN">需要处理的文件地址列表</span>
	 */
	private final List<String> languages = new ArrayList<>();
	/**
	 * <span class="en-US">Processed resource file mapping table</span>
	 * <span class="zh-CN">处理的资源文件映射表</span>
	 */
	private final Map<String, Properties> propertiesMap = new HashMap<>();

	@Override
	public void processResource(final String resource, final InputStream is,
	                            final List<Relocator> relocators, final long time) throws IOException {
		if (this.canTransformResource(resource)) {
			Properties properties = new Properties();
			if (StringUtils.endsWithIgnoreCase(resource, ".properties")) {
				properties.load(new InputStreamReader(is, StandardCharsets.UTF_8));
			} else if (StringUtils.endsWithIgnoreCase(resource, ".xml")) {
				properties.loadFromXML(is);
			} else {
				throw new IllegalArgumentException("Unknown file extension: " + resource);
			}
			this.propertiesMap.computeIfAbsent(resource, k -> new Properties()).putAll(properties);
			if (StringUtils.startsWithIgnoreCase(resource, MULTI_RESOURCES_PREFIX)) {
				String languageCode = resource.substring(MULTI_RESOURCES_PREFIX.length(), resource.lastIndexOf('.'));
				if (!this.languages.contains(languageCode)) {
					this.languages.add(languageCode);
				}
			}
		}
	}

	@Override
	public boolean canTransformResource(final String resource) {
		if (StringUtils.isEmpty(resource)) {
			return false;
		}
		return PREFIXES.stream().anyMatch(prefix -> StringUtils.startsWithIgnoreCase(resource, prefix));
	}

	@Override
	@Deprecated
	public void processResource(final String resource, final InputStream inputStream,
	                            final List<Relocator> relocatorList) throws IOException {
		this.processResource(resource, inputStream, relocatorList, 0L);
	}

	@Override
	public boolean hasTransformedResource() {
		return !this.propertiesMap.isEmpty();
	}

	@Override
	public void modifyOutputStream(final JarOutputStream jarOutputStream) throws IOException {
		if (StringUtils.isEmpty(this.groupId) || StringUtils.isEmpty(this.bundle)) {
			throw new IllegalArgumentException("Both groupId and bundle are required");
		}
		long currentTime = DateTimeUtils.currentTimeMillis() / 1000 * 1000;
		for (Map.Entry<String, Properties> entry : this.propertiesMap.entrySet()) {
			JarEntry jarEntry = new JarEntry(entry.getKey());
			jarEntry.setTime(currentTime);
			jarOutputStream.putNextEntry(jarEntry);
			if (StringUtils.endsWithIgnoreCase(entry.getKey(), ".properties")) {
				entry.getValue().store(new OutputStreamWriter(jarOutputStream, StandardCharsets.UTF_8), null);
			} else {
				entry.getValue().storeToXML(jarOutputStream, null, Globals.DEFAULT_ENCODING);
			}
			jarOutputStream.write(FileUtils.CRLF.getBytes(Globals.DEFAULT_ENCODING));
			jarOutputStream.flush();
		}
		StringBuilder languages = new StringBuilder();
		for (String language : this.languages) {
			languages.append(",").append(LocaleUtils.languageCode(LocaleUtils.parseLocale(language)));
		}
		Properties properties = new Properties();
		properties.put("groupId", this.groupId);
		properties.put("bundle", this.bundle);
		if (languages.length() > 0) {
			properties.put("languages", languages.substring(1));
		}
		JarEntry jarEntry = new JarEntry("META-INF/i18n.xml");
		jarEntry.setTime(currentTime);
		jarOutputStream.putNextEntry(jarEntry);
		properties.storeToXML(jarOutputStream, null, Globals.DEFAULT_ENCODING);
		jarOutputStream.write(FileUtils.CRLF.getBytes(Globals.DEFAULT_ENCODING));
		jarOutputStream.flush();
	}

	/**
	 * <h3 class="en-US">Setter method for the organization identification code</h3>
	 * <h3 class="zh-CN">组织识别代码的 Setter 方法</h3>
	 *
	 * @param groupId <span class="en-US">Organization identification code</span>
	 *                <span class="zh-CN">组织识别代码</span>
	 */
	public void setGroupId(final String groupId) {
		this.groupId = groupId;
	}

	/**
	 * <h3 class="en-US">Setter method for the project identification code</h3>
	 * <h3 class="zh-CN">项目识别代码的 Setter 方法</h3>
	 *
	 * @param bundle <span class="en-US">Project identification code</span>
	 *               <span class="zh-CN">项目识别代码</span>
	 */
	public void setBundle(final String bundle) {
		this.bundle = bundle;
	}
}
