# utils-id

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/id/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-id:2.0.0-SNAPSHOT`

依儲存型別選擇識別碼格式。IDUtils 提供明確的回傳型別，免去對通用產生器結果進行強制轉型。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `UUIDv1 … UUIDv7` | 回傳 java.util.UUID。版本 3 與 5 接受位元組輸入，需要第 7 版格式時使用 UUIDv7。 |
| `ULID` / `CUIDv1` / `CUIDv2` | 回傳值物件，寫入文字欄位時再轉成字串。CUIDv2 也可指定長度。 |
| `nano` / `nanoConfig` | 產生字串，可設定字元集與長度。 |
| `snowflake` / `sparkID` | 設定 Snowflake 的起始時間、裝置編號與執行個體編號。SparkID 可指定起始時間。 |
| `registeredGenerators` / `generate` | 依名稱尋找 `IGenerator` 實作。名稱未註冊時可能回傳 null，建議先檢查註冊清單。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "id" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-id</artifactId>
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
    implementation("org.nervousync:utils-id:2.0.0-SNAPSHOT")
}
```

</details>

## 檢查 UUID 版本與已註冊的產生器

`src/main/java/Demo.java` · UTF-8

```java
import org.nervousync.utils.id.IDUtils;

public class Demo {
    public static void main(String[] args) throws Exception {
        var id = IDUtils.UUIDv7();
        System.out.println(id.version());
        System.out.println(IDUtils.ULID());
        System.out.println(IDUtils.CUIDv2());
        System.out.println(IDUtils.registeredGenerators());
    }
}
```

在使用端專案中使用 Maven 3.9 或更新版本執行，編譯目標設為 Java 17 或更新版本。

```sh
mvn compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java "-Dexec.mainClass=Demo"
```

第一行應為 `7`。接下來兩個值每次不同。最後一行列出目前類別路徑中的產生器名稱，順序不固定。

## 整合注意事項

啟動時設定共用產生器，為同時運作的節點分配不同的 Snowflake 裝置與執行個體編號組合。`destroy()` 會清空註冊表，請勿在單次請求結束時呼叫。

## 原始碼與相關指南

[IDUtils](src/main/java/org/nervousync/utils/id/IDUtils.java) · [IGenerator](src/main/java/org/nervousync/generator/IGenerator.java) · [SnowflakeGenerator](src/main/java/org/nervousync/generator/snowflake/SnowflakeGenerator.java) · [UUIDv7Generator](src/main/java/org/nervousync/generator/uuid/impl/UUIDv7Generator.java) · [ULIDGenerator](src/main/java/org/nervousync/generator/ulid/ULIDGenerator.java) · [GeneratorTest](src/test/java/org/nervousync/test/generator/GeneratorTest.java) · [GeneratorBenchmark](src/test/java/org/nervousync/test/generator/GeneratorBenchmark.java)

[`utils-commons`](../commons/README_zh_TW.md) · [`utils-bom`](../bom/README_zh_TW.md)
