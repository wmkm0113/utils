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

package org.nervousync.maven.plugins;

import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

public abstract class AbstractMojo extends org.apache.maven.plugin.AbstractMojo {

	@Parameter(defaultValue = "${project}", readonly = true, required = true)
	protected MavenProject project;
	@Parameter(property = "i18n.skip", defaultValue = "false")
	protected boolean skip;

	@Override
	public final void execute() throws MojoExecutionException, MojoFailureException {
		if (this.skip || !"jar".equalsIgnoreCase(this.project.getPackaging())) {
			return;
		}
		this.process();
	}

	protected abstract void process() throws MojoExecutionException, MojoFailureException;

	protected final Path resourceFolder() {
		return this.project.getBasedir().toPath().resolve("src/main/resources/META-INF");
	}

	protected final Map<String, Path> localizedFiles() throws IOException {
		Map<String, Path> files = new TreeMap<>();
		Path folder = this.resourceFolder();
		if (Files.isDirectory(folder)) {
			try (Stream<Path> paths = Files.list(folder)) {
				for (Path path : (Iterable<Path>) paths.filter(Files::isRegularFile)::iterator) {
					String name = path.getFileName().toString();
					String lower = name.toLowerCase(Locale.ROOT);
					if (lower.startsWith("resources-") && (lower.endsWith(".xml") || lower.endsWith(".properties"))) {
						String language = format(name.substring("Resources-".length(), name.lastIndexOf('.')));
						// Match the default provider's XML-first precedence.
						if (lower.endsWith(".xml") || !files.containsKey(language)) {
							files.put(language, path);
						}
					}
				}
			}
		}
		return files;
	}

	protected static Properties load(final Path file) throws IOException {
		Properties properties = new Properties();
		if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".xml")) {
			try (InputStream input = Files.newInputStream(file)) {
				properties.loadFromXML(input);
			}
		} else {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				properties.load(reader);
			}
		}
		return properties;
	}

	protected final void generateConfig() throws MojoExecutionException {
		Path folder = this.resourceFolder();
		if (!Files.isRegularFile(folder.resolve("Resources.xml"))
				&& !Files.isRegularFile(folder.resolve("Resources.properties"))) {
			return;
		}
		try {
			Set<String> languages = this.localizedFiles().keySet();
			if (!languages.isEmpty()) {
				Properties properties = new Properties();
				properties.setProperty("groupId", this.project.getGroupId());
				properties.setProperty("bundle", this.project.getArtifactId());
				properties.setProperty("languages", String.join(",", languages));
				try (OutputStream output = Files.newOutputStream(folder.resolve("i18n.xml"))) {
					properties.storeToXML(output, null, StandardCharsets.UTF_8.name());
				}
			}
		} catch (IOException | IllegalArgumentException e) {
			throw new MojoExecutionException("Cannot generate i18n.xml in " + folder, e);
		}
	}

	/**
	 * <h3 class="en-US">Format language code</h3>
	 * <h3 class="zh-CN">格式化语言代码字符串</h3>
	 *
	 * @param languageCode <span class="en-US">Language code string</span>
	 *                     <span class="zh-CN">语言代码字符串</span>
	 * @return <span class="en-US">Formatted language code</span>
	 * <span class="zh-CN">格式化后的语言代码</span>
	 */
	protected static String format(final String languageCode) throws IllegalArgumentException {
		return Optional.ofNullable(parseLocale(languageCode))
				.map(AbstractMojo::languageCode)
				.orElseThrow(() -> new IllegalArgumentException("Invalid language code: " + languageCode));
	}

	/**
	 * <h3 class="en-US">Convert locale instance to string.</h3>
	 * <h3 class="zh-CN">将语言环境实例转换为字符串。</h3>
	 *
	 * @param locale <span class="en-US">locale instance</span>
	 *               <span class="zh-CN">区域设置实例</span>
	 * @return <span class="en-US">Converted string</span>
	 * <span class="zh-CN">转换后的字符串</span>
	 */
	private static String languageCode(final Locale locale) {
		return Optional.of(Objects.requireNonNull(locale, "locale").getCountry())
				.filter(string -> !string.trim().isEmpty())
				.map(countryCode -> locale.getLanguage() + "-" + countryCode.toUpperCase(Locale.ROOT))
				.orElse(locale.getLanguage());
	}

	/**
	 * <h3 class="en-US">Convert language code string to locale instance.</h3>
	 * <h3 class="zh-CN">将语言代码字符串转换为语言环境实例。</h3>
	 *
	 * @param languageCode <span class="en-US">Language code string</span>
	 *                     <span class="zh-CN">语言代码字符串</span>
	 * @return <span class="en-US">Locale instance</span>
	 * <span class="zh-CN">语言环境实例</span>
	 */
	private static Locale parseLocale(final String languageCode) {
		if (languageCode == null) {
			return null;
		}
		String locale = languageCode.replace("-", "_");

		String language = "";
		String country = "";
		String variant = "";
		StringTokenizer st = new StringTokenizer(locale, "_");
		int index = 0;
		while (st.hasMoreTokens()) {
			String token = st.nextToken().trim();
			switch (index) {
				case 0:
					language = token;
					break;
				case 1:
					country = token;
					break;
				case 2:
					variant = token;
					break;
			}
			index++;
		}
		return (!language.isEmpty() ? new Locale(language, country, variant) : null);
	}
}
