# Campus-Trade 校园二手交易平台

“2024 级网络工程第 2 组”的软件工程课程项目，现已从实验文档和业务规则原型继续实现为一个可运行的 Web 最小成品（MVP）。

当前版本包含 Vue 3 响应式页面、Spring Boot REST API、MySQL 持久化、登录身份、商品发布与图片上传、订单锁货、沙箱支付、退款、卖家结算、交易互评、举报审核和平台管理中心。原来的实验报告与测试程序保持不变。

## 已实现功能

| 模块 | 功能 |
|---|---|
| 账号 | 学号/手机号登录、BCrypt 密码、学号注册、HTTP-only 会话 Cookie、登录状态恢复 |
| 市场 | 关键词搜索、分类/校区筛选、价格与热度排序、分页、商品详情 |
| 商品 | 图片上传、发布商品、我的发布、下架商品、浏览计数 |
| 订单 | 事务锁货、防止购买自己的商品、取消订单、沙箱支付、退款、确认收货 |
| 结算 | 创建支付流水、退款状态、98% 卖家应结金额、结算状态 |
| 评价 | 仅完成后交易互评、1—5 星、评价标签、重复评价拦截、信用分与等级更新 |
| 消息 | 订单内买卖双方沟通、4 秒短轮询刷新、未读角标、系统通知、手机号自动打码 |
| 审核 | 商品举报、重复举报拦截、多人举报自动升级、管理员/审核员工作台、审核下架、处置日志与结果通知 |
| 管理 | 运营统计与沙箱资金概览、商品搜索下架、用户认证/冻结/恢复、分类新增与编辑、角色权限隔离、操作日志 |
| 页面 | 桌面端与手机端自适应，包含首页、登录注册、详情、发布、订单、消息中心、我的发布、管理中心和审核工作台 |
| 部署 | 本地 Jar 运行、Docker Compose 部署、数据库初始化脚本 |

## 技术架构

```text
浏览器
  │
  ├── Vue 3 + Vue Router + Vite
  │        │ /api
  │        ▼
  └── Spring Boot 3.4 + JDBC + HikariCP
           │
           └── MySQL 8.0 / 9.x
```

前端生产文件已经构建到 `server/src/main/resources/static`，因此只启动 Spring Boot 即可访问完整页面。

## 快速启动

### 1. 环境要求

- JDK 21 或更高版本
- Maven 3.6.3 或更高版本
- MySQL 8.0 或 9.x
- Node.js 20+ 与 pnpm/npm，仅在修改前端源码时需要

### 2. 配置并初始化 MySQL

```bash
cp db/db.properties.example db/db.properties
```

编辑 `db/db.properties`，填写本机 MySQL 用户名和密码。然后执行：

```bash
./scripts/setup-db.sh
```

脚本会提示确认，因为 `schema.sql` 会删除并重建 `campus_trade` 中同名的 14 张表。也可以手动导入：

```bash
mysql -u root -p < db/schema.sql
mysql -u root -p < db/data.sql
```

### 3. 启动应用

```bash
./scripts/run-local.sh
```

访问 [http://localhost:8080](http://localhost:8080)。

课程演示账号密码统一为 `Campus@123`：

| 账号 | 姓名 | 角色 |
|---|---|---|
| `20240004` | 陈浩 | 买家 |
| `20240002` | 李晓明 | 卖家 |
| `20240003` | 王雪 | 卖家 |
| `20240001` | 董文杰 | 管理员 |

支付为课程沙箱流程，不会产生真实扣款。

## 在 IntelliJ IDEA 中运行

1. 打开仓库根目录。
2. 在 `server/pom.xml` 上右键，选择 **Add as Maven Project**。
3. 将 `com.campustrade.CampusTradeApplication` 设为运行入口。
4. 运行配置的工作目录设为仓库根目录 `Campus-Trade`。
5. 配置环境变量 `DB_USERNAME` 和 `DB_PASSWORD`；数据库地址默认为本机 `campus_trade`。
6. 启动后访问 `http://localhost:8080`。

原有的 `CampusMarketTest` 与 `Experiment8Test` IDEA 运行配置仍保留，不受 Web 应用运行配置影响。
仓库已把根模块的字节码目标固定为 Java 21。若 IDEA 里仍提示
`UnsupportedClassVersionError`，先执行 **Build → Rebuild Project**，清除之前用更高版本 JDK
生成的 `out/production/Campus-Trade` 缓存后再运行。

## 前端开发

开发时需要分别启动后端和 Vite：

```bash
# 终端 1：仓库根目录
./scripts/run-local.sh

# 终端 2
cd web
pnpm install
pnpm dev
```

访问 [http://localhost:5173](http://localhost:5173)。Vite 会将 `/api` 与 `/uploads` 代理到 `8080`。

修改前端后重新生成可随 Spring Boot 一起运行的文件：

```bash
./scripts/build.sh
```

## Docker 部署

### 本地演示

```bash
docker compose up --build
```

默认开放：

- Web 应用：`http://localhost:8080`
- MySQL：`localhost:13306`

如果端口已被其他程序占用，可以在启动前覆盖宿主机端口：

```bash
APP_HOST_PORT=18080 MYSQL_HOST_PORT=13307 docker compose up --build
```

`docker-compose.yml` 中的密码和 `APP_AUTH_SECRET` 仅用于本地演示，正式部署前必须替换。

### 云服务器生产部署

仓库提供独立的 `docker-compose.production.yml`。它使用随机密码、限制 Java 和 MySQL
内存，并且不向宿主机映射 MySQL 端口。

完整操作步骤见 [轻量服务器部署说明](docs/轻量服务器部署说明.md)。

## 主要 API

| 方法 | 地址 | 说明 |
|---|---|---|
| `POST` | `/api/auth/register` | 注册 |
| `POST` | `/api/auth/login` | 登录并设置会话 Cookie |
| `GET` | `/api/auth/me` | 当前用户 |
| `GET` | `/api/goods` | 搜索和筛选商品 |
| `GET` | `/api/goods/{id}` | 商品详情 |
| `POST` | `/api/goods` | 发布商品 |
| `POST` | `/api/uploads/images` | 上传 JPG/PNG/WebP 图片 |
| `GET` | `/api/goods/mine` | 我的发布 |
| `POST` | `/api/orders` | 创建订单并锁定商品 |
| `GET` | `/api/orders?role=buyer` | 我买到的订单 |
| `GET` | `/api/orders?role=seller` | 我卖出的订单 |
| `POST` | `/api/orders/{id}/pay` | 沙箱支付 |
| `POST` | `/api/orders/{id}/cancel` | 取消待付款订单 |
| `POST` | `/api/orders/{id}/refund` | 全额沙箱退款 |
| `POST` | `/api/orders/{id}/complete` | 确认收货并结算 |
| `POST` | `/api/evaluations` | 买卖双方提交交易评价 |
| `GET` | `/api/evaluations/orders/{orderId}` | 交易方查看订单双方评价 |
| `GET` | `/api/evaluations/users/{userId}` | 查看卖家信用和近期评价 |
| `GET` | `/api/messages/conversations` | 查看订单会话和未读数量 |
| `GET` | `/api/messages/orders/{orderId}` | 查看订单消息 |
| `POST` | `/api/messages/orders/{orderId}` | 发送订单消息 |
| `POST` | `/api/messages/orders/{orderId}/read` | 标记订单消息已读 |
| `GET` | `/api/messages/notifications` | 查看系统通知 |
| `POST` | `/api/messages/notifications/read` | 标记系统通知已读 |
| `GET` | `/api/messages/unread-count` | 获取当前用户未读消息数 |
| `POST` | `/api/reports` | 举报在售商品 |
| `GET` | `/api/reports/mine` | 查看我提交的举报 |
| `GET` | `/api/admin/reports?status=PENDING` | 审核员查看举报队列 |
| `POST` | `/api/admin/reports/{id}/review` | 审核举报并下架或保留商品 |
| `GET` | `/api/admin/overview` | 管理概览、统计和最近操作日志 |
| `GET` | `/api/admin/goods` | 管理员/审核员搜索与筛选全部商品 |
| `POST` | `/api/admin/goods/{id}/off-shelf` | 管理员/审核员下架商品并通知卖家 |
| `GET` | `/api/admin/users` | 管理员搜索与筛选用户 |
| `POST` | `/api/admin/users/{id}/status` | 管理员通过、冻结或恢复账号 |
| `GET` | `/api/admin/categories` | 管理员查看全部商品分类 |
| `POST` | `/api/admin/categories` | 新增商品分类 |
| `PUT` | `/api/admin/categories/{id}` | 编辑分类名称、层级、排序与状态 |

## 数据库

[schema.sql](db/schema.sql) 包含 14 张表、21 个外键、CHECK 约束和订单/资金相关索引。核心资金状态保存在 `t_payment`，商品与订单通过 `t_order.goods_id → t_goods.seller_id` 关联卖家，不在订单表重复保存卖家字段。

详细说明见 [数据库实验说明](db/README.md)。

## 测试与实验成果

### 数据库结构校验

```bash
javac -encoding UTF-8 --release 21 -d out/production/Campus-Trade \
  -cp lib/mysql-connector-j-8.0.31.jar \
  src/DatabaseSmokeTest.java

java -cp "out/production/Campus-Trade:lib/mysql-connector-j-8.0.31.jar" \
  DatabaseSmokeTest
```

### 核心业务回归

```bash
javac -encoding UTF-8 --release 21 -d out/production/Campus-Trade \
  src/CampusMarketTest.java

java -cp out/production/Campus-Trade CampusMarketTest
java -cp out/production/Campus-Trade CampusMarketTest --legacy
```

### 实验八测试

```bash
javac -encoding UTF-8 --release 21 -d out/production/Campus-Trade \
  src/CampusMarketTest.java src/Experiment8Test.java

java -cp out/production/Campus-Trade Experiment8Test
```

也可以一次完成编译、回归和实验八测试：

```bash
./scripts/run-tests.sh
```

MySQL 已启动并完成建库后，追加 `--with-db` 运行数据库结构校验：

```bash
./scripts/run-tests.sh --with-db
```

测试程序只依赖根目录 `out/` 编译产物；`--release 21` 确保即使使用 JDK 24 编译，
也不会生成只有 JDK 24 才能运行的 class 文件。

### 管理后台回归

Spring Boot 单元测试可验证状态筛选、处置原因、举报优先级等业务规则：

```bash
cd server
mvn test
```

管理后台的临时 MySQL 联调覆盖商品下架、账号冻结与恢复、分类维护、层级循环拦截、
审核员权限隔离和操作日志生成。统计页中的交易额、退款与结算均为课程沙箱数据。

### 实验报告

- [实验一 项目选题与任务分解](<docs/实验一 项目选题与任务分解.docx>)
- [实验二 需求分析](<docs/实验二 需求分析实验报告.docx>)
- [实验三 软件设计](<docs/实验三 软件设计实验报告.docx>)
- [实验三 软件测试](<docs/实验三 软件测试实验报告.docx>)
- [实验五 数据库结构设计](<docs/实验五 数据库结构设计实验报告.docx>)
- [实验八 软件测试](<docs/实验八 软件测试实验报告.docx>)
- [实验八 八人个人测试报告](<docs/实验八 八人个人测试报告/>)
- [实验八 八人个人测试报告压缩包](<docs/实验八 八人个人测试报告.zip>)

## 仓库结构

```text
Campus-Trade/
├── server/       Spring Boot API、静态页面、资源配置
├── web/          Vue 3 页面源码、图片与 Vite 配置
├── db/           MySQL 结构、演示数据和说明
├── src/          课程业务规则与测试夹具
├── docs/         实验报告
├── scripts/      构建、数据库初始化和本地启动脚本
├── Dockerfile
├── docker-compose.yml
└── docker-compose.production.yml
```

## 当前边界与下一步

- 当前支付、退款与结算为沙箱状态流转，不调用真实支付平台。
- 图片保存到本地目录；生产环境应改为对象存储与图片压缩。
- 交易评价已实现，评价按报告规则调整被评价人的信用分，并将结果限制在 0—100。
- 消息中心采用短轮询实现近实时刷新，尚未接入 WebSocket；手机号会以 `138****8000` 形式展示。
- 举报审核已实现，后台入口仅对 `ADMIN` 和具有 `report:handle` 权限的 `AUDITOR` 开放。
- 管理后台目前聚焦内容审核，商品、用户、分类和统计管理尚未展开。
- 下一步可增加更完整的 API 集成测试、WebSocket 消息、对象存储，并在 API 稳定后接入微信小程序。
