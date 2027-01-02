# utils-bom

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/bom/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-bom:2.0.0-SNAPSHOT` · POM

导入此 BOM 统一管理应用中的 Nervousync 模块版本，再按需声明运行依赖。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `dependencyManagement` | 通常在父 POM 中导入一次。继承该配置的子项目可以省略受管模块的版本。 |
| `platform` | 在 Gradle 中，将平台和所需模块添加到同一依赖配置。 |
| `utils-commons` / `utils-id` / `utils-markdown` | 三个依赖均无需指定版本。示例生成 ID，将其渲染成 HTML 并验证结果。 |

## 受管模块

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-all`](../all/README_zh_CN.md) · [`utils-archive`](../archive/README_zh_CN.md) · [`utils-beans`](../beans/README_zh_CN.md) · [`utils-config`](../config/README_zh_CN.md) · [`utils-i18n`](../i18n/README_zh_CN.md) · [`utils-id`](../id/README_zh_CN.md) · [`utils-image`](../image/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md) · [`utils-mail`](../mail/README_zh_CN.md) · [`utils-markdown`](../markdown/README_zh_CN.md) · [`utils-net`](../net/README_zh_CN.md) · [`utils-office`](../office/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md)

BOM 统一管理 [`utils-markdown`](../markdown/README_zh_CN.md) 的版本，使用时仍需声明该依赖。请在 `build/plugins` 下单独指定 [i18n-maven-plugin](../i18n-maven-plugin/README_zh_CN.md) 的版本。

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "bom,commons,id,markdown" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

### Maven

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-bom</artifactId>
      <version>2.0.0-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-commons</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-id</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-markdown</artifactId>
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
    implementation(platform("org.nervousync:utils-bom:2.0.0-SNAPSHOT"))
    implementation("org.nervousync:utils-commons")
    implementation("org.nervousync:utils-id")
    implementation("org.nervousync:utils-markdown")
}
```

</details>

## 用小型应用验证依赖版本

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.md.MarkdownUtils;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        String html = MarkdownUtils.markdownToHtml("**" + id + "**", true);
        System.out.println(StringUtils.notBlank(id) && html.contains("<strong>" + id + "</strong>"));
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

运行后输出 `true`。在使用方项目中执行 `mvn dependency:tree "-Dincludes=org.nervousync"` 查看最终解析的版本。

## 集成注意事项

BOM 只为其 POM 列出的依赖提供版本约束，不会引入 Java 类。若版本不符，请用 `mvn help:effective-pom` 检查显式覆盖和其他已导入的 BOM。

## 源码与相关指南

[`utils-all`](../all/README_zh_CN.md) · [`utils-id`](../id/README_zh_CN.md) · [`utils-commons`](../commons/README_zh_CN.md)
