# i18n-maven-plugin

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/i18n-maven-plugin/README_zh_CN.md)

**Java 17+** · `org.nervousync:i18n-maven-plugin:2.0.0-SNAPSHOT` · `mainline`

这个 Maven 构建插件在 `generate-resources` 阶段处理打包类型为 `jar` 的模块，生成 [utils-i18n](../i18n/README_zh_CN.md) 使用的资源包元数据和多语言消息。

## 从仓库根目录构建

```sh
mvn -pl i18n-maven-plugin install
```

[父 POM](../pom.xml) 已绑定 `enhance`。独立项目可将以下配置放入 `build/plugins`。

```xml
<plugin>
  <groupId>org.nervousync</groupId>
  <artifactId>i18n-maven-plugin</artifactId>
  <version>2.0.0-SNAPSHOT</version>
  <configuration>
    <mappings>
      <en>en-US</en>
      <zh>zh-CN</zh>
    </mappings>
  </configuration>
  <executions>
    <execution>
      <goals><goal>enhance</goal></goals>
    </execution>
  </executions>
</plugin>
```

## 生成订单资源包

以坐标为 `example:orders` 的 JAR 为例，在 `src/main/resources/META-INF/` 中创建以下 UTF-8 文件。每行对应一个文件。

| 文件 | 内容 |
|---|---|
| `Resources.properties` | `order.missing=Order {0} was not found.` |
| `Resources-en-US.properties` | `order.missing=Order {0} was not found.` |
| `Resources-zh-CN.properties` | `order.missing=未找到订单 {0}。` |
| `ErrorCode.properties` | `0x1001=order.missing` |

在示例项目中执行 `mvn generate-resources`。生成的 `i18n.xml` 使用 `example` 作为 groupId，`orders` 作为 bundle。JSON 将 `0x1001` 映射到 `order.missing`，并包含两种译文。如需繁体中文，可增加 `Resources-zh-TW.properties`。

## 更新资源并保留手工修改

- `config` 在基础文件和至少一个语言文件存在时写入或覆盖 `i18n.xml`。默认 bundle 为 Maven artifactId。
- `enhance` 补齐缺失的元数据，并从语言文件生成 `i18n/Resources.json`。已有的 XML 元数据和 JSON 会保留。别名只指向已存在的语言。
- 同一语言或错误码同时存在两种格式时，优先读取 Java Properties XML，其次是 UTF-8 的 `.properties` 文件。使用 `-Di18n.skip=true` 可跳过两个目标。

两个输出文件都在 `src/main/resources/META-INF/` 中，执行 `clean` 会保留它们。修改译文时同步更新 JSON。如需重新生成，请先备份自定义内容，仅移开自动生成的 JSON，再执行 `enhance`，并核对命名参数。插件不处理 `src/test/resources`。

## 验证与源码

```sh
mvn -pl i18n-maven-plugin test
```

[config](src/main/java/org/nervousync/maven/plugins/I18nConfigureMojo.java) · [enhance](src/main/java/org/nervousync/maven/plugins/EnhanceResourceMojo.java) · [ResourceMojoTest](src/test/java/org/nervousync/maven/plugins/ResourceMojoTest.java)
