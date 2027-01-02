# utils-all

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/all/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-all:2.0.0-SNAPSHOT`

应用同时使用多个 Nervousync 模块时，可以引入这个聚合 JAR。Maven Shade 汇集项目类并合并服务注册文件，第三方库仍由依赖管理工具解析。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `utils-commons` / `beans` / `i18n` / `config` | 组合基础接口、对象转换、消息资源和配置管理能力。 |
| `archive` / `image` / `office` | 沿用各模块原有的包名处理归档、条码、图像和电子表格。 |
| `markdown` | 用 `MarkdownUtils` 将 Markdown 表格、任务列表和行内格式转换为 HTML。 |
| `id` / `security` / `net` / `mail` | 生成标识符、加载服务实现、构建请求并配置邮件客户端。 |
| `META-INF/services` | Shade 合并服务声明、Schema 映射和国际化资源。应用二次打包后请检查这些文件。 |

## 聚合 JAR 包含的模块

[`utils-config`](../config/README_zh_CN.md) · [`utils-i18n`](../i18n/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md) · [`utils-net`](../net/README_zh_CN.md) · [`utils-beans`](../beans/README_zh_CN.md) · [`utils-mail`](../mail/README_zh_CN.md) · [`utils-markdown`](../markdown/README_zh_CN.md) · [`utils-office`](../office/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md) · [`utils-image`](../image/README_zh_CN.md) · [`utils-commons`](../commons/README_zh_CN.md) · [`utils-id`](../id/README_zh_CN.md) · [`utils-archive`](../archive/README_zh_CN.md)

聚合包已包含 [`utils-markdown`](../markdown/README_zh_CN.md)，可以直接调用 `MarkdownUtils.markdownToHtml`。CommonMark 相关库由 Maven 作为外部依赖解析。

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "all" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

**此快照的运行条件。** 聚合包注册了 Log4jConfiguratorImpl。缺少 Log4j Core 时，加载 LoggerUtils 可能报缺少 `ComponentBuilder`。示例补充 Core 和 Log4j 的 SLF4J 绑定。已有绑定时避免重复引入。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-all</artifactId>
    <version>2.0.0-SNAPSHOT</version>
  </dependency>
  <dependency>
    <groupId>org.apache.logging.log4j</groupId>
    <artifactId>log4j-core</artifactId>
    <version>2.26.1</version>
    <scope>runtime</scope>
  </dependency>
  <dependency>
    <groupId>org.apache.logging.log4j</groupId>
    <artifactId>log4j-slf4j2-impl</artifactId>
    <version>2.26.1</version>
    <scope>runtime</scope>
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
    implementation("org.nervousync:utils-all:2.0.0-SNAPSHOT")
    runtimeOnly("org.apache.logging.log4j:log4j-core:2.26.1")
    runtimeOnly("org.apache.logging.log4j:log4j-slf4j2-impl:2.26.1")
}
```

</details>

## 生成标识符并转换成 JSON

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.beans.BeanUtils;
import org.nervousync.enumerations.beans.StringType;
import java.util.Map;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        String json = BeanUtils.objectToString(Map.of("id", id), StringType.JSON);
        if (!json.contains(id)) throw new AssertionError(json);
        System.out.println(json);
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

输出 JSON 的 `id` 字段包含新生成的 UUID。示例同时验证生成器发现和对象转换功能。

## 集成注意事项

聚合包与单独模块按需择一，避免重复类。如果只需统一版本，可导入 `utils-bom`。使用 Servlet 工具时由宿主提供 Jakarta Servlet API。

本分支的聚合包将项目资源合并到 `org.nervousync:utils`。类与资源一起打包时，可用 `MultilingualUtils.newAgent(YourClass.class)` 定位资源。[BundleAccessTest](../all/src/test/java/org/nervousync/test/BundleAccessTest.java) 会分别验证合并前后的查找结果。

## 源码与相关指南

[IDUtils](../id/src/main/java/org/nervousync/utils/id/IDUtils.java) · [BeanUtils](../commons/src/main/java/org/nervousync/utils/beans/BeanUtils.java)

[`utils-bom`](../bom/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md)
