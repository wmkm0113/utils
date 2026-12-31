# utils-i18n

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml)

**Java 17+** · `org.nervousync:utils-i18n:2.0.0-SNAPSHOT`

Return localized messages for the same business error code across an SDK, service or command-line tool. Keep translations in resources so callers only pass a code, a locale and arguments.

## What the module provides

| API or component | Usage |
|---|---|
| `MultilingualUtils.newAgent` | Select the resource set by groupId and bundle, or resolve it from a class. |
| `errors` / `errorMessage` | Map a numeric code to a stable message key, then format the translation for the requested locale. |
| `messages` / `findMessage` | Look up a message by key. Pass a language explicitly before string arguments, for example `findMessage("order.missing", "en-US", "A-42")`. |
| `alias` / `MessageResource` | Map short language tags to locale tags. ICU patterns can format positional arguments or names supplied in `arguments`. |
| `I18nResourceTransformer` | Merge resources for a shaded JAR. Configure the output groupId and bundle in the Maven Shade plugin. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "i18n" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md).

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

## Localize one order error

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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

```text
Order A-42 was not found.
未找到订单 A-42。
找不到訂單 A-42。
```

The first call resolves `en` through its alias. The next two calls address the Chinese locales directly. All three messages include the order number.

## Integration notes

Keep the exact case of `Resources.json`. If an error code appears instead of a message, compare groupId, bundle and the key on both sides of the mapping. Check the final JAR for the resource and `META-INF/services/org.nervousync.i18n.MessageProvider`.

This line uses Jackson 3. Check for Jackson 2 imports when migrating application code.

## Source and related guides

[BundleResource](src/main/java/org/nervousync/beans/i18n/BundleResource.java) · [BundleMessage](src/main/java/org/nervousync/beans/i18n/BundleMessage.java) · [MessageResource](src/main/java/org/nervousync/i18n/impl/MessageResource.java) · [EnhanceMessageProviderImpl](src/main/java/org/nervousync/i18n/impl/EnhanceMessageProviderImpl.java) · [I18nResourceTransformer](src/main/java/org/nervousync/shade/resource/I18nResourceTransformer.java) · [MultilingualTest](src/test/java/org/nervousync/test/utils/MultilingualTest.java)

[`utils-commons`](../commons/README.md) · [`utils-log4j`](../log4j/README.md)
