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

package org.nervousync.markdown;

import jakarta.annotation.Nonnull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.nervousync.utils.md.MarkdownUtils;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class MarkdownConverterTest {

	@Nonnull
	static Stream<Arguments> inlineExtensionCases() {
		return Stream.of(
				Arguments.of("~~删除~~", "<p><del>删除</del></p>\n"),
				Arguments.of("++下划线++", "<p><ins>下划线</ins></p>\n"),
				Arguments.of("https://a.test", "<p><a href=\"https://a.test\">https://a.test</a></p>\n")
		);
	}

	@ParameterizedTest
	@MethodSource("inlineExtensionCases")
	void shouldRenderInlineExtensions(String markdown, String expectedHtml) {
		assertEquals(expectedHtml, MarkdownUtils.markdownToHtml(markdown));
	}

	@Test
	void shouldRenderBlockExtensions() {
		String md = String.join("\n",
				"# 快速开始",
				"",
				"- [x] 已完成",
				"",
				"| 列A | 列B |",
				"| --- | --- |",
				"| 1   | 2   |",
				"",
				"![logo](logo.png){width=120}"
		);

		String html = MarkdownUtils.markdownToHtml(md);
		assertTrue(html.contains("<h1 id="));
		assertTrue(html.contains("type=\"checkbox\""));
		assertTrue(html.contains("<table>"));
		assertTrue(html.contains("width=\"120\""));
	}

	// 3. 验证 YAML Front Matter 解析（元数据走 Visitor，不出现在正文 HTML 里）
	@Test
	void shouldExtractYamlFrontMatterWithoutRenderingIt() {
		String md = String.join("\n",
				"---",
				"title: 测试文章",
				"tags:",
				"  - java",
				"  - markdown",
				"---",
				"正文内容"
		);

		assertEquals("<p>正文内容</p>\n", MarkdownUtils.markdownToHtml(md));
	}

	// 4. 验证原始 HTML 转义开关（防 XSS 场景）
	@Test
	void shouldEscapeRawHtmlWhenEnabled() {
		String html = MarkdownUtils.markdownToHtml("<script>alert(1)</script>", true);
		assertEquals("<p>&lt;script&gt;alert(1)&lt;/script&gt;</p>\n", html);
	}
}
