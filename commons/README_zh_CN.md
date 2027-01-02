# utils-commons

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/commons/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-commons:2.0.0-SNAPSHOT`

处理文本、二进制记录、日期、文件和坐标。其他 Nervousync 模块也通过这里定义的接口提供扩展。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `StringUtils` / `CollectionUtils` | 编解码 Base32 和 Base64、拆分分隔文本、校验格式、转换或合并集合。 |
| `RawUtils` / `ConvertUtils` | 按字节偏移读写基本类型。字节序要与文件格式一致。 |
| `FileUtils` / `IOUtils` / `DataFile` | 读取本地文件、复制流，并向归档读取器提供支持定位的数据源。 |
| `DateTimeUtils` / `LocationUtils` | 解析日期、转换 DOS 时间戳，在 GPS、GCJ-02 和 BD-09 之间转换坐标并计算距离。 |
| `ClassUtils` / `ReflectionUtils` / `BeanUtils` | 检查类和字段、复制对象属性，并通过默认实现转换 XML 和 JSON。 |
| `LoggerUtils` / `MultilingualUtils` | 获取日志记录器和消息代理，按需接入日志配置或消息格式化实现。 |
| `DigestUtils` / `CryptoUtils` | 调用摘要、加解密和校验和适配器。可用实现取决于类路径中的服务提供者。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "commons" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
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
    implementation("org.nervousync:utils-commons:2.0.0-SNAPSHOT")
}
```

</details>

## 用 Base64 编解码 UTF-8 标识符

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.charset.StandardCharsets;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        byte[] payload = "A-42".getBytes(StandardCharsets.UTF_8);
        String encoded = StringUtils.base64Encode(payload);
        byte[] decoded = StringUtils.base64Decode(encoded);
        System.out.println(encoded);
        System.out.println(new String(decoded, StandardCharsets.UTF_8));
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

依次输出 `QS00Mg==` 和 `A-42`。两端都指定 UTF-8，确保字节表示一致。

## 集成注意事项

基础转换只需引入本模块。需要 YAML 时添加 `utils-beans`，需要 ICU 消息时添加 `utils-i18n`。合并 JAR 时保留 `META-INF/services`，供 ServiceLoader 发现扩展。

调用 `LoggerUtils` 的日志方法时，首个参数应为调用模块或 `utils-commons` 中已定义的非空消息 Key。如果输出了原始 Key，请检查创建日志对象时传入的类，并参阅[资源包指南](../i18n/README_zh_CN.md)。

## 源码与相关指南

[StringUtils](src/main/java/org/nervousync/utils/commons/StringUtils.java) · [RawUtils](src/main/java/org/nervousync/utils/commons/RawUtils.java) · [DateTimeUtils](src/main/java/org/nervousync/utils/commons/DateTimeUtils.java) · [LocationUtils](src/main/java/org/nervousync/utils/commons/LocationUtils.java) · [BeanUtils](src/main/java/org/nervousync/utils/beans/BeanUtils.java) · [LoggerUtils](src/main/java/org/nervousync/utils/logger/LoggerUtils.java) · [DataFile](src/main/java/org/nervousync/archive/DataFile.java) · [CollectionTest](src/test/java/org/nervousync/test/commons/CollectionTest.java) · [RawTest](src/test/java/org/nervousync/test/commons/RawTest.java) · [LocationTest](src/test/java/org/nervousync/test/commons/LocationTest.java) · [StringTest](src/test/java/org/nervousync/test/commons/StringTest.java)

[`utils-beans`](../beans/README_zh_CN.md) · [`utils-i18n`](../i18n/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md)
