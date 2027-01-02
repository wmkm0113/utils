# utils-markdown

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/markdown/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-markdown:2.0.0-SNAPSHOT` · `mainline`

使用 `MarkdownUtils.markdownToHtml` 將 Markdown 轉成網頁或預覽所需的 HTML 片段。支援表格、工作清單、自動連結、標題 ID、圖片屬性、刪除線與插入文字。開頭的 YAML 中繼資料不會出現在正文中。

## 從儲存庫根目錄建置

在 `mainline` 分支執行以下指令，將本模組與相依套件安裝到 Maven 本機儲存庫。

```sh
mvn -pl markdown -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

單獨使用時請加入下列相依套件。若已匯入 [utils-bom](../bom/README_zh_TW.md)，可省略版本號。使用 [utils-all](../all/README_zh_TW.md) 時無須重複加入。

```xml
<dependency>
  <groupId>org.nervousync</groupId>
  <artifactId>utils-markdown</artifactId>
  <version>2.0.0-SNAPSHOT</version>
</dependency>
```

Gradle 專案以 `mavenLocal()` 解析本機建置結果，以 `mavenCentral()` 取得第三方相依套件。

```kotlin
repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-markdown:2.0.0-SNAPSHOT")
}
```

## 產生預覽

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.md.MarkdownUtils;

public class Demo {
    public static void main(String[] args) {
        String source = "~~Draft~~ ++Published++";
        System.out.print(MarkdownUtils.markdownToHtml(source, true));
    }
}
```

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

```html
<p><del>Draft</del> <ins>Published</ins></p>
```

單一參數的多載會保留原始 HTML。傳入 `true` 可跳脫輸入中的 HTML 標籤。若內容來自使用者，嵌入網頁前還應檢查連結並過濾產生的 HTML。

## 驗證與原始碼

```sh
mvn -pl markdown -am test -Dtest=MarkdownConverterTest "-Dsurefire.failIfNoSpecifiedTests=false"
```

[MarkdownUtils](src/main/java/org/nervousync/utils/md/MarkdownUtils.java) · [MarkdownConverterTest](src/test/java/org/nervousync/markdown/MarkdownConverterTest.java) · [utils-commons](../commons/README_zh_TW.md)
