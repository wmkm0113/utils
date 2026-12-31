# utils-i18n

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml)

**Java 17+** · `org.nervousync:utils-i18n:2.0.0-SNAPSHOT`

在 SDK、服务或命令行工具中，用同一业务错误码返回本地化消息。译文集中存放在资源文件中，调用方只需提供错误码、语言和参数。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `MultilingualUtils.newAgent` | 通过 groupId 和 bundle 选择资源集，也可以按类定位。 |
| `errors` / `errorMessage` | 把数字错误码映射到稳定的消息键，再按指定语言格式化译文。 |
| `messages` / `findMessage` | 按键查找消息。字符串参数前要明确写出语言，例如 `findMessage("order.missing", "en-US", "A-42")`。 |
| `alias` / `MessageResource` | 将短语言标签映射到地区标签。ICU 模板可按位置取值，也可使用 `arguments` 声明的参数名。 |
| `I18nResourceTransformer` | 用 Maven Shade 插件合并资源时，配置输出的 groupId 和 bundle。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "i18n" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-i18n</artifactId>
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
    implementation("org.nervousync:utils-i18n:2.0.0-SNAPSHOT")
}
```

</details>

## 用一个错误码显示三种本地化提示

`src/main/resources/META-INF/i18n/Resources.json` · UTF-8

```json
{
  "groupId": "example",
  "bundle": "orders",
  "alias": {"en": "en-US"},
  "errors": {"0x1001": "order.missing"},
  "messages": {
    "en-US": {"order.missing": {"pattern": "Order {0} was not found."}},
    "zh-CN": {"order.missing": {"pattern": "未找到订单 {0}。"}},
    "zh-TW": {"order.missing": {"pattern": "找不到訂單 {0}。"}}
  }
}
```

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.i18n.MultilingualUtils;

public class Demo {
    public static void main(String[] args) {
        var orders = MultilingualUtils.newAgent("example", "orders");
        for (String lang : new String[]{"en", "zh-CN", "zh-TW"}) {
            System.out.println(orders.errorMessage(0x1001L, lang, "A-42"));
        }
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

```text
Order A-42 was not found.
未找到订单 A-42。
找不到訂單 A-42。
```

第一条通过别名解析 `en`，后两条直接指定中文地区标签。三条消息都包含订单号。

## 集成注意事项

注意 `Resources.json` 的大小写。如果只显示错误码，请核对 groupId、bundle 和映射两端的键名，并检查最终 JAR 中的资源与 `META-INF/services/org.nervousync.i18n.MessageProvider`。

本版本使用 Jackson 3，迁移应用时请检查 Jackson 2 的导入。

## 源码与相关指南

[BundleResource](src/main/java/org/nervousync/beans/i18n/BundleResource.java) · [BundleMessage](src/main/java/org/nervousync/beans/i18n/BundleMessage.java) · [MessageResource](src/main/java/org/nervousync/i18n/impl/MessageResource.java) · [EnhanceMessageProviderImpl](src/main/java/org/nervousync/i18n/impl/EnhanceMessageProviderImpl.java) · [I18nResourceTransformer](src/main/java/org/nervousync/shade/resource/I18nResourceTransformer.java) · [MultilingualTest](src/test/java/org/nervousync/test/utils/MultilingualTest.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md)
