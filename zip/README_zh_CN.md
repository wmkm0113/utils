# utils-zip

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/archive/README_zh_CN.md)

**Java 11+** · `org.nervousync:utils-zip:1.5.0` · POM · [从源码构建](../README_zh_CN.md#从源码构建与测试)

此目录保存 `org.nervousync:utils-zip` 的迁移 POM。自 1.4.0 起应直接引入 `org.nervousync:utils-archive`。该目录没有独立的 Java 源码。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `distributionManagement.relocation` | Maven 读取旧坐标后会解析替代模块。直接修改依赖声明可以消除迁移警告。 |
| `org.nervousync.zip` | 旧类位于 1.x 的 archive 模块中，可以先切换依赖坐标，再逐步迁移 API。 |
| `org.nervousync.archive` | 新代码使用 ArchiveFile、LocalDataFile 和 `org.nervousync.archive.zip.ZipOptions`，同时替换旧的选项及文件头类型。 |

## 安装依赖

在构建文件中使用以下替代坐标。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-archive</artifactId>
    <version>1.5.0</version>
  </dependency>
</dependencies>
```

<details>
<summary>Gradle (Kotlin DSL)</summary>

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-archive:1.5.0")
}
```

</details>

## 用新接口列出归档条目

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.nervousync.archive.ArchiveFile;
import org.nervousync.archive.data.LocalDataFile;
import org.nervousync.archive.zip.ZipOptions;

public class Demo {
    public static void main(String[] args) throws Exception {
        var path = Files.createTempFile("migration-", ".zip");
        try {
            try (var out = new ZipOutputStream(Files.newOutputStream(path))) {
                out.putNextEntry(new ZipEntry("orders.csv"));
                out.closeEntry();
            }
            try (var zip = ArchiveFile.zipFile(new LocalDataFile(path.toString(), "r"),
                                               ZipOptions.newBuilder().build())) {
                System.out.println(zip.entryList());
            }
        } finally {
            Files.deleteIfExists(path);
        }
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 11 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

JDK 创建临时样例，新读取器输出 `[orders.csv]`，随后删除临时 ZIP。

## 集成注意事项

升级至 2.x 前，请替换余下的 `org.nervousync.zip` 导入，并用代表性归档检查密码编码、分卷布局、重名路径及编辑时的提交与回滚行为。

## 源码与相关指南

[ArchiveFile](../archive/src/main/java/org/nervousync/archive/ArchiveFile.java) · [ZipOptions](../archive/src/main/java/org/nervousync/archive/zip/ZipOptions.java) · [ZipEntryRenameTest](../archive/src/test/java/org/nervousync/archive/zip/ZipEntryRenameTest.java) · [ZipTest](../archive/src/test/java/org/nervousync/test/zip/ZipTest.java)

[`utils-archive`](../archive/README_zh_CN.md)
