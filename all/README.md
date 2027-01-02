# utils-all

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/all/README.md)

**Java 17+** · `org.nervousync:utils-all:2.0.0-SNAPSHOT`

Use the combined JAR when an application needs several Nervousync libraries. Maven Shade collects the project classes and merges their registration files. Third-party libraries still come from your dependency manager.

## What the module provides

| API or component | Usage |
|---|---|
| `utils-commons` / `beans` / `i18n` / `config` | Combine shared interfaces, object conversion, message resources and configuration management. |
| `archive` / `image` / `office` | Process archives, codes, images and spreadsheets through their original package names. |
| `markdown` | Render Markdown tables, task lists and inline formatting with `MarkdownUtils`. |
| `id` / `security` / `net` / `mail` | Generate identifiers, load providers, construct requests and configure mail clients. |
| `META-INF/services` | Shade merges service descriptors along with schema mappings and i18n resources. Check them again if your application repackages the result. |

## Libraries in the combined JAR

[`utils-config`](../config/README.md) · [`utils-i18n`](../i18n/README.md) · [`utils-security`](../security/README.md) · [`utils-net`](../net/README.md) · [`utils-beans`](../beans/README.md) · [`utils-mail`](../mail/README.md) · [`utils-markdown`](../markdown/README.md) · [`utils-office`](../office/README.md) · [`utils-log4j`](../log4j/README.md) · [`utils-image`](../image/README.md) · [`utils-commons`](../commons/README.md) · [`utils-id`](../id/README.md) · [`utils-archive`](../archive/README.md)

The combined JAR includes [`utils-markdown`](../markdown/README.md). Call `MarkdownUtils.markdownToHtml` directly. Maven resolves the CommonMark libraries as external dependencies.

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "all" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

By default, `utils-all` brings in Log4j API, Log4j Core and the `log4j-slf4j2-impl` provider for SLF4J 2. If you use Log4j 2, the dependency below is sufficient.

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-all</artifactId>
    <version>2.0.0-SNAPSHOT</version>
  </dependency>
</dependencies>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-all:2.0.0-SNAPSHOT")
}
```

</details>

## Use an existing SLF4J provider

If your application already uses another SLF4J 2 provider, such as Logback, replace the `utils-all` declaration above with the one below. Keep your existing provider and exclude only `log4j-slf4j2-impl` from `utils-all`. The bundled `Log4jConfiguratorImpl` still needs `log4j-api` and `log4j-core`.

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-all</artifactId>
    <version>2.0.0-SNAPSHOT</version>
    <exclusions>
      <exclusion>
        <groupId>org.apache.logging.log4j</groupId>
        <artifactId>log4j-slf4j2-impl</artifactId>
      </exclusion>
    </exclusions>
  </dependency>
</dependencies>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
dependencies {
    implementation("org.nervousync:utils-all:2.0.0-SNAPSHOT") {
        exclude(group = "org.apache.logging.log4j", module = "log4j-slf4j2-impl")
    }
}
```

</details>

Keep one SLF4J provider on the runtime classpath. If SLF4J reports multiple providers, check whether another dependency also brings in `log4j-slf4j2-impl`. The exclusion applies only to the dependency path through `utils-all`.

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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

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
