# utils-log4j

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/log4j/README_zh_CN.md)

**Java 11+** · `org.nervousync:utils-log4j:1.5.0` · [从源码构建](../README_zh_CN.md#从源码构建与测试)

用 Java 设置根日志级别并覆盖指定包。本模块将 commons 日志 SPI 接到 Log4j 2，并提供 SLF4J 绑定。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `LoggerUtils.initLoggerConfigure` | 配置根记录器及控制台输出，默认写入标准输出流。 |
| `LoggerUtils.newLogger` | 创建包级规则并与根级别一起传入。例如只为订单处理包开启 DEBUG。 |
| `initLoggerConfigure(basePath, …)` | 传入非空目录时，在控制台之外还写入该目录下的 `nervousync-log.log`。 |
| `Log4jConfiguratorImpl` | 构建 Log4j 配置并更新当前 LoggerContext，同一上下文中的其他记录器也受影响。 |

## 安装依赖

1.x 将 `utils-commons` 标记为 provided。应用要使用 LoggerUtils，需显式引入它。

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

## 只为一个包启用调试输出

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

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 11 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

应输出 `true` 和一条含 `Order A-42 is ready` 的 DEBUG 日志。根级别保持 INFO。

## 集成注意事项

在启动阶段集中配置日志。LoggerUtils 选择首个可用的 LogConfigurator。若配置未生效，请检查 `META-INF/services/org.nervousync.logger.LogConfigurator` 及实际 SLF4J 绑定，避免多个后端并存。

调用 `LoggerUtils` 的日志方法时，首个参数应为调用模块或 `utils-commons` 中已定义的非空消息 Key。如果输出了原始 Key，请检查创建日志对象时传入的类，并参阅[资源包指南](../i18n/README_zh_CN.md)。

## 源码与相关指南

[Log4jConfiguratorImpl](src/main/java/org/nervousync/logger/impl/Log4jConfiguratorImpl.java) · [LogConfigurator](../commons/src/main/java/org/nervousync/logger/LogConfigurator.java) · [LoggerUtils](../commons/src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [LogLevel](../commons/src/main/java/org/nervousync/enumerations/logger/LogLevel.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-i18n`](../i18n/README_zh_CN.md)
