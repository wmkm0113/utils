# utils-config

[English](README.md) · **简体中文** · [繁體中文](README_zh_TW.md)　|　[项目首页](../README_zh_CN.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/config/README_zh_CN.md)

**Java 17+** · `org.nervousync:utils-config:2.0.0-SNAPSHOT`

将配置对象保存到目录，通过后缀区分环境，并在常驻 Java 进程中管理启动项。

## 功能与入口

| API 或组件 | 使用说明 |
|---|---|
| `ConfigureManager.initialize` | 指定存储目录并启动定期文件扫描。默认目录为用户主目录下的 `.configs`。 |
| `saveConfigure` / `readConfigure` | 用 `@OutputConfig` 指定 XML、JSON 或 YAML。检查保存结果，并处理读取返回的空 Optional。 |
| `checkExists` / `identifyCode` / `importConfigure` | 检查配置是否存在、获取内容标识或导入配置。后缀应与保存时一致。 |
| `AutoConfig` / `Configuration` | 先初始化管理器，再创建 AutoConfig 子类实例。基类构造函数会加载标有 `@Configuration` 的字段。 |
| `StartupManager` / `StartupLauncher` | 通过 SPI 发现启动器，按类名管理启动、停止和重启。 |

## 安装依赖

本版本为快照。先在仓库根目录用 JDK 17 或更新版本执行以下命令，将所需项目模块安装到本地 Maven 仓库。

```sh
mvn -pl "config" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

直接依赖的 Nervousync 模块有 [`utils-commons`](../commons/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md)。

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

## 保存并读取带后缀的配置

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

在 IDE 中用独立 JVM 运行 `Demo.main`。

示例在新建的临时目录写入 `Settings_demo.json`，输出 `eu`。管理器的定时线程会保持运行。独立试用时，确认结果后停止 JVM，再清理该临时目录。

## 集成注意事项

使用 `@Password` 前先在 `SecureFactory` 注册对应配置。保存过程可能改写传入对象的标注字符串字段。需要还原值时，请重新读取实例。

在应用启动时初始化一次管理器。`removeConfigure` 还会匹配文件名前缀，删除前请检查同前缀的其他配置。

## 源码与相关指南

[ConfigureManager](src/main/java/org/nervousync/configs/ConfigureManager.java) · [AutoConfig](src/main/java/org/nervousync/configs/AutoConfig.java) · [Configuration](src/main/java/org/nervousync/annotations/configs/Configuration.java) · [Password](src/main/java/org/nervousync/annotations/configs/Password.java) · [StartupManager](src/main/java/org/nervousync/launcher/StartupManager.java) · [StartupLauncher](src/main/java/org/nervousync/launcher/StartupLauncher.java) · [ProxyConfigBuilder](src/main/java/org/nervousync/proxy/ProxyConfigBuilder.java) · [ConfigureTest](src/test/java/org/nervousync/test/config/ConfigureTest.java)

[`utils-beans`](../beans/README_zh_CN.md) · [`utils-security`](../security/README_zh_CN.md) · [`utils-mail`](../mail/README_zh_CN.md)
