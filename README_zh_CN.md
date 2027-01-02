# Nervousync Utils

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)

[![CI](https://github.com/wmkm0113/utils/actions/workflows/ci.yml/badge.svg?branch=mainline)](https://github.com/wmkm0113/utils/actions/workflows/ci.yml?query=branch%3Amainline)
![Java 17+](https://img.shields.io/badge/Java-17%2B-2563eb)
![Snapshot](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fcentral.sonatype.com%2Frepository%2Fmaven-snapshots%2Forg%2Fnervousync%2Futils-bom%2Fmaven-metadata.xml&strategy=highestVersion&label=Snapshot&color=orange)
[![Apache License 2.0](https://img.shields.io/badge/License-Apache%202.0-208460)](LICENSE)

**一组可按需引入的 Java 组件，支持 ZIP 和 TAR 归档处理、多语言错误消息及应用配置管理。**

交付报表前，你可以在 ZIP 内为文件改名，也可以撤销这次修改。面向不同地区的用户，你可以用一个订单错误码生成英文、简体中文和繁体中文提示。两个示例都能在普通 Java 程序中运行，无需启动应用框架。

[选择版本](#选择版本) · [试用 ZIP 示例](#快速开始--在-zip-内改名并验证回滚) · [多语言错误码](#一个错误码三种本地化提示) · [模块一览](#模块一览) · [归档指南](archive/README_zh_CN.md)

## 选择版本

当前分支开发 `2.0.0-SNAPSHOT`，最低需要 JDK 17。使用 JDK 11 的项目请选择同一仓库的 `release/1.x` 分支。

| 分支 | 版本线 | 最低 JDK | CI 测试 JDK | 发布版或快照版 |
|---|---|---|---|---|
| [`release/1.x`](https://github.com/wmkm0113/utils/blob/release/1.x/README_zh_CN.md) | 1.x | 11 | 11, 17, 21 | `1.5.0` |
| **`mainline`** （当前） | 2.x | 17 | 17, 21, 25 | `2.0.0-SNAPSHOT` |

运行示例前请先在本地构建 2.x 快照。Maven Central 徽章显示已发布的 BOM 版本。使用正式版 `1.5.0` 请参阅 [1.x 快速开始](https://github.com/wmkm0113/utils/blob/release/1.x/README_zh_CN.md)。

## 快速开始 · 在 ZIP 内改名并验证回滚

示例先创建一个临时 ZIP，再在编辑会话中用两次调用完成改名与回滚。

```java
try (var zip = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"),
                                   ZipOptions.newBuilder().build())) {
    zip.renameEntry("draft.csv", "annual.csv");
    zip.rollback();
}
```

<details>
<summary>展开完整示例 · Maven 配置、Java 源码与运行命令</summary>

克隆本仓库后，在根目录使用 JDK 17 及以上版本和 Maven，将示例所需模块与 BOM 安装到本地。此命令跳过测试和 Javadoc 生成。

```sh
mvn -pl "archive,i18n,id,config,markdown,bom" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

在空目录中创建 `pom.xml` 和 `src/main/java/ZipDemo.java`。建议用 Maven 3.9 或更新版本运行示例。程序会自行创建和删除临时 ZIP。

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>example</groupId>
  <artifactId>utils-demo</artifactId>
  <version>1.0.0</version>
  <properties>
    <maven.compiler.release>17</maven.compiler.release>
    <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.nervousync</groupId>
      <artifactId>utils-archive</artifactId>
      <version>2.0.0-SNAPSHOT</version>
    </dependency>
  </dependencies>
</project>
```

**`ZipDemo.java`**

```java
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.zip.ZipOptions;

public class ZipDemo {
    public static void main(String[] args) throws Exception {
        Path path = Files.createTempFile("reports-", ".zip");
        try {
            try (var out = new ZipOutputStream(Files.newOutputStream(path))) {
                out.putNextEntry(new ZipEntry("draft.csv"));
                out.write(42);
                out.closeEntry();
            }
            byte[] original = Files.readAllBytes(path);
            try (var zip = edit(path)) {
                zip.renameEntry("draft.csv", "annual.csv");
                zip.rollback();
            }
            if (!Arrays.equals(original, Files.readAllBytes(path))) {
                throw new AssertionError("Rollback changed the archive");
            }
            System.out.println("PASS rollback");

            try (var zip = edit(path)) {
                zip.renameEntry("draft.csv", "annual.csv");
            }
            try (var zip = new ZipFile(path.toFile())) {
                var entry = zip.getEntry("annual.csv");
                if (entry == null || zip.getEntry("draft.csv") != null
                        || zip.getInputStream(entry).read() != 42) {
                    throw new AssertionError("Rename failed");
                }
                System.out.println("PASS draft.csv -> annual.csv");
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }

    static ArchiveFile edit(Path path) throws Exception {
        return ArchiveFile.zipFile(new LocalDataFile(path.toString(), "rw"),
                                   ZipOptions.newBuilder().build());
    }
}
```

在示例的 `pom.xml` 所在目录运行以下命令。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=ZipDemo"
```

</details>

预期输出

```text
PASS rollback
PASS draft.csv -> annual.csv
```

第一次改名后调用 `rollback()`，逐字节比较回滚前后的 ZIP。第二次在关闭可写会话时提交，再用 JDK 检查文件名和内容。**需要取消时，请在关闭会话前显式调用 `rollback()`。** 提交时请为重写预留临时空间。示例只对微型样本使用全量内存读取。

[ZIP 与 TAR 使用指南](archive/README_zh_CN.md) · [改名测试](archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [提交与取消测试](archive/src/test/java/org/nervousync/archive/zip/ZipWorkflowAcceptanceTest.java)

## 一个错误码，三种本地化提示

新建一个空目录，仅复制上面完整 ZIP 示例中的 POM 到该目录。将 `utils-archive` 替换为 `utils-i18n`，保持版本号不变。用 UTF-8 保存以下两个文件。

**`src/main/resources/META-INF/i18n/Resources.json`**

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

**`src/main/java/Orders.java`**

```java
import org.nervousync.utils.i18n.MultilingualUtils;

public class Orders {
    public static void main(String[] args) {
        var orders = MultilingualUtils.newAgent("example", "orders");
        for (String lang : new String[]{"en", "zh-CN", "zh-TW"}) {
            System.out.println(orders.errorMessage(0x1001L, lang, "A-42"));
        }
    }
}
```

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Orders"
```

```text
Order A-42 was not found.
未找到订单 A-42。
找不到訂單 A-42。
```

## 更多示例

### 将 Markdown 转成 HTML

引入 [`utils-markdown`](markdown/README_zh_CN.md) 或 [`utils-all`](all/README_zh_CN.md)。以下示例将粗体文本转换为 HTML，并启用原始 HTML 标签转义。

```java
String html = org.nervousync.utils.md.MarkdownUtils.markdownToHtml("**Ready**", true);
System.out.print(html); // <p><strong>Ready</strong></p>
```

### 生成 ID

引入 `org.nervousync:utils-id:2.0.0-SNAPSHOT`，导入 `org.nervousync.utils.id.IDUtils`，即可在方法体中调用以下代码。

```java
System.out.println(IDUtils.UUIDv7());
System.out.println(IDUtils.ULID());
System.out.println(IDUtils.CUIDv2());
```

### 读取应用配置

使用 `utils-config` 时，在应用启动时初始化一次 `ConfigureManager`。读取带 `@OutputConfig` 注解的配置类时，显式处理配置缺失的情况。示例中的 `AppSettings` 代表你的配置类。

```java
ConfigureManager.initialize();
var settings = ConfigureManager.getInstance()
        .readConfigure(AppSettings.class)
        .orElseThrow(() -> new IllegalStateException("Missing settings"));
```

使用 `@Password` 标注字段前，请先通过 `SecureFactory` 注册对应的安全配置。 [ConfigureManager](config/src/main/java/org/nervousync/configs/ConfigureManager.java) · [StartupManager](config/src/main/java/org/nervousync/launcher/StartupManager.java)

## 模块一览

所有模块共用 `org.nervousync` 组名，可按任务选择依赖。

| 模块 | 用途 |
|---|---|
| [`utils-archive`](archive/README_zh_CN.md) | ZIP 编辑与回滚、分卷归档、TAR 流 |
| [`utils-i18n`](i18n/README_zh_CN.md) | 多语言错误码、语言别名和 ICU 消息格式化 |
| [`i18n-maven-plugin`](i18n-maven-plugin/README_zh_CN.md) | 在构建时生成资源包元数据和多语言 JSON |
| [`utils-config`](config/README_zh_CN.md) | 配置读写与应用启动项管理 |
| [`utils-id`](id/README_zh_CN.md) | UUID v1–v7、ULID、CUID、Snowflake、NanoID 和 SparkID |
| [`utils-commons`](commons/README_zh_CN.md) | 文件操作、字节转换、坐标转换与 SPI 接口 |
| [`utils-beans`](beans/README_zh_CN.md) | JavaBean 映射与 XML、JSON、YAML 转换 |
| [`utils-security`](security/README_zh_CN.md) | 密码哈希、签名、证书、HOTP 和 TOTP |
| [`utils-net`](net/README_zh_CN.md) | HTTP、REST、SOAP、SMB、SNMP 和 JMX |
| [`utils-mail`](mail/README_zh_CN.md) | 收发邮件、管理文件夹与邮件标记 |
| [`utils-markdown`](markdown/README_zh_CN.md) | 将 Markdown 表格、任务列表和标题渲染为 HTML |
| [`utils-office`](office/README_zh_CN.md) | 读写 XLS 和 XLSX 工作簿 |
| [`utils-image`](image/README_zh_CN.md) | 图像缩放、水印、条形码与二维码 |
| [`utils-log4j`](log4j/README_zh_CN.md) | Log4j 2 日志配置 |
| [`utils-bom`](bom/README_zh_CN.md) | 统一 Maven 和 Gradle 依赖版本 |
| [`utils-all`](all/README_zh_CN.md) | 面向多模块应用的聚合包 |

BOM 已管理 `utils-markdown` 的版本。使用 `utils-all` 时已包含 Markdown 功能，无需重复添加依赖。请在 `build/plugins` 下配置 `i18n-maven-plugin`。

**从 1.x 升级**　将 `utils-zip` 替换为 `utils-archive`，并迁移到 `org.nervousync.archive`。2.x 不再包含 `org.nervousync.zip` 旧包。请同时检查 record 访问器，例如 `ArchiveDescriptor.getFormat()` 已改为 `format()`。

## 同时使用多个模块

导入一次 BOM，再声明实际使用的模块。

<details>
<summary>Maven</summary>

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
    <artifactId>utils-archive</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-i18n</artifactId>
  </dependency>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-markdown</artifactId>
  </dependency>
</dependencies>
```

</details>

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}
dependencies {
    implementation(platform("org.nervousync:utils-bom:2.0.0-SNAPSHOT"))
    implementation("org.nervousync:utils-archive")
    implementation("org.nervousync:utils-i18n")
    implementation("org.nervousync:utils-markdown")
}
```

</details>

## 模块如何协作

`utils-commons` 通过 Java SPI 加载服务提供者。引入扩展模块即可提供相应实现。打包为单个 JAR 时，请合并 `META-INF/services` 中的服务声明，并检查多语言资源是否完整。

```mermaid
flowchart LR
    A["utils-commons"] --> B["Java ServiceLoader"]
    B -->|BeanConverter| C["utils-beans"]
    B -->|MessageProvider| D["utils-i18n"]
    B -->|CryptoProvider| E["utils-security"]
    B -->|LogConfigurator| F["utils-log4j"]
```

## 更多用法与测试

[对象映射](beans/src/test/java/org/nervousync/test/beans/BeanTest.java) · [坐标转换](commons/src/test/java/org/nervousync/test/commons/LocationTest.java) · [ID 生成](id/src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [HOTP / TOTP](security/src/test/java/org/nervousync/test/otp/OTPTest.java) · [多语言日志](i18n/src/test/java/org/nervousync/test/utils/MultilingualTest.java)

## 从源码构建与测试

使用 JDK 17 或更高版本，在仓库根目录执行 Maven 命令。

```sh
git clone --branch mainline https://github.com/wmkm0113/utils.git
cd utils
mvn -B clean verify
```

如需在独立项目中运行以上示例，请安装 BOM 和对应模块。`-am` 会同时构建仓库内的依赖。

```sh
mvn -pl archive,i18n,id,config,markdown,bom -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

邮件集成测试会操作邮箱。配置前请阅读 [`utils-mail`](mail/README_zh_CN.md)，使用隔离测试账号。

## 参与贡献与支持

欢迎提交翻译、测试和代码改进，请参阅[贡献指南](CONTRIBUTING.md)。在 [GitHub Issues](https://github.com/wmkm0113/utils/issues) 反馈问题时，请附上 JDK、模块版本、最小复现示例和预期结果。安全问题请按[安全报告指南](SECURITY_zh_CN.md)私下提交。

[联系维护者](mailto:wmkm0113@gmail.com?subject=bugs_and_features) · [关注 @wmkm0113](https://twitter.com/wmkm0113) · [Apache License 2.0](LICENSE)

<details>
<summary>定制开发与捐赠</summary>

如需付费定制开发，请将需求和预算发送至 [wmkm0113@gmail.com](mailto:wmkm0113@gmail.com?subject=payment_features)。费用按工作量评估。也欢迎通过以下地址捐赠。

- Bitcoin · `bc1q3nfj9gafu3x25ea260g7cyhh5s9gnx347tznsf`
- Ethereum · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`
- Solana · `4Fvujk8DEkVAtYwzim1vrobNm4s72Ra6Xrsu83v2hqE2`
- BNB · `0x849D143e943bAA6Dd078d02ebAEc205E2b00a7CA`

</details>

如果示例帮你解决了问题，欢迎给 [Nervousync Utils](https://github.com/wmkm0113/utils) 点一颗 Star，方便日后查阅。
