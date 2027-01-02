# utils-beans

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/beans/README.md)

**Java 17+** · `org.nervousync:utils-beans:2.0.0-SNAPSHOT`

Keep the same JavaBean when a JSON API and a YAML settings file represent the same data. The module supplies a BeanConverter that BeanUtils discovers at runtime.

## What the module provides

| API or component | Usage |
|---|---|
| `BeanUtils.objectToString` / `stringToObject` | Choose JSON, YAML or XML with StringType. Jackson handles JSON and YAML. XML uses the default converter. |
| `streamToList` / `streamToMap` | Read typed lists or JSON and YAML maps from streams. For a list, pass the element class. |
| `BeanProperty` / `DataTransfer` | Map properties across object types and select adapters for numbers, dates, nested beans or binary data. |
| `OutputConfig` / `Signature` | Describe a preferred output format and a signature field. Check the result after reading signed objects because failed validation can return null. |
| `mdToHtml` | Render Markdown using Flexmark through the same BeanUtils entry point. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "beans" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md).

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-beans</artifactId>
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
    implementation("org.nervousync:utils-beans:2.0.0-SNAPSHOT")
}
```

</details>

## Read a JSON order and verify a YAML round trip

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.enumerations.beans.StringType;
import org.nervousync.utils.beans.BeanUtils;

public class Demo {
    public static class Order {
        private String id;
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
    }

    public static void main(String[] args) throws Exception {
        Order item = BeanUtils.stringToObject("{\"id\":\"A-42\"}", StringType.JSON, Order.class);
        String yaml = BeanUtils.objectToString(item, StringType.YAML);
        Order copy = BeanUtils.stringToObject(yaml, StringType.YAML, Order.class);
        if (!"A-42".equals(copy.getId())) throw new AssertionError(yaml);
        System.out.println(copy.getId());
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The program prints `A-42` after reading the YAML back into a new Order. Compare business fields instead of relying on the whitespace of generated YAML.

## Integration notes

Import `org.nervousync.utils.beans.BeanUtils` from commons. If YAML fails only in a packaged application, inspect `META-INF/services/org.nervousync.beans.converter.BeanConverter` in the final JAR.

This line uses Jackson 3. Check for Jackson 2 imports when migrating application code.

## Source and related guides

[EnhanceBeanConverterImpl](src/main/java/org/nervousync/beans/converter/impl/EnhanceBeanConverterImpl.java) · [OutputConfig](src/main/java/org/nervousync/annotations/beans/OutputConfig.java) · [Signature](src/main/java/org/nervousync/annotations/beans/Signature.java) · [BeanTest](src/test/java/org/nervousync/test/beans/BeanTest.java) · [BeanConverterTest](src/test/java/org/nervousync/test/beans/BeanConverterTest.java)

[`utils-commons`](../commons/README.md) · [`utils-config`](../config/README.md) · [`utils-i18n`](../i18n/README.md)
