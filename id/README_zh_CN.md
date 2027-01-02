# utils-id

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/id/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-id:2.0.0-SNAPSHOT`

根据存储类型选择标识符格式。IDUtils 提供明确返回类型的方法，避免对通用生成接口的结果做强制转换。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `UUIDv1 … UUIDv7` | 返回 java.util.UUID。版本 3 和 5 接受字节输入，需要版本 7 布局时使用 UUIDv7。 |
| `ULID` / `CUIDv1` / `CUIDv2` | 返回值对象，写入文本字段时再转换为字符串。CUIDv2 还可以指定长度。 |
| `nano` / `nanoConfig` | 生成字符串，可设置字符集和长度。 |
| `snowflake` / `sparkID` | 配置 Snowflake 的起始时间、设备号和实例号。SparkID 可指定起始时间。 |
| `registeredGenerators` / `generate` | 按名称查找 `IGenerator` 实现。名称未注册时可能返回 null，建议先检查注册列表。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "id" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md)。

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

## 检查 UUID 版本和已注册生成器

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

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

首行应为 `7`。接下来两个值每次不同。最后一行列出当前类路径的生成器名称，顺序不固定。

## 集成注意事项

启动时配置共享生成器，为并发生成节点分配不同的 Snowflake 设备号和实例号组合。`destroy()` 会清空注册表，勿在单次请求结束时调用。

## 源码与相关指南

[IDUtils](src/main/java/org/nervousync/utils/id/IDUtils.java) · [IGenerator](src/main/java/org/nervousync/generator/IGenerator.java) · [SnowflakeGenerator](src/main/java/org/nervousync/generator/snowflake/SnowflakeGenerator.java) · [UUIDv7Generator](src/main/java/org/nervousync/generator/uuid/impl/UUIDv7Generator.java) · [ULIDGenerator](src/main/java/org/nervousync/generator/ulid/ULIDGenerator.java) · [GeneratorTest](src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [GeneratorBenchmark](src/test/java/org/nervousync/test/generator/GeneratorBenchmark.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-bom`](../bom/README_zh_CN.md)
