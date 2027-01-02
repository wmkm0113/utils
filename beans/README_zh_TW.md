# utils-beans

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/beans/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-beans:2.0.0-SNAPSHOT`

當 JSON API 與 YAML 設定檔描述相同資料時，可共用一個 JavaBean。本模組提供 BeanConverter 實作，由 BeanUtils 在執行時載入。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `BeanUtils.objectToString` / `stringToObject` | 使用 StringType 選擇 JSON、YAML 或 XML。Jackson 處理 JSON 與 YAML，XML 交由預設轉換器處理。 |
| `streamToList` / `streamToMap` | 從串流讀取指定元素類別的清單，或讀取 JSON、YAML 對應表。清單請傳入元素類別。 |
| `BeanProperty` / `DataTransfer` | 對應不同類別的屬性，並為數值、日期、巢狀物件或二進位欄位選擇轉接器。 |
| `OutputConfig` / `Signature` | 宣告輸出格式與簽章欄位。讀取含簽章的物件時須檢查回傳值，驗證失敗可能回傳 null。 |
| `mdToHtml` | 透過 BeanUtils 呼叫 Flexmark，將 Markdown 轉為 HTML。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "beans" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-beans</artifactId>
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
    implementation("org.nervousync:utils-beans:2.0.0-SNAPSHOT")
}
```

</details>

## 讀取 JSON 訂單並驗證 YAML 雙向轉換

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.enumerations.beans.StringType;
import org.nervousync.utils.beans.BeanUtils;

public class Demo {
    public static class Order {
        private String id;
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
    }

    public static void main(String[] args) throws Exception {
        Order item = BeanUtils.stringToObject("{\"id\":\"A-42\"}", StringType.JSON, Order.class);
        String yaml = BeanUtils.objectToString(item, StringType.YAML);
        Order copy = BeanUtils.stringToObject(yaml, StringType.YAML, Order.class);
        if (!"A-42".equals(copy.getId())) throw new AssertionError(yaml);
        System.out.println(copy.getId());
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

重新讀取 YAML 取得新的 Order，輸出 `A-42`。請比對業務欄位，避免依賴 YAML 的空白與換行。

## 整合注意事項

入口仍是 commons 中的 `org.nervousync.utils.beans.BeanUtils`。若 YAML 只在封裝後失效，請檢查最終 JAR 中的 `META-INF/services/org.nervousync.beans.converter.BeanConverter`。

此版本使用 Jackson 3，移轉應用程式時請檢查 Jackson 2 的匯入。

## 原始碼與相關指南

[EnhanceBeanConverterImpl](src/main/java/org/nervousync/beans/converter/impl/EnhanceBeanConverterImpl.java) · [OutputConfig](src/main/java/org/nervousync/annotations/beans/OutputConfig.java) · [Signature](src/main/java/org/nervousync/annotations/beans/Signature.java) · [BeanTest](src/test/java/org/nervousync/test/beans/BeanTest.java) · [BeanConverterTest](src/test/java/org/nervousync/test/beans/BeanConverterTest.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md)
