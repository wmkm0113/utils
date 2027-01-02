# utils-bom

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/bom/README.md)

**Java 17+** · `org.nervousync:utils-bom:2.0.0-SNAPSHOT` · POM

Import this bill of materials to align Nervousync versions across an application. Choose each runtime dependency separately.

## What the module provides

| API or component | Usage |
|---|---|
| `dependencyManagement` | Import the POM once, usually in your parent POM. Child projects that inherit it can omit versions for managed artifacts. |
| `platform` | In Gradle, add the platform to the same configuration as your module dependencies. |
| `utils-commons` / `utils-id` / `utils-markdown` | Declare all three without versions. The example generates an ID, renders it as HTML and checks the result. |

## Managed artifacts

[`utils-commons`](../commons/README.md) · [`utils-all`](../all/README.md) · [`utils-archive`](../archive/README.md) · [`utils-beans`](../beans/README.md) · [`utils-config`](../config/README.md) · [`utils-i18n`](../i18n/README.md) · [`utils-id`](../id/README.md) · [`utils-image`](../image/README.md) · [`utils-log4j`](../log4j/README.md) · [`utils-mail`](../mail/README.md) · [`utils-markdown`](../markdown/README.md) · [`utils-net`](../net/README.md) · [`utils-office`](../office/README.md) · [`utils-security`](../security/README.md)

The BOM supplies the version of [`utils-markdown`](../markdown/README.md). Add the dependency to use it. Set the [i18n-maven-plugin](../i18n-maven-plugin/README.md) version separately under `build/plugins`.

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "bom,commons,id,markdown" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

### Maven

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-bom</artifactId>
      <version>2.0.0-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-id</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-markdown</artifactId>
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
    implementation(platform("org.nervousync:utils-bom:2.0.0-SNAPSHOT"))
    implementation("org.nervousync:utils-commons")
    implementation("org.nervousync:utils-id")
    implementation("org.nervousync:utils-markdown")
}
```

</details>

## Check version alignment with a small consumer

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.md.MarkdownUtils;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        String html = MarkdownUtils.markdownToHtml("**" + id + "**", true);
        System.out.println(StringUtils.notBlank(id) && html.contains("<strong>" + id + "</strong>"));
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

A successful build prints `true`. Run `mvn dependency:tree "-Dincludes=org.nervousync"` in the consumer project to inspect the resolved versions.

## Integration notes

The BOM supplies version constraints only for the artifacts listed in its POM. It adds no Java classes. If a version differs, check explicit overrides and other imported BOMs with `mvn help:effective-pom`.

## Source and related guides

[`utils-all`](../all/README.md) · [`utils-id`](../id/README.md) · [`utils-commons`](../commons/README.md)
