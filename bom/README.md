# utils-bom

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/bom/README.md)

**Java 11+** · `org.nervousync:utils-bom:1.5.0` · POM · [Build from source](../README.md#build-and-test-this-branch)

Import this bill of materials to align Nervousync versions across an application. Choose each runtime dependency separately.

## What the module provides

| API or component | Usage |
|---|---|
| `dependencyManagement` | Import the POM once, usually in your parent POM. Child projects that inherit it can omit versions for managed artifacts. |
| `platform` | In Gradle, add the platform to the same configuration as your module dependencies. |
| `utils-commons + utils-id` | The sample declares both artifacts without explicit versions. The example class uses one API from each. |

## Managed artifacts

[`utils-commons`](../commons/README.md) · [`utils-all`](../all/README.md) · [`utils-archive`](../archive/README.md) · [`utils-beans`](../beans/README.md) · [`utils-config`](../config/README.md) · [`utils-i18n`](../i18n/README.md) · [`utils-id`](../id/README.md) · [`utils-image`](../image/README.md) · [`utils-log4j`](../log4j/README.md) · [`utils-mail`](../mail/README.md) · [`utils-markdown`](../markdown/README.md) · [`utils-net`](../net/README.md) · [`utils-office`](../office/README.md) · [`utils-security`](../security/README.md) · [`utils-zip`](../zip/README.md)

The BOM manages the libraries above, including [`utils-markdown`](../markdown/README.md) since `1.5.0`. Set the [i18n-maven-plugin](../i18n-maven-plugin/README.md) version separately to `1.0.0` under `build/plugins`.

## Installation

### Maven

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-bom</artifactId>
      <version>1.5.0</version>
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
</dependencies>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation(platform("org.nervousync:utils-bom:1.5.0"))
    implementation("org.nervousync:utils-commons")
    implementation("org.nervousync:utils-id")
}
```

</details>

## Check version alignment with a small consumer

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        System.out.println(StringUtils.notBlank(id));
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 11 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

A successful build prints `true`. Run `mvn dependency:tree "-Dincludes=org.nervousync"` in the consumer project to inspect the resolved versions.

## Integration notes

The BOM supplies version constraints only for the artifacts listed in its POM. It adds no Java classes. If a version differs, check explicit overrides and other imported BOMs with `mvn help:effective-pom`.

## Source and related guides

[`utils-all`](../all/README.md) · [`utils-id`](../id/README.md) · [`utils-commons`](../commons/README.md)
