# utils-beans

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/beans/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-beans:2.0.0-SNAPSHOT`

当 JSON 接口与 YAML 配置文件描述同一份数据时，可以共用一个 JavaBean。本模块提供 BeanConverter 实现，由 BeanUtils 在运行时加载。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `BeanUtils.objectToString` / `stringToObject` | 用 StringType 选择 JSON、YAML 或 XML。Jackson 处理 JSON 和 YAML，XML 交由默认转换器处理。 |
| `streamToList` / `streamToMap` | 从流读取指定元素类型的列表，或读取 JSON、YAML 映射。列表传入元素类型。 |
| `BeanProperty` / `DataTransfer` | 映射不同类型的属性，为数值、日期、嵌套对象或二进制字段选择适配器。 |
| `OutputConfig` / `Signature` | 声明输出格式和签名字段。读取带签名的对象时要检查返回值，校验失败可能返回 null。 |
| `mdToHtml` | 通过 BeanUtils 调用 Flexmark，将 Markdown 转换为 HTML。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "beans" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md)。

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

## 读取 JSON 订单并验证 YAML 往返转换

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

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

重新读取 YAML 得到新的 Order，输出 `A-42`。请比较业务字段，避免依赖 YAML 的空格和换行。

## 集成注意事项

入口仍是 commons 中的 `org.nervousync.utils.beans.BeanUtils`。若 YAML 仅在打包后失效，请检查最终 JAR 中的 `META-INF/services/org.nervousync.beans.converter.BeanConverter`。

本版本使用 Jackson 3，迁移应用时请检查 Jackson 2 的导入。

## 源码与相关指南

[EnhanceBeanConverterImpl](src/main/java/org/nervousync/beans/converter/impl/EnhanceBeanConverterImpl.java) · [OutputConfig](src/main/java/org/nervousync/annotations/beans/OutputConfig.java) · [Signature](src/main/java/org/nervousync/annotations/beans/Signature.java) · [BeanTest](src/test/java/org/nervousync/test/beans/BeanTest.java) · [BeanConverterTest](src/test/java/org/nervousync/test/beans/BeanConverterTest.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-config`](../config/README_zh_CN.md) · [`utils-i18n`](../i18n/README_zh_CN.md)
