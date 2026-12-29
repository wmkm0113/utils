# utils-all

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml)

**Java 11+** · `org.nervousync:utils-all:1.4.0`

應用程式同時使用多個 Nervousync 模組時，可引入這個整合 JAR。Maven Shade 彙整專案類別並合併服務註冊檔，第三方程式庫仍由套件管理工具解析。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `utils-commons` / `beans` / `i18n` / `config` | 整合基礎介面、物件轉換、訊息資源與設定管理功能。 |
| `archive` / `image` / `office` | 沿用各模組原有的套件名稱處理封存檔、條碼、影像與試算表。 |
| `id` / `security` / `net` / `mail` | 產生識別碼、載入服務實作、建立請求並設定郵件用戶端。 |
| `META-INF/services` | Shade 合併服務宣告、Schema 對應與多語系資源。應用程式再次封裝後請檢查這些檔案。 |

## 整合 JAR 內含的模組

[`utils-beans`](../beans/README_zh_TW.md) · [`utils-commons`](../commons/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-net`](../net/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md) · [`utils-office`](../office/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md) · [`utils-image`](../image/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md)

## 安裝相依套件

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-all</artifactId>
    <version>1.4.0</version>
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
    implementation("org.nervousync:utils-all:1.4.0")
}
```

</details>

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 11 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

輸出 JSON 的 `id` 欄位會包含新產生的 UUID。範例同時驗證產生器探索與物件轉換功能。

## 整合注意事項

整合套件與個別模組請擇一使用，避免類別重複。如果只需統一版本，可匯入 `utils-bom`。使用 Servlet 工具時由執行環境提供 Jakarta Servlet API。

## 原始碼與相關指南

[IDUtils](../id/src/main/java/org/nervousync/utils/id/IDUtils.java) · [BeanUtils](../commons/src/main/java/org/nervousync/utils/beans/BeanUtils.java)

[`utils-bom`](../bom/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)
