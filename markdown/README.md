# utils-markdown

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/markdown/README.md)

**Java 17+** · `org.nervousync:utils-markdown:2.0.0-SNAPSHOT` · `mainline`

Use `MarkdownUtils.markdownToHtml` to turn Markdown into an HTML fragment for a page or preview. The renderer supports tables, task lists, automatic links, heading IDs, image attributes, strikethrough and inserted text. YAML front matter stays out of the rendered body.

## Build from the repository root

Check out `mainline` and install this module and its dependencies into your local Maven repository.

```sh
mvn -pl markdown -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Use the dependency below for a standalone installation. With [utils-bom](../bom/README.md), omit the version. Applications using [utils-all](../all/README.md) already have this module.

```xml
<dependency>
  <groupId>org.nervousync</groupId>
  <artifactId>utils-markdown</artifactId>
  <version>2.0.0-SNAPSHOT</version>
</dependency>
```

For Gradle, use `mavenLocal()` for the local build and `mavenCentral()` for third-party dependencies.

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-markdown:2.0.0-SNAPSHOT")
}
```

## Render a preview

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.md.MarkdownUtils;

public class Demo {
    public static void main(String[] args) {
        String source = "~~Draft~~ ++Published++";
        System.out.print(MarkdownUtils.markdownToHtml(source, true));
    }
}
```

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

```html
<p><del>Draft</del> <ins>Published</ins></p>
```

The one-argument overload preserves raw HTML. Pass `true` to escape HTML tags in the input. If the input comes from users, also validate links and sanitize the rendered fragment before embedding it.

## Verification and source

```sh
mvn -pl markdown -am test -Dtest=MarkdownConverterTest "-Dsurefire.failIfNoSpecifiedTests=false"
```

[MarkdownUtils](src/main/java/org/nervousync/utils/md/MarkdownUtils.java) · [MarkdownConverterTest](src/test/java/org/nervousync/markdown/MarkdownConverterTest.java) · [utils-commons](../commons/README.md)
