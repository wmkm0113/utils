# utils-config

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/config/README_zh_TW.md)

**Java 17+** · `org.nervousync:utils-config:2.0.0-SNAPSHOT`

將設定物件儲存於目錄中，以後綴區分環境，並在常駐 Java 程序中管理啟動項目。

## 功能與入口

| API 或元件 | 使用說明 |
|---|---|
| `ConfigureManager.initialize` | 指定儲存目錄並啟動定期檔案掃描。預設目錄為使用者家目錄下的 `.configs`。 |
| `saveConfigure` / `readConfigure` | 用 `@OutputConfig` 指定 XML、JSON 或 YAML。檢查儲存結果，並處理讀取時回傳的空 Optional。 |
| `checkExists` / `identifyCode` / `importConfigure` | 檢查設定是否存在、取得內容識別碼或匯入設定。後綴須與儲存時相同。 |
| `AutoConfig` / `Configuration` | 先初始化管理器，再建立 AutoConfig 子類別的實例。基底類別建構式會載入標有 `@Configuration` 的欄位。 |
| `StartupManager` / `StartupLauncher` | 透過 SPI 尋找啟動器，依類別名稱管理啟動、停止與重新啟動。 |

## 安裝相依套件

此版本為快照。先在儲存庫根目錄使用 JDK 17 或更新版本執行以下指令，將所需模組安裝至本機 Maven 儲存庫。

```sh
mvn -pl "config" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接相依的 Nervousync 模組有 [`utils-commons`](../commons/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md)。

### Maven

```xml
<dependencies>
  <dependency>
    <groupId>org.nervousync</groupId>
    <artifactId>utils-config</artifactId>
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
    implementation("org.nervousync:utils-config:2.0.0-SNAPSHOT")
}
```

</details>

## 儲存並讀取含後綴的設定

`src/main/java/Demo.java` · UTF-8

```java
import java.nio.file.Files;
import org.nervousync.annotations.beans.OutputConfig;
import org.nervousync.configs.ConfigureManager;
import org.nervousync.enumerations.beans.StringType;

public class Demo {
    @OutputConfig(type = StringType.JSON)
    public static class Settings {
        private String region;
        public String getRegion() { return region; }
        public void setRegion(String region) { this.region = region; }
    }

    public static void main(String[] args) throws Exception {
        var folder = Files.createTempDirectory("settings-");
        ConfigureManager.initialize(folder.toString());
        var manager = ConfigureManager.getInstance();
        var settings = new Settings();
        settings.setRegion("eu");
        if (!manager.saveConfigure(settings, "demo")) throw new IllegalStateException();
        Settings saved = manager.readConfigure(Settings.class, "demo").orElseThrow();
        System.out.println(saved.getRegion());
    }
}
```

請在 IDE 中使用獨立 JVM 執行 `Demo.main`。

範例會在新的暫存目錄寫入 `Settings_demo.json`，輸出 `eu`。管理器的排程執行緒會持續運作。單獨試用時，請在確認結果後停止 JVM，再清理該暫存目錄。

## 整合注意事項

使用 `@Password` 前先在 `SecureFactory` 註冊對應設定。儲存過程可能會改寫傳入物件的已標註字串欄位。需要還原值時，請重新讀取實例。

請在應用程式啟動時初始化一次管理器。`removeConfigure` 也會比對檔名前綴，移除前請檢查前綴相同的其他設定。

## 原始碼與相關指南

[ConfigureManager](src/main/java/org/nervousync/configs/ConfigureManager.java) · [AutoConfig](src/main/java/org/nervousync/configs/AutoConfig.java) · [Configuration](src/main/java/org/nervousync/annotations/configs/Configuration.java) · [Password](src/main/java/org/nervousync/annotations/configs/Password.java) · [StartupManager](src/main/java/org/nervousync/launcher/StartupManager.java) · [StartupLauncher](src/main/java/org/nervousync/launcher/StartupLauncher.java) · [ProxyConfigBuilder](src/main/java/org/nervousync/proxy/ProxyConfigBuilder.java) · [ConfigureTest](src/test/java/org/nervousync/test/config/ConfigureTest.java)

[`utils-beans`](../beans/README_zh_TW.md) · [`utils-security`](../security/README_zh_TW.md) · [`utils-mail`](../mail/README_zh_TW.md)
