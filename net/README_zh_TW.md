# utils-net

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/net/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-net:2.0.0-SNAPSHOT`

建立 HTTP 請求、串接遠端服務及處理網路檔案。範例將建立請求與傳送請求分開，可離線執行。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `RequestInfo.builder` | 設定 URL、方法、逾時、標頭、Cookie、代理伺服器、查詢參數與上傳內容。 |
| `RequestUtils` | 用 `sendRequest` 指定回應型別，或用 `sendAsyncRequest` 傳入 JDK 回應處理器。也能處理查詢字串及 Servlet 請求屬性。 |
| `ServiceUtils` / `CookieUtils` | 建立 SOAP 與 REST 用戶端，或在 Servlet 應用程式中管理 Cookie。 |
| `IPUtils` | 轉換子網路遮罩、IPv4 與 IPv6 表示法、位元組陣列及數值。 |
| `EnhanceFileUtils` / `SambaDataFile` | 複製、分割及合併檔案，或將可定位的 SMB 資料來源傳給封存檔介面。 |
| `SNMPUtils` / `JMXUtils` | 排程 SNMP 監控工作並註冊或取消註冊 JMX MBean。結束時呼叫 `SNMPUtils.destroy()` 釋放監控資源。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "net" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md) · [`utils-beans`](../beans/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-net</artifactId>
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
    implementation("org.nervousync:utils-net:2.0.0-SNAPSHOT")
}
```

</details>

## 離線建立請求並轉換遮罩

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.beans.request.RequestInfo;
import org.nervousync.enumerations.web.HttpMethodOption;
import org.nervousync.utils.net.IPUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var request = RequestInfo.builder(HttpMethodOption.GET)
                .requestUrl("https://example.org/orders")
                .addParameter("page", new String[]{"1"})
                .build();
        System.out.println(request.getRequestUrl());
        System.out.println(IPUtils.CIDRToNetmask(24));
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

輸出的 URL 仍為 `https://example.org/orders`，參數另行儲存。第二行是 `255.255.255.0`。

## 整合注意事項

Jakarta Servlet 使用 provided 範圍，使用 Servlet 輔助方法時須由容器或應用程式提供 API。實際逾時及服務認證資料由呼叫端設定。

## 原始碼與相關指南

[RequestInfo](src/main/java/org/nervousync/beans/request/RequestInfo.java) · [RequestUtils](src/main/java/org/nervousync/utils/net/RequestUtils.java) · [ServiceUtils](src/main/java/org/nervousync/utils/net/ServiceUtils.java) · [IPUtils](src/main/java/org/nervousync/utils/net/IPUtils.java) · [EnhanceFileUtils](src/main/java/org/nervousync/utils/net/EnhanceFileUtils.java) · [SambaDataFile](src/main/java/org/nervousync/archive/data/SambaDataFile.java) · [SNMPUtils](src/main/java/org/nervousync/utils/net/SNMPUtils.java) · [JMXUtils](src/main/java/org/nervousync/utils/net/JMXUtils.java) · [RequestTest](src/test/java/org/nervousync/test/net/RequestTest.java) · [IPTest](src/test/java/org/nervousync/test/net/IPTest.java) · [SNMPTest](src/test/java/org/nervousync/test/net/SNMPTest.java)

[`utils-archive`](../archive/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md)
