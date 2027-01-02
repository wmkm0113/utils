# utils-office

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/office/README.md)

**Java 17+** · `org.nervousync:utils-office:2.0.0-SNAPSHOT`

Read XLS or XLSX workbooks, select sheets and row ranges, then write results to a file or an output stream using the Apache POI integration.

## What the module provides

| API or component | Usage |
|---|---|
| `excelRowsCount` / `sheetExists` | Inspect row counts and check required sheet names before loading cell data. |
| `readExcel` | Read a workbook into a sheet-name map or a single sheet into rows of strings. Stream overloads require the file extension. |
| `UserModelReaderImpl` / `EventModelReaderImpl` | XLS uses the user model. XLSX uses event-driven parsing. Restrict the requested rows to limit the returned collection. |
| `newWriter` / `sheetWriter` | Open an existing workbook or create one for a new path. Select a sheet by name and use zero-based `writeData` or `appendData`. |
| `ExcelWriter.write` | Write to the configured path or supply an OutputStream. Explicitly write before closing the workbook. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "office" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md) · [`utils-log4j`](../log4j/README.md).

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-office</artifactId>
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
    implementation("org.nervousync:utils-office:2.0.0-SNAPSHOT")
}
```

</details>

## Write two rows and read back an order number

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.file.Files;
import java.util.List;
import org.nervousync.utils.office.OfficeUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var dir = Files.createTempDirectory("orders-");
        var file = dir.resolve("orders.xlsx");
        try {
            try (var book = OfficeUtils.newWriter(file.toString())) {
                var sheet = book.sheetWriter("Orders");
                sheet.writeData(0, List.of("ID", "Status"));
                sheet.writeData(1, List.of("A-42", "Ready"));
                book.write();
            }
            var rows = OfficeUtils.readExcel(file.toString(), "Orders");
            System.out.println(rows.get(1).get(0));
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The example prints `A-42`, then removes the workbook and its temporary directory.

## Integration notes

Use a new path for a new workbook. An empty file that already exists will be opened as a workbook. Reading returns text, so preserve leading zeros and other business formatting explicitly when exporting identifiers.

For an uploaded workbook, call `OfficeUtils.readExcel(input, "xlsx")`. To count rows, the arguments are reversed in `OfficeUtils.excelRowsCount("xlsx", input)`. Open a fresh stream for each operation and close it with try-with-resources.

## Source and related guides

[OfficeUtils](src/main/java/org/nervousync/utils/office/OfficeUtils.java) · [ExcelReader](src/main/java/org/nervousync/office/excel/ExcelReader.java) · [ExcelWriter](src/main/java/org/nervousync/office/excel/ExcelWriter.java) · [SheetWriter](src/main/java/org/nervousync/office/excel/SheetWriter.java) · [EventModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/EventModelReaderImpl.java) · [UserModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/UserModelReaderImpl.java) · [OfficeTest](src/test/java/org/nervousync/test/office/OfficeTest.java)

[`utils-image`](../image/README.md) · [`utils-archive`](../archive/README.md) · [`utils-log4j`](../log4j/README.md)
