# utils-security

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/security/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-security:2.0.0-SNAPSHOT`

为一次性口令、登录密码校验、证书和可还原的配置值提供不同接口。模块还为 commons 接口注册 Bouncy Castle 实现。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `OTPUtils` | 按计数器生成与验证 HOTP，或按时间步生成与验证 TOTP。验证方法的第一个参数为数字口令。 |
| `PasswordUtils` | 通过 initialize 重载选用 BCrypt、Argon2id 或 PBKDF2，再调用 `encode`、`verify` 和 `needsUpgrade`。 |
| `SecureFactory` | 为应用需要还原的值注册命名配置，使用前通过 `registeredConfig` 检查名称。 |
| `CertificateUtils` | 从字节或证书库读取 X.509 证书，调用验证与域名匹配方法。 |
| `CryptoProvider` / `DigestProvider` | 通过 SPI 扩展 CryptoUtils 和 DigestUtils，重新打包时保留两份服务声明。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "security" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md) · [`utils-beans`](../beans/README_zh_CN.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-security</artifactId>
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
    implementation("org.nervousync:utils-security:2.0.0-SNAPSHOT")
}
```

</details>

## 用两个计数值验证同一测试口令

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.otp.OTPUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        String secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        long counter = 0L;
        int code = OTPUtils.generateHOTPCode(secret, counter);
        System.out.println(OTPUtils.validateHOTPCode(code, secret, counter));
        System.out.println(OTPUtils.validateHOTPCode(code, secret, counter + 1));
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

这组公开测试数据依次输出 `true` 和 `false`，用于说明计数器参数的作用。示例密钥仅用于测试。

## 集成注意事项

`PasswordUtils.initialize(...)` 设置共享状态，适合在启动时调用。OTP 计数器和账户状态由应用管理。提交问题时请移除凭据与私钥。

## 源码与相关指南

[OTPUtils](src/main/java/org/nervousync/utils/otp/OTPUtils.java) · [PasswordUtils](src/main/java/org/nervousync/utils/password/PasswordUtils.java) · [SecureFactory](src/main/java/org/nervousync/security/factory/SecureFactory.java) · [CertificateUtils](src/main/java/org/nervousync/utils/cert/CertificateUtils.java) · [BouncyCastleCryptoProviderImpl](src/main/java/org/nervousync/security/crypto/BouncyCastleCryptoProviderImpl.java) · [BouncyCastleDigestProviderImpl](src/main/java/org/nervousync/security/digest/BouncyCastleDigestProviderImpl.java) · [OTPTest](src/test/java/org/nervousync/test/otp/OTPTest.java) · [PasswordTest](src/test/java/org/nervousync/test/security/PasswordTest.java) · [FactoryTest](src/test/java/org/nervousync/test/security/FactoryTest.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-config`](../config/README_zh_CN.md) · [`utils-archive`](../archive/README_zh_CN.md)
