# utils-office

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/office/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-office:2.0.0-SNAPSHOT`

透過 Apache POI 讀取 XLS 與 XLSX 活頁簿，選擇工作表及列範圍後，將結果寫入檔案或輸出串流。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `excelRowsCount` / `sheetExists` | 讀取列數，在載入儲存格資料前檢查必要的工作表。 |
| `readExcel` | 讀取整份活頁簿時依工作表名稱建立對應表，單表則回傳字串列清單。使用輸入串流時須指定副檔名。 |
| `UserModelReaderImpl` / `EventModelReaderImpl` | XLS 使用使用者模型，XLSX 使用事件解析。限制讀取列範圍能縮小回傳的集合。 |
| `newWriter` / `sheetWriter` | 開啟既有活頁簿，路徑不存在時建立新檔。依名稱選擇工作表，用從 0 起算的 `writeData` 或 `appendData` 寫入。 |
| `ExcelWriter.write` | 寫入目標路徑或指定的 OutputStream。關閉活頁簿前請明確呼叫寫入方法。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "office" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)。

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

## 寫入兩列，再讀回訂單編號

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

輸出 `A-42` 後刪除範例活頁簿與暫存目錄。

## 整合注意事項

新增活頁簿請使用尚不存在的路徑，既有空檔也會被當成活頁簿開啟。讀取結果是文字，匯出編號時請明確保留前置零等格式。

讀取上傳的活頁簿可呼叫 `OfficeUtils.readExcel(input, "xlsx")`。統計列數時參數順序相反，請使用 `OfficeUtils.excelRowsCount("xlsx", input)`。每次操作請重新開啟輸入串流，並用 try-with-resources 關閉。

## 原始碼與相關指南

[OfficeUtils](src/main/java/org/nervousync/utils/office/OfficeUtils.java) · [ExcelReader](src/main/java/org/nervousync/office/excel/ExcelReader.java) · [ExcelWriter](src/main/java/org/nervousync/office/excel/ExcelWriter.java) · [SheetWriter](src/main/java/org/nervousync/office/excel/SheetWriter.java) · [EventModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/EventModelReaderImpl.java) · [UserModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/UserModelReaderImpl.java) · [OfficeTest](src/test/java/org/nervousync/test/office/OfficeTest.java)

[`utils-image`](../image/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)
