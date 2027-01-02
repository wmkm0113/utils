# i18n-maven-plugin

**English** · [简体中文](README_zh_CN.md) · [繁體中文](README_zh_TW.md)　|　[Project home](../README.md) · [POM](pom.xml) · [2.x · Java 17+](https://github.com/wmkm0113/utils/tree/mainline/i18n-maven-plugin)

**Java 11+** · `org.nervousync:i18n-maven-plugin:1.0.0` · `release/1.x`

Generate the bundle metadata and translated messages used by [utils-i18n](../i18n/README.md). This Maven build plugin runs during `generate-resources` for modules with `jar` packaging.

## Build from the repository root

```sh
mvn -pl i18n-maven-plugin install
```

The [parent POM](../pom.xml) already binds `enhance`. In an independent project, add the following under `build/plugins`.

```xml
<plugin>
  <groupId>org.nervousync</groupId>
  <artifactId>i18n-maven-plugin</artifactId>
  <version>1.0.0</version>
  <configuration>
    <mappings>
      <en>en-US</en>
      <zh>zh-CN</zh>
    </mappings>
  </configuration>
  <executions>
    <execution>
      <goals><goal>enhance</goal></goals>
    </execution>
  </executions>
</plugin>
```

## Build an orders bundle

For a JAR with coordinates `example:orders`, create these UTF-8 files under `src/main/resources/META-INF/`. Each row is a separate file.

| File | Contents |
|---|---|
| `Resources.properties` | `order.missing=Order {0} was not found.` |
| `Resources-en-US.properties` | `order.missing=Order {0} was not found.` |
| `Resources-zh-CN.properties` | `order.missing=未找到订单 {0}。` |
| `ErrorCode.properties` | `0x1001=order.missing` |

Run `mvn generate-resources` in the example project. The generated `i18n.xml` identifies group `example` and bundle `orders`. The JSON maps `0x1001` to `order.missing` and includes both translations. Add `Resources-zh-TW.properties` to include a Traditional Chinese translation.

## Update resources without losing edits

- `config` writes or replaces `i18n.xml` when a base file and at least one locale file exist. The default bundle is the Maven artifactId.
- `enhance` creates missing metadata and generates `i18n/Resources.json` from locale files. It preserves existing XML metadata and JSON. Only aliases pointing to available locales are emitted.
- Java Properties XML takes precedence over UTF-8 `.properties` for the same locale and error codes. Use `-Di18n.skip=true` to skip both goals.

Both outputs live under `src/main/resources/META-INF/`. Maven `clean` leaves them in place. When translations change, update the JSON too. To regenerate, back up custom entries first and move only the generated JSON aside before running `enhance`. Check the diff for named arguments. The plugin does not process `src/test/resources`.

## Repair a legacy i18n.xml

If generation fails with `SAXParseException`, check the beginning of `i18n.xml`. Older local builds could write plain `key=value` lines under this name. Back up the file, install the plugin from this branch, then run the command below in the affected JAR project with the plugin configured as above. The `config` goal replaces metadata with the project coordinates. Restore any custom bundle settings before regenerating JSON.

```sh
mvn org.nervousync:i18n-maven-plugin:1.0.0:config
mvn generate-resources
```

## Verification and source

```sh
mvn -pl i18n-maven-plugin test
```

[config](src/main/java/org/nervousync/maven/plugins/I18nConfigureMojo.java) · [enhance](src/main/java/org/nervousync/maven/plugins/EnhanceResourceMojo.java) · [ResourceMojoTest](src/test/java/org/nervousync/maven/plugins/ResourceMojoTest.java)
