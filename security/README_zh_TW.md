# utils-security

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/security/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-security:2.0.0-SNAPSHOT`

分別提供一次性密碼、登入密碼驗證、憑證及可還原設定值的介面。模組也為 commons 介面註冊 Bouncy Castle 實作。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `OTPUtils` | 依計數器產生與驗證 HOTP，或依時間步長產生與驗證 TOTP。驗證方法的第一個參數是數字密碼。 |
| `PasswordUtils` | 透過 initialize 多載選用 BCrypt、Argon2id 或 PBKDF2，再呼叫 `encode`、`verify` 與 `needsUpgrade`。 |
| `SecureFactory` | 為應用程式需要還原的值註冊具名設定，使用前以 `registeredConfig` 檢查名稱。 |
| `CertificateUtils` | 從位元組或憑證存放區讀取 X.509 憑證，使用驗證及網域名稱比對方法。 |
| `CryptoProvider` / `DigestProvider` | 透過 SPI 擴充 CryptoUtils 與 DigestUtils，重新封裝時請保留兩份服務宣告。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "security" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md) · [`utils-beans`](../beans/README_zh_TW.md)。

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

## 用兩個計數值驗證同一組測試密碼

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

這組公開測試資料依序輸出 `true` 與 `false`，用來說明計數器參數的作用。範例金鑰僅供測試。

## 整合注意事項

`PasswordUtils.initialize(...)` 設定共用狀態，適合在啟動時呼叫。OTP 計數器與帳號狀態由應用程式管理。回報問題時請移除憑證資料與私密金鑰。

## 原始碼與相關指南

[OTPUtils](src/main/java/org/nervousync/utils/otp/OTPUtils.java) · [PasswordUtils](src/main/java/org/nervousync/utils/password/PasswordUtils.java) · [SecureFactory](src/main/java/org/nervousync/security/factory/SecureFactory.java) · [CertificateUtils](src/main/java/org/nervousync/utils/cert/CertificateUtils.java) · [BouncyCastleCryptoProviderImpl](src/main/java/org/nervousync/security/crypto/BouncyCastleCryptoProviderImpl.java) · [BouncyCastleDigestProviderImpl](src/main/java/org/nervousync/security/digest/BouncyCastleDigestProviderImpl.java) · [OTPTest](src/test/java/org/nervousync/test/otp/OTPTest.java) · [PasswordTest](src/test/java/org/nervousync/test/security/PasswordTest.java) · [FactoryTest](src/test/java/org/nervousync/test/security/FactoryTest.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md)
