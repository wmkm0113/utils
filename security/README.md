# utils-security

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/security/README.md)

**Java 17+** · `org.nervousync:utils-security:2.0.0-SNAPSHOT`

Use distinct APIs for one-time codes, password verification, certificates and reversible configuration values. The module also registers Bouncy Castle providers for the commons interfaces.

## What the module provides

| API or component | Usage |
|---|---|
| `OTPUtils` | Generate and validate HOTP counters or TOTP time steps. The validation methods take the numeric code first. |
| `PasswordUtils` | Select BCrypt, Argon2id or PBKDF2 with an initialize overload. Use `encode`, `verify` and `needsUpgrade` with the chosen encoder. |
| `SecureFactory` | Register named settings for values that must be recovered by the application. Inspect `registeredConfig` before looking up a name. |
| `CertificateUtils` | Read X.509 certificates from bytes or a store and access verification and domain matching methods. |
| `CryptoProvider` / `DigestProvider` | Extend CryptoUtils and DigestUtils via SPI. Preserve both provider descriptors when repackaging. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "security" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md) · [`utils-beans`](../beans/README.md).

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

## Verify a test HOTP against two counters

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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

This public test fixture prints `true` and `false`. It demonstrates the counter argument with fixed data. Never reuse the sample secret for an account.

## Integration notes

`PasswordUtils.initialize(...)` selects shared state. Set it at startup. Keep OTP counter management and account state in your application. Do not include real credentials or private keys in issue reports.

## Source and related guides

[OTPUtils](src/main/java/org/nervousync/utils/otp/OTPUtils.java) · [PasswordUtils](src/main/java/org/nervousync/utils/password/PasswordUtils.java) · [SecureFactory](src/main/java/org/nervousync/security/factory/SecureFactory.java) · [CertificateUtils](src/main/java/org/nervousync/utils/cert/CertificateUtils.java) · [BouncyCastleCryptoProviderImpl](src/main/java/org/nervousync/security/crypto/BouncyCastleCryptoProviderImpl.java) · [BouncyCastleDigestProviderImpl](src/main/java/org/nervousync/security/digest/BouncyCastleDigestProviderImpl.java) · [OTPTest](src/test/java/org/nervousync/test/otp/OTPTest.java) · [PasswordTest](src/test/java/org/nervousync/test/security/PasswordTest.java) · [FactoryTest](src/test/java/org/nervousync/test/security/FactoryTest.java)

[`utils-commons`](../commons/README.md) · [`utils-config`](../config/README.md) · [`utils-archive`](../archive/README.md)
