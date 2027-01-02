# utils-mail

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/mail/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-mail:2.0.0-SNAPSHOT`

分别配置收发服务，通过可关闭的客户端创建邮件、按文件夹和 UID 读取邮件并更新标记。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `MailConfigBuilder` | 用 `sendConfig()` 配置 SMTP，用 `receiveConfig()` 配置 IMAP 或 POP3。调用 `confirm()` 返回父构建器。 |
| `MailUtils.mailProperties` | 将主机、端口、代理和超时转换成邮件属性。SMTP 的 TLS 选项使用 STARTTLS，SSL 选项使用加密套接字。 |
| `MailObject` / `sendMail` | 设置发件人、收件人、抄送、密送、主题、正文、附件和内嵌文件，并检查发送结果。 |
| `folderList` / `mailUids` / `readMail` | 枚举文件夹，分段读取 UID，按需读取单封邮件或通过 `readMailList` 批量读取。 |
| `readMails` / `unreadMails` / `flagMails` | 变更邮件状态。删除、恢复和标记行为取决于邮箱和协议支持。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "mail" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md) · [`utils-config`](../config/README_zh_CN.md)。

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

## 检查 SMTP 配置，不发送邮件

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

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

示例输出 `smtp.example.org:587`，不会创建连接或加载账户密码。

## 集成注意事项

实际连接时从运行环境获取凭据，用 try-with-resources 管理 `MailUtils.client(settings)`。连接方式需与服务商匹配。测试标记和删除操作时使用独立测试邮箱。

无需连接邮箱即可运行 [MailConfigRoundTripTest](src/test/java/org/nervousync/test/MailConfigRoundTripTest.java)，验证 XML 和 SMTP、IMAP 配置。[MailTest](src/test/java/org/nervousync/test/mail/MailTest.java) 读取 `src/test/resources/mail.xml`，会执行发信和删信。请使用专用测试邮箱，避免提交真实凭据。

## 源码与相关指南

[MailConfigBuilder](src/main/java/org/nervousync/mail/config/MailConfigBuilder.java) · [MailConfig](src/main/java/org/nervousync/mail/config/MailConfig.java) · [MailObject](src/main/java/org/nervousync/mail/MailObject.java) · [MailUtils](src/main/java/org/nervousync/utils/mail/MailUtils.java) · [MailClient](src/main/java/org/nervousync/utils/mail/MailClient.java) · [MailProtocol](src/main/java/org/nervousync/enumerations/mail/MailProtocol.java) · [SecureProtocol](src/main/java/org/nervousync/enumerations/mail/SecureProtocol.java) · [MailTest](src/test/java/org/nervousync/test/mail/MailTest.java)

[`utils-config`](../config/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md) · [`utils-net`](../net/README_zh_CN.md)
