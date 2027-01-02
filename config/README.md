# utils-config

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/config/README.md)

**Java 17+** · `org.nervousync:utils-config:2.0.0-SNAPSHOT`

Store typed application settings in a directory, select a profile by suffix and manage startup tasks in a long-running Java process.

## What the module provides

| API or component | Usage |
|---|---|
| `ConfigureManager.initialize` | Select a storage directory and start periodic file discovery. The default directory is `.configs` under the user home. |
| `saveConfigure` / `readConfigure` | Use `@OutputConfig` to select XML, JSON or YAML. Check the save result and handle an empty Optional on read. |
| `checkExists` / `identifyCode` / `importConfigure` | Check a profile, identify saved content or import configuration data. Match the suffix used on save. |
| `AutoConfig` / `Configuration` | Initialize the manager before constructing an AutoConfig subclass. Its constructor reads fields marked `@Configuration`. |
| `StartupManager` / `StartupLauncher` | Discover launchers via SPI and manage startup, stop and restart by class name. |

## Installation

For this snapshot, first run the following command at the repository root with JDK 17 or later. It installs the required project artifacts in your local Maven repository.

```sh
mvn -pl "config" -am install -DskipTests "-Dmaven.javadoc.skip=true"
```

Direct Nervousync dependencies include [`utils-commons`](../commons/README.md) · [`utils-security`](../security/README.md).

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

## Save and read a named profile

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

Run `Demo.main` from your IDE in its own JVM.

The example writes `Settings_demo.json` in a new temporary directory and prints `eu`. The manager keeps a scheduled thread alive. In a standalone demo, stop the JVM after checking the result and remove the temporary directory when done.

## Integration notes

Register the matching configuration in `SecureFactory` before using `@Password`. The save path can modify annotated string fields on the supplied object. Read back a fresh instance when you need the restored value.

Initialize the manager once at application startup. `removeConfigure` also checks file name prefixes. Review related profiles before removing one.

## Source and related guides

[ConfigureManager](src/main/java/org/nervousync/configs/ConfigureManager.java) · [AutoConfig](src/main/java/org/nervousync/configs/AutoConfig.java) · [Configuration](src/main/java/org/nervousync/annotations/configs/Configuration.java) · [Password](src/main/java/org/nervousync/annotations/configs/Password.java) · [StartupManager](src/main/java/org/nervousync/launcher/StartupManager.java) · [StartupLauncher](src/main/java/org/nervousync/launcher/StartupLauncher.java) · [ProxyConfigBuilder](src/main/java/org/nervousync/proxy/ProxyConfigBuilder.java) · [ConfigureTest](src/test/java/org/nervousync/test/config/ConfigureTest.java)

[`utils-beans`](../beans/README.md) · [`utils-security`](../security/README.md) · [`utils-mail`](../mail/README.md)
