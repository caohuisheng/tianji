# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概述

云梯学堂（tjxt / 天机学堂）—— 在线教育平台的 Spring Cloud Alibaba 微服务后端。技术栈：Java 11、Spring Boot 2.7.2、Spring Cloud 2021.0.3、Spring Cloud Alibaba 2021.0.1.0、MyBatis-Plus、MySQL 8、Redis/Redisson、RabbitMQ、Seata、XXL-Job、Elasticsearch 7.12、Nacos、OpenFeign、Knife4j。

## 构建与运行

无 Maven Wrapper，依赖本机 JDK 11 + Maven 3.6+。

```bash
# 全量构建并安装公共库（首次或修改 tj-common/tj-api 后必须 install）
mvn clean install -DskipTests

# 只构建某个服务及其依赖模块
mvn clean package -pl tj-course -am -DskipTests

# 运行全部测试 / 单个测试类 / 单个方法
mvn test
mvn test -pl tj-learning -Dtest=DelayTaskTest
mvn test -pl tj-learning -Dtest=DelayTaskTest#testMethod

# 本地启动单个服务（也可在 IDE 中运行 XxxApplication）
mvn spring-boot:run -pl tj-course
```

服务启动**必须能连上 Nacos**（`bootstrap-dev.yml` 中为 `192.168.150.101:8848`），以及 Nacos 共享配置里定义的 MySQL/Redis/RabbitMQ/Seata/XXL-Job 等中间件。部分测试同样依赖这些环境。

部署通过 `startup.sh`（Jenkins + Docker）：

```bash
./startup.sh -n tj-course -c course-service -d tj-course -p 8086
# -a 指定远程调试端口，-o 指定 JAVA_OPTS
```

## 微服务与端口

| 模块 | 服务名 | 端口 | 数据库 | 网关前缀 |
|---|---|---|---|---|
| tj-gateway | gateway-service | 10010 | - | - |
| tj-auth/tj-auth-service | auth-service | 8081 | tj_auth | /as/** |
| tj-user | user-service | 8082 | tj_user | /us/** |
| tj-search | search-service | 8083 | tj_search | /ss/** |
| tj-media | media-service | 8084 | tj_media | /ms/** |
| tj-message/tj-message-service | message-service | 8085 | tj_message | /sms/** |
| tj-course | course-service | 8086 | tj_course | /cs/** |
| tj-pay/tj-pay-service | pay-service | 8087 | tj_pay | /ps/** |
| tj-trade | trade-service | 8088 | tj_trade | /os/** |
| tj-exam | exam-service | 8089 | tj_exam | /es/** |
| tj-learning | learning-service | 8090 | tj_learning | /ls/** |
| tj-remark | remark-service | 8091 | tj_remark | /rs/** |
| tj-promotion | promotion-service | 8092 | tj_promotion | /prs/** |
| tj-data | data-service | 8093 | tj_data | /ds/** |

网关还路由 `/ais/** → aigc-service`，但 **aigc-service 不在本仓库**，是外部 AI 服务（学习中心提问后异步调用它生成回复）。

## 架构要点

### 配置模型

所有服务只保留少量本地配置（端口、服务名、Swagger、`tj.jdbc.database`）；数据源、Redis、MQ、Seata、XXL-Job 等全在 **Nacos 共享配置** 中（`shared-spring.yaml`、`shared-redis.yaml`、`shared-mybatis.yaml`、`shared-mq.yaml`、`shared-seata.yaml`、`shared-xxljob.yaml` 等），见各服务 `src/main/resources/bootstrap.yml`。默认 `spring.profiles.active=dev`；`dev` 与 `local` 仅注册 IP 不同。修改中间件配置应改 Nacos，而不是仓库里的 yml。

### 鉴权链路

1. 登录由 `tj-auth-service` 完成，签发 **Hutool JWT + RSA**（密钥库 `classpath:tjxt.jks`，见 `AuthConfig`）。
2. 网关 `AccountAuthFilter`（`tj-gateway/.../filter/`）校验 JWT 与接口权限（权限缓存于 Redis），并把 userId 放入请求头。
3. 业务服务通过 `tj-auth-resource-sdk` 的拦截器解析请求头写入 `UserContext`（ThreadLocal），并可通过 Feign 透传用户。
4. 各服务可配置 `tj.auth.resource.enable` 开关；`tj-course`、`tj-exam` 当前为 `false`，其余服务通过 `includeLoginPaths` / `excludeLoginPaths` 精细控制。

新增受保护的接口/服务时，需同时考虑网关路由和资源端拦截器配置。

### 服务间通信

- 所有 Feign 客户端定义在 `tj-api`（`com.tianji.api.client.*`），按服务分目录，并配套 `fallback/` 降级类和 `FallbackConfig` 中的 Bean 注册。
- `tj-api` 通过 `RequestIdRelayConfiguration` 上的 `@EnableFeignClients(basePackages = "com.tianji.api.client")` 自动启用。
- 传输用的跨服务 DTO 也在 `tj-api/dto/` 下；本服务内部模型不要跨服务暴露。
- `tj-pay`、`tj-message` 各自有独立的 `*-api` 子模块提供 Feign SDK。

### 公共基础设施（tj-common）

通过 `META-INF/spring.factories` 自动装配，业务服务引入依赖即可用：

- 统一响应 `R<T>` + `WrapperResponseBodyAdvice` 自动包装；全局异常 `CommonExceptionAdvice`
- 参数校验 `@Checker` + `CheckerAspect`、RequestId 透传过滤器
- MyBatis-Plus 字段自动填充（`BaseMetaObjectHandler`）
- **声明式分布式锁 `@Lock`**（SPEL key、锁类型/策略，基于 Redisson）
- **RabbitMQ**：`RabbitMqHelper.send()` / `sendDelayMessage()`、消息 ID 幂等、延迟消息
- XXL-Job、Knife4j/Swagger 自动配置

### 单服务内部分层

```
controller/  →  service/ + service/impl/  →  mapper/  →  MySQL
domain/po|dto|query|vo|enums    mq/（消费者）   handler/（XXL-Job）   task/（@Scheduled）
config/ constants/ utils/       resources/mapper/*.xml
```

启动类上有 `@MapperScan("com.tianji.<module>.mapper")`，新增服务时不要遗漏。

### 核心业务

- **tj-learning**（最复杂）：学习进度（延迟任务批量落库）、积分与排行榜（Redis ZSet + XXL-Job 分片持久化）、签到、互动问答（AI 自动回复在 `AIServiceImpl`）、笔记。
- **tj-exam**：题库管理 + 组卷 + `ExamRecordServiceImpl.commitExam()` 自动判分。
- **tj-course**：课程、分类、目录章节。
- **tj-trade / tj-pay**：订单状态流转、支付宝/微信支付渠道、退款与定时对账。
- **tj-promotion**：优惠券策略模式 + Lua 脚本原子扣减。
- **tj-search**：ES 索引与推荐，通过 MQ 同步课程数据。
- **tj-data**：运营看板接口（ECharts 数据），结构与其他服务略有差异（`model/dto|po|vo`）。

## 约定与注意事项

- 根 `pom.xml` 统一管理依赖版本，业务模块通常只写 `artifactId`；新增依赖优先放入 `dependencyManagement`。
- 新增业务服务：在根 pom `modules` 注册 → 新建 `bootstrap.yml`（端口、服务名、Nacos shared-configs、数据库名）→ 依赖 `tj-common`/`tj-api`/`tj-auth-resource-sdk` → 在 `tj-gateway/bootstrap.yml` 加路由 → 启动类加 `@MapperScan`。
- 跨服务调用先在 `tj-api` 建 Feign 接口与 DTO，并实现 fallback。
- `target/`、`logs/`、`job/`（XXL-Job GLUE 源码）已被 `.gitignore` 忽略。
- `logs/` 下出现 `aigc-service` 日志不代表本仓库包含该服务。
