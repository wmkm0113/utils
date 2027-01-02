# utils-mail

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/mail/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-mail:2.0.0-SNAPSHOT`

分別設定收發服務，使用可關閉的用戶端建立郵件、依資料夾與 UID 讀取郵件及更新旗標。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `MailConfigBuilder` | 用 `sendConfig()` 設定 SMTP，用 `receiveConfig()` 設定 IMAP 或 POP3。呼叫 `confirm()` 回到上一層建構器。 |
| `MailUtils.mailProperties` | 將主機、連接埠、代理與逾時設定轉成郵件屬性。SMTP 的 TLS 選項使用 STARTTLS，SSL 選項使用加密通訊端。 |
| `MailObject` / `sendMail` | 設定寄件者、收件者、副本、密件副本、主旨、內文、附件與內嵌檔案，並檢查傳送結果。 |
| `folderList` / `mailUids` / `readMail` | 列出資料夾、分段取得 UID，視需要讀取單封郵件或使用 `readMailList` 批次讀取。 |
| `readMails` / `unreadMails` / `flagMails` | 變更郵件狀態。刪除、復原及旗標操作取決於信箱與通訊協定支援。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "mail" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-mail</artifactId>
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
    implementation("org.nervousync:utils-mail:2.0.0-SNAPSHOT")
}
```

</details>

## 檢查 SMTP 設定，不傳送郵件

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.mail.config.MailConfigBuilder;
import org.nervousync.enumerations.mail.MailProtocol;
import org.nervousync.enumerations.mail.SecureProtocol;

public class Demo {
    public static void main(String[] args) throws Exception {
        var settings = MailConfigBuilder.newBuilder()
                .sendConfig()
                .mailProtocol(MailProtocol.SMTP)
                .configHost("smtp.example.org", 587)
                .secureProtocol(SecureProtocol.TLS)
                .authLogin(true)
                .confirm()
                .build();
        var smtp = settings.getSendConfig();
        System.out.println(smtp.getHostName() + ":" + smtp.getHostPort());
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

範例輸出 `smtp.example.org:587`，不會建立連線或載入帳號密碼。

## 整合注意事項

實際連線時從執行環境取得認證資料，以 try-with-resources 管理 `MailUtils.client(settings)`。連線方式須符合服務商設定。測試旗標及刪除操作時請使用獨立測試信箱。

不必連線至信箱即可執行 [MailConfigRoundTripTest](src/test/java/org/nervousync/test/MailConfigRoundTripTest.java)，驗證 XML 與 SMTP、IMAP 設定。[MailTest](src/test/java/org/nervousync/test/mail/MailTest.java) 讀取 `src/test/resources/mail.xml`，會執行寄信與刪信。請使用專用測試信箱，避免提交真實憑證。

## 原始碼與相關指南

[MailConfigBuilder](src/main/java/org/nervousync/mail/config/MailConfigBuilder.java) · [MailConfig](src/main/java/org/nervousync/mail/config/MailConfig.java) · [MailObject](src/main/java/org/nervousync/mail/MailObject.java) · [MailUtils](src/main/java/org/nervousync/utils/mail/MailUtils.java) · [MailClient](src/main/java/org/nervousync/utils/mail/MailClient.java) · [MailProtocol](src/main/java/org/nervousync/enumerations/mail/MailProtocol.java) · [SecureProtocol](src/main/java/org/nervousync/enumerations/mail/SecureProtocol.java) · [MailTest](src/test/java/org/nervousync/test/mail/MailTest.java)

[`utils-config`](../config/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-net`](../net/README_zh_TW.md)
