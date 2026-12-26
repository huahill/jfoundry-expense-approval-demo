# 团队费用报销审批 Demo

中文 | [English](README.md)

> **当前分支：** 本 README 和当前检出的 `hexagonal/mybatis-plus` 分支描述 Hexagonal Architecture 实现。
> Onion Simple 实现单独维护在
> [`onion/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/onion/mybatis-plus) 分支。

这是一个业务轻量、架构链路完整的 Demo，用于验证 AI Agent 能否借助
[domain-architecture-skills](https://github.com/huahill/domain-architecture-skills) 插件和可选的 [jfoundry](https://github.com/huahill/jfoundry)，从完整需求出发完成领域建模、架构决策、
实现与自动化验收。项目刻意不扩展组织、审批矩阵等复杂业务。当前 `hexagonal/mybatis-plus` 分支重点验证 DDD、
Hexagonal Architecture、CQRS、命令幂等、Outbox、Inbox、Kafka、分布式锁和持久化能力能否正确组合；
独立 Onion 分支复用相同业务与验收基线验证 Onion Simple，不改变 `hexagonal/mybatis-plus` 的架构风格。

本项目明确使用 jfoundry，以验证插件的 `using-jfoundry` 落地阶段。
**jfoundry 不是 `domain-architecture` 插件的必备条件**；不使用 jfoundry 的项目仍可独立使用
领域建模和架构指导能力。

## 架构变体

| 分支 | 架构风格 | 本 README 中的状态 |
|------|----------|--------------------|
| `hexagonal/mybatis-plus` | Hexagonal Architecture | 仓库默认分支上的当前实现；下文包结构和运行时说明均以此分支为准。 |
| [`hexagonal/jpa`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/hexagonal/jpa) | Hexagonal Architecture | 结构相同，持久化由 MyBatis-Plus 换成 JPA，拥有自己的 README。 |
| [`onion/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/onion/mybatis-plus) | Onion Simple Architecture | 单独维护的验证变体，拥有自己的 README 和架构语义。 |

除非某一节明确写明“跨变体”或直接点名 Onion 分支，本 README 中关于 `application`、Port、
Adapter、包结构和依赖方向的说明都指当前 Hexagonal `hexagonal/mybatis-plus` 分支。

## 项目结构

```text
jfoundry-expense-approval-demo/
├── integration-contracts/          # 版本化的跨进程消息契约，不共享领域模型
├── expense-approval-service/       # DDD 费用审批服务；main 为 Hexagonal，变体分支为 Onion Simple
├── payment-processor-simulator/    # 业务简单的外部支付系统模拟器
├── end-to-end-tests/               # 两个应用及真实中间件的完整链路测试
├── AGENTS.md                       # 给编码代理使用的仓库说明
└── docs/domain-architecture/       # 领域与架构决策、规则及其反例
```

根项目是 Maven 聚合工程。普通构建包含前三个模块；`end-to-end-tests` 只在 `e2e` profile
中启用，避免日常模块构建无条件启动完整容器拓扑。

## 架构与技术（`hexagonal/mybatis-plus`：Hexagonal）

- Java 25、Maven、Spring Boot 和 JFoundry（依赖版本见 `pom.xml`）
- MyBatis-Plus、PostgreSQL 17、Flyway
- Kafka、Redis/Redisson、Testcontainers
- JUnit 5、ArchUnit、Awaitility
- 命令侧使用 `ExpenseClaim` 聚合和显式 Command/Handler/Dispatcher
- 报销单的生命周期由 jfoundry 状态机的转换表表达；
  最终审批之后的报销付款流程运行在 jfoundry 工作流引擎上
- 查询侧使用面向视图的 MyBatis 查询与支付状态投影，不还原聚合
- CQRS 不使用 Event Sourcing，命令表和查询投影仍位于同一个费用数据库

费用服务在明确表达 Hexagonal 角色的同时，按业务能力组织应用核心：

```text
expenseapproval
├── domain                    聚合、值对象、Repository、状态机与领域策略
├── application
│   ├── claim/command         命令处理器；port/in 放置命令 Primary Port 及其命令对象
│   ├── claim/port            入站契约的明细标识（ItemId）
│   ├── claim/view            共享的报销单标识（ClaimId）
│   ├── claim/query           查询服务；port/in、port/out、view 中的读模型、failure 中的失败类型
│   ├── approval              审批路径、月度额度锁、终审执行；port/out
│   ├── payment               支付结果投影；port/in 供 Kafka 监听器使用，port/out 对接持久化
│   ├── reimbursement         报销付款流程的任务步骤与运维入口；port/in、port/out 与 view
│   └── identity/port         入站契约中的操作者（审批参与者与角色）
└── adapter
    ├── in                    HTTP、Kafka 与工作流的 Primary Adapter
    │   ├── web
    │   ├── messaging
    │   └── workflow          注册工作流引擎回调的任务处理器
    └── out                   持久化与查询 Secondary Adapter
        ├── persistence
        ├── workflow          在工作流引擎上驱动报销付款流程
        └── reimbursement     写入报销付款记录
```

`expenseapproval` 是一个 jMolecules 架构单元，在它的 `package-info.java` 中以
`@Hexagon(exposes = PRIMARY_PORTS)` 声明：单元之外的代码只能引用它的入站 Port。
组合根 `io.huahill.jfoundry.demo.boot` 位于单元之外，负责装配 Adapter 与应用服务，
只在单元边界检查中被排除；单元内的任何代码都不得依赖它。

应用核心以业务能力优先，只在需要方向契约时向下设置 `port.in` 和 `port.out`。本分支使用
`UseCase`、`Port`、`Adapter`，是因为它明确选择了 Hexagonal Architecture；这些名称不是通用
DDD 规则。本分支选择 `adapter.in/out` 包约定；`adapter.primary/secondary` 是等价替代，但同一
项目不能混用两套词汇。

入站访问策略是 Port-only：驱动适配器只引用入站 Port 及其暴露的模型，不引用应用服务，也不引用
领域类型。入站契约拥有自己的词汇——`ClaimId`、`ItemId`、`ExpenseCategory`、`ApprovalActor` 以及
`ClaimViews` 中的状态——由命令处理器和服务把它们翻译成领域类型。`ClaimViews` 位于中立的
`application.claim.query.view`，因为入站与出站查询契约都会使用它；`ReimbursementRecord` 与
`PaymentOutcome` 出于同样的原因位于 `application.reimbursement.view`。共享的报销单标识 `ClaimId` 位于
`application.claim.view`。仅供报销记录端口使用的 `ReimbursementEntry` 则放在 `application.reimbursement.port.out`。

各机制承担不同职责：

- `ExpenseClaim` 保护单张报销单的状态转换和审批规则。
- `ClaimTransitions` 用一张转换表表达报销单的生命周期；聚合触发事件，并应用转换表返回的目标状态。
- MyBatis-Plus 乐观锁保护单个聚合的并发修改。
- Redis 锁串行化“员工 + 月份”维度的跨聚合额度判断。
- 创建报销单是幂等的：请求携带 `Idempotency-Key`，jFoundry 的 `IdempotencyExecutor` 对重复的键
  返回第一张报销单，不会再建一张。
- Transactional Outbox 保证业务修改与待发布消息在同一数据库事务提交。
- Inbox 以 `eventId + consumerName` 处理 Kafka 至少一次投递产生的重复消息。
- Kafka 只承载版本化集成事件，不直接发布内部领域事件。
- 支付结果属于查询投影，不进入 `ExpenseClaim` 聚合，也不会因支付失败撤销审批。
- 工作流引擎负责最终审批之后的报销付款流程；报销单一旦批准，自身不再变化。

## 完整消息链路

```text
HTTP 命令
  -> ExpenseClaim 聚合
  -> 费用 PostgreSQL + 审批 Outbox
  -> Kafka: expense-approval.events.v1
  -> 支付 Inbox + 支付结果 Outbox
  -> Kafka: payment.events.v1
  -> 费用 Inbox + claim_payment_status 投影
  -> 向该报销单的报销付款工作流发送 signal
  -> 工作流：await-payment-result，然后 settle
  -> HTTP 查询返回 PENDING / PAID / FAILED
```

默认业务规则只保留验证架构所需的最小复杂度：员工每月最终批准额度为
`10,000.00 CNY`；单笔支付金额不超过 `8,000.00 CNY` 时成功，超过时返回确定性的失败结果。

## 报销单生命周期与报销付款工作流

jfoundry 的两项能力分别决定报销单的不同阶段，并且互不重叠：状态机负责报销单自身的生命周期，
工作流引擎负责从最终审批开始的跨系统流程。

### 状态机

`ClaimTransitions.LIFECYCLE` 是一张转换表，`ExpenseClaim` 的每一次状态变更都经过它。聚合保存
当前状态，触发事件时附带守卫需要的事实；转换表返回目标状态，或者抛出带稳定编码的领域异常。

```java
public static final StateMachine<ClaimState, ClaimEvent, ClaimFacts> LIFECYCLE =
        StateMachineBuilder.<ClaimState, ClaimEvent, ClaimFacts>builder()
                .from(ClaimState.DRAFT).on(ClaimEvent.SUBMIT)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .when(ITEM_REQUIRED, ClaimFacts::hasItems)
                        .to(ClaimState.PENDING_MANAGER)
                .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.MANAGER_APPROVE)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .when(FINANCE_APPROVAL_REQUIRED, FINANCE_APPROVAL_NEEDED)
                        .to(ClaimState.PENDING_FINANCE)
                // 其余边按相同形式声明。
                .build();

state = ClaimTransitions.LIFECYCLE.fire(state, event,
        new ClaimFacts(claimant.equals(actor), !items.isEmpty(), financeApprovalRequired));
```

当前状态没有对应边的事件抛出 `DomainStateException`，编码为 `statemachine.transition.undefined`；
守卫拒绝时抛出 `DomainRuleViolationException`，携带该守卫自己的编码。编码在 HTTP 边界通过
`messages.properties` 解析为文案，因此领域层不拼装面向调用方的消息：跳过审批阶段返回 `409`，
审批自己的报销单返回 `422`，两者的问题响应体中都带有稳定的 `code`。

`ClaimTransitionsTest` 展示转换表的另一面：`reachableFrom` 证明所有状态都能从 `DRAFT` 到达，
`availableEvents` 预览某个参与者接下来可以做什么，`StateMachineDiagram.mermaid` 固定已声明的边。

### 报销付款工作流

最终审批是报销单自身最后一次变化。等待支付处理器返回结果并完成报销付款结算，是一个包含外部等待的
流程，因此交给工作流引擎，而不是继续堆进聚合状态。最终审批事务在批准报销单的同一个数据库事务中
启动一个 `claim-reimbursement` 工作流。

```text
await-payment-result   INDEPENDENT   读取支付投影；结果已经到达时直接完成该步骤，
                                    否则以对 payment-processor 的异步等待结束
        |
        |             来自支付结果 Inbox 的 signal，或等待超时
        v
settle                 LOCAL         在完成任务的那一个事务中写入报销付款记录
```

引擎和其他技术一样位于端口之后：

- `JfoundryReimbursementProcessAdapter` 提交工作流定义，并把启动、支付结果 signal 和运维重启转换为
  引擎调用，实现 `ReimbursementProcessPort`。
- `ReimbursementTaskHandlers` 按编码注册两个任务处理器，在引擎的 `TaskContext`/`TaskResult` 与
  `ReimbursementTasks` 这个 Primary Port 之间转换。
- `ReimbursementTaskService` 定义两个步骤的业务含义。它不接触引擎，这同时让 Bean 依赖图没有环：
  引擎创建时就需要它的任务处理器。
- `MybatisReimbursementRecordAdapter` 通过 `ReimbursementRecordPort` 保存报销付款记录：
  报销单与其工作流之间的关联，以及结算结果。

支付结果经 Kafka Inbox 到达。`PaymentResultProjector` 在同一个事务中完成投影并向等待中的尝试发送
signal，因此结果不会被投影却不推进报销付款流程。

引擎不会保留等待尚未建立时到达的 signal：步骤运行中返回 `NOT_READY`，步骤尚未开始返回 `STALE`。
Demo 在两侧都处理了这种情况：结果提交之后才启动的步骤自行从投影中发现它；结果提交时正在运行的步骤
在建立等待后会再次收到 signal。

如果超过 `expense-approval.reimbursement.payment-result-timeout` 仍没有结果，等待步骤以未知结果
超时，工作流失败。引擎不会在缺少证据时重放未知结果，因此运维人员先向支付处理器核实，再调用
`ReimbursementOperations.restartPaymentWait(claimId)`，以 `Recovery.CONFIRMED_NOT_EXECUTED`
恢复工作流。

工作流 worker 运行在费用服务内，与 Outbox dispatcher 一样默认关闭。五张引擎表来自 jfoundry 的
PostgreSQL 模板，由 `V3__workflow_and_reimbursement.sql` 安装。命令幂等记录表同样来自 jfoundry 的
PostgreSQL 模板，由 `V4__idempotency.sql` 安装。

## 前置条件

- JDK 25
- Maven 3.9+；已用 Maven 4.0.0-rc-7 验证
- Docker 可用；容器测试会启动两个 PostgreSQL、Kafka 和 Redis

jFoundry 的命令幂等能力尚未进入正式版本，因此根 POM 把 `io.github.huahill:jfoundry-*` 固定为快照版本，
并声明 Maven Central 的快照仓库。等包含 `jfoundry-idempotency-core` 的正式版本发布后，
把 `jfoundry.version` 改为该版本并删掉这个仓库声明。

架构注解统一使用 `org.jmolecules.architecture.*`
原生包，对应 jMolecules 制品的版本由 jfoundry 的 BOM 依赖链管理；架构规则来自
`jfoundry-test-support`。报销单查询使用 `PaginationInnerInterceptor` 分页，因此
`expense-approval-service` 显式声明 `mybatis-plus-jsqlparser`：jfoundry 的 Outbox 与 Inbox
存储改为直接使用 JDBC，启动器不再传递分页插件。

`HexagonalArchitectureTest` 只分析生产代码。它把 jfoundry 的守卫规则与带单元意识的
Hexagonal 规则组合起来，为 Port-only 的入站访问策略启用 jfoundry 的单元结构规则，并加入两条
项目规则。项目可能违反的每条规则都配有 `…Fixture` 反例：应用核心保持运行时中立
（`application` 与 `domain` 中不得出现 Spring、Jakarta、MyBatis-Plus、Quarkus、Helidon 类型），
单元不得依赖组合根，驱动适配器只引用入站契约，入站契约在单元内只依赖契约包，
共享视图独立于两个方向的端口。每个应用核心包都声明
`@Application`，应用服务的构造参数不超过七个。这些决策记录在 `AGENTS.md` 与
`docs/domain-architecture/` 中。

## 测试与验收

普通模块测试：

```bash
mvn test
```

包含完整跨应用链路的验收：

```bash
mvn clean verify -Pe2e
```

`e2e` profile 使用 Testcontainers 启动两个独立 PostgreSQL、Kafka、Redis 和两个 Spring Boot
应用上下文，验证以下 6 个真实场景：

1. 最终审批后支付成功、投影为 `PAID`，并且报销付款工作流完成结算。
2. 单笔金额超过支付上限后投影为 `FAILED`，报销付款工作流以 `FAILED` 结果完成结算。
3. 重复投递同一个审批事件时，支付 Inbox 只处理一次。
4. 同一员工同月两笔并发额度竞争时，只允许一笔最终批准。
5. 月度额度超限时聚合状态回滚，且不写审批 Outbox。
6. 用同一个 `Idempotency-Key` 创建两次报销单时返回第一张；同一个键配不同的标题则返回 `409`。

模块测试独立于消息链路，分别覆盖 jfoundry 的状态机、工作流引擎和命令幂等。`ClaimTransitionsTest` 和 `ExpenseClaimTest`
通过聚合验证转换表。`ReimbursementWorkflowIntegrationTest` 在关闭 worker 的情况下
对接引擎运行工作流，由每个用例决定步骤何时执行：正常的等待与 signal、等待建立前到达的结果、
支付失败，以及超时导致工作流失败后由运维人员重启。`ExpenseApprovalAcceptanceTest` 补上命令幂等的
另一面：创建被拒绝时，幂等记录随之回滚，同一个键可以再次使用。

Demo 不重复 jfoundry 已覆盖的 dispatcher 重试、恢复、清理和并发 claim 细节；这里验证的是
框架能力能否在真实业务边界上正确组合。

### 原生镜像验收

普通的 `-Pe2e` 命令运行 JVM 测试；其中的原生镜像测试仅在两个原生可执行文件都存在时启用。
使用以下带检查的入口构建两个应用，再共同验证 JVM 和原生场景：

```bash
scripts/native-acceptance.sh -o
```

需要包含 `native-image` 的 GraalVM 25、平台 C 编译工具链和 Docker。使用 `-o` 时，Maven 依赖
需已缓存。脚本检查两个可执行文件，并要求原生测试报告确实执行了测试且没有跳过；缺少镜像或
跳过原生测试都会让命令失败。

两个镜像已从当前检出构建完成时，可仅运行验证阶段：

```bash
scripts/native-acceptance.sh --test-only -o
```

原生构建启用了 Flyway 启动所需的 HTTPS URL 协议支持。

编译和验证之间应保留构建产物，`clean` 会删除原生可执行文件。

## 本地运行

本地运行需要预先准备：

- 费用 PostgreSQL：`localhost:5432/expense_approval`
- 支付 PostgreSQL：`localhost:5432/payment_simulator`
- Kafka：`localhost:9092`
- Redis：`localhost:6379`

两个应用启动时会分别执行各自模块 `src/main/resources/db/migration/` 下的 Flyway migration。
也可以通过下列环境变量覆盖连接信息：

| 环境变量 | 默认值 |
|---|---|
| `EXPENSE_APPROVAL_DB_URL` | `jdbc:postgresql://localhost:5432/expense_approval` |
| `EXPENSE_APPROVAL_DB_USERNAME` / `EXPENSE_APPROVAL_DB_PASSWORD` | `expense_approval` |
| `PAYMENT_SIMULATOR_DB_URL` | `jdbc:postgresql://localhost:5432/payment_simulator` |
| `PAYMENT_SIMULATOR_DB_USERNAME` / `PAYMENT_SIMULATOR_DB_PASSWORD` | `payment_simulator` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `EXPENSE_APPROVAL_REDIS_HOST` / `EXPENSE_APPROVAL_REDIS_PORT` | `localhost` / `6379` |

默认配置会关闭 Kafka listener、Outbox dispatcher 和工作流 worker，避免只启动单个应用时产生无效
后台重试。完整联调时显式开启：

```bash
export JFOUNDRY_OUTBOX_DISPATCHER_ENABLED=true
export JFOUNDRY_WORKFLOW_WORKER_ENABLED=true
export EXPENSE_APPROVAL_KAFKA_LISTENER_ENABLED=true
export PAYMENT_SIMULATOR_KAFKA_LISTENER_ENABLED=true

mvn -pl payment-processor-simulator spring-boot:run
```

另开终端启动费用服务：

```bash
mvn -pl expense-approval-service spring-boot:run
```

没有工作流 worker 时，已批准报销单的报销付款流程停留在初始状态，直到有 worker 运行，
不会丢失任何内容。`EXPENSE_APPROVAL_PAYMENT_RESULT_TIMEOUT` 可以覆盖工作流等待支付结果的时间，
超过后工作流失败并等待运维人员处理（默认 `PT1H`）。

费用服务默认监听 `8080`：

- Swagger UI：<http://localhost:8080/swagger-ui.html>
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>

支付模拟器是 Kafka 驱动的无 Web 应用，不暴露 HTTP 端口。

## 业务接口

每个费用业务请求使用两个简化身份请求头：

```text
X-User-Id: employee-1
X-User-Role: EMPLOYEE
```

角色可选值为 `EMPLOYEE`、`MANAGER`、`FINANCE`。主要流程是员工创建草稿、维护费用项并提交；
主管审批低金额报销后直接进入最终批准，高金额报销继续进入财务审批；最终批准会检查月度额度并
异步发起支付。任何人不能审批自己的报销单。

`POST /api/claims` 必须携带不超过 128 个字符的 `Idempotency-Key` 请求头。客户端为每一次创建意图生成一个键，
重试同一个请求时沿用。同一个键配同一个标题，返回 `201` 和第一张报销单的 `Location`；
同一个键配不同的标题，返回 `409`，问题码为 `idempotency.key-conflict`。

创建报销单示例：

```bash
curl --fail-with-body -i -X POST http://localhost:8080/api/claims \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: employee-1' \
  -H 'X-User-Role: EMPLOYEE' \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"title":"客户拜访"}'
```

查询报销单详情时，响应中的支付状态会从 `PENDING` 最终收敛为 `PAID` 或 `FAILED`。

---

## 验证结论与能力边界

### 当前分支判断

在 Java 25、Spring Boot、MyBatis-Plus、PostgreSQL、Kafka 和 Redis 这一已选技术栈内，本 Demo
当前在 `hexagonal/mybatis-plus` 使用 Hexagonal Architecture。本分支证明 `domain-architecture` 插件与可选的
jfoundry 可以支撑 AI Agent 从业务需求、领域建模和 Hexagonal 架构决策，一直完成领域实现、
用状态机表达报销单生命周期、用工作流引擎承载审批之后的报销付款流程、CQRS、命令幂等、Outbox、Inbox、
分布式锁、持久化和端到端验收。

### 跨变体验证

单独维护的 `onion/mybatis-plus` 分支把同一个应用改为 Onion Simple Architecture，没有改变业务
规则、数据库模型、集成契约或验收场景；`hexagonal/jpa` 分支保持本分支的 Hexagonal 结构，只把
MyBatis-Plus 换成 JPA。三个分支共同验证两种可选的架构决策和两种持久化技术；没有一个分支混用两种风格。

这个结论不是由脚手架结构得出的，而是来自真实业务链路：HTTP 命令进入聚合，重复的创建请求得到第一张
报销单，业务数据与 Outbox 在同一事务提交，Kafka 跨进程投递，两个消费者通过 Inbox 保证幂等，支付结果最终进入查询投影；
跨聚合月度额度则由 Redis 锁与数据库事务共同保护。

### 跨变体验证证据

- jfoundry 以 Java 25 作为发布基线，并已通过 Java 25 CI 测试矩阵。
- `domain-architecture` 插件的全部 skill、Codex plugin manifest 和 Claude marketplace 通过校验。
- 三个分支均通过各自的完整自动化测试，每个分支都运行全部 6 个容器 E2E 场景。
- Onion 验证覆盖显式 Domain、Application、Infrastructure Ring、向内依赖规则、DDD Repository
  约定和已有的按需 CQRS 结构。
- E2E 覆盖支付成功、支付失败、重复投递、并发月度额度、超额回滚且不写 Outbox，以及幂等地创建报销单。
- 独立启动两个应用和真实中间件后，HTTP 审批到支付状态 `PAID` 的完整链路再次通过。

### Demo 自身得到的修正

Demo 从原来的单模块费用审批项目演进为四模块项目，并保持业务逻辑刻意简单。CQRS 没有演变成通用
命令总线，支付模拟器也没有被强行建模为 DDD 聚合；每个机制只承担一个真实且必要的职责。

同时修正了混合包使用包级 Port 注解、E2E 无独立 Maven profile、固定 sleep 等项目表达问题，
并让 Kafka listener 与 Outbox dispatcher 在普通本地启动时默认关闭、在完整集成环境中显式开启。
应用核心现在按报销单、审批、支付和身份组织，不再使用全局 `command`、`service`、`integration`、
`port` 技术桶，方向性的 Port 包改为位于其所属业务能力之下；领域策略回到 domain，同时在类型级
继续明确表达 Hexagonal 的 Primary/Secondary Port 与 Adapter 角色。

随后在不改变验收行为的前提下，将同一业务实现迁移为 Onion Ring：Web 与消息入口进入
infrastructure，应用依赖采用职责优先命名，领域 Repository 继续保留为内环的 DDD 契约。

### 能力边界

当前可以确认的是：在已经验证的技术栈和业务复杂度内，jfoundry 与 `domain-architecture` 插件足以
支撑 AI Agent 开发一个基于 DDD、分别经过验证的 Hexagonal 或 Onion Simple 架构风格，以及可靠消息的
完整业务项目。两种风格仍是独立的架构选择，不是一套合并模型。

本次 Onion 验证是在一个 Maven 应用模块内通过包级 Ring 完成的，因此验证了 ArchUnit 依赖规则，
但尚未验证 Ring 拆分为独立 Maven 模块后的编译期隔离。结论也不能直接外推到非 Spring Runtime、
其他 ORM 或其他消息中间件；安全、可观测性、部署、容量和生产运维也不在本 Demo 的验证范围。
Spring 7 复合注解属性映射问题
已经由 jMolecules 上游的开放 [issue #153](https://github.com/xmolecules/jmolecules/issues/153) 跟踪，
不应在 jfoundry 的框架中立模块中通过 Spring `@AliasFor` 兼容。Demo 暴露的 BeanPostProcessor
提前初始化问题实际来自 jfoundry Spring AOP 自动配置，而不是 `jmolecules-jackson`；jfoundry
现已统一使用 Spring 规范的 auto-proxy creator 并延迟解析 advisor interceptor。后续验证应优先
选择真正不同的 Runtime 或基础设施实现，而不是继续增加费用审批业务复杂度。
