# utils-zip

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/archive/README.md)

**Java 11+** · `org.nervousync:utils-zip:1.5.0` · POM · [Build from source](../README.md#build-and-test-this-branch)

This directory contains the relocation POM for `org.nervousync:utils-zip`. Starting at 1.4.0, use `org.nervousync:utils-archive`. This directory has no Java sources of its own.

## What the module provides

| API or component | Usage |
|---|---|
| `distributionManagement.relocation` | Maven reads the old coordinates and resolves the replacement artifact. Update the dependency declaration to remove the relocation warning. |
| `org.nervousync.zip` | Legacy classes live in the 1.x archive module. Updating coordinates can be a separate step from changing the API. |
| `org.nervousync.archive` | Start new code with ArchiveFile, LocalDataFile and `org.nervousync.archive.zip.ZipOptions`. Replace legacy option and header types together. |

## Installation

Use these replacement coordinates in your build.

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-archive</artifactId>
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
    implementation("org.nervousync:utils-archive:1.5.0")
}
```

</details>

## List entries with the replacement API

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.zip.ZipOptions;

public class Demo {
    public static void main(String[] args) throws Exception {
        var path = Files.createTempFile("migration-", ".zip");
        try {
            try (var out = new ZipOutputStream(Files.newOutputStream(path))) {
                out.putNextEntry(new ZipEntry("orders.csv"));
                out.closeEntry();
            }
            try (var zip = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "r"),
                                               ZipOptions.newBuilder().build())) {
                System.out.println(zip.entryList());
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 11 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The JDK creates a temporary sample. The new reader prints `[orders.csv]` and the example deletes the temporary ZIP.

## Integration notes

Before moving to 2.x, remove remaining `org.nervousync.zip` imports and test with representative archives. Recheck password encoding, split layout, duplicate paths and the commit or rollback behavior for edits.

## Source and related guides

[ArchiveFile](../archive/src/main/java/org/nervousync/archive/ArchiveFile.java) · [ZipOptions](../archive/src/main/java/org/nervousync/archive/zip/ZipOptions.java) · [ZipEntryRenameTest](../archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [ZipTest](../archive/src/test/java/org/nervousync/test/zip/ZipTest.java)

[`utils-archive`](../archive/README.md)
