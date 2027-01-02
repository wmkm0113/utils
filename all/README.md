# utils-all

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/all/README.md)

**Java 11+** · `org.nervousync:utils-all:1.5.0` · [Build from source](../README.md#build-and-test-this-branch)

Use the combined JAR when an application needs several Nervousync libraries. Maven Shade collects the project classes and merges their registration files. Third-party libraries still come from your dependency manager.

## What the module provides

| API or component | Usage |
|---|---|
| `utils-commons` / `beans` / `i18n` / `config` | Combine shared interfaces, object conversion, message resources and configuration management. |
| `archive` / `image` / `office` | Process archives, codes, images and spreadsheets through their original package names. |
| `id` / `security` / `net` / `mail` | Generate identifiers, load providers, construct requests and configure mail clients. |
| `META-INF/services` | Shade merges service descriptors along with schema mappings and i18n resources. Check them again if your application repackages the result. |

## Libraries in the combined JAR

[`utils-beans`](../beans/README.md) · [`utils-commons`](../commons/README.md) · [`utils-config`](../config/README.md) · [`utils-i18n`](../i18n/README.md) · [`utils-id`](../id/README.md) · [`utils-security`](../security/README.md) · [`utils-net`](../net/README.md) · [`utils-mail`](../mail/README.md) · [`utils-markdown`](../markdown/README.md) · [`utils-office`](../office/README.md) · [`utils-log4j`](../log4j/README.md) · [`utils-image`](../image/README.md) · [`utils-archive`](../archive/README.md)

Since `1.5.0` the combined JAR includes [`utils-markdown`](../markdown/README.md). You can use `MarkdownUtils.markdownToHtml` directly.

## Installation

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-all</artifactId>
    <version>1.5.0</version>
  </dependency>
</dependencies>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-all:1.5.0")
}
```

</details>

## Generate an identifier and serialize it as JSON

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.beans.BeanUtils;
import org.nervousync.enumerations.beans.StringType;
import java.util.Map;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        String json = BeanUtils.objectToString(Map.of("id", id), StringType.JSON);
        if (!json.contains(id)) throw new AssertionError(json);
        System.out.println(json);
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 11 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The JSON object contains the newly generated UUID in the `id` field. This exercises both generator discovery and the bean converter.

## Integration notes

Choose the aggregate or individual Nervousync modules to avoid duplicate classes. If you only need version alignment, import `utils-bom` instead. Keep Jakarta Servlet APIs available from the host when using servlet-specific helpers.

In this branch, the combined JAR merges the project bundles into `org.nervousync:utils`. Prefer `MultilingualUtils.newAgent(YourClass.class)` for a class packaged with its resources. [BundleAccessTest](../all/src/test/java/org/nervousync/test/BundleAccessTest.java) verifies lookups before and after shading.

## Source and related guides

[IDUtils](../id/src/main/java/org/nervousync/utils/id/IDUtils.java) · [BeanUtils](../commons/src/main/java/org/nervousync/utils/beans/BeanUtils.java)

[`utils-bom`](../bom/README.md) · [`utils-log4j`](../log4j/README.md)
