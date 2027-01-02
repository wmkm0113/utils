# utils-commons

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/commons/README.md)

**Java 17+** · `org.nervousync:utils-commons:2.0.0-SNAPSHOT`

Use the common APIs for text, binary records, dates, files and coordinates. This module also defines the extension points used by other Nervousync libraries.

## What the module provides

| API or component | Usage |
|---|---|
| `StringUtils` / `CollectionUtils` | Encode Base32 or Base64, split delimited text, validate formats and convert or merge collections. |
| `RawUtils` / `ConvertUtils` | Read and write primitive values at byte offsets. Match the byte order to the file format. |
| `FileUtils` / `IOUtils` / `DataFile` | Read local files, copy streams and expose seekable storage to archive readers. |
| `DateTimeUtils` / `LocationUtils` | Parse dates, convert DOS timestamps, transform GPS, GCJ-02 and BD-09 coordinates and calculate distance. |
| `ClassUtils` / `ReflectionUtils` / `BeanUtils` | Inspect classes and fields, copy bean properties and convert XML or JSON using the default provider. |
| `LoggerUtils` / `MultilingualUtils` | Look up loggers and message agents. Add providers for backend configuration or richer formatting. |
| `DigestUtils` / `CryptoUtils` | Access digest, cipher and checksum adapters. The available implementations depend on the providers on the classpath. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "commons" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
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
    implementation("org.nervousync:utils-commons:2.0.0-SNAPSHOT")
}
```

</details>

## Round-trip a UTF-8 identifier through Base64

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.charset.StandardCharsets;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        byte[] payload = "A-42".getBytes(StandardCharsets.UTF_8);
        String encoded = StringUtils.base64Encode(payload);
        byte[] decoded = StringUtils.base64Decode(encoded);
        System.out.println(encoded);
        System.out.println(new String(decoded, StandardCharsets.UTF_8));
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The two lines are `QS00Mg==` and `A-42`. Using UTF-8 on both sides keeps the byte representation consistent.

## Integration notes

Start with this artifact for basic conversions. Add `utils-beans` for YAML or `utils-i18n` for ICU messages. Preserve `META-INF/services` when merging JARs so that ServiceLoader can discover those extensions.

Pass a message key as the first argument to `LoggerUtils` logging methods. Use a nonempty key from the calling module or `utils-commons`. For an unresolved key, check the logger’s owning class and the [bundle guide](../i18n/README.md).

## Source and related guides

[StringUtils](src/main/java/org/nervousync/utils/commons/StringUtils.java) · [RawUtils](src/main/java/org/nervousync/utils/commons/RawUtils.java) · [DateTimeUtils](src/main/java/org/nervousync/utils/commons/DateTimeUtils.java) · [LocationUtils](src/main/java/org/nervousync/utils/commons/LocationUtils.java) · [BeanUtils](src/main/java/org/nervousync/utils/beans/BeanUtils.java) · [LoggerUtils](src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [DataFile](src/main/java/org/nervousync/archive/DataFile.java) · [CollectionTest](src/test/java/org/nervousync/test/commons/CollectionTest.java) · [RawTest](src/test/java/org/nervousync/test/commons/RawTest.java) · [LocationTest](src/test/java/org/nervousync/test/commons/LocationTest.java) · [StringTest](src/test/java/org/nervousync/test/commons/StringTest.java)

[`utils-beans`](../beans/README.md) · [`utils-i18n`](../i18n/README.md) · [`utils-security`](../security/README.md) · [`utils-log4j`](../log4j/README.md)
