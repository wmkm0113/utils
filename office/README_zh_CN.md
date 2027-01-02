# utils-office

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/office/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-office:2.0.0-SNAPSHOT`

通过 Apache POI 读取 XLS 和 XLSX 工作簿，按工作表和行范围取数，再将结果写入文件或输出流。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `excelRowsCount` / `sheetExists` | 读取行数，在加载单元格数据前检查必需的工作表。 |
| `readExcel` | 整本读取时返回按工作表名索引的映射，单表返回字符串行列表。使用输入流时需指定扩展名。 |
| `UserModelReaderImpl` / `EventModelReaderImpl` | XLS 使用用户模型，XLSX 使用事件解析。限制读取行范围可以缩小返回的集合。 |
| `newWriter` / `sheetWriter` | 打开已有工作簿，路径不存在时创建。按名称选择工作表，使用从 0 开始的 `writeData` 或 `appendData` 写入。 |
| `ExcelWriter.write` | 写入目标路径或指定的 OutputStream。关闭工作簿前应显式调用写入方法。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "office" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-office</artifactId>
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
    implementation("org.nervousync:utils-office:2.0.0-SNAPSHOT")
}
```

</details>

## 写入两行，再读回订单号

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.file.Files;
import java.util.List;
import org.nervousync.utils.office.OfficeUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var dir = Files.createTempDirectory("orders-");
        var file = dir.resolve("orders.xlsx");
        try {
            try (var book = OfficeUtils.newWriter(file.toString())) {
                var sheet = book.sheetWriter("Orders");
                sheet.writeData(0, List.of("ID", "Status"));
                sheet.writeData(1, List.of("A-42", "Ready"));
                book.write();
            }
            var rows = OfficeUtils.readExcel(file.toString(), "Orders");
            System.out.println(rows.get(1).get(0));
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

输出 `A-42` 后删除样例工作簿和临时目录。

## 集成注意事项

新建工作簿请使用尚不存在的路径，已有的空文件也会被尝试作为工作簿打开。读取结果是文本，导出编号时请显式保留前导零等格式。

读取上传的工作簿可调用 `OfficeUtils.readExcel(input, "xlsx")`。统计行数时参数顺序相反，使用 `OfficeUtils.excelRowsCount("xlsx", input)`。每次操作请重新打开输入流，并用 try-with-resources 关闭。

## 源码与相关指南

[OfficeUtils](src/main/java/org/nervousync/utils/office/OfficeUtils.java) · [ExcelReader](src/main/java/org/nervousync/office/excel/ExcelReader.java) · [ExcelWriter](src/main/java/org/nervousync/office/excel/ExcelWriter.java) · [SheetWriter](src/main/java/org/nervousync/office/excel/SheetWriter.java) · [EventModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/EventModelReaderImpl.java) · [UserModelReaderImpl](src/main/java/org/nervousync/office/excel/core/impl/UserModelReaderImpl.java) · [OfficeTest](src/test/java/org/nervousync/test/office/OfficeTest.java)

[`utils-image`](../image/README_zh_CN.md) · [`utils-archive`](../archive/README_zh_CN.md) · [`utils-log4j`](../log4j/README_zh_CN.md)
