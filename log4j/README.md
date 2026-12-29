# utils-log4j

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml)

**Java 11+** · `org.nervousync:utils-log4j:1.4.0`

Set a root log level and override individual packages from Java. This module connects the commons logging SPI to Log4j 2 and includes the SLF4J binding.

## What the module provides

| API or component | Usage |
|---|---|
| `LoggerUtils.initLoggerConfigure` | Configure the root logger and the console appender. The console writes to standard output. |
| `LoggerUtils.newLogger` | Create a package-level rule to pass alongside the root level. A rule can enable DEBUG for just one part of the application. |
| `initLoggerConfigure(basePath, …)` | Pass a nonblank directory to add a file appender for `nervousync-log.log` alongside console output. |
| `Log4jConfiguratorImpl` | Build the Log4j configuration and update the active LoggerContext. Changes affect other loggers in that context. |

## Installation

The 1.x POM marks `utils-commons` as provided. Declare it explicitly in the application to use LoggerUtils.

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
    <version>1.4.0</version>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-log4j</artifactId>
    <version>1.4.0</version>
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
    implementation("org.nervousync:utils-commons:1.4.0")
    implementation("org.nervousync:utils-log4j:1.4.0")
}
```

</details>

## Enable debug output for one package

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

Run from the consumer project with Maven 3.9+ and a compiler release of 11 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

Expect `true` and a DEBUG message containing `Order A-42 is ready`. The root level remains INFO.

## Integration notes

Configure logging once at startup. LoggerUtils selects the first LogConfigurator it finds. If nothing changes, check `META-INF/services/org.nervousync.logger.LogConfigurator` and the active SLF4J binding. Keep only the intended logging backend.

## Source and related guides

[Log4jConfiguratorImpl](src/main/java/org/nervousync/logger/impl/Log4jConfiguratorImpl.java) · [LogConfigurator](../commons/src/main/java/org/nervousync/logger/LogConfigurator.java) · [LoggerUtils](../commons/src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [LogLevel](../commons/src/main/java/org/nervousync/enumerations/logger/LogLevel.java)

[`utils-commons`](../commons/README.md) · [`utils-i18n`](../i18n/README.md)
