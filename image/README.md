# utils-image

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/image/README.md)

**Java 17+** · `org.nervousync:utils-image:2.0.0-SNAPSHOT`

Generate and read machine-readable codes, transform images and compare visual similarity. The example keeps the QR image in memory.

## What the module provides

| API or component | Usage |
|---|---|
| `CodeOptions.newBuilder` | Select a ZXing BarcodeFormat, dimensions, character encoding, colors and format-specific correction settings. |
| `CodeUtils.generate` / `parse` | Generate a BufferedImage, file or stream. Decode a BufferedImage, byte array or input stream with the chosen encoding. |
| `ImageUtils` / `CutOptions` | Read dimensions, crop, resize by ratio or target size and process in-memory images. |
| `MarkOptions` | Apply an icon or text watermark and select its position. |
| `dHash` / `pHash` | Compare hashes with the matching Hamming distance method to rank visually similar images. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "image" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md).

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

## Generate and decode a QR code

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

Run from the consumer project with Maven 3.9+ and a compiler release of 17 or later.

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

The decoded value must be `order:A-42`. The example checks generation and decoding separately.

## Integration notes

Recheck the final image after resizing or adding a logo. For similarity search, choose a threshold using known pairs from your dataset. A small Hamming distance alone does not prove two files are identical.

## Source and related guides

[CodeOptions](src/main/java/org/nervousync/beans/image/CodeOptions.java) · [CodeUtils](src/main/java/org/nervousync/utils/image/CodeUtils.java) · [ImageUtils](src/main/java/org/nervousync/utils/image/ImageUtils.java) · [CutOptions](src/main/java/org/nervousync/beans/image/CutOptions.java) · [MarkOptions](src/main/java/org/nervousync/beans/image/MarkOptions.java) · [CodeTest](src/test/java/org/nervousync/test/image/CodeTest.java)

[`utils-commons`](../commons/README.md) · [`utils-office`](../office/README.md)
