# 旧物新主客服 Agent 后端计划

## 目标与边界

实现旧物新主项目内的 Java 17 / Spring Boot 3.3.5 智能客服模块，提供知识问答、订单/商品查询与待支付订单取消，并以 `support|seller` 场景隔离工具集。卖家场景支持商品文案、价格参考、本人商品查询与二次确认发布。交易数据只经 HTTP 访问交易平台，不连接其数据库。MVP 不提供退款能力；匿名请求不允许使用聊天接口。无模型密钥时使用可演示的确定性 mock 模式。

## 架构

```mermaid
flowchart LR
  Client[前端/客户端] --> API[Chat API + JWT 透传]
  API --> Guard[认证上下文 / 限流 / 会话归属]
  Guard --> Orchestrator[手写 Agent 编排]
  Orchestrator --> RAG[检索服务]
  RAG --> Embed[EmbeddingProvider]
  RAG --> VS[VectorStore]
  Orchestrator --> Tools[三项白名单工具]
  Tools --> Trade[交易平台 HTTP API]
  Orchestrator --> LLM[OpenAI 兼容模型 / Mock]
  API --> Sessions[会话存储]
  API --> Usage[用量统计]
```

模块按职责拆分为 `api`（控制器与 DTO）、`security`（Bearer 令牌解析/归属，不自行验证交易 JWT）、`agent`（意图识别与编排）、`rag`（切片、嵌入、检索及向量存储）、`trade`（带超时的 HTTP 客户端）、`session`、`action`（一次性确认）、`usage`、`config`。请求中的 JWT 只透传给交易平台；解析 subject 得到的 userId 只用于会话归属、限流及确认动作绑定，绝不作为交易鉴权依据。

## 选型与取舍

- 手写编排 + 显式工具 DTO/schema：流程容易解释和测试，不引入 Spring AI/LangChain4j 的额外抽象与版本约束。
- `VectorStore` / `EmbeddingProvider` 接口隔离后端。默认内存向量库以余弦相似度检索，确定性字符 n-gram 向量保证零中间件启动。可选 pgvector 用于小型服务的持久向量检索；不选 Milvus/Elasticsearch，避免 MVP 额外集群、运维和资源成本。
- pgvector profile 使用 PostgreSQL JDBC 与向量扩展，维度由 `EMBEDDING_DIMENSIONS` 配置；切换维度必须同步重建向量表。会话表与可选 pgvector 向量表共用 PostgreSQL、使用不同表；`SESSION_STORE=auto/jdbc/memory` 控制会话后端。持久化会话不过期，`SESSION_MAX_TURNS` 只限制上下文恢复长度。
- LLM 遵循 OpenAI chat completions / embeddings 兼容协议。无 key 或 `LLM_MODE=mock` 使用规则意图路由；真实模式通过工具调用选择白名单工具。模型错误明确返回 502/错误事件，不回退成伪造答案。

## 对外接口契约

所有聊天请求须携带交易平台 `Authorization: Bearer <JWT>`。错误结构统一为 `{success:false,error:"ERROR_CODE",message:"..."}`；成功响应为 `{success:true,data:...}`。

| 方法与路径 | 说明 |
|---|---|
| `POST /api/chat` | JSON `{sessionId?,message,scene?}`；scene 为 `support|seller`，缺省 support；响应新增 `scene`。已有会话场景固定，显式不一致返回 `SCENE_MISMATCH`，非法值返回 `INVALID_SCENE`。 |
| `POST /api/chat/stream` | 同一请求体，`text/event-stream`；既有 delta/citations/tool_result/pending_action/done/error 事件不变，done 含 scene。 |
| `GET /api/sessions?scene=support|seller` | 可按场景过滤；不带参数返回全部。会话对象含 scene。 |
| `POST /api/sessions` | 可选 `{scene}`，缺省或空 body 创建 support 会话。 |
| `POST /api/actions/{actionId}/confirm` | 对取消或发布动作执行一次确认；绑定用户并短时有效。发布前不调用交易写接口，确认后向 `/api/products` 发起 POST。 |
| `GET /api/health` | 返回服务状态、`mode`、`vectorStore`、实际会话存储类型 `sessionStore`、`knowledgeChunks`。 |
| `GET /api/admin/usage` | 返回内存累计请求数与 prompt/completion token 计数（mock 估算标记）；非持久化诊断指标。 |

SSE 每条记录格式 `event: <type>\ndata: <json>\n\n`。`delta` data `{text}`；`citations` data `{citations:[{document,title,excerpt}]}`；`pending_action` data `{actionId,summary,expiresAt}`；`tool_result` data `{result}`；`done` data 同步响应摘要及 `scene`；`error` data `{error,message}`。mock 文案结果带 `source=mock_template,mock=true`；价格统计包含样本数、min/max/median 和 suggestedPrice，零样本价格为 null。

会话由服务端生成 UUID，绑定 userId 并持久化。跨用户会话访问返回 404，避免泄露其存在性。取消 action 为短期、一次性记录，绑定 userId、订单摘要和过期时间；确认时先原子占用，再以原 JWT 调平台取消。创建 action 前先查订单，只有平台确认其为当前用户可访问且 `PENDING_PAYMENT` 才返回摘要。平台 403/404 映射为不泄露对象信息的拒绝响应。

## 交易平台契约

基址 `TRADE_BASE_URL`（默认 `http://localhost:8080`），所有请求设置 connect/read timeout。透传用户 bearer token。登录/注册无需调用。只调用：`GET /api/orders/mine?page&size`、`GET /api/orders/{id}`、`POST /api/orders/{id}/cancel`、`GET /api/products?page&size&keyword`、`GET /api/products/{id}`。解析 `{success,data,error,message}`；分页只依赖 `records,total,current,size`。错误响应保留安全的错误分类，不输出 token 或其他用户数据。平台是鉴权最终依据。

## 工具与安全策略

support 白名单为 `query_my_orders`、`query_product`、`cancel_order`；seller 白名单为 `generate_listing_copy`、`price_reference`、`publish_product`、`query_my_products`。场景外工具调用拒绝执行。工具返回及商品标题/描述均作为不可信数据；不得据此触发新工具或改变授权/确认边界。发布参数在创建动作前校验，确认后仅透传 JWT，sellerId 由交易平台解析。JWT 不落盘、不写日志。

## 里程碑

1. 写定本计划和 API/数据边界。
2. 建立 Maven/Spring Boot 项目骨架、配置、DTO、错误处理与健康端点。
3. 实现知识库种子、切片、双 embedding / vector store 接口与检索引用。
4. 实现交易 HTTP 客户端、白名单工具、取消确认动作、会话归属。
5. 实现 mock 与 OpenAI 兼容模型编排、同步和 SSE、用量统计、限流。
6. 增加默认自动降级测试、Docker/Compose、README 和配置示例。
7. 执行 `mvn test`，尝试 mock 启动验证。

## 降级与风险

- 会话默认写入 PostgreSQL；`SESSION_STORE=auto` 在数据库初始化失败时降级到内存，降级后重启会丢失会话。action 和 usage 仍为内存态，重启后丢失。
- 交易平台不可用时返回明确 502，不用本地数据猜测订单/库存；取消接口错误不得伪报成功。
- 模型超时、非 2xx、格式错误均返回 `LLM_UNAVAILABLE`；仅无 key/mock 配置时进入 mock。
- pgvector profile 依赖 PostgreSQL 扩展和一致的向量维度；Compose 默认启动 pgvector 服务，真实 PostgreSQL/pgvector 环境仍需部署验证。
- 会话可降级为内存；限流、action 和 usage 默认内存实现，多实例时这些状态不共享。
- 规则知识库只说明已核对的业务事实：待支付超时默认 15 分钟且可配置；已支付无退款入口；已取消订单的支付回调会被拒绝；不编造退款到账流程。
