# i18n-maven-plugin

[English](README.md) · [简体中文](README_zh_CN.md) · **繁體中文**　|　[專案首頁](../README_zh_TW.md) · [POM](pom.xml) · [1.x · Java 11+](https://github.com/wmkm0113/utils/blob/release/1.x/i18n-maven-plugin/README_zh_TW.md)

**Java 17+** · `org.nervousync:i18n-maven-plugin:2.0.0-SNAPSHOT` · `mainline`

此 Maven 建置外掛會在 `generate-resources` 階段處理封裝類型為 `jar` 的模組，產生 [utils-i18n](../i18n/README_zh_TW.md) 使用的資源套件中繼資料與多語系訊息。

## 從儲存庫根目錄建置

```sh
mvn -pl i18n-maven-plugin install
```

[父 POM](../pom.xml) 已綁定 `enhance`。獨立專案可將以下設定放入 `build/plugins`。

```xml
<plugin>
  <groupId>org.nervousync</groupId>
  <artifactId>i18n-maven-plugin</artifactId>
  <version>2.0.0-SNAPSHOT</version>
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

## 產生訂單資源套件

以座標為 `example:orders` 的 JAR 為例，在 `src/main/resources/META-INF/` 建立下列 UTF-8 檔案。每列代表一個檔案。

| 檔案 | 內容 |
|---|---|
| `Resources.properties` | `order.missing=Order {0} was not found.` |
| `Resources-en-US.properties` | `order.missing=Order {0} was not found.` |
| `Resources-zh-CN.properties` | `order.missing=未找到订单 {0}。` |
| `ErrorCode.properties` | `0x1001=order.missing` |

在範例專案執行 `mvn generate-resources`。產生的 `i18n.xml` 使用 `example` 作為 groupId、`orders` 作為 bundle。JSON 會將 `0x1001` 對應至 `order.missing`，並包含兩種譯文。若需要繁體中文，可加入 `Resources-zh-TW.properties`。

## 更新資源並保留手動修改

- `config` 在基礎檔與至少一個語系檔存在時寫入或覆寫 `i18n.xml`。預設 bundle 為 Maven artifactId。
- `enhance` 補齊缺少的中繼資料，並從語系檔產生 `i18n/Resources.json`。既有的 XML 中繼資料和 JSON 會保留。別名只會指向現有的語系。
- 同一語系或錯誤代碼有兩種格式時，優先讀取 Java Properties XML，再讀取 UTF-8 的 `.properties` 檔案。使用 `-Di18n.skip=true` 可略過兩個目標。

兩個輸出檔都在 `src/main/resources/META-INF/`，執行 `clean` 會保留它們。修改譯文時請同步更新 JSON。若需重新產生，請先備份自訂內容，只移走自動產生的 JSON，再執行 `enhance`，並檢查具名參數。外掛不處理 `src/test/resources`。

## 驗證與原始碼

```sh
mvn -pl i18n-maven-plugin test
```

[config](src/main/java/org/nervousync/maven/plugins/I18nConfigureMojo.java) · [enhance](src/main/java/org/nervousync/maven/plugins/EnhanceResourceMojo.java) · [ResourceMojoTest](src/test/java/org/nervousync/maven/plugins/ResourceMojoTest.java)
