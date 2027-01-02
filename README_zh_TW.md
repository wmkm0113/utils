# Nervousync Utils

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**

[![CI](https://github.com/wmkm0113/utils/actions/workflows/ci.yml/badge.svg?branch=mainline)](https://github.com/wmkm0113/utils/actions/workflows/ci.yml?query=branch%3Amainline)
![Java 17+](https://img.shields.io/badge/Java-17%2B-2563eb)
![Snapshot](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fcentral.sonatype.com%2Frepository%2Fmaven-snapshots%2Forg%2Fnervousync%2Futils-bom%2Fmaven-metadata.xml&strategy=highestVersion&label=Snapshot&color=orange)
[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-208460)](LICENSE)

**一套可依需求選用的 Java 模組，支援 ZIP 與 TAR 封存檔處理、多語系錯誤訊息及應用程式設定管理。**

交付報表前，你可以替 ZIP 裡的檔案重新命名，或復原這次變更。面對不同地區的使用者，只要一個訂單錯誤代碼，就能顯示英文、簡體中文與繁體中文訊息。兩個範例都能在一般 Java 程式中執行，無須啟動應用程式框架。

[選擇版本](#選擇版本) · [試用 ZIP 範例](#快速入門--在-zip-內重新命名並驗證復原結果) · [多語系錯誤代碼](#一個錯誤代碼三種語系的訊息) · [模組一覽](#模組一覽) · [封存檔指南](archive/README_zh_TW.md)

## 選擇版本

本分支開發 `2.0.0-SNAPSHOT`，最低需要 JDK 17。使用 JDK 11 的專案請選擇同一儲存庫的 `release/1.x` 分支。

| 分支 | 版本系列 | 最低 JDK | CI 測試 JDK | 發行版或快照版 |
|---|---|---|---|---|
| [`release/1.x`](https://github.com/wmkm0113/utils/blob/release/1.x/README_zh_TW.md) | 1.x | 11 | 11, 17, 21 | `1.5.0` |
| **`mainline`** （目前） | 2.x | 17 | 17, 21, 25 | `2.0.0-SNAPSHOT` |

執行範例前請先在本機建置 2.x 快照。Maven Central 徽章顯示已發行的 BOM 版本。使用正式版 `1.5.0` 請參閱 [1.x 快速入門](https://github.com/wmkm0113/utils/blob/release/1.x/README_zh_TW.md)。

## 快速入門 · 在 ZIP 內重新命名並驗證復原結果

範例會先建立暫存的 ZIP，再在編輯工作階段中呼叫兩個方法，重新命名後復原。

```java
try (var zip = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"),
                                   ZipOptions.newBuilder().build())) {
    zip.renameEntry("draft.csv", "annual.csv");
    zip.rollback();
}
```

<details>
<summary>展開完整範例 · Maven 設定、Java 原始碼與執行指令</summary>

複製本儲存庫後，在根目錄使用 JDK 17 或更新版本及 Maven，將範例所需的模組與 BOM 安裝到本機。此指令會略過測試與 Javadoc 產生作業。

```sh
mvn -pl "archive,i18n,id,config,markdown,bom" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

在空目錄中建立 `pom.xml` 與 `src/main/java/ZipDemo.java`。建議使用 Maven 3.9 或更新版本執行範例。程式會自行建立並刪除暫存的 ZIP 檔。

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>example</groupId>
  <artifactId>utils-demo</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>17</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-archive</artifactId>
      <version>2.0.0-SNAPSHOT</version>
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

請在範例的 `pom.xml` 所在目錄執行以下指令。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=ZipDemo"
```

</details>

預期輸出

```text
PASS rollback
PASS draft.csv -> annual.csv
```

第一次重新命名後呼叫 `rollback()`，逐位元組比對復原後的 ZIP 與原檔。第二次在關閉可寫入的工作階段時提交，再使用 JDK 檢查檔名與內容。**若要取消，請在關閉前明確呼叫 `rollback()`。** 請為重寫封存檔預留暫存空間。範例僅將小型測試檔完整讀入記憶體。

[ZIP 與 TAR 使用指南](archive/README_zh_TW.md) · [重新命名測試](archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [提交與取消測試](archive/src/test/java/org/nervousync/archive/zip/ZipWorkflowAcceptanceTest.java)

## 一個錯誤代碼，三種語系的訊息

建立空目錄，只將上述完整 ZIP 範例的 POM 複製到該目錄。再將 `utils-archive` 換成 `utils-i18n`，版本號維持不變。請以 UTF-8 儲存以下兩個檔案。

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

## 更多範例

### 將 Markdown 轉成 HTML

加入 [`utils-markdown`](markdown/README_zh_TW.md) 或 [`utils-all`](all/README_zh_TW.md)。以下範例將粗體文字轉成 HTML，並啟用原始 HTML 標籤跳脫。

```java
String html = org.nervousync.utils.md.MarkdownUtils.markdownToHtml("**Ready**", true);
System.out.print(html); // <p><strong>Ready</strong></p>
```

### 產生 ID

加入 `org.nervousync:utils-id:2.0.0-SNAPSHOT`，匯入 `org.nervousync.utils.id.IDUtils`，即可在方法內執行以下程式碼。

```java
System.out.println(IDUtils.UUIDv7());
System.out.println(IDUtils.ULID());
System.out.println(IDUtils.CUIDv2());
```

### 讀取應用程式設定

使用 `utils-config` 時，請在應用程式啟動時初始化一次 `ConfigureManager`。讀取標有 `@OutputConfig` 的設定類別時，請明確處理找不到設定的情況。範例中的 `AppSettings` 代表你自己的設定類別。

```java
ConfigureManager.initialize();
var settings = ConfigureManager.getInstance()
        .readConfigure(AppSettings.class)
        .orElseThrow(() -> new IllegalStateException("Missing settings"));
```

使用 `@Password` 標註欄位前，請先透過 `SecureFactory` 註冊對應的安全設定。 [ConfigureManager](config/src/main/java/org/nervousync/configs/ConfigureManager.java) · [StartupManager](config/src/main/java/org/nervousync/launcher/StartupManager.java)

## 模組一覽

所有模組都使用 `org.nervousync` 群組識別碼，可依需求選用相依套件。

| 模組 | 用途 |
|---|---|
| [`utils-archive`](archive/README_zh_TW.md) | ZIP 編輯與復原、分割封存檔、TAR 串流 |
| [`utils-i18n`](i18n/README_zh_TW.md) | 多語系錯誤代碼、語系別名與 ICU 訊息格式化 |
| [`i18n-maven-plugin`](i18n-maven-plugin/README_zh_TW.md) | 建置時產生資源套件中繼資料與多語系 JSON |
| [`utils-config`](config/README_zh_TW.md) | 設定檔讀寫與應用程式啟動項目管理 |
| [`utils-id`](id/README_zh_TW.md) | UUID v1–v7、ULID、CUID、Snowflake、NanoID 與 SparkID |
| [`utils-commons`](commons/README_zh_TW.md) | 檔案操作、位元組轉換、座標轉換與 SPI 介面 |
| [`utils-beans`](beans/README_zh_TW.md) | JavaBean 對應與 XML、JSON、YAML 轉換 |
| [`utils-security`](security/README_zh_TW.md) | 密碼雜湊、簽章、憑證、HOTP 與 TOTP |
| [`utils-net`](net/README_zh_TW.md) | HTTP、REST、SOAP、SMB、SNMP 與 JMX |
| [`utils-mail`](mail/README_zh_TW.md) | 收發電子郵件、管理資料夾與郵件旗標 |
| [`utils-markdown`](markdown/README_zh_TW.md) | 將 Markdown 表格、工作清單與標題轉成 HTML |
| [`utils-office`](office/README_zh_TW.md) | 讀寫 XLS 與 XLSX 活頁簿 |
| [`utils-image`](image/README_zh_TW.md) | 影像縮放、浮水印、條碼與 QR Code |
| [`utils-log4j`](log4j/README_zh_TW.md) | Log4j 2 日誌設定 |
| [`utils-bom`](bom/README_zh_TW.md) | 統一 Maven 與 Gradle 相依套件版本 |
| [`utils-all`](all/README_zh_TW.md) | 適用於多模組應用程式的整合套件 |

BOM 已管理 `utils-markdown` 的版本。使用 `utils-all` 時已包含 Markdown 功能，無須重複加入相依套件。請在 `build/plugins` 下設定 `i18n-maven-plugin`。

**從 1.x 升級**　將 `utils-zip` 換成 `utils-archive`，並移轉至 `org.nervousync.archive`。2.x 已移除 `org.nervousync.zip` 舊套件。請一併檢查 record 存取方法，例如 `ArchiveDescriptor.getFormat()` 已改為 `format()`。

## 同時使用多個模組

匯入一次 BOM，再宣告實際需要的模組。

<details>
<summary>Maven</summary>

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
    <artifactId>utils-archive</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-i18n</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-markdown</artifactId>
  </dependency>
</dependencies>
```

</details>

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}
dependencies {
    implementation(platform("org.nervousync:utils-bom:2.0.0-SNAPSHOT"))
    implementation("org.nervousync:utils-archive")
    implementation("org.nervousync:utils-i18n")
    implementation("org.nervousync:utils-markdown")
}
```

</details>

## 模組如何搭配使用

`utils-commons` 透過 Java SPI 載入服務提供者。加入擴充模組即可提供對應的實作。封裝為單一 JAR 時，請合併 `META-INF/services` 中的服務宣告，並確認多語系資源完整保留。

```mermaid
flowchart LR
    A["utils-commons"] --> B["Java ServiceLoader"]
    B -->|BeanConverter| C["utils-beans"]
    B -->|MessageProvider| D["utils-i18n"]
    B -->|CryptoProvider| E["utils-security"]
    B -->|LogConfigurator| F["utils-log4j"]
```

## 更多用法與測試

[物件對應](beans/src/test/java/org/nervousync/test/beans/BeanTest.java) · [座標轉換](commons/src/test/java/org/nervousync/test/commons/LocationTest.java) · [ID 產生器](id/src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [HOTP / TOTP](security/src/test/java/org/nervousync/test/otp/OTPTest.java) · [多語系日誌](i18n/src/test/java/org/nervousync/test/utils/MultilingualTest.java)

## 從原始碼建置與測試

使用 JDK 17 或更新版本，在儲存庫根目錄執行 Maven 指令。

```sh
git clone --branch mainline https://github.com/wmkm0113/utils.git
cd utils
mvn -B clean verify
```

若要在獨立專案執行以上範例，請安裝 BOM 與對應模組。`-am` 會一併建置儲存庫內的相依模組。

```sh
mvn -pl archive,i18n,id,config,markdown,bom -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

郵件整合測試會操作信箱。設定前請參閱 [`utils-mail`](mail/README_zh_TW.md)，使用獨立測試帳號。

## 參與貢獻及支援

歡迎提交翻譯、測試與程式碼改進，請參閱[貢獻指南](CONTRIBUTING.md)。在 [GitHub Issues](https://github.com/wmkm0113/utils/issues) 回報問題時，請附上 JDK、模組版本、最小重現範例與預期結果。安全性問題請依照[安全性問題回報指南](SECURITY_zh_TW.md)私下回報。

[聯絡維護者](mailto:wmkm0113@gmail.com?subject=bugs_and_features) · [追蹤 @wmkm0113](https://twitter.com/wmkm0113) · [Apache License 2.0](LICENSE)

<details>
<summary>客製化開發與捐款</summary>

如需付費客製化開發，請將需求與預算寄至 [wmkm0113@gmail.com](mailto:wmkm0113@gmail.com?subject=payment_features)。費用依工作量評估。也歡迎透過以下地址捐款。

- Bitcoin · `bc1q3nfj9gafu3x25ea260g7cyhh5s9gnx347tznsf`
- Ethereum · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`
- Solana · `4Fvujk8DEkVAtYwzim1vrobNm4s72Ra6Xrsu83v2hqE2`
- BNB · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`

</details>

如果範例對你有幫助，歡迎到 [Nervousync Utils](https://github.com/wmkm0113/utils) 按下 Star，方便日後查閱。
