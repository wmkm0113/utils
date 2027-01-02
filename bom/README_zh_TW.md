# utils-bom

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/bom/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-bom:2.0.0-SNAPSHOT` · POM

匯入這份 BOM 來統一管理應用程式中的 Nervousync 模組版本，再依需求宣告執行階段的相依套件。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `dependencyManagement` | 通常在父 POM 匯入一次。繼承該設定的子專案可省略受管理模組的版本。 |
| `platform` | 在 Gradle 中，將平台及所需模組加入同一相依設定。 |
| `utils-commons` / `utils-id` / `utils-markdown` | 三個相依套件均無須指定版本。範例產生 ID，將其轉成 HTML 並驗證結果。 |

## 受管理的模組

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-all`](../all/README_zh_TW.md) · [`utils-archive`](../archive/README_zh_TW.md) · [`utils-beans`](../beans/README_zh_TW.md) · [`utils-config`](../config/README_zh_TW.md) · [`utils-i18n`](../i18n/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-image`](../image/README_zh_TW.md) · [`utils-log4j`](../log4j/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md) · [`utils-markdown`](../markdown/README_zh_TW.md) · [`utils-net`](../net/README_zh_TW.md) · [`utils-office`](../office/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md)

BOM 統一管理 [`utils-markdown`](../markdown/README_zh_TW.md) 的版本，使用時仍須宣告該相依套件。請在 `build/plugins` 下另外指定 [i18n-maven-plugin](../i18n-maven-plugin/README_zh_TW.md) 的版本。

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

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

## 使用小型應用程式驗證相依版本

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

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

執行後會輸出 `true`。在使用端專案執行 `mvn dependency:tree "-Dincludes=org.nervousync"` 檢視實際解析的版本。

## 整合注意事項

BOM 僅為其 POM 列出的套件提供版本限制，不會加入 Java 類別。若版本不符，請用 `mvn help:effective-pom` 檢查明確覆寫的版本及其他已匯入的 BOM。

## 原始碼與相關指南

[`utils-all`](../all/README_zh_TW.md) · [`utils-id`](../id/README_zh_TW.md) · [`utils-commons`](../commons/README_zh_TW.md)
