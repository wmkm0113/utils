# utils-log4j

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/log4j/README_zh_TW.md)

**Java 11+** · `org.nervousync:utils-log4j:1.5.0` · [從原始碼建置](../README_zh_TW.md#從原始碼建置與測試)

用 Java 設定根日誌層級並覆寫指定套件的層級。本模組將 commons 日誌 SPI 連接至 Log4j 2，並提供 SLF4J 繫結。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `LoggerUtils.initLoggerConfigure` | 設定根記錄器與主控台輸出，預設寫入標準輸出串流。 |
| `LoggerUtils.newLogger` | 建立套件層級的規則，與根層級一起傳入。例如只對訂單處理套件啟用 DEBUG。 |
| `initLoggerConfigure(basePath, …)` | 提供非空白的目錄路徑時，除了主控台，也會將日誌寫入該目錄的 `nervousync-log.log`。 |
| `Log4jConfiguratorImpl` | 建立 Log4j 設定並更新目前的 LoggerContext，相同環境中的其他記錄器也會受到影響。 |

## 安裝相依套件

1.x 將 `utils-commons` 標記為 provided。應用程式若要使用 LoggerUtils，須明確引入該套件。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
    <version>1.5.0</version>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-log4j</artifactId>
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
    implementation("org.nervousync:utils-log4j:1.5.0")
}
```

</details>

## 只為一個套件啟用偵錯輸出

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.enumerations.logger.LogLevel;
import org.nervousync.utils.logger.LoggerUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var rule = LoggerUtils.newLogger("example.orders", LogLevel.DEBUG);
        LoggerUtils.initLoggerConfigure(LogLevel.INFO, rule);
        var log = org.slf4j.LoggerFactory.getLogger("example.orders.Import");
        System.out.println(log.isDebugEnabled());
        log.debug("Order {} is ready", "A-42");
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 11 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

預期輸出 `true` 與一筆包含 `Order A-42 is ready` 的 DEBUG 日誌。根層級維持 INFO。

## 整合注意事項

請在啟動階段統一設定日誌。LoggerUtils 會選擇找到的第一個 LogConfigurator。若設定未生效，請檢查 `META-INF/services/org.nervousync.logger.LogConfigurator` 與實際的 SLF4J 繫結，避免並存多個後端。

呼叫 `LoggerUtils` 的記錄方法時，第一個參數應為呼叫模組或 `utils-commons` 已定義的非空白訊息 Key。若輸出原始 Key，請檢查建立記錄器時傳入的類別，並參閱[資源套件指南](../i18n/README_zh_TW.md)。

## 原始碼與相關指南

[Log4jConfiguratorImpl](src/main/java/org/nervousync/logger/impl/Log4jConfiguratorImpl.java) · [LogConfigurator](../commons/src/main/java/org/nervousync/logger/LogConfigurator.java) · [LoggerUtils](../commons/src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [LogLevel](../commons/src/main/java/org/nervousync/enumerations/logger/LogLevel.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md)
