# utils-id

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/id/README.md)

**Java 17+** · `org.nervousync:utils-id:2.0.0-SNAPSHOT`

Choose an identifier format by the type your application stores. The typed IDUtils methods avoid casting results from the generic generator API.

## What the module provides

| API or component | Usage |
|---|---|
| `UUIDv1 … UUIDv7` | Return java.util.UUID. Versions 3 and 5 accept input bytes. Use UUIDv7 when you need the version 7 layout. |
| `ULID` / `CUIDv1` / `CUIDv2` | Return value objects. Convert to text at the storage boundary. CUIDv2 also accepts a length. |
| `nano` / `nanoConfig` | Generate a string with a configurable alphabet and length. |
| `snowflake` / `sparkID` | Configure the Snowflake epoch, device and instance identifiers. SparkID accepts an optional epoch. |
| `registeredGenerators` / `generate` | Discover `IGenerator` providers by name. A missing generator can yield null, so check the registry first. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "id" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md).

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-id</artifactId>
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
    implementation("org.nervousync:utils-id:2.0.0-SNAPSHOT")
}
```

</details>

## Inspect the UUID version and installed generators

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var id = IDUtils.UUIDv7();
        System.out.println(id.version());
        System.out.println(IDUtils.ULID());
        System.out.println(IDUtils.CUIDv2());
        System.out.println(IDUtils.registeredGenerators());
    }
}
```

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The first line is `7`. The next two values vary. The last line lists the generator names available on this classpath. Do not depend on their order.

## Integration notes

Configure shared generators at startup. Assign distinct Snowflake device and instance combinations to concurrent producers. `destroy()` clears the registry for the process, so keep it out of request handlers.

## Source and related guides

[IDUtils](src/main/java/org/nervousync/utils/id/IDUtils.java) · [IGenerator](src/main/java/org/nervousync/generator/IGenerator.java) · [SnowflakeGenerator](src/main/java/org/nervousync/generator/snowflake/SnowflakeGenerator.java) · [UUIDv7Generator](src/main/java/org/nervousync/generator/uuid/impl/UUIDv7Generator.java) · [ULIDGenerator](src/main/java/org/nervousync/generator/ulid/ULIDGenerator.java) · [GeneratorTest](src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [GeneratorBenchmark](src/test/java/org/nervousync/test/generator/GeneratorBenchmark.java)

[`utils-commons`](../commons/README.md) · [`utils-bom`](../bom/README.md)
