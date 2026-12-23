# 旧物新主（二手交易与智能客服平台）

面向二手闲置物品发布与交易的完整项目：交易平台与智能客服同属一个项目、一个仓库。交易侧提供 REST API、基础交易闭环和 `frontend/` 前端工程；智能客服模块在 `support-agent/`，提供带引用的 RAG 客服问答与订单/商品工具调用，入口在交易页面右下角，无独立页面。

## 技术栈

- Java 17、Spring Boot 3.3.5、Spring MVC、Bean Validation、Spring Security
- MyBatis-Plus 3.5.7、MySQL 8、Redis 7、RabbitMQ 3
- JWT（JJWT 0.12.6）、Maven、JUnit 5、Spring Boot Test、H2 测试库
- 智能客服模块：PostgreSQL、RAG 检索与引用、工具调用白名单与二次确认、SSE 流式输出

## 功能清单

- 用户注册、登录、JWT 认证。
- 商品发布、分页/分类列表、详情、编辑、上下架。
- 订单创建、买卖双方订单列表与详情、模拟支付回调、买家确认完成、超时关单。
- 议价、卖家接受或拒绝、过期状态。
- 求购发布、本人列表和关闭；新商品按分类、标题关键词及预算匹配通知。
- 收藏商品、收藏列表、降价和售罄/下架通知；站内通知分页、未读数和标记已读。
- 已完成订单评价，并按评价调整信用分。
- 智能客服：规则文档切片后以 N-gram 向量 Top-K 相似度检索构建模型上下文，回答附检索引用；可查询本人订单/商品，取消待支付订单需二次确认。

## 核心设计

- **防止超卖**：库存通过单条条件 SQL `stock > 0 AND status = 'ON_SALE'` 扣减；只有更新成功才创建订单。取消待支付订单时条件更新状态并返还库存。
- **订单状态**：`PENDING_PAYMENT -> PAID -> COMPLETED`，或 `PENDING_PAYMENT -> CANCELLED`。支付、完成、取消均使用带原状态条件的更新。
- **支付回调幂等**：金额用 `BigDecimal.compareTo` 校验；同一已支付订单重复收到相同流水号会成功返回，不同流水号会拒绝。此端点为本地模拟入口，不校验第三方签名。
- **事务发件箱与订单超时**：创建订单和 `ORDER_TIMEOUT` 本地消息在同一事务写入；定时发布器扫描 `PENDING` 消息，按业务类型路由，RabbitMQ publisher confirm/return 成功后标记 `SENT`，失败保留待重试。订单超时仍投递 TTL 延迟队列，死信消费者执行条件关单和库存返还；关单仅影响仍待支付订单。
- **议价状态**：`PENDING -> ACCEPTED / REJECTED / EXPIRED`。只有商品卖家可决策；接受时用议价金额创建订单并沿用条件扣库存逻辑。
- **求购匹配**：新上架商品匹配状态为 `OPEN` 且分类完全相等的求购；关键词按去空格、不区分大小写的标题字面包含判断，预算需不低于商品价格。
- **站内通知**：所有业务通知先生成包含 UUID `eventId`、接收人、类型、标题、内容和关联信息的 JSON 事件，并与业务数据在同一事务写入 `local_message`。定时发布器发送到持久化 `notification.event` 队列，消费者异步落入 `notification` 表；通知队列最多重试 3 次，仍失败的消息拒绝重入主队列并转到持久化死信队列。`notification.event_id` 唯一索引使发布确认丢失、消息重投等场景幂等。幂等键不用 `type + related + user`，因为同一收藏商品多次合法降价可以产生多条相同类型和关联对象的通知。
- **业务通知防重**：事件产生侧仍由业务状态机防止重复通知，例如相同支付流水回调只处理一次，超时关闭只对待支付订单成功一次，议价接受只对待处理议价成功一次。议价接受只产生 `BARGAIN_ACCEPTED`，不额外发送 `ORDER_CREATED`。
- **收藏与求购通知**：商品降价或从在售变为不可售时通知收藏者；新商品按匹配规则通知求购发布者。此类通知也走相同的事务发件箱和 RabbitMQ 流程。
- **通知降级**：设置 `app.messaging.enabled=false` 时不启用消息消费者/队列配置，`NotificationService.add` 在当前业务事务里同步写入通知表，保留无 RabbitMQ 环境的运行方式。默认值为开启。
- **信用分**：初始 100，评价 1–2 分扣 5，5 分加 1，3–4 分不变，范围限制在 0–100；低于 60 禁止发布商品和下单。
- **Redis 缓存**：商品详情按 `product:detail:{id}` 缓存 10 分钟；商品编辑、上下架、订单扣库存和超时返还库存时失效。Redis 不可用时详情查询回源数据库。
- **智能客服鉴权**：客服模块与交易服务共用同一 `JWT_SECRET`（两边 `.env` 必须一致）；客服侧校验 JWT 的 HMAC 签名（HS256/384/512 按 header alg）与有效期，伪造或过期 token 返回 401，会话归属、限流与待确认动作都绑定校验后的用户 ID。
- **越权防护**：除注册/登录外接口均需 JWT。商品编辑仅卖家本人；订单详情限买卖双方、完成仅买家；议价决策仅卖家；求购关闭仅发布者；通知仅本人读取/标记；评价仅已完成订单参与者且每位参与者每单一次。
- **统一错误格式**：业务、参数校验和未处理异常均返回 `success/data/error/message` 结构；未认证请求由 JWT 过滤器返回同一结构。

## 表结构概览

`src/main/resources/db/schema.sql` 定义以下表：

| 表 | 用途 |
| --- | --- |
| `sys_user` | 账号、密码哈希、联系方式、信用分 |
| `product` | 商品信息、价格、库存和上架状态 |
| `trade_order` | 买卖双方、成交价、订单状态、支付流水及超时时间 |
| `local_message` | 订单超时和站内通知事件的事务发件箱、发布重试状态 |
| `bargain` | 买家报价、卖家决策状态及关联订单 |
| `want_buy` | 求购分类、关键词、预算和状态 |
| `favorite` | 用户与商品收藏关系 |
| `notification` | 站内通知、`event_id` 消费幂等键及已读状态 |
| `review` | 订单评价及评价对象 |

价格和预算字段使用 `DECIMAL(12,2)`。表间业务 ID 当前未声明外键约束。

## API 列表

除注册和登录外，以下接口均需 `Authorization: Bearer <JWT>`。参数省略时分页默认 `page=1,size=20`。

| 方法 | 路径 | 说明 | 需登录 |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | 注册 | 否 |
| POST | `/api/auth/login` | 登录并签发 JWT | 否 |
| POST | `/api/products` | 发布商品 | 是 |
| GET | `/api/products` | 在售商品分页列表，可传 `category`、`keyword`（标题/描述包含匹配，最多 50 字） | 是 |
| GET | `/api/products/mine?page=&size=` | 我的商品分页列表，按创建时间倒序 | 是 |
| GET | `/api/products/{id}` | 商品详情 | 是 |
| PUT | `/api/products/{id}` | 编辑本人商品 | 是 |
| PATCH | `/api/products/{id}/status?status=ON_SALE\|OFF_SHELF` | 修改本人商品状态 | 是 |
| POST | `/api/orders` | 创建订单（JSON: `productId`） | 是 |
| POST | `/api/orders/pay-callback` | 模拟支付回调（JSON: `orderId,paymentSerialNo,amount`） | 是 |
| GET | `/api/orders/mine` | 我买入的订单分页列表 | 是 |
| GET | `/api/orders/sold` | 我卖出的订单分页列表 | 是 |
| GET | `/api/orders/{id}` | 订单详情（仅参与者） | 是 |
| POST | `/api/orders/{id}/complete` | 买家确认完成 | 是 |
| POST | `/api/orders/{id}/cancel` | 买家取消待支付订单并返还库存 | 是 |
| POST | `/api/orders/{orderId}/reviews` | 对已完成订单评价 | 是 |
| POST | `/api/bargains` | 提交议价 | 是 |
| POST | `/api/bargains/{id}/accept` | 卖家接受议价 | 是 |
| POST | `/api/bargains/{id}/reject` | 卖家拒绝议价 | 是 |
| GET | `/api/bargains/sent` | 我发出的议价 | 是 |
| GET | `/api/bargains/received` | 我收到的议价 | 是 |
| POST | `/api/want-buys` | 发布求购 | 是 |
| GET | `/api/want-buys?page=&size=` | 全部未关闭求购分页列表，按创建时间倒序 | 是 |
| GET | `/api/want-buys/mine` | 我的求购 | 是 |
| POST | `/api/want-buys/{id}/close` | 关闭本人求购 | 是 |
| POST | `/api/favorites/{productId}` | 收藏商品 | 是 |
| DELETE | `/api/favorites/{productId}` | 取消收藏 | 是 |
| GET | `/api/favorites/mine` | 我的收藏 | 是 |
| GET | `/api/notifications/mine` | 我的通知分页列表 | 是 |
| GET | `/api/notifications/unread-count` | 未读通知数 | 是 |
| POST | `/api/notifications/{id}/read` | 标记本人通知已读 | 是 |

通知会在议价、订单创建/支付/取消/超时关闭/完成、评价、求购匹配和收藏商品变化后，同事务写出站事件，再由 RabbitMQ 消费者异步落库；列表、未读数和标记已读 API 契约保持不变，包含可空的 `relatedType`（`ORDER`、`BARGAIN`、`PRODUCT`）和 `relatedId`，且只能查看或标记本人通知。议价接受仅向买家发送 `BARGAIN_ACCEPTED`，其关联指向生成的订单；接受时不会向买家另发 `ORDER_CREATED`。支付成功通知买卖双方。求购匹配和收藏通知关联商品。

商品关键词搜索按标题或描述做 `LOCATE` 子串匹配（等价于 `LIKE %kw%`，且 `%`、`_` 不作为通配符）；与分类条件取 AND，空白关键词不筛选。当前数据量较小时足够使用，数据量增长后再评估全文索引。

## 本地启动

### 前置条件

- [Docker](https://docs.docker.com/get-docker/) 与 Docker Compose v2（`docker compose version` 能输出版本号即可），并确保 Docker 已启动。
- Git。
- 本地空闲端口：`5173`（交易前端）、`8080`（交易后端）、`3306`（MySQL）、`6379`（Redis）、`5672`/`15672`（RabbitMQ 及管理界面）；智能客服另需 `8090`（客服后端）、`5433`（客服 PostgreSQL）。
- 无需本机安装 Java、Maven、Node 或 MySQL，全部在容器内运行。首次构建需拉取镜像并编译，耗时几分钟属正常。

### 克隆仓库

旧物新主是一个项目：交易平台与智能客服模块同仓部署，客服模块代码在 `support-agent/` 子目录，一键脚本默认按这个布局启动：

```bash
git clone https://github.com/shibo-zhao-spirit/idle-trade-platform.git
cd idle-trade-platform
```

目录结构应为：

```
.
├── src/、frontend/             # 交易后端与前端
└── support-agent/              # 智能客服模块
```

### 配置环境变量

交易与客服各复制一份示例配置（本地体验可直接用默认值，正式部署请修改其中的密码与 `JWT_SECRET`）：

```bash
cp .env.example .env
cp support-agent/.env.example support-agent/.env
```

客服默认 `LLM_MODE=mock`，无需任何 API Key 即可体验；接真实模型时在客服的 `.env` 中改 `LLM_MODE=real` 并填写 `LLM_BASE_URL`、`LLM_MODEL`、`LLM_API_KEY`。

### 一键启动（交易 + 智能客服）

在仓库根目录执行：

```bash
chmod +x start-all.sh stop-all.sh
./start-all.sh
```

脚本依次构建并启动交易平台与智能客服，等待健康检查通过后打印访问地址。

启动后访问：

| 入口 | 地址 |
| --- | --- |
| 交易平台 | <http://localhost:5173> |
| 交易后端 API | <http://localhost:8080> |
| 客服后端健康检查 | <http://localhost:8090/api/health> |
| RabbitMQ 管理界面 | <http://localhost:15672> |

演示账号（启动时自动创建，含 66 件示例商品）：

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| `demo1` | `123456` | 演示卖家小林 |
| `demo2` | `123456` | 演示买家小周 |

也可以在登录页自行注册新账号。

### 只启动交易平台

不需要智能客服时，只起交易平台即可（右下角客服入口将不可用，其余功能正常）：

```bash
cp .env.example .env
docker compose up -d --build
```

访问 <http://localhost:5173>。前端由 Nginx 提供静态页面，并将同源 `/api` 请求反向代理到 `app:8080`。修改前端代码后需重新运行 `docker compose up -d --build` 以重建镜像；容器版占用 `5173` 端口，不要与本地 `npm run dev` 同时启动。

### 停止

```bash
./stop-all.sh    # 停止交易与客服，数据卷保留，下次启动数据还在
```

只停交易平台：`docker compose down`。如需连数据一起清空（演示数据会重新生成）：`docker compose down -v`。

### 常见问题

- **端口被占用**（启动报 `port is already allocated`）：交易前端端口可在 `.env` 中加 `FRONTEND_PORT=5174` 后重新启动，访问地址随之变为 <http://localhost:5174>；交易后端端口改 `SERVER_PORT`。MySQL `3306`、Redis `6379`、RabbitMQ `5672` 被本机已有服务占用时，先停掉本机对应服务，或改 `docker-compose.yml` 中对应服务的宿主机映射端口。
- **右下角智能客服打不开/报错**：多半是客服服务没起。确认已按上文复制客服的 `.env`，用 `./start-all.sh` 启动（只跑 `docker compose up` 只起交易）；再访问 <http://localhost:8090/api/health> 确认客服后端正常，异常时看客服目录下 `docker compose logs`。
- **页面能开但登录/列表报错**：后端可能还在初始化，等 1–2 分钟刷新；仍异常时 `docker compose ps` 看各容器状态、`docker compose logs app` 看后端日志。
- **改了代码没生效**：容器版需重新构建，`./start-all.sh` 或 `docker compose up -d --build`。

Compose 将 `src/main/resources/db/schema.sql` 挂载到 MySQL 首次初始化目录，因此**仅在空的数据卷首次初始化时自动建表**；已有 `mysql_data` 数据卷不会再次执行该脚本。应用在 MySQL、Redis、RabbitMQ 健康后启动。服务端口：前端 `${FRONTEND_PORT:-5173}`、应用 `${SERVER_PORT:-8080}`、MySQL `3306`、Redis `6379`、RabbitMQ `5672`，管理界面 `15672`。

商品图片可在发布或编辑时先登录后调用 `POST /api/uploads/image` 上传（multipart 字段 `file`），再将响应中的 `url` 作为可选 `imageUrl` 提交。支持 jpg/jpeg/png/webp，扩展名与 `Content-Type` 必须匹配，单张最大 5 MB。图片保存在 `UPLOAD_DIR` 指定目录（默认 `./uploads`）；Compose 使用持久化命名卷 `uploads_data` 挂载至 `/app/uploads`。已有 MySQL 数据卷无需手动改表：应用启动时会幂等检查并补充 `product.image_url`，迁移失败会阻止应用启动。

### 演示数据

应用启动时默认创建演示账号和商品、求购数据。账号为 `demo1` / `123456`（演示卖家小林）和 `demo2` / `123456`（演示买家小周）。**仅供本地演示，生产环境请删除演示账号或改密，并可用 `DEMO_SEED_ENABLED=false` 关闭种子。**

账号按用户名检查，已存在账号会复用且不会重置密码；启动时按 demo1/demo2 名下商品标题逐条补齐 66 件示例商品，旧版本已有的 16 件会保留且不会重复插入，用户发布的商品不影响补种。求购表为空时插入约 4 条示例求购；两张表分别判断。种子失败会记录醒目的错误日志，应用仍继续启动，因为演示数据不是核心功能。

### 手动启动

需要 Java 17、Maven、MySQL 8、Redis 7 和 RabbitMQ 3。先创建数据库和账号，并在 MySQL 中执行 schema：

```bash
mysql -u root -p -e "CREATE DATABASE campus_trade CHARACTER SET utf8mb4; CREATE USER 'campus_dev'@'%' IDENTIFIED BY 'change_me'; GRANT ALL PRIVILEGES ON campus_trade.* TO 'campus_dev'@'%';"
mysql -u root -p campus_trade < src/main/resources/db/schema.sql
cp .env.example .env
```

按实际账号、密码和地址修改 `.env`，并在 Bash 中加载变量后，在仓库根目录运行：

```bash
set -a
. ./.env
set +a
mvn spring-boot:run
```

也可先构建，再运行 `java -jar target/campus-idle-trade-0.0.1-SNAPSHOT.jar`。

## 环境变量

应用读取以下变量；`.env.example` 中的应用变量名与 `application.yml` 一致。Compose 的应用容器会将数据库、Redis、RabbitMQ 主机名覆盖为服务名。

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | 应用监听端口 |
| `DB_URL` | 本机 `campus_trade` JDBC URL | JDBC 连接串；Compose 自动指向 `mysql` 服务 |
| `DB_USERNAME` | `campus_dev` | MySQL 应用用户 |
| `DB_PASSWORD` | `change_me` | MySQL 应用密码 |
| `REDIS_HOST` | `localhost` | Redis 主机；Compose 使用 `redis` |
| `REDIS_PORT` | `6379` | Redis 端口 |
| `REDIS_PASSWORD` | 空 | Redis 密码 |
| `RABBITMQ_HOST` | `localhost` | RabbitMQ 主机；Compose 使用 `rabbitmq` |
| `RABBITMQ_PORT` | `5672` | RabbitMQ AMQP 端口 |
| `RABBITMQ_USERNAME` | `guest` | RabbitMQ 用户 |
| `RABBITMQ_PASSWORD` | `guest` | RabbitMQ 密码 |
| `JWT_SECRET` | 本地示例密钥 | JWT HMAC 密钥，至少 32 字节；部署时替换 |
| `JWT_TTL_SECONDS` | `86400` | JWT 有效期秒数 |
| `ORDER_TIMEOUT_MINUTES` | `15` | 待支付订单超时关单分钟数；可临时设为 `1` 分钟复测超时关单 |
| `MYSQL_ROOT_PASSWORD` | `change_root_me` | 仅 Compose MySQL root 初始化密码，不由应用读取 |

`.env` 不提交到版本库。手动运行时 Spring Boot 默认读取的不是 `.env` 文件本身；请将变量导出到进程环境或由启动工具加载。

## 前端启动

前端在 `frontend/`，Vue 3 + Vite，无重型 UI 库。先按上文启动后端（默认 8080），再：

```bash
cd frontend
npm install
npm run dev
```

开发服务器默认 `http://localhost:5173`，`/api` 请求经 Vite 代理转发到 `http://localhost:8080`，前端代码只用相对路径。生产构建：`npm run build`，产物在 `frontend/dist/`。

页面包括：注册/登录、商品列表/详情/发布、我的商品（上下架、改价）、订单（买入/卖出、模拟支付、确认完成、评价）、议价（发出/收到、接受/拒绝）、求购发布与我的求购、收藏、通知（未读角标、标记已读）。

## 测试

运行 `mvn test`。当前集成测试使用 H2 MySQL 兼容模式和 `schema-test.sql`。`PlatformIntegrationTest` 覆盖：注册登录和认证、商品访问控制、商品详情、并发下单不超卖、支付回调重复调用、超时关单返还库存及已支付订单不关单、订单详情越权、议价接受/拒绝和售罄失败、求购匹配与收藏降价通知、完成订单评价/信用分/重复评价、议价和求购资源归属检查。

并发抢购验证分两层：仓库自动化测试（`PlatformIntegrationTest`，H2 MySQL 兼容模式）以两个并发线程验证条件扣库存不超卖；另外在真实 MySQL 环境手工验证过 20 个用户同时下单抢购同一件库存为 1 的商品，仅 1 人下单成功，其余 19 人收到售罄失败，最终库存为 0。20 人场景是手工验证记录，仓库内暂无可复现脚本，与自动化测试不是同一件事。
