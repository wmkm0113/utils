# utils-zip

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/archive/README_zh_TW.md)

**Java 11+** · `org.nervousync:utils-zip:1.5.0` · POM · [從原始碼建置](../README_zh_TW.md#從原始碼建置與測試)

此目錄保存 `org.nervousync:utils-zip` 的移轉 POM。自 1.4.0 起應直接引入 `org.nervousync:utils-archive`。本目錄沒有獨立的 Java 原始碼。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `distributionManagement.relocation` | Maven 讀取舊座標後會解析替代模組。直接修改相依宣告可移除移轉警告。 |
| `org.nervousync.zip` | 舊類別位於 1.x 的 archive 模組中，可先切換相依套件座標，再逐步移轉 API。 |
| `org.nervousync.archive` | 新程式碼請使用 ArchiveFile、LocalDataFile 與 `org.nervousync.archive.zip.ZipOptions`，並一併替換舊版的選項與標頭類別。 |

## 安裝相依套件

建置檔請使用以下替代座標。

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

## 用新介面列出封存項目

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 11 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

JDK 建立暫存範例，新讀取器輸出 `[orders.csv]`，接著刪除暫存 ZIP。

## 整合注意事項

升級至 2.x 前，請替換剩餘的 `org.nervousync.zip` 匯入，使用具代表性的封存檔檢查密碼編碼、分割格式、重名路徑，以及編輯時的提交與復原行為。

## 原始碼與相關指南

[ArchiveFile](../archive/src/main/java/org/nervousync/archive/ArchiveFile.java) · [ZipOptions](../archive/src/main/java/org/nervousync/archive/zip/ZipOptions.java) · [ZipEntryRenameTest](../archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [ZipTest](../archive/src/test/java/org/nervousync/test/zip/ZipTest.java)

[`utils-archive`](../archive/README_zh_TW.md)
