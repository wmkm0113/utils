# utils-log4j

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/log4j/README.md)

**Java 17+** · `org.nervousync:utils-log4j:2.0.0-SNAPSHOT`

Set a root log level and override individual packages from Java. This module connects the commons logging SPI to Log4j 2 and includes the SLF4J binding.

## What the module provides

| API or component | Usage |
|---|---|
| `LoggerUtils.initLoggerConfigure` | Configure the root logger and the console appender. The console writes to standard output. |
| `LoggerUtils.newLogger` | Create a package-level rule to pass alongside the root level. A rule can enable DEBUG for just one part of the application. |
| `initLoggerConfigure(basePath, …)` | Pass a nonblank directory to add a file appender for `nervousync-log.log` alongside console output. |
| `Log4jConfiguratorImpl` | Build the Log4j configuration and update the active LoggerContext. Changes affect other loggers in that context. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "log4j" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md).

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-log4j</artifactId>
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
    implementation("org.nervousync:utils-log4j:2.0.0-SNAPSHOT")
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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

Expect `true` and a DEBUG message containing `Order A-42 is ready`. The root level remains INFO.

## Integration notes

Configure logging once at startup. LoggerUtils selects the first LogConfigurator it finds. If nothing changes, check `META-INF/services/org.nervousync.logger.LogConfigurator` and the active SLF4J binding. Keep only the intended logging backend.

Pass a message key as the first argument to `LoggerUtils` logging methods. Use a nonempty key from the calling module or `utils-commons`. For an unresolved key, check the logger’s owning class and the [bundle guide](../i18n/README.md).

## Source and related guides

[Log4jConfiguratorImpl](src/main/java/org/nervousync/logger/impl/Log4jConfiguratorImpl.java) · [LogConfigurator](../commons/src/main/java/org/nervousync/logger/LogConfigurator.java) · [LoggerUtils](../commons/src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [LogLevel](../commons/src/main/java/org/nervousync/enumerations/logger/LogLevel.java)

[`utils-commons`](../commons/README.md) · [`utils-i18n`](../i18n/README.md)
