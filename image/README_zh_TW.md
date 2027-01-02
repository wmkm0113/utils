# utils-image

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/image/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-image:2.0.0-SNAPSHOT`

產生與辨識條碼及 QR Code，處理影像並比較視覺相似度。範例全程在記憶體中處理 QR Code。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `CodeOptions.newBuilder` | 選擇 ZXing 的 BarcodeFormat、尺寸、字元編碼、顏色及對應的錯誤更正設定。 |
| `CodeUtils.generate` / `parse` | 輸出 BufferedImage、檔案或串流。以指定編碼從 BufferedImage、位元組陣列或輸入串流解碼。 |
| `ImageUtils` / `CutOptions` | 讀取尺寸、裁切、依比例或目標尺寸縮放，也可處理記憶體中的影像。 |
| `MarkOptions` | 設定圖示或文字浮水印並選擇位置。 |
| `dHash` / `pHash` | 使用對應的漢明距離方法比較感知雜湊值，為相似影像排序。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "image" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-image</artifactId>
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
    implementation("org.nervousync:utils-image:2.0.0-SNAPSHOT")
}
```

</details>

## 產生並辨識 QR Code

`src/main/java/Demo.java` · UTF-8

```java
import com.google.zxing.BarcodeFormat;
import org.nervousync.beans.image.CodeOptions;
import org.nervousync.utils.image.CodeUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var options = CodeOptions.newBuilder(BarcodeFormat.QR_CODE)
                .codeSize(256, 256).build();
        var image = CodeUtils.generate("order:A-42", options);
        if (image == null) throw new IllegalStateException("QR generation failed");
        String value = CodeUtils.parse(image, "UTF-8");
        if (!"order:A-42".equals(value)) throw new AssertionError(value);
        System.out.println(value);
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

解碼結果應為 `order:A-42`。範例分別檢查影像產生及內容辨識。

## 整合注意事項

縮放或加入標誌後請重新解碼最終影像。相似度搜尋的門檻應由自己的樣本配對決定，不能只憑較小的漢明距離認定檔案完全相同。

## 原始碼與相關指南

[CodeOptions](src/main/java/org/nervousync/beans/image/CodeOptions.java) · [CodeUtils](src/main/java/org/nervousync/utils/image/CodeUtils.java) · [ImageUtils](src/main/java/org/nervousync/utils/image/ImageUtils.java) · [CutOptions](src/main/java/org/nervousync/beans/image/CutOptions.java) · [MarkOptions](src/main/java/org/nervousync/beans/image/MarkOptions.java) · [CodeTest](src/test/java/org/nervousync/test/image/CodeTest.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-office`](../office/README_zh_TW.md)
