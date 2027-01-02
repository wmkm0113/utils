# utils-mail

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/mail/README.md)

**Java 17+** · `org.nervousync:utils-mail:2.0.0-SNAPSHOT`

Configure outbound and inbound mail separately. Compose messages, fetch them by folder and UID, and update mailbox flags through a closeable client.

## What the module provides

| API or component | Usage |
|---|---|
| `MailConfigBuilder` | Use `sendConfig()` for SMTP and `receiveConfig()` for IMAP or POP3. Call `confirm()` to return to the parent builder. |
| `MailUtils.mailProperties` | Translate host, port, proxy and timeout settings into mail properties. For SMTP, TLS selects STARTTLS and SSL selects a TLS socket. |
| `MailObject` / `sendMail` | Set sender, recipients, CC, BCC, subject, body, attachments and inline files. Inspect the boolean result. |
| `folderList` / `mailUids` / `readMail` | List folders, page through UIDs and retrieve one message or a group with `readMailList`. |
| `readMails` / `unreadMails` / `flagMails` | Change message state. Deletion, recovery and flag operations depend on the mailbox and protocol. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "mail" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md) · [`utils-security`](../security/README.md) · [`utils-config`](../config/README.md).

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

## Inspect SMTP settings without sending mail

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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The example prints `smtp.example.org:587` without opening a session or loading an account password.

## Integration notes

For live use, supply credentials at runtime and wrap `MailUtils.client(settings)` in try-with-resources. Match connection security to your provider. Use a separate test mailbox for any operation that changes flags or deletes messages.

Run [MailConfigRoundTripTest](src/test/java/org/nervousync/test/MailConfigRoundTripTest.java) without a mailbox to check XML and SMTP/IMAP settings. [MailTest](src/test/java/org/nervousync/test/mail/MailTest.java) reads `src/test/resources/mail.xml` and can send and delete mail. Use a disposable mailbox and keep credentials out of version control.

## Source and related guides

[MailConfigBuilder](src/main/java/org/nervousync/mail/config/MailConfigBuilder.java) · [MailConfig](src/main/java/org/nervousync/mail/config/MailConfig.java) · [MailObject](src/main/java/org/nervousync/mail/MailObject.java) · [MailUtils](src/main/java/org/nervousync/utils/mail/MailUtils.java) · [MailClient](src/main/java/org/nervousync/utils/mail/MailClient.java) · [MailProtocol](src/main/java/org/nervousync/enumerations/mail/MailProtocol.java) · [SecureProtocol](src/main/java/org/nervousync/enumerations/mail/SecureProtocol.java) · [MailTest](src/test/java/org/nervousync/test/mail/MailTest.java)

[`utils-config`](../config/README.md) · [`utils-security`](../security/README.md) · [`utils-net`](../net/README.md)
