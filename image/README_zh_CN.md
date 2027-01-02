# utils-image

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/image/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-image:2.0.0-SNAPSHOT`

生成和识别条码及二维码，处理图像并比较视觉相似度。示例全程在内存中处理二维码。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `CodeOptions.newBuilder` | 选择 ZXing 的 BarcodeFormat、尺寸、字符编码、颜色和对应的纠错参数。 |
| `CodeUtils.generate` / `parse` | 输出 BufferedImage、文件或流。用指定编码从 BufferedImage、字节数组或输入流解码。 |
| `ImageUtils` / `CutOptions` | 读取尺寸、裁切、按比例或目标尺寸缩放，也可处理内存中的图像。 |
| `MarkOptions` | 设置图标或文字水印并选择位置。 |
| `dHash` / `pHash` | 使用对应的汉明距离方法比较感知哈希，为相似图像排序。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "image" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md)。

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

## 生成并识别二维码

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

在使用方项目中用 Maven 3.9 或更新版本运行，编译目标设为 Java 17 或更高。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

解码结果应为 `order:A-42`。示例分别检查图像生成和内容识别。

## 集成注意事项

缩放或添加徽标后请重新解码最终图像。相似检索的阈值应通过自己的样本对确定，不能只凭较小的汉明距离认定文件完全相同。

## 源码与相关指南

[CodeOptions](src/main/java/org/nervousync/beans/image/CodeOptions.java) · [CodeUtils](src/main/java/org/nervousync/utils/image/CodeUtils.java) · [ImageUtils](src/main/java/org/nervousync/utils/image/ImageUtils.java) · [CutOptions](src/main/java/org/nervousync/beans/image/CutOptions.java) · [MarkOptions](src/main/java/org/nervousync/beans/image/MarkOptions.java) · [CodeTest](src/test/java/org/nervousync/test/image/CodeTest.java)

[`utils-commons`](../commons/README_zh_CN.md) · [`utils-office`](../office/README_zh_CN.md)
