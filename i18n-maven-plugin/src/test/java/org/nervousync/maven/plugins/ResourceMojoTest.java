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

import tools.jackson.databind.json.JsonMapper;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.nervousync.beans.i18n.BundleResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ResourceMojoTest {
	@TempDir Path project;
	private final EnhanceResourceMojo mojo = new EnhanceResourceMojo();
	private Path folder;

	@BeforeEach
	void setup() throws IOException {
		folder = Files.createDirectories(project.resolve("src/main/resources/META-INF"));
		mojo.project = new MavenProject();
		mojo.project.setFile(project.resolve("pom.xml").toFile());
		mojo.project.setGroupId("org.nervousync");
		mojo.project.setArtifactId("utils-example");
		mojo.project.setPackaging("jar");
	}

	private void xml(String name, String key, String value) throws IOException {
		Properties p = new Properties();
		p.setProperty(key, value);
		try (var out = Files.newOutputStream(folder.resolve(name))) {
			p.storeToXML(out, null, StandardCharsets.UTF_8);
		}
	}

	private Properties config() throws IOException {
		Properties p = new Properties();
		try (var in = Files.newInputStream(folder.resolve("i18n.xml"))) {
			p.loadFromXML(in);
		}
		return p;
	}

	@Test
	void generateBothResourcesAndPreserveExistingJson() throws Exception {
		xml("Resources.xml", "sample", "Hello {0}");
		xml("Resources-en-US.xml", "sample", "Hello {0}");
		xml("Resources-zh-CN.xml", "sample", "你好 & {0}");
		xml("ErrorCode.xml", "0x01", "sample");
		mojo.execute();
		assertEquals("en-US,zh-CN", config().getProperty("languages"));
		assertEquals("utils-example", config().getProperty("bundle"));
		Path target = folder.resolve("i18n/Resources.json");
		BundleResource bundle = JsonMapper.builder().build().readValue(target.toFile(), BundleResource.class);
		assertEquals(config().getProperty("groupId"), bundle.getGroupId());
		assertEquals(config().getProperty("bundle"), bundle.getBundle());
		assertEquals("sample", bundle.getErrorCodes().get("0x01"));
		assertEquals("你好 & {0}", bundle.getBundleMessages().get("zh-CN").get("sample").getPattern());
		Files.delete(folder.resolve("i18n.xml"));
		Files.writeString(target, "{}");
		mojo.execute();
		assertEquals("utils-example", config().getProperty("bundle"));
		assertEquals("{}", Files.readString(target));
	}

	@Test
	void propertiesAndConfigGoalSupportUtf8AndTruncateOldOutput() throws Exception {
		Files.writeString(folder.resolve("Resources.properties"), "sample=Hello");
		Files.writeString(folder.resolve("Resources-zh-CN.properties"), "sample=你好");
		Files.writeString(folder.resolve("ErrorCode.properties"), "0x01=sample");
		Files.writeString(folder.resolve("i18n.xml"), "x".repeat(2048));
		I18nConfigureMojo config = new I18nConfigureMojo();
		config.project = mojo.project;
		config.execute();
		assertEquals("zh-CN", config().getProperty("languages"));
		mojo.execute();
		BundleResource bundle = JsonMapper.builder().build().readValue(folder.resolve("i18n/Resources.json").toFile(), BundleResource.class);
		assertEquals("你好", bundle.getBundleMessages().get("zh-CN").get("sample").getPattern());
		assertEquals("sample", bundle.getErrorCodes().get("0x01"));
	}

	@Test
	void malformedXmlFailsInsteadOfPublishingAnEmptyBundle() throws Exception {
		xml("Resources.xml", "sample", "Hello");
		Files.writeString(folder.resolve("Resources-en-US.xml"), "not XML");
		assertThrows(MojoExecutionException.class, mojo::execute);
		assertFalse(Files.exists(folder.resolve("i18n/Resources.json")));
	}
}
