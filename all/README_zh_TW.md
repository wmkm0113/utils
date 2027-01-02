# utils-all

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/all/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-all:2.0.0-SNAPSHOT`

應用程式同時使用多個 Nervousync 模組時，可引入這個整合 JAR。Maven Shade 彙整專案類別並合併服務註冊檔，第三方程式庫仍由套件管理工具解析。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `utils-commons` / `beans` / `i18n` / `config` | 整合基礎介面、物件轉換、訊息資源與設定管理功能。 |
| `archive` / `image` / `office` | 沿用各模組原有的套件名稱處理封存檔、條碼、影像與試算表。 |
| `markdown` | 使用 `MarkdownUtils` 將 Markdown 表格、工作清單及行內格式轉成 HTML。 |
| `id` / `security` / `net` / `mail` | 產生識別碼、載入服務實作、建立請求並設定郵件用戶端。 |
| `META-INF/services` | Shade 合併服務宣告、Schema 對應與多語系資源。應用程式再次封裝後請檢查這些檔案。 |

## 整合 JAR 內含的模組

[`utils-config`](../config/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-net`](../net/README_zh_TW.md) · [`utils-beans`](../beans/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md) · [`utils-markdown`](../markdown/README_zh_TW.md) · [`utils-office`](../office/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md) · [`utils-image`](../image/README_zh_TW.md) · [`utils-commons`](../commons/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md)

整合 JAR 已包含 [`utils-markdown`](../markdown/README_zh_TW.md)，可直接呼叫 `MarkdownUtils.markdownToHtml`。CommonMark 相關程式庫由 Maven 解析為外部相依套件。

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "all" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

`utils-all` 預設引入 Log4j API、Log4j Core 和 SLF4J 2 的日誌繫結 `log4j-slf4j2-impl`。使用 Log4j 2 時，只需加入以下相依套件。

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

## 排除預設日誌繫結

如果應用程式已使用 Logback 等其他 SLF4J 2 實作，請將上方的 `utils-all` 相依性宣告替換為以下設定。保留應用程式現有的日誌實作，只排除 `utils-all` 引入的 `log4j-slf4j2-impl`。內建的 `Log4jConfiguratorImpl` 仍需使用 `log4j-api` 和 `log4j-core`。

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

執行階段的類別路徑中應只保留一個 SLF4J 實作。排除規則只對經由 `utils-all` 的相依路徑生效。如果仍收到多個實作的警告，請檢查其他相依套件是否也引入了 `log4j-slf4j2-impl`。

## 產生識別碼並轉成 JSON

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

輸出 JSON 的 `id` 欄位會包含新產生的 UUID。範例同時驗證產生器探索與物件轉換功能。

## 整合注意事項

整合套件與個別模組請擇一使用，避免類別重複。如果只需統一版本，可匯入 `utils-bom`。使用 Servlet 工具時由執行環境提供 Jakarta Servlet API。

本分支的整合 JAR 將專案資源合併至 `org.nervousync:utils`。類別與資源一同封裝時，可用 `MultilingualUtils.newAgent(YourClass.class)` 找出資源。[BundleAccessTest](../all/src/test/java/org/nervousync/test/BundleAccessTest.java) 會分別驗證合併前後的查詢結果。

## 原始碼與相關指南

[IDUtils](../id/src/main/java/org/nervousync/utils/id/IDUtils.java) · [BeanUtils](../commons/src/main/java/org/nervousync/utils/beans/BeanUtils.java)

[`utils-bom`](../bom/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)
