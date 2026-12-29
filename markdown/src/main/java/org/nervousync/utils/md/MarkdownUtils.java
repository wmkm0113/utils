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

package org.nervousync.utils.md;

import jakarta.annotation.Nonnull;
import org.commonmark.Extension;
import org.commonmark.ext.front.matter.YamlFrontMatterExtension;
import org.commonmark.ext.github.GitHubExtensions;
import org.commonmark.ext.heading.anchor.HeadingAnchorExtension;
import org.commonmark.ext.image.attributes.ImageAttributesExtension;
import org.commonmark.ext.ins.InsExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.nervousync.commons.Globals;
import org.nervousync.utils.commons.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * <h2 class="en-US">Markdown convert utilities</h2>
 * <h2 class="zh-CN">Markdown 转换工具集</h2>
 *
 * @author Steven Wee	<a href="mailto:wmkm0113@gmail.com">wmkm0113@gmail.com</a>
 * @version $Revision: 1.2.0 $ $Date: Sep 13, 2017 11:27:28 $
 */
public final class MarkdownUtils {

	/**
	 * <h3 class="en-US">Convert Markdown string to HTML code</h3>
	 * <h3 class="zh-CN">转换 Markdown 字符串为 HTML 代码</h3>
	 *
	 * @param markdown   <span class="en-US">Markdown string</span>
	 *                   <span class="zh-CN">Markdown字符串</span>
	 * @return <span class="en-US">Converted HTML code</span>
	 * <span class="zh-CN">转换后的HTML代码</span>
	 */
	@Nonnull
	public static String markdownToHtml(final String markdown) {
		return markdownToHtml(markdown, false);
	}

	/**
	 * <h3 class="en-US">Convert Markdown string to HTML code</h3>
	 * <h3 class="zh-CN">转换 Markdown 字符串为 HTML 代码</h3>
	 *
	 * @param markdown   <span class="en-US">Markdown string</span>
	 *                   <span class="zh-CN">Markdown字符串</span>
	 * @param escapeHtml <span class="en-US">Escape html flag</span>
	 *                   <span class="zh-CN">编码 Html 标记</span>
	 * @return <span class="en-US">Converted HTML code</span>
	 * <span class="zh-CN">转换后的HTML代码</span>
	 */
	@Nonnull
	public static String markdownToHtml(final String markdown, final boolean escapeHtml) {
		if (StringUtils.isEmpty(markdown)) {
			return Globals.DEFAULT_VALUE_STRING;
		}
		List<Extension> exceptions = new ArrayList<>(GitHubExtensions.create());
		exceptions.add(HeadingAnchorExtension.create());
		exceptions.add(InsExtension.create());
		exceptions.add(YamlFrontMatterExtension.create());
		exceptions.add(ImageAttributesExtension.create());
		return HtmlRenderer.builder()
				.extensions(exceptions)
				.escapeHtml(escapeHtml)
				.build()
				.render(Parser.builder().extensions(exceptions).build().parse(markdown));
	}

	private MarkdownUtils() {
	}
}
