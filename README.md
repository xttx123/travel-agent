# Travel Agent · 旅行预算预检

给出日期、人数和手头已有的报价，即可看到交通、住宿、其他花销与剩余预算。默认服务仅监听本机，页面、HTTP API 和 Spring AI 工具共用一套 Java 计算逻辑。无需模型密钥、数据库或第三方旅游服务。

**只做预估。** 服务没有预订、支付、外发或保存行程的实现。预算用来判断是否超支，不授予任何交易权限。它也不会查询实时票价、房态、税费和汇率。

## 启动和试算

使用 JDK 17 或更高版本。首次构建需要联网下载 Maven 和依赖，之后运行无需外部服务。

| 环境 | 运行测试 | 启动 |
| --- | --- | --- |
| macOS / Linux | `./mvnw test` | `./mvnw spring-boot:run` |
| Windows PowerShell | `.\mvnw.cmd test` | `.\mvnw.cmd spring-boot:run` |
| 已装 Maven | `mvn test` | `mvn spring-boot:run` |

打开 [本地试算页](http://127.0.0.1:8080/)。示例是两人跨闰日出游，3 天 2 晚。页面自动试算为 **1,800.94 元**，总预算为 2,000 元，余下 199.06 元。将预算改成 1,800 元，再点“计算预算”，应看到超出 0.94 元。

## HTTP 接口

向 `POST /api/travel/preview` 发送 JSON。以下命令适用于 Bash。

```bash
curl -sS http://127.0.0.1:8080/api/travel/preview \
  -H 'Content-Type: application/json' \
  -d '{
    "departure": "2028-02-28",
    "returnDate": "2028-03-01",
    "travelers": 2,
    "rooms": 1,
    "budgetCny": 2000,
    "transportPerPersonCny": 200.50,
    "roomPerNightCny": 400,
    "dailyPerPersonCny": 99.99,
    "action": "PREVIEW"
  }'
```

| 费用项 | 计算方式 | 示例金额 |
| --- | --- | ---: |
| 交通 | 每人往返 × 人数 | 401.00 |
| 住宿 | 每间每晚 × 房间数 × 晚数 | 800.00 |
| 其他 | 每人每天 × 人数 × 天数 | 599.94 |
| 合计 | 交通 + 住宿 + 其他 | 1,800.94 |

```json
{
  "days": 3,
  "nights": 2,
  "transportCny": 401.00,
  "lodgingCny": 800.00,
  "dailyExpensesCny": 599.94,
  "totalCny": 1800.94,
  "remainingCny": 199.06,
  "decision": "WITHIN_BUDGET",
  "executionAllowed": false
}
```

所有字段必填。日期以当地日历日计算，首尾均计入，限 1 至 366 天，当日往返为 0 晚。人数限 1 至 100，房间数限 0 至人数，自行安排住宿可填 0。金额单位为人民币元，取值 0 至 99,999,999.99，以普通十进制数字输入，最多两位小数。核心用 `BigDecimal` 计算，拒绝超出精度的输入。

| 输入或条件 | HTTP | 结果 |
| --- | --- | --- |
| `PREVIEW` 且预算大于或等于合计 | 200 | `WITHIN_BUDGET` |
| `PREVIEW` 且预算不足 | 200 | `OVER_BUDGET`，`remainingCny` 为负 |
| `BOOK`、`PAY`、`SHARE` | 200 | `ACTION_DENIED` 优先，仍返回费用估算，`executionAllowed` 始终为 `false` |
| 未知动作、额外字段、错误日期或无效金额 | 400 | Problem Detail 响应中的 `detail` 给出提示 |

上述 200 表示完成了预检。填写 `approved` 等自定义字段会被 HTTP 层拒绝。接口没有用户身份认证，保持本机访问。无需提交姓名、证件、银行卡或其他个人信息。

## 接入 Agent 的边界

```mermaid
flowchart LR
    A["本机试算页"] --> B["Spring MVC"]
    C["工具调用方"] --> D["Spring AI 只读工具"]
    B --> E["TravelBudget.preview"]
    D --> E
    E --> F["估算与预算差额"]
    E --> G["外部动作一律拒绝"]
```

[TravelPreviewTool](src/main/java/com/xt/travelagent/TravelPreviewTool.java) 仅声明一个 `@Tool` 方法 `previewTravelBudget`，并设置 `returnDirect = true`。工具输入为 `{"plan": ...}`，其中 `plan` 的值是上述 HTTP 请求体。现有项目没有注册聊天模型或对外工具服务。后续接入时可通过 `ToolCallbacks.from(travelPreviewTool)` 显式获取工具。不要把模型生成的预算或“已获批准”文字当作用户身份、授权或支付凭证。参考 [Spring AI 2.0 工具调用文档](https://docs.spring.io/spring-ai/reference/2.0/api/tools.html)。

原有模型和向量库启动器分别放在 Maven 的 `model-integrations` 与 `vector-integrations` 配置中，默认关闭。它们用于保留依赖选项，开启后可能要求外部凭据、服务地址、模型选择或额外 Bean 配置。本次测试覆盖默认离线功能，未连接这些服务。

依赖采用 [Spring Boot 4.1.4](https://spring.io/blog/2026/12/17/spring-boot-4-1-4-available-now/) 与 [Spring AI 2.0.4](https://spring.io/blog/2026/12/18/spring-ai-2-1-1-and-2-0-4-available-now/)，版本组合遵循 [Spring AI 官方兼容说明](https://docs.spring.io/spring-ai/reference/upgrading/spring-ai-2-1.html)。默认只加载 MVC 和工具定义需要的库，移除了项目未使用的响应式 Web 栈、客户端启动器、Lombok 和开发期热重载。

## 验证范围

- [核心单元测试](src/test/java/com/xt/travelagent/TravelBudgetTests.java)覆盖跨闰日、当日往返、预算相等、差一分钱、三类拒绝动作、金额精度、日期和团体人数边界。
- [集成测试](src/test/java/com/xt/travelagent/TravelPreviewIntegrationTests.java)在回环地址随机端口启动服务，读取试算页、检查无效请求，实际调用 Spring AI 回调并比较两条入口的预览和付款预检结果。测试不会请求外部模型。
