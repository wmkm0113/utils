# utils-commons

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/commons/README_zh_TW.md)

**Java 11+** · `org.nervousync:utils-commons:1.5.0` · [從原始碼建置](../README_zh_TW.md#從原始碼建置與測試)

處理文字、二進位資料、日期、檔案與座標。其他 Nervousync 模組也透過這裡定義的介面提供擴充功能。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `StringUtils` / `CollectionUtils` | 編解碼 Base32 與 Base64、分割文字、驗證格式、轉換或合併集合。 |
| `RawUtils` / `ConvertUtils` | 依位元組位移讀寫基本型別。位元組順序須符合檔案格式。 |
| `FileUtils` / `IOUtils` / `DataFile` | 讀取本機檔案、複製串流，並為封存檔讀取器提供可定位的資料來源。 |
| `DateTimeUtils` / `LocationUtils` | 解析日期、轉換 DOS 時間戳記，在 GPS、GCJ-02 與 BD-09 之間轉換座標並計算距離。 |
| `ClassUtils` / `ReflectionUtils` / `BeanUtils` | 檢視類別與欄位、複製物件屬性，並透過預設實作轉換 XML 與 JSON。 |
| `LoggerUtils` / `MultilingualUtils` | 取得日誌記錄器與訊息代理，按需加入日誌設定或訊息格式化實作。 |
| `DigestUtils` / `CryptoUtils` | 使用摘要、加解密與校驗和介面。可用實作取決於類別路徑中的服務提供者。 |

## 安裝相依套件

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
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
    implementation("org.nervousync:utils-commons:1.5.0")
}
```

</details>

## 以 Base64 編解碼 UTF-8 識別碼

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 11 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

依序輸出 `QS00Mg==` 與 `A-42`。讀寫兩端都指定 UTF-8，確保位元組表示方式一致。

## 整合注意事項

基本轉換只需引入本模組。需要 YAML 時加入 `utils-beans`，需要 ICU 訊息時加入 `utils-i18n`。合併 JAR 時請保留 `META-INF/services`，讓 ServiceLoader 找到擴充實作。

呼叫 `LoggerUtils` 的記錄方法時，第一個參數應為呼叫模組或 `utils-commons` 已定義的非空白訊息 Key。若輸出原始 Key，請檢查建立記錄器時傳入的類別，並參閱[資源套件指南](../i18n/README_zh_TW.md)。

## 原始碼與相關指南

[StringUtils](src/main/java/org/nervousync/utils/commons/StringUtils.java) · [RawUtils](src/main/java/org/nervousync/utils/commons/RawUtils.java) · [DateTimeUtils](src/main/java/org/nervousync/utils/commons/DateTimeUtils.java) · [LocationUtils](src/main/java/org/nervousync/utils/commons/LocationUtils.java) · [BeanUtils](src/main/java/org/nervousync/utils/beans/BeanUtils.java) · [LoggerUtils](src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [DataFile](src/main/java/org/nervousync/archive/DataFile.java) · [CollectionTest](src/test/java/org/nervousync/test/commons/CollectionTest.java) · [RawTest](src/test/java/org/nervousync/test/commons/RawTest.java) · [LocationTest](src/test/java/org/nervousync/test/commons/LocationTest.java) · [StringTest](src/test/java/org/nervousync/test/commons/StringTest.java)

[`utils-beans`](../beans/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)
