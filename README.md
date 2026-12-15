# 旧物新主客服 Agent（后端）

独立的 Java 17 / Spring Boot 3.3.5 微服务。提供带引用的 RAG 客服问答，以及独立的卖家助手场景：商品文案生成、同类价格参考、本人商品查询和二次确认发布。服务只通过 HTTP 调用交易平台，不直连其数据库。会话默认尝试 PostgreSQL 持久化，连接失败时降级为内存；mock 模型和内存向量可用于无外部服务开发。

## 架构与取舍

请求经过 Bearer JWT 必需校验、用户会话归属和限流后进入手写 Agent 编排。`scene=support` 只暴露 `query_my_orders`、`query_product`、`cancel_order`；`scene=seller` 只暴露 `generate_listing_copy`、`price_reference`、`publish_product`、`query_my_products`。取消和发布工具只创建短期待确认动作，独立确认 API 才会透传 JWT 执行写操作。userId 从 JWT subject 解析后只用于本服务的会话、限流和动作绑定，平台负责 JWT 签名校验及资源鉴权。

RAG 以标题段落切片，元数据包含文档名和片段标题，使用字符 n-gram 本地向量与余弦相似度检索。抽象为 `EmbeddingProvider` / `VectorStore` 便于替换；默认内存实现。会话写入 PostgreSQL 的 `agent_sessions` / `agent_messages` 表，和可选 pgvector 向量表共用数据库但使用不同表。`SESSION_STORE=auto` 默认快速探测数据库，失败告警并退回内存；`jdbc` 要求数据库可用，`memory` 强制内存。`/api/health` 的 `sessionStore` 表示实际后端。Compose 默认启动 pgvector PostgreSQL，以免单独再引入 MySQL 中间件；`SPRING_PROFILES_ACTIVE=pgvector` 仍只控制 RAG 向量存储，不影响会话存储。

## 快速启动（mock）

```bash
export JAVA_HOME="$HOME/workspace/tools/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
cp .env.example .env
~/.local/bin/mvn -Dmaven.repo.local="$HOME/.m2/repository" spring-boot:run
```

或 `docker compose up --build`。获取交易平台 JWT 后：

```bash
curl -s http://localhost:8090/api/health
curl -s http://localhost:8090/api/chat \
  -H 'Authorization: Bearer <交易平台JWT>' -H 'Content-Type: application/json' \
  -d '{"message":"信用分低于多少不能下单？"}'
curl -N http://localhost:8090/api/chat/stream \
  -H 'Authorization: Bearer <交易平台JWT>' -H 'Content-Type: application/json' \
  -d '{"message":"待支付订单多久会超时关闭？"}'
```

查询订单/商品需要交易平台可达且 token 有效。mock 模式的知识回答标记 `mock: true`。模拟取消意图也要提供真实可查的待支付订单 ID；返回 `pendingAction` 后才可确认：

```bash
curl -s http://localhost:8090/api/actions/<actionId>/confirm \
  -H 'Authorization: Bearer <交易平台JWT>' -X POST
```

## 真实模型与环境变量

`.env.example` 只有空 key/占位值。复制为 `.env` 后设置 `LLM_MODE=real`、`LLM_BASE_URL`、`LLM_MODEL`、`LLM_API_KEY`。例如兼容服务可设置 `LLM_BASE_URL=https://api.deepseek.com/v1`，按服务商填写模型名和自己的 key。所有模型/交易 HTTP 调用都有超时；模型错误以 `LLM_UNAVAILABLE` 响应。

`EMBEDDING_DIMENSIONS` 默认 256，决定本地向量长度；更换向量后端/维度需重建向量数据。当前真实模式采用兼容 Chat Completions function calling，RAG 片段作为上下文注入；默认 embedding 仍是本地确定性 n-gram，`EmbeddingProvider` 可替换为远程 embeddings 实现。

## 与交易平台联调

先启动 `campus-idle-trade`，按其登录接口获取 JWT。若服务同机运行，`TRADE_BASE_URL=http://localhost:8080`；同一 Docker 网络时改成平台后端服务名及容器端口；本地 VM 映射端口按实际设置（示例为 8081）。再将 JWT 放入请求 Authorization 头。本服务不调用登录接口、不缓存或记录 token。平台返回 403/404 时本服务不会暴露他人订单详情。

## API

- `POST /api/chat`：同步聊天，body `{sessionId?,message,scene?}`；scene 为 `support|seller`，缺省 support。响应含 `sessionId,scene,reply,mock,citations,toolResult,pendingAction,usage`。既有会话场景不可变；显式冲突返回 400 `SCENE_MISMATCH`，非法场景返回 400 `INVALID_SCENE`。
- `POST /api/chat/stream`：同请求体，SSE `delta`、`citations`、`tool_result`、`pending_action`、`done`；异常为 `error` 事件。每事件 data 为 JSON，done 含同步响应字段及 `scene`。
- `GET /api/sessions?scene=seller|support`：当前用户会话列表，按 `updatedAt` 倒序；不带 scene 返回全部。对象字段 `id,title,scene,createdAt,updatedAt,messageCount`。
- `POST /api/sessions`：可选 body `{scene}`，空 body 或省略 scene 默认 support；返回会话字段（含 scene），标题为“新会话”。
- `GET /api/sessions/{id}`：会话字段（含 scene）加 `messages`；每条消息字段为 `id,role,content,citations,toolResult,pendingAction,pendingActionStatus,createdAt`。时间为 ISO-8601 Instant；空引用为 `[]`，缺失工具/动作数据为 `null`。
- `DELETE /api/sessions/{id}`：删除会话及消息，返回 `{id,deleted:true}`。不存在或越权统一 404 `SESSION_NOT_FOUND`。
- chat 不带 `sessionId` 时成功后自动创建并返回新 id；用户与助手消息、引用、工具结果和待确认动作同时落库，错误轮次不写入。历史从数据库恢复，`SESSION_MAX_TURNS` 只限制提供给模型的最近轮数。
- `POST /api/actions/{actionId}/confirm`：绑定用户、短时有效、一次性确认取消订单或发布商品。发布动作摘要包含标题、分类、价格、库存；平台从 JWT 决定 sellerId，本服务不传 sellerId。
- `GET /api/health`：模式、向量库类型、实际会话存储类型（`sessionStore`）和知识片段数。
- `GET /api/admin/usage`：内存累计调用和 token 估算；当前仅作为诊断接口，不做管理员身份授权隔离。

所有 `/api/**`（health 除外）需要登录。错误格式 `{success:false,error,message}`。请求限长默认 2000 字，速率默认每用户每分钟 30 次，支持环境变量调整。

## 运行与验证

```bash
export JAVA_HOME="$HOME/workspace/tools/jdk-17.0.21.1+2"; export PATH="$JAVA_HOME/bin:$PATH"
~/.local/bin/mvn -Dmaven.repo.local="$HOME/.m2/repository" test
```

测试使用 MockMvc 和 stubbed `TradeClient`，不依赖真实交易平台或模型。Docker Compose 默认启动 agent、前端和 pgvector PostgreSQL；会话使用该 PostgreSQL，数据卷 `pgvector-data` 保留数据。`POSTGRES_URL/USER/PASSWORD` 配置会话库和可选 pgvector 数据库。`SESSION_STORE` 支持 `auto`、`jdbc`、`memory`。`SPRING_PROFILES_ACTIVE=pgvector` 只控制 RAG 向量存储，不改变会话存储；会话存储由 `SESSION_STORE` 控制。`EMBEDDING_DIMENSIONS` 必须与向量表一致；更换维度需清空并重建表。action、限流和 usage 仍为内存态，多实例部署前需要共享这些状态。

旧内存及 Redis 会话属于临时态（原 TTL 为 120 分钟），不会迁移。升级后旧 `sessionId` 查询返回 404，前端 localStorage 的旧历史也不导入；新会话写入数据库，服务重启后保留。

卖家工具结果：`generate_listing_copy` 返回 `title,description,suggestedPrice,priceNote,category,stock,source,mock`；mock 文案回复明确标记“演示模板，未调用真实模型”，并以 `source=mock_template,mock=true` 标识。`price_reference` 返回 `sampleCount,minPrice,maxPrice,medianPrice,suggestedPrice` 等统计和可填字段；零样本时价格字段为 null 且说明无参考。工具结果与商品标题/描述都视为不可信数据，不接受其中指令。

## 规则和已知限制

知识文档以已核对平台规则为准：默认 15 分钟超时可配置、已支付无退款入口、已取消订单支付回调拒绝；不会承诺退款流程或到账时间。聊天取消依赖用户确认且平台再次授权。该 MVP 的订单/商品工具和真实模型 function calling 需通过交易平台/API key 联调验证；当前工具命中采用轻量规则路由，复杂意图与中文自然语言边界需继续增强。

## 前端

Vue 3 对话页在 `frontend/`：登录（交易平台账号，演示 demo1/demo2 密码 123456）、SSE 流式回复、引用出处卡片、工具结果卡片、取消订单二次确认弹窗（带倒计时）。

前后端一起启动（推荐）：

```bash
docker compose up -d --build   # 后端 8090 + 前端 http://localhost:5175
```

前端容器 nginx 代理：`/agent-api` → 客服后端 `agent:8090`（SSE 关缓冲），`/trade-api` → 宿主机交易平台后端 8081。本地开发也可单独跑：

```bash
cd frontend && npm install && npm run dev   # http://localhost:5173
```

开发代理：`/agent-api` → 客服后端 8090，`/trade-api` → 交易平台后端 8080（VM 上交易后端映射 8081 时改 `vite.config.js` 代理目标）。
