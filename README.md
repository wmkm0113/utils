# Nervousync Utils

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)

[![CI](https://github.com/wmkm0113/utils/actions/workflows/ci.yml/badge.svg?branch=release%2F1.x)](https://github.com/wmkm0113/utils/actions/workflows/ci.yml?query=branch%3Arelease%2F1.x)
![Java 11+](https://img.shields.io/badge/Java-11%2B-2563eb)
![Maven Central](https://img.shields.io/maven-central/v/org.nervousync/utils-bom?filter=1.*&strategy=highestVersion&label=Release)
![Snapshot](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fcentral.sonatype.com%2Frepository%2Fmaven-snapshots%2Forg%2Fnervousync%2Futils-bom%2Fmaven-metadata.xml&filter=1.*-SNAPSHOT&strategy=highestVersion&label=Snapshot&color=orange)
[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-208460)](LICENSE)

**Modular Java libraries for ZIP and TAR archives, multilingual error messages and application configuration.**

Rename a report inside a ZIP and undo the change before publishing it. Show the same order error in English, Simplified Chinese and Traditional Chinese. Both examples run in a plain Java application without a framework.

[Choose a version](#choose-a-version) · [Try the ZIP demo](#quick-start--rename-a-zip-entry-and-roll-it-back) · [Localize an error](#one-error-code-three-locales) · [Browse modules](#modules) · [Archive guide](archive/README.md)

## Choose a version

Use the Java 11 release line for existing 1.x applications. For the Java 17+ development line, choose `mainline`. Both branches use this repository.

| Branch | Series | Minimum JDK | CI JDKs | Release or snapshot |
|---|---|---|---|---|
| **`release/1.x`** (here) | 1.x | 11 | 11, 17, 21 | `1.5.0` |
| [`mainline`](https://github.com/wmkm0113/utils/blob/mainline/README.md) | 2.x | 17 | 17, 21, 25 | `2.0.0-SNAPSHOT` |

**1.5.0 is the latest 1.x release.** The examples use [utils-archive 1.5.0](https://central.sonatype.com/artifact/org.nervousync/utils-archive/1.5.0). For multiple libraries, import [utils-bom 1.5.0](https://central.sonatype.com/artifact/org.nervousync/utils-bom/1.5.0) to keep their versions aligned.

## Quick start · Rename a ZIP entry and roll it back

The key step is an edit session. For the temporary ZIP in this example, cancelling the rename takes two calls.

```java
try (var zip = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"),
                                   ZipOptions.newBuilder().build())) {
    zip.renameEntry("draft.csv", "annual.csv");
    zip.rollback();
}
```

<details>
<summary>Run the full example · Maven, Java source and command</summary>

In an empty directory, create `pom.xml` and `src/main/java/ZipDemo.java`. Use Maven 3.9+ for this example. The program creates and deletes its own temporary ZIP.

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>example</groupId>
  <artifactId>utils-demo</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>11</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-archive</artifactId>
      <version>1.5.0</version>
    </dependency>
  </dependencies>
</project>
```

**`ZipDemo.java`**

```java
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.zip.ZipOptions;

public class ZipDemo {
    public static void main(String[] args) throws Exception {
        Path path = Files.createTempFile("reports-", ".zip");
        try {
            try (var out = new ZipOutputStream(Files.newOutputStream(path))) {
                out.putNextEntry(new ZipEntry("draft.csv"));
                out.write(42);
                out.closeEntry();
            }
            byte[] original = Files.readAllBytes(path);
            try (var zip = edit(path)) {
                zip.renameEntry("draft.csv", "annual.csv");
                zip.rollback();
            }
            if (!Arrays.equals(original, Files.readAllBytes(path))) {
                throw new AssertionError("Rollback changed the archive");
            }
            System.out.println("PASS rollback");

            try (var zip = edit(path)) {
                zip.renameEntry("draft.csv", "annual.csv");
            }
            try (var zip = new ZipFile(path.toFile())) {
                var entry = zip.getEntry("annual.csv");
                if (entry == null || zip.getEntry("draft.csv") != null
                        || zip.getInputStream(entry).read() != 42) {
                    throw new AssertionError("Rename failed");
                }
                System.out.println("PASS draft.csv -> annual.csv");
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }

    static ArchiveFile edit(Path path) throws Exception {
        return ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"),
                                   ZipOptions.newBuilder().build());
    }
}
```

Run from the directory containing the demo POM.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=ZipDemo"
```

</details>

Expected output

```text
PASS rollback
PASS draft.csv -> annual.csv
```

The first edit calls `rollback()` and compares the archive byte for byte. The second commits when the writable session closes. The JDK then checks the new name and content. **Call `rollback()` before closing if you want to cancel.** Allow temporary space for rewriting. This tiny example reads all bytes into memory.

[ZIP and TAR guide](archive/README.md) · [Rename tests](archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [Commit and cancellation tests](archive/src/test/java/org/nervousync/archive/zip/ZipWorkflowAcceptanceTest.java)

## One error code, three locales

Copy only the POM from the full ZIP example into a new directory. In the copy, replace `utils-archive` with `utils-i18n` and keep the version. Save the next two files as UTF-8.

**`src/main/resources/META-INF/i18n/Resources.json`**

```json
{
  "groupId": "example",
  "bundle": "orders",
  "alias": {"en": "en-US"},
  "errors": {"0x1001": "order.missing"},
  "messages": {
    "en-US": {"order.missing": {"pattern": "Order {0} was not found."}},
    "zh-CN": {"order.missing": {"pattern": "未找到订单 {0}。"}},
    "zh-TW": {"order.missing": {"pattern": "找不到訂單 {0}。"}}
  }
}
```

**`src/main/java/Orders.java`**

```java
import org.nervousync.utils.i18n.MultilingualUtils;

public class Orders {
    public static void main(String[] args) {
        var orders = MultilingualUtils.newAgent("example", "orders");
        for (String lang : new String[]{"en", "zh-CN", "zh-TW"}) {
            System.out.println(orders.errorMessage(0x1001L, lang, "A-42"));
        }
    }
}
```

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Orders"
```

```text
Order A-42 was not found.
未找到订单 A-42。
找不到訂單 A-42。
```

## More examples

### Generate IDs

With `org.nervousync:utils-id:1.5.0`, import `org.nervousync.utils.id.IDUtils` and call these methods inside your application.

```java
System.out.println(IDUtils.UUIDv7());
System.out.println(IDUtils.ULID());
System.out.println(IDUtils.CUIDv2());
```

### Load application settings

With `utils-config`, initialize `ConfigureManager` once at startup. For a class annotated with `@OutputConfig`, handle a missing configuration explicitly. Here `AppSettings` stands for your own class.

```java
ConfigureManager.initialize();
var settings = ConfigureManager.getInstance()
        .readConfigure(AppSettings.class)
        .orElseThrow(() -> new IllegalStateException("Missing settings"));
```

For fields marked `@Password`, register the matching security configuration with `SecureFactory` first. [ConfigureManager](config/src/main/java/org/nervousync/configs/ConfigureManager.java) · [StartupManager](config/src/main/java/org/nervousync/launcher/StartupManager.java)

## Modules

All modules use the `org.nervousync` group. Choose the artifact that matches your task.

| Artifact | What you can do |
|---|---|
| [`utils-archive`](archive/README.md) | ZIP editing, rollback, split archives and TAR streams |
| [`utils-i18n`](i18n/README.md) | Localized errors, language aliases and ICU message formatting |
| [`i18n-maven-plugin`](i18n-maven-plugin/README.md) | Generate bundle metadata and JSON messages at build time |
| [`utils-config`](config/README.md) | Configuration files and application startup tasks |
| [`utils-id`](id/README.md) | UUID v1–v7, ULID, CUID, Snowflake, NanoID and SparkID |
| [`utils-commons`](commons/README.md) | Files, byte conversion, coordinates and SPI interfaces |
| [`utils-beans`](beans/README.md) | JavaBean mapping and XML, JSON and YAML conversion |
| [`utils-security`](security/README.md) | Password hashing, signatures, certificates, HOTP and TOTP |
| [`utils-net`](net/README.md) | HTTP, REST, SOAP, SMB, SNMP and JMX |
| [`utils-mail`](mail/README.md) | Send and read email, manage folders and flags |
| [`utils-markdown`](markdown/README.md) | Render Markdown tables, tasks and headings as HTML |
| [`utils-office`](office/README.md) | Read and write XLS and XLSX workbooks |
| [`utils-image`](image/README.md) | Image resizing, watermarks, barcodes and QR codes |
| [`utils-log4j`](log4j/README.md) | Log4j 2 configuration provider |
| [`utils-bom`](bom/README.md) | Align Maven and Gradle dependency versions |
| [`utils-all`](all/README.md) | Combined distribution for applications using multiple modules |
| [`utils-zip`](zip/README.md) | Legacy Maven relocation to `utils-archive` |

Version `1.5.0` includes `utils-markdown` in both the BOM and `utils-all`. Configure `i18n-maven-plugin` separately under `build/plugins` with its own version, `1.0.0`.

**Migrating from `utils-zip`?** Since 1.4.0, depend on `utils-archive`. The legacy `org.nervousync.zip` API remains in 1.x. Use `org.nervousync.archive` for new code. Keep the option classes of the two APIs separate.

## Using several modules

Import the BOM once and declare the modules you need.

<details>
<summary>Maven</summary>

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
    <artifactId>utils-archive</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-i18n</artifactId>
  </dependency>
</dependencies>
```

</details>

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenCentral()
}
dependencies {
    implementation(platform("org.nervousync:utils-bom:1.5.0"))
    implementation("org.nervousync:utils-archive")
    implementation("org.nervousync:utils-i18n")
}
```

</details>

## How modules fit together

`utils-commons` loads providers through Java SPI. Adding a module supplies an implementation. When packaging a single JAR, merge `META-INF/services` entries and check that the language resources survive packaging.

```mermaid
flowchart LR
    A["utils-commons"] --> B["Java ServiceLoader"]
    B -->|BeanConverter| C["utils-beans"]
    B -->|MessageProvider| D["utils-i18n"]
    B -->|CryptoProvider| E["utils-security"]
    B -->|LogConfigurator| F["utils-log4j"]
```

## Examples in the test suite

[Bean mapping](beans/src/test/java/org/nervousync/test/beans/BeanTest.java) · [Coordinates](commons/src/test/java/org/nervousync/test/commons/LocationTest.java) · [ID generators](id/src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [HOTP / TOTP](security/src/test/java/org/nervousync/test/otp/OTPTest.java) · [Multilingual logging](i18n/src/test/java/org/nervousync/test/utils/MultilingualTest.java)

## Build and test this branch

Use JDK 11 or later. Run the Maven commands at the repository root.

```sh
git clone --branch release/1.x https://github.com/wmkm0113/utils.git
cd utils
mvn -B clean verify
```

If your Maven Central mirror has not synced `1.5.0` yet, install the BOM and the modules used in the examples locally. `-am` also builds their project dependencies.

```sh
mvn -pl archive,i18n,id,config,markdown,bom -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

For live mail tests, use an isolated test account. See the [`utils-mail`](mail/README.md) guide before providing mailbox settings.

## Contributing and support

We welcome translations, tests and pull requests. See [Contributing](CONTRIBUTING.md). For bugs, include the JDK, module version, a minimal example and the expected result in [GitHub Issues](https://github.com/wmkm0113/utils/issues). Report security issues privately using the [Security policy](SECURITY.md).

[Email the maintainer](mailto:wmkm0113@gmail.com?subject=bugs_and_features) · [Follow @wmkm0113](https://twitter.com/wmkm0113) · [Apache License 2.0](LICENSE)

<details>
<summary>Custom development and donations</summary>

For paid custom development, email [wmkm0113@gmail.com](mailto:wmkm0113@gmail.com?subject=payment_features) with the scope and budget. Estimates depend on the work involved. You can also support the project through donations.

- Bitcoin · `bc1q3nfj9gafu3x25ea260g7cyhh5s9gnx347tznsf`
- Ethereum · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`
- Solana · `4Fvujk8DEkVAtYwzim1vrobNm4s72Ra6Xrsu83v2hqE2`
- BNB · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`

</details>

If these examples helped, you can star [Nervousync Utils](https://github.com/wmkm0113/utils) to find the project again.
