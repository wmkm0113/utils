# utils-markdown

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/tree/mainline/markdown)

**Java 11+** · `org.nervousync:utils-markdown:1.5.0` · `release/1.x`

用 `MarkdownUtils.markdownToHtml` 将 Markdown 转为网页或预览所需的 HTML 片段。支持表格、任务列表、自动链接、标题 ID、图片属性、删除线和插入文本。文首的 YAML 元数据不会出现在正文中。

## 安装依赖

在 Maven 中添加以下依赖。已导入 [utils-bom](../bom/README_zh_CN.md) `1.5.0` 时可省略版本号。使用 [utils-all](../all/README_zh_CN.md) 时无需重复引入。

```xml
<dependency>
  <groupId>org.nervousync</groupId>
  <artifactId>utils-markdown</artifactId>
  <version>1.5.0</version>
</dependency>
```

### Gradle (Kotlin DSL)

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-markdown:1.5.0")
}
```

## 生成预览

```java
import org.nervousync.utils.md.MarkdownUtils;

public class Demo {
    public static void main(String[] args) {
        String source = "~~Draft~~ ++Published++";
        System.out.print(MarkdownUtils.markdownToHtml(source, true));
    }
}
```

```html
<p><del>Draft</del> <ins>Published</ins></p>
```

单参数重载会保留原始 HTML。传入 `true` 可转义输入中的 HTML 标签。对于用户提交的内容，嵌入页面前还应检查链接并过滤生成的 HTML。

## 验证与源码

如需从源码安装，请在仓库根目录执行以下命令。

```sh
mvn -pl markdown -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

单独运行转换测试。

```sh
mvn -pl markdown -am test -Dtest=MarkdownConverterTest "-Dsurefire.failIfNoSpecifiedTests=false"
```

[MarkdownUtils](src/main/java/org/nervousync/utils/md/MarkdownUtils.java) · [MarkdownConverterTest](src/test/java/org/nervousync/markdown/MarkdownConverterTest.java) · [utils-commons](../commons/README_zh_CN.md)
