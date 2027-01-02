# utils-markdown

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/tree/mainline/markdown)

**Java 11+** · `org.nervousync:utils-markdown:1.5.0` · `release/1.x`

使用 `MarkdownUtils.markdownToHtml` 將 Markdown 轉成網頁或預覽所需的 HTML 片段。支援表格、工作清單、自動連結、標題 ID、圖片屬性、刪除線與插入文字。開頭的 YAML 中繼資料不會出現在正文中。

## 安裝相依套件

在 Maven 加入下列相依套件。若已匯入 [utils-bom](../bom/README_zh_TW.md) `1.5.0`，可省略版本號。使用 [utils-all](../all/README_zh_TW.md) 時無須重複加入。

```xml
<dependency>
  <groupId>org.nervousync</groupId>
  <artifactId>utils-markdown</artifactId>
  <version>1.5.0</version>
</dependency>
```

### Gradle (Kotlin DSL)

```kotlin
repositories {
    mavenCentral()
}

dependencies {
    implementation("org.nervousync:utils-markdown:1.5.0")
}
```

## 產生預覽

```java
import org.nervousync.utils.md.MarkdownUtils;

public class Demo {
    public static void main(String[] args) {
        String source = "~~Draft~~ ++Published++";
        System.out.print(MarkdownUtils.markdownToHtml(source, true));
    }
}
```

```html
<p><del>Draft</del> <ins>Published</ins></p>
```

單一參數的多載會保留原始 HTML。傳入 `true` 可跳脫輸入中的 HTML 標籤。若內容來自使用者，嵌入網頁前還應檢查連結並過濾產生的 HTML。

## 驗證與原始碼

若要從原始碼安裝，請在儲存庫根目錄執行下列指令。

```sh
mvn -pl markdown -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

單獨執行轉換測試。

```sh
mvn -pl markdown -am test -Dtest=MarkdownConverterTest "-Dsurefire.failIfNoSpecifiedTests=false"
```

[MarkdownUtils](src/main/java/org/nervousync/utils/md/MarkdownUtils.java) · [MarkdownConverterTest](src/test/java/org/nervousync/markdown/MarkdownConverterTest.java) · [utils-commons](../commons/README_zh_TW.md)
