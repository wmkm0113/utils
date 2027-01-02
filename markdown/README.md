# utils-markdown

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/tree/mainline/markdown)

**Java 11+** · `org.nervousync:utils-markdown:1.5.0` · `release/1.x`

Use `MarkdownUtils.markdownToHtml` to turn Markdown into an HTML fragment for a page or preview. The renderer supports tables, task lists, automatic links, heading IDs, image attributes, strikethrough and inserted text. YAML front matter stays out of the rendered body.

## Installation

Use the Maven dependency below. If you import [utils-bom](../bom/README.md) `1.5.0`, omit the version. [utils-all](../all/README.md) already includes Markdown support.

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

## Render a preview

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

The one-argument overload preserves raw HTML. Pass `true` to escape HTML tags in the input. If the input comes from users, also validate links and sanitize the rendered fragment before embedding it.

## Verification and source

To install from source, run this at the repository root.

```sh
mvn -pl markdown -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Run the conversion tests separately.

```sh
mvn -pl markdown -am test -Dtest=MarkdownConverterTest "-Dsurefire.failIfNoSpecifiedTests=false"
```

[MarkdownUtils](src/main/java/org/nervousync/utils/md/MarkdownUtils.java) · [MarkdownConverterTest](src/test/java/org/nervousync/markdown/MarkdownConverterTest.java) · [utils-commons](../commons/README.md)
