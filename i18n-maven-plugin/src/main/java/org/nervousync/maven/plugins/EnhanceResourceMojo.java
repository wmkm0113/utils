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
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.nervousync.beans.i18n.BundleMessage;
import org.nervousync.beans.i18n.BundleResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

@Mojo(name = "enhance", defaultPhase = LifecyclePhase.GENERATE_RESOURCES, threadSafe = true)
public final class EnhanceResourceMojo extends AbstractMojo {

	@Parameter
	private Map<String, String> mappings;

	@Override
	public void process() throws MojoExecutionException {
		Path folder = this.resourceFolder();
		Path config = folder.resolve("i18n.xml");
		Path target = folder.resolve("i18n/Resources.json");
		// Hand-maintained JSON can include named arguments. Generate only missing artifacts.
		if (!Files.exists(config)) {
			this.generateConfig();
		}
		if (Files.exists(target)) {
			return;
		}
		try {
			Map<String, Path> files = this.localizedFiles();
			if (files.isEmpty()) {
				return;
			}
			Properties metadata = Files.isRegularFile(config) ? load(config) : new Properties();
			BundleResource resource = new BundleResource();
			resource.setGroupId(metadata.getProperty("groupId", this.project.getGroupId()));
			resource.setBundle(metadata.getProperty("bundle", this.project.getArtifactId()));
			for (String name : new String[]{"ErrorCode.xml", "ErrorCode.properties"}) {
				Path path = folder.resolve(name);
				if (Files.isRegularFile(path)) {
					load(path).forEach((key, value) -> resource.getErrorCodes().put(key.toString(), value.toString()));
					break;
				}
			}
			for (Map.Entry<String, Path> file : files.entrySet()) {
				Map<String, BundleMessage> messages = new TreeMap<>();
				load(file.getValue()).forEach((key, value) -> {
					BundleMessage message = new BundleMessage();
					message.setPattern(value.toString());
					messages.put(key.toString(), message);
				});
				resource.getBundleMessages().put(file.getKey(), messages);
			}
			if (this.mappings != null) {
				this.mappings.forEach((key, value) -> {
					String language = format(value);
					if (files.containsKey(language)) {
						resource.getAliasLocale().put(format(key), language);
					}
				});
			}
			Files.createDirectories(target.getParent());
			Files.writeString(target, JsonMapper.builder().build().writerWithDefaultPrettyPrinter().writeValueAsString(resource));
		} catch (IOException | IllegalArgumentException e) {
			throw new MojoExecutionException("Cannot generate " + target, e);
		}
	}
}
