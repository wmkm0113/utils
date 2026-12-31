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

package org.nervousync.i18n.impl;

import jakarta.annotation.Nonnull;
import org.nervousync.annotations.provider.Provider;
import org.nervousync.commons.Globals;
import org.nervousync.i18n.MessageAgent;
import org.nervousync.i18n.MessageProvider;
import org.nervousync.utils.i18n.MultilingualUtils;
import org.nervousync.utils.logger.LoggerUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.net.JarURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.text.MessageFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * <h2 class="en-US">Default internationalization provider implement class</h2>
 * <h2 class="zh-CN">默认的国际化适配器实现类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Jul 19, 2023 16:39:41 $
 */
@Provider(name = "defaultI18NProvider", titleKey = "default.i18n.provider.title", descriptionKey = "default.i18n.provider.description")
public final class DefaultMessageProviderImpl implements MessageProvider {

	/**
	 * <span class="en-US">Logger instance</span>
	 * <span class="zh-CN">日志实例</span>
	 */
	private final static Logger LOGGER = LoggerFactory.getLogger(DefaultMessageProviderImpl.class);

	/**
	 * <span class="en-US">Cached resource formatter map</span>
	 * <span class="zh-CN">缓存的资源信息格式化器实例映射表</span>
	 */
	private static final Map<List<String>, MessageFormat> CACHED_FORMATTERS = new ConcurrentHashMap<>();

	/**
	 * <span class="en-US">Jar file to bundle identify information map</span>
	 * <span class="zh-CN">JAR 文件和资源唯一识别代码映射表</span>
	 */
	private static final Map<String, String> JAR_BUNDLE_MAP = new ConcurrentHashMap<>();
	/**
	 * <span class="en-US">Registered error code to message mapping table</span>
	 * <span class="zh-CN">已注册的错误代码和错误信息映射表</span>
	 */
	private static final Map<String, Map<Long, String>> REGISTERED_ERROR_CODE_MAP = new HashMap<>();
	/**
	 * <span class="en-US">Registered message mapping table</span>
	 * <span class="zh-CN">已注册的信息映射表</span>
	 */
	private static final Map<String, Map<String, String>> REGISTERED_MESSAGE_MAP = new HashMap<>();
	/**
	 * <span class="en-US">Internationalization define resource path</span>
	 * <span class="zh-CN">国际化定义文件路径</span>
	 */
	private static final String I18n_DEFINE_PATH = "META-INF/i18n.xml";
	/**
	 * <span class="en-US">Error message resource name</span>
	 * <span class="zh-CN">错误信息资源文件名</span>
	 */
	private static final String ERROR_RESOURCE_NAME = "ErrorCode";
	/**
	 * <span class="en-US">Default message resource name</span>
	 * <span class="zh-CN">默认资源文件名</span>
	 */
	private static final String DEFAULT_RESOURCE_NAME = "Resources";
	/**
	 * <span class="en-US">Message resource name prefix</span>
	 * <span class="zh-CN">信息资源文件名前缀</span>
	 */
	private static final String RESOURCE_PREFIX = "Resources-";
	/**
	 * <span class="en-US">Resource extension name list</span>
	 * <span class="zh-CN">资源文件扩展名列表</span>
	 */
	private static final List<String> EXT_NAMES = List.of(".xml", ".properties");

	/**
	 * <h3 class="en-US">Constructor method for the default internationalization provider implement class</h3>
	 * <h3 class="zh-CN">默认的国际化适配器实现类的构造方法</h3>
	 */
	public DefaultMessageProviderImpl() {
		try {
			DefaultMessageAgentImpl.class.getClassLoader().getResources(I18n_DEFINE_PATH)
					.asIterator()
					.forEachRemaining(this::registerBundle);
		} catch (IOException e) {
			LOGGER.error("Load internationalization resource error!", e);
		}
	}

	@Override
	public void registerBundle(final URL url) {
		Properties define = loadProperties(url);
		if (define.getProperty("groupId") != null && !define.getProperty("groupId").isEmpty()
				&& define.getProperty("bundle") != null && !define.getProperty("bundle").isEmpty()
				&& define.getProperty("languages") != null && !define.getProperty("languages").isEmpty()) {
			try {
				String bundleKey =
						MultilingualUtils.bundleKey(define.getProperty("groupId"), define.getProperty("bundle"));
				String[] languages = define.getProperty("languages").split(",");
				String path;
				if ("file".equalsIgnoreCase(url.getProtocol())) {
					String basePath = Paths.get(url.toURI()).getParent().toAbsolutePath().toString();
					path = new URL(url, "../").getPath();
					for (String extName : EXT_NAMES) {
						String resourcePath = basePath + Globals.DEFAULT_PAGE_SEPARATOR + ERROR_RESOURCE_NAME + extName;
						if (Files.exists(Paths.get(resourcePath))) {
							loadProperties(getURL(resourcePath))
									.forEach((key, value) ->
											REGISTER_ERROR_CODE(bundleKey, key.toString(), value.toString()));
							break;
						}
					}
					for (String extName : EXT_NAMES) {
						String resourcePath = basePath + Globals.DEFAULT_PAGE_SEPARATOR + DEFAULT_RESOURCE_NAME + extName;
						if (Files.exists(Paths.get(resourcePath))) {
							loadProperties(getURL(resourcePath))
									.forEach((key, value) ->
											REGISTER_MESSAGE(bundleKey, Globals.DEFAULT_VALUE_STRING,
													key.toString(), value.toString()));
							break;
						}
					}
					for (String languageCode : languages) {
						for (String extName : EXT_NAMES) {
							String resourcePath =
									basePath + Globals.DEFAULT_PAGE_SEPARATOR + RESOURCE_PREFIX + languageCode + extName;
							if (Files.exists(Paths.get(resourcePath))) {
								loadProperties(getURL(resourcePath))
										.forEach((key, value) ->
												REGISTER_MESSAGE(bundleKey, languageCode, key.toString(), value.toString()));
								break;
							}
						}
					}
				} else if ("jar".equalsIgnoreCase(url.getProtocol())) {
					JarURLConnection connection = (JarURLConnection) url.openConnection();
					JarFile jarFile = connection.getJarFile();
					path = connection.getJarFileURL().getPath();
					for (String extName : EXT_NAMES) {
						String resourcePath =
								"META-INF" + Globals.DEFAULT_JAR_PAGE_SEPARATOR + ERROR_RESOURCE_NAME + extName;
						JarEntry jarEntry = jarFile.getJarEntry(resourcePath);
						if (jarEntry != null) {
							try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
								loadProperties(inputStream, resourcePath)
										.forEach((key, value) ->
												REGISTER_ERROR_CODE(bundleKey, key.toString(), value.toString()));
								break;
							}
						}
					}
					for (String extName : EXT_NAMES) {
						String resourcePath =
								"META-INF" + Globals.DEFAULT_JAR_PAGE_SEPARATOR + DEFAULT_RESOURCE_NAME + extName;
						JarEntry jarEntry = jarFile.getJarEntry(resourcePath);
						if (jarEntry != null) {
							try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
								loadProperties(inputStream, resourcePath)
										.forEach((key, value) ->
												REGISTER_MESSAGE(bundleKey, Globals.DEFAULT_VALUE_STRING,
														key.toString(), value.toString()));
								break;
							}
						}
					}
					for (String languageCode : languages) {
						for (String extName : EXT_NAMES) {
							String resourcePath =
									"META-INF" + Globals.DEFAULT_JAR_PAGE_SEPARATOR + RESOURCE_PREFIX + languageCode + extName;
							JarEntry jarEntry = jarFile.getJarEntry(resourcePath);
							if (jarEntry != null) {
								try (InputStream inputStream = jarFile.getInputStream(jarEntry)) {
									loadProperties(inputStream, resourcePath)
											.forEach((key, value) ->
													REGISTER_MESSAGE(bundleKey, languageCode,
															key.toString(), value.toString()));
									break;
								}
							}
						}
					}
				} else {
					return;
				}
				JAR_BUNDLE_MAP.put(path, bundleKey);
				CACHED_FORMATTERS.clear();
			} catch (Exception ignore) {
			}
		}
	}

	@Override
	public void removeBundle(@Nonnull final String groupId, @Nonnull final String bundle) {
		String bundleKey = MultilingualUtils.bundleKey(groupId, bundle);
		List<String> removeKeys = new ArrayList<>();
		REGISTERED_MESSAGE_MAP.keySet().stream().filter(key -> key.equals(bundleKey)
				|| key.startsWith(bundleKey + ":")).forEach(removeKeys::add);
		for (String removeKey : removeKeys) {
			REGISTERED_MESSAGE_MAP.remove(removeKey);
		}
		REGISTERED_ERROR_CODE_MAP.remove(bundleKey);
		JAR_BUNDLE_MAP.values().removeIf(bundleKey::equals);
		CACHED_FORMATTERS.keySet().removeIf(key -> bundleKey.equals(key.get(0)));
	}

	@Override
	@Nonnull
	public MessageAgent newAgent(final String groupId, final String bundle) {
		return new DefaultMessageAgentImpl(MultilingualUtils.bundleKey(groupId, bundle));
	}

	@Override
	@Nonnull
	public MessageAgent newAgent(@Nonnull final Class<?> clazz) {
		CodeSource source = clazz.getProtectionDomain().getCodeSource();
		String path = source == null || source.getLocation() == null
				? Globals.DEFAULT_VALUE_STRING : source.getLocation().getPath();
		return new DefaultMessageAgentImpl(JAR_BUNDLE_MAP.getOrDefault(path, Globals.DEFAULT_VALUE_STRING));
	}

	/**
	 * <h3 class="en-US">Static method for register the error code</h3>
	 * <h3 class="zh-CN">静态方法用于注册错误代码</h3>
	 *
	 * @param key   <span class="en-US">Error code</span>
	 *              <span class="zh-CN">错误代码</span>
	 * @param value <span class="en-US">Message resource key</span>
	 *              <span class="zh-CN">资源信息键值</span>
	 */
	private static void REGISTER_ERROR_CODE(final String bundleKey, final String key, final String value) {
		long errorCode = LoggerUtils.parseErrorCode(key);
		if (errorCode != Globals.DEFAULT_VALUE_LONG) {
			Map<Long, String> errorCodeMap = REGISTERED_ERROR_CODE_MAP.getOrDefault(bundleKey, new HashMap<>());
			if (errorCodeMap.containsKey(errorCode)) {
				LOGGER.warn("Duplicate error code for bundleKey: {}, key: {}", bundleKey, key);
			}
			errorCodeMap.put(errorCode, value);
			REGISTERED_ERROR_CODE_MAP.put(bundleKey, errorCodeMap);
		}
	}

	/**
	 * <h3 class="en-US">Static method for register the resource message</h3>
	 * <h3 class="zh-CN">静态方法用于注册资源信息</h3>
	 *
	 * @param key   <span class="en-US">Message resource key</span>
	 *              <span class="zh-CN">资源信息键值</span>
	 * @param value <span class="en-US">Message resource content</span>
	 *              <span class="zh-CN">资源信息内容</span>
	 */
	private static void REGISTER_MESSAGE(final String bundleKey, final String languageCode,
	                                     final String key, final String value) {
		String mapKey = mapKey(bundleKey, languageCode);
		Map<String, String> messageMap = REGISTERED_MESSAGE_MAP.getOrDefault(mapKey, new HashMap<>());
		if (messageMap.containsKey(key)) {
			LOGGER.warn("Duplicate message for bundleKey: {}, key: {}", bundleKey, key);
		}
		messageMap.put(key, value);
		REGISTERED_MESSAGE_MAP.put(mapKey, messageMap);
	}

	/**
	 * <h3 class="en-US">Static method for load properties resource</h3>
	 * <h3 class="zh-CN">静态方法用于加载资源文件</h3>
	 *
	 * @param url <span class="en-US">Resources file URL</span>
	 *            <span class="zh-CN">资源文件 URL</span>
	 * @return <span class="en-US">Properties instance object</span>
	 * <span class="zh-CN">资源文件实例对象</span>
	 */
	@Nonnull
	private static Properties loadProperties(final URL url) {
		try (InputStream inputStream = url.openStream()) {
			return loadProperties(inputStream, url.getPath());
		} catch (Exception ignore) {
			return new Properties();
		}
	}

	/**
	 * <h3 class="en-US">Static method for load properties resource</h3>
	 * <h3 class="zh-CN">静态方法用于加载资源文件</h3>
	 *
	 * @param inputStream <span class="en-US">Input stream</span>
	 *                    <span class="zh-CN">输入流</span>
	 * @param path resource path / 资源路径
	 * @return <span class="en-US">Properties instance object</span>
	 * <span class="zh-CN">资源文件实例对象</span>
	 */
	@Nonnull
	private static Properties loadProperties(final InputStream inputStream, final String path) {
		Properties properties = new Properties();
		try {
			if (path.endsWith(".properties")) {
				properties.load(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
			} else {
				properties.loadFromXML(inputStream);
			}
		} catch (Exception ignore) {
		}
		return properties;
	}

	/**
	 * <h3 class="en-US">Resolve the given resource location to a <code>java.net.URL</code>.</h3>
	 * <h3 class="zh-CN">将给定资源位置解析为 <code>java.net.URL</code>。</h3>
	 *
	 * @param resourceLocation <span class="en-US">the resource location to resolve</span>
	 *                         <span class="zh-CN">要解析的资源位置</span>
	 * @return <span class="en-US">a corresponding URL object</span>
	 * <span class="zh-CN">对应的URL对象</span>
	 * @throws FileNotFoundException <span class="en-US">if the resource cannot be resolved to a URL</span>
	 *                               <span class="zh-CN">如果资源无法解析为 URL</span>
	 */
	@Nonnull
	private static URL getURL(final String resourceLocation) throws FileNotFoundException {
		try {
			// try URL
			return new URL(resourceLocation);
		} catch (MalformedURLException ex) {
			// no URL -> treat as the file path
			try {
				return new File(resourceLocation).toURI().toURL();
			} catch (MalformedURLException ex2) {
				throw new FileNotFoundException("Resource location [" + resourceLocation +
						"] is neither a URL not a well-formed file path");
			}
		}
	}

	/**
	 * <h3 class="en-US">Static method for obtain resource message key by the given error code</h3>
	 * <h3 class="zh-CN">静态方法用于获取错误代码对应的资源信息键值</h3>
	 *
	 * @param bundleKey <span class="en-US">Bundle identify information</span>
	 *                  <span class="zh-CN">资源唯一识别代码</span>
	 * @param errorCode <span class="en-US">Error code</span>
	 *                  <span class="zh-CN">错误代码</span>
	 * @return <span class="en-US">Message identify key</span>
	 * <span class="zh-CN">信息识别键值</span>
	 */
	@Nonnull
	private static String messageKey(final String bundleKey, final long errorCode) {
		if (REGISTERED_ERROR_CODE_MAP.containsKey(bundleKey)) {
			return REGISTERED_ERROR_CODE_MAP.get(bundleKey).getOrDefault(errorCode, Globals.DEFAULT_VALUE_STRING);
		}
		return Globals.DEFAULT_VALUE_STRING;
	}

	/**
	 * <h3 class="en-US">Static method for obtain resource message formatter</h3>
	 * <h3 class="zh-CN">静态方法用于获取资源信息格式化器</h3>
	 *
	 * @param messageKey <span class="en-US">Message identify key</span>
	 *                   <span class="zh-CN">信息识别键值</span>
	 * @return <span class="en-US">Resource message formatter</span>
	 * <span class="zh-CN">资源信息格式化器</span>
	 */
	private static MessageFormat obtainFormatter(final String bundleKey, final String languageCode,
	                                             final String messageKey) {
		MessageFormat formatter =
				CACHED_FORMATTERS.computeIfAbsent(Arrays.asList(bundleKey, languageCode, messageKey),
						key -> newFormatter(bundleKey, languageCode, messageKey));
		return formatter == null ? null : (MessageFormat) formatter.clone();
	}

	/**
	 * <h3 class="en-US">Static method for initialize resource message formatter</h3>
	 * <h3 class="zh-CN">静态方法用于初始化资源信息格式化器</h3>
	 *
	 * @param bundleKey    <span class="en-US">Bundle identify information</span>
	 *                     <span class="zh-CN">资源唯一识别代码</span>
	 * @param languageCode <span class="en-US">Language code</span>
	 *                     <span class="zh-CN">语言代码</span>
	 * @param messageKey   <span class="en-US">Message identify key</span>
	 *                     <span class="zh-CN">信息识别键值</span>
	 * @return <span class="en-US">Resource message formatter</span>
	 * <span class="zh-CN">资源信息格式化器</span>
	 */
	private static MessageFormat newFormatter(final String bundleKey, final String languageCode,
	                                          final String messageKey) {
		String mapKey = mapKey(bundleKey, languageCode);
		String pattern = REGISTERED_MESSAGE_MAP.getOrDefault(mapKey, Collections.emptyMap()).get(messageKey);
		if (pattern == null) {
			pattern = REGISTERED_MESSAGE_MAP.getOrDefault(bundleKey, Collections.emptyMap()).get(messageKey);
		}
		// A missing key is literal text, never a format pattern supplied by the caller.
		return pattern == null ? null : new MessageFormat(encodePattern(pattern));
	}

	/**
	 * <h3 class="en-US">Static method for obtain resource message mapping key</h3>
	 * <h3 class="zh-CN">静态方法用于获取映射键值</h3>
	 *
	 * @param bundleKey    <span class="en-US">Bundle identify information</span>
	 *                     <span class="zh-CN">资源唯一识别代码</span>
	 * @param languageCode <span class="en-US">Language code</span>
	 *                     <span class="zh-CN">语言代码</span>
	 * @return <span class="en-US">Mapping key</span>
	 * <span class="zh-CN">映射键值</span>
	 */
	private static String mapKey(final String bundleKey, final String languageCode) {
		String mapKey = bundleKey;
		if (languageCode != null && !languageCode.isEmpty()) {
			mapKey += (":" + languageCode);
		}
		return mapKey;
	}

	/**
	 * <h3 class="en-US">Static method for process the single quotation mark in the message pattern</h3>
	 * <h3 class="zh-CN">静态方法用于处理资源信息模板中的单引号</h3>
	 *
	 * @param pattern <span class="en-US">The message pattern</span>
	 *                <span class="zh-CN">资源信息模板</span>
	 * @return <span class="en-US">The processed message pattern</span>
	 * <span class="zh-CN">处理后的资源信息模板</span>
	 */
	@Nonnull
	private static String encodePattern(@Nonnull final String pattern) {
		return Objects.requireNonNull(pattern, "pattern").replace("'", "''");
	}

	/**
	 * <h2 class="en-US">Default internationalization message agent implement class</h2>
	 * <h2 class="zh-CN">默认的国际化信息代理实现类</h2>
	 *
	 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
	 * @version $Revision: 1.0.0 $ $Date: Jul 19, 2023 16:39:41 $
	 */
	private static final class DefaultMessageAgentImpl extends MessageAgent {

		/**
		 * <span class="en-US">Bundle identify information</span>
		 * <span class="zh-CN">资源唯一识别代码</span>
		 */
		private final String bundleKey;

		/**
		 * <h3 class="en-US">Constructor method for the default internationalization message agent implement class</h3>
		 * <h3 class="zh-CN">默认的国际化信息代理实现类的构造方法</h3>
		 *
		 * @param bundleKey <span class="en-US">Bundle identify information</span>
		 *                  <span class="zh-CN">资源唯一识别代码</span>
		 */
		DefaultMessageAgentImpl(final String bundleKey) {
			this.bundleKey = bundleKey;
		}

		@Override
		public String errorMessage(final long errorCode, final String languageCode, final Object... collections) {
			String owner = BundleLookup.errorOwner(this.bundleKey, JAR_BUNDLE_MAP.values(),
					candidate -> !messageKey(candidate, errorCode).isEmpty());
			String key = messageKey(owner, errorCode);
			if (key.isBlank()) {
				return unknownError(errorCode);
			}
			try {
				MessageFormat formatter = obtainFormatter(owner, languageCode, key);
				return formatter == null ? unknownError(errorCode) : formatter.format(collections);
			} catch (IllegalArgumentException e) {
				return unknownError(errorCode);
			}
		}

		@Override
		@Nonnull
		public String findMessage(final String messageKey, final String languageCode, final Object... collections) {
			MessageFormat formatter = obtainFormatter(this.bundleKey, languageCode, messageKey);
			if (formatter == null && BundleLookup.usesCommons(this.bundleKey, JAR_BUNDLE_MAP.values())) {
				formatter = obtainFormatter(BundleLookup.COMMONS, languageCode, messageKey);
			}
			return formatter == null ? messageKey : formatter.format(collections);
		}
	}
}
