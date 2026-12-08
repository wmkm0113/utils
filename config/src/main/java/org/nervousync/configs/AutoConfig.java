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

package org.nervousync.configs;

import jakarta.annotation.Nonnull;
import org.nervousync.annotations.configs.Configuration;
import org.nervousync.utils.commons.ReflectionUtils;

import java.lang.reflect.Field;
import java.util.Objects;
import java.util.Optional;

/**
 * <h2 class="en-US">Abstract class of configured file automatically loading</h2>
 * <h2 class="zh-CN">配置文件自动加载的抽象类</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.0.0 $ $Date: Feb 6, 2024 17:10:21 $
 */
public abstract class AutoConfig {

	/**
	 * <h3 class="en-US">Constructor method for the abstract class of configured file automatically loading</h3>
	 * <h3 class="zh-CN">配置文件自动加载的抽象类的构造方法</h3>
	 */
	protected AutoConfig() {
		Optional.ofNullable(ConfigureManager.getInstance())
				.ifPresent(configureManager ->
						ReflectionUtils.getAllDeclaredFields(this.getClass(), Boolean.TRUE)
								.stream()
								.filter(field -> field.isAnnotationPresent(Configuration.class))
								.forEach(field -> this.readConfig(configureManager, field)));
	}

	/**
	 * <h3 class="en-US">Read configure information</h3>
	 * <h3 class="zh-CN">读取配置信息</h3>
	 *
	 * @param configureManager <span class="en-US">Configure information manager</span>
	 *                         <span class="zh-CN">配置信息管理器</span>
	 * @param field            <span class="en-US">Field instance of the configure information</span>
	 *                         <span class="zh-CN">配置信息属性对象</span>
	 */
	private void readConfig(@Nonnull final ConfigureManager configureManager, @Nonnull final Field field) {
		Objects.requireNonNull(configureManager, "configureManager");
		Objects.requireNonNull(field, "field");
		Optional.ofNullable(field.getAnnotation(Configuration.class))
				.map(Configuration::value)
				.flatMap(suffix -> configureManager.readConfigure(field.getType(), suffix))
				.ifPresent(configure -> ReflectionUtils.setField(field, this, configure));
	}
}
