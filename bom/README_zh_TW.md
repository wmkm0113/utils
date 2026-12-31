# utils-bom

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml)

**Java 17+** · `org.nervousync:utils-bom:2.0.0-SNAPSHOT` · POM

匯入這份 BOM 來統一管理應用程式中的 Nervousync 模組版本，再依需求宣告執行階段的相依套件。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `dependencyManagement` | 通常在父 POM 匯入一次。繼承該設定的子專案可省略受管理模組的版本。 |
| `platform` | 在 Gradle 中，將平台及所需模組加入同一相依設定。 |
| `utils-commons + utils-id` | 範例宣告兩個未指定版本號的相依套件，並各呼叫一個 API。 |

## 受管理的模組

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-all`](../all/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md) · [`utils-beans`](../beans/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-image`](../image/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md) · [`utils-net`](../net/README_zh_TW.md) · [`utils-office`](../office/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md)

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "bom,commons,id" -am install -DskipTests "-Dmaven.javadoc.skip=true"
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
}
```

</details>

## 使用小型應用程式驗證相依版本

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;
import org.nervousync.utils.commons.StringUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        String id = IDUtils.UUIDv7().toString();
        System.out.println(StringUtils.notBlank(id));
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

執行後會輸出 `true`。在使用端專案執行 `mvn dependency:tree "-Dincludes=org.nervousync"` 檢視實際解析的版本。

## 整合注意事項

BOM 僅為其 POM 列出的套件提供版本限制，不會加入 Java 類別。若版本不符，請用 `mvn help:effective-pom` 檢查明確覆寫的版本及其他已匯入的 BOM。

## 原始碼與相關指南

[`utils-all`](../all/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-commons`](../commons/README_zh_TW.md)
