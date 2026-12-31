# utils-i18n

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml)

**Java 17+** · `org.nervousync:utils-i18n:2.0.0-SNAPSHOT`

在 SDK、服務或命令列工具中，使用相同的業務錯誤代碼回傳在地化訊息。譯文集中於資源檔，呼叫端只需提供錯誤代碼、語系與參數。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `MultilingualUtils.newAgent` | 使用 groupId 與 bundle 選擇資源集，也可依類別尋找。 |
| `errors` / `errorMessage` | 將數字錯誤代碼對應到固定的訊息鍵，再依指定語系格式化譯文。 |
| `messages` / `findMessage` | 依鍵查找訊息。字串參數前請明確指定語系，例如 `findMessage("order.missing", "en-US", "A-42")`。 |
| `alias` / `MessageResource` | 將簡短的語言標籤對應至地區語系。ICU 樣板可依位置取值，也可使用 `arguments` 宣告的參數名稱。 |
| `I18nResourceTransformer` | 使用 Maven Shade 外掛程式合併資源時，請設定輸出的 groupId 與 bundle。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "i18n" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-i18n</artifactId>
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
    implementation("org.nervousync:utils-i18n:2.0.0-SNAPSHOT")
}
```

</details>

## 使用一個錯誤代碼顯示三種語系的訊息

`src/main/resources/META-INF/i18n/Resources.json` · UTF-8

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

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.i18n.MultilingualUtils;

public class Demo {
    public static void main(String[] args) {
        var orders = MultilingualUtils.newAgent("example", "orders");
        for (String lang : new String[]{"en", "zh-CN", "zh-TW"}) {
            System.out.println(orders.errorMessage(0x1001L, lang, "A-42"));
        }
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

```text
Order A-42 was not found.
未找到订单 A-42。
找不到訂單 A-42。
```

第一筆透過別名解析 `en`，後兩筆直接指定中文語系。三筆訊息都包含訂單編號。

## 整合注意事項

請注意 `Resources.json` 的大小寫。若只顯示錯誤代碼，請核對 groupId、bundle 與對應兩端的鍵名，並檢查最終 JAR 中的資源與 `META-INF/services/org.nervousync.i18n.MessageProvider`。

此版本使用 Jackson 3，移轉應用程式時請檢查 Jackson 2 的匯入。

## 原始碼與相關指南

[BundleResource](src/main/java/org/nervousync/beans/i18n/BundleResource.java) · [BundleMessage](src/main/java/org/nervousync/beans/i18n/BundleMessage.java) · [MessageResource](src/main/java/org/nervousync/i18n/impl/MessageResource.java) · [EnhanceMessageProviderImpl](src/main/java/org/nervousync/i18n/impl/EnhanceMessageProviderImpl.java) · [I18nResourceTransformer](src/main/java/org/nervousync/shade/resource/I18nResourceTransformer.java) · [MultilingualTest](src/test/java/org/nervousync/test/utils/MultilingualTest.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md)
