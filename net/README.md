# utils-net

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/blob/mainline/net/README.md)

**Java 11+** · `org.nervousync:utils-net:1.5.0` · [Build from source](../README.md#build-and-test-this-branch)

Build HTTP requests, integrate remote services and handle network files. The example separates request construction from sending so it can run offline.

## What the module provides

| API or component | Usage |
|---|---|
| `RequestInfo.builder` | Set the URL, method, timeouts, headers, cookies, proxy, query parameters and upload parts. |
| `RequestUtils` | Use `sendRequest` with a response type or `sendAsyncRequest` with a JDK body handler. Handle query strings and servlet request attributes. |
| `ServiceUtils` / `CookieUtils` | Create SOAP and REST clients or manage cookies in a servlet application. |
| `IPUtils` | Convert subnet masks, IPv4 and IPv6 representations, byte arrays and numeric forms. |
| `EnhanceFileUtils` / `SambaDataFile` | Copy, split and reassemble files or supply a seekable SMB source for archive operations. |
| `SNMPUtils` / `JMXUtils` | Schedule SNMP monitoring and register or unregister JMX MBeans. Release the monitor with `SNMPUtils.destroy()`. |

## Installation

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md) · [`utils-beans`](../beans/README.md).

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-net</artifactId>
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
    implementation("org.nervousync:utils-net:1.5.0")
}
```

</details>

## Prepare a request without contacting a server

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

Run from the consumer project with Maven 3.9+ and a compiler release of 11 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The URL remains `https://example.org/orders`. Parameters are stored separately. The second line is `255.255.255.0`.

## Integration notes

Jakarta Servlet is a provided dependency. Ensure that your container or application supplies the API when using servlet helpers. Configure actual timeouts and service credentials in the calling application.

In `1.5.0`, `RequestUtils.parseQueryString("tag=a&tag=b")` keeps the last value (`b`). Pass `false` as the second argument to keep encoded text. If repeated values matter, retain the original query or use the servlet parameter array.

## Source and related guides

[RequestInfo](src/main/java/org/nervousync/beans/request/RequestInfo.java) · [RequestUtils](src/main/java/org/nervousync/utils/net/RequestUtils.java) · [ServiceUtils](src/main/java/org/nervousync/utils/net/ServiceUtils.java) · [IPUtils](src/main/java/org/nervousync/utils/net/IPUtils.java) · [EnhanceFileUtils](src/main/java/org/nervousync/utils/net/EnhanceFileUtils.java) · [SambaDataFile](src/main/java/org/nervousync/archive/data/SambaDataFile.java) · [SNMPUtils](src/main/java/org/nervousync/utils/net/SNMPUtils.java) · [JMXUtils](src/main/java/org/nervousync/utils/net/JMXUtils.java) · [RequestTest](src/test/java/org/nervousync/test/net/RequestTest.java) · [IPTest](src/test/java/org/nervousync/test/net/IPTest.java) · [SNMPTest](src/test/java/org/nervousync/test/net/SNMPTest.java)

[`utils-archive`](../archive/README.md) · [`utils-mail`](../mail/README.md)
