# utils-net

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/net/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-net:2.0.0-SNAPSHOT`

构建 HTTP 请求、对接远程服务并处理网络文件。示例将构建请求与发送请求分开，可以离线运行。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `RequestInfo.builder` | 设置 URL、方法、超时、请求头、Cookie、代理、查询参数和上传内容。 |
| `RequestUtils` | 用 `sendRequest` 指定响应类型，或用 `sendAsyncRequest` 传入 JDK 响应处理器。也可处理查询字符串和 Servlet 请求属性。 |
| `ServiceUtils` / `CookieUtils` | 创建 SOAP 和 REST 客户端，或在 Servlet 应用中管理 Cookie。 |
| `IPUtils` | 转换子网掩码、IPv4 与 IPv6 表示、字节数组及数值。 |
| `EnhanceFileUtils` / `SambaDataFile` | 复制、分段及合并文件，或将支持定位的 SMB 数据源传给归档接口。 |
| `SNMPUtils` / `JMXUtils` | 调度 SNMP 监控任务并注册或注销 JMX MBean。结束时调用 `SNMPUtils.destroy()` 释放监控资源。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "net" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md) · [`utils-beans`](../beans/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-net</artifactId>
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
    implementation("org.nervousync:utils-net:2.0.0-SNAPSHOT")
}
```

</details>

## 离线构建请求并转换掩码

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.beans.request.RequestInfo;
import org.nervousync.enumerations.web.HttpMethodOption;
import org.nervousync.utils.net.IPUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var request = RequestInfo.builder(HttpMethodOption.GET)
                .requestUrl("https://example.org/orders")
                .addParameter("page", new String[]{"1"})
                .build();
        System.out.println(request.getRequestUrl());
        System.out.println(IPUtils.CIDRToNetmask(24));
    }
}
```

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

输出的 URL 仍为 `https://example.org/orders`，参数单独存放。第二行是 `255.255.255.0`。

## 集成注意事项

Jakarta Servlet 采用 provided 范围，使用 Servlet 辅助方法时需由容器或应用提供 API。实际超时和服务凭据由调用方配置。

## 源码与相关指南

[RequestInfo](src/main/java/org/nervousync/beans/request/RequestInfo.java) · [RequestUtils](src/main/java/org/nervousync/utils/net/RequestUtils.java) · [ServiceUtils](src/main/java/org/nervousync/utils/net/ServiceUtils.java) · [IPUtils](src/main/java/org/nervousync/utils/net/IPUtils.java) · [EnhanceFileUtils](src/main/java/org/nervousync/utils/net/EnhanceFileUtils.java) · [SambaDataFile](src/main/java/org/nervousync/archive/data/SambaDataFile.java) · [SNMPUtils](src/main/java/org/nervousync/utils/net/SNMPUtils.java) · [JMXUtils](src/main/java/org/nervousync/utils/net/JMXUtils.java) · [RequestTest](src/test/java/org/nervousync/test/net/RequestTest.java) · [IPTest](src/test/java/org/nervousync/test/net/IPTest.java) · [SNMPTest](src/test/java/org/nervousync/test/net/SNMPTest.java)

[`utils-archive`](../archive/README_zh_CN.md) · [`utils-mail`](../mail/README_zh_CN.md)
