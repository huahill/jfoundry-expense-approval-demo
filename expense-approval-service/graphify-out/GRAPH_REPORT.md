# Graph Report - .  (2026-07-20)

## Corpus Check
- Corpus is ~9,332 words - fits in a single context window. You may not need a graph.

## Summary
- 692 nodes · 2063 edges · 18 communities (17 shown, 1 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 213 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- [[_COMMUNITY_Claim Command Support|Claim Command Support]]
- [[_COMMUNITY_Final Approval Workflow|Final Approval Workflow]]
- [[_COMMUNITY_Claim Web Adapter|Claim Web Adapter]]
- [[_COMMUNITY_Claim Query Service|Claim Query Service]]
- [[_COMMUNITY_Claim Primary Ports|Claim Primary Ports]]
- [[_COMMUNITY_Expense Claim Aggregate|Expense Claim Aggregate]]
- [[_COMMUNITY_Payment Message Flow|Payment Message Flow]]
- [[_COMMUNITY_Expense Item Commands|Expense Item Commands]]
- [[_COMMUNITY_Domain Values And Identities|Domain Values And Identities]]
- [[_COMMUNITY_Command Handler Tests|Command Handler Tests]]
- [[_COMMUNITY_Access Error Handling|Access Error Handling]]
- [[_COMMUNITY_Remove Item Use Case|Remove Item Use Case]]
- [[_COMMUNITY_Reject Claim Use Case|Reject Claim Use Case]]
- [[_COMMUNITY_Command Contract Tests|Command Contract Tests]]
- [[_COMMUNITY_Hexagonal Architecture Tests|Hexagonal Architecture Tests]]
- [[_COMMUNITY_OpenAPI Configuration|OpenAPI Configuration]]
- [[_COMMUNITY_Project Metadata|Project Metadata]]

## God Nodes (most connected - your core abstractions)
1. `ExpenseClaim` - 61 edges
2. `ApprovalActor` - 54 edges
3. `ExpenseClaimId` - 47 edges
4. `UserId` - 40 edges
5. `FinalApprovalCoordinator` - 35 edges
6. `ExpenseClaimCommandSupport` - 33 edges
7. `ExpenseClaimController` - 32 edges
8. `ClaimState` - 25 edges
9. `ExpenseItem` - 23 edges
10. `ExpenseClaimRepository` - 23 edges

## Surprising Connections (you probably didn't know these)
- `ExpenseClaimController` --references--> `AddExpenseItemUseCase`  [EXTRACTED]
  src/main/java/io/github/xfoundries/demo/expenseapproval/adapter/in/web/claim/ExpenseClaimController.java → src/main/java/io/github/xfoundries/demo/expenseapproval/application/claim/command/port/in/AddExpenseItemUseCase.java
- `ExpenseClaimController` --references--> `ApproveExpenseClaimByFinanceUseCase`  [EXTRACTED]
  src/main/java/io/github/xfoundries/demo/expenseapproval/adapter/in/web/claim/ExpenseClaimController.java → src/main/java/io/github/xfoundries/demo/expenseapproval/application/claim/command/port/in/ApproveExpenseClaimByFinanceUseCase.java
- `ExpenseClaimController` --references--> `ApproveExpenseClaimByManagerUseCase`  [EXTRACTED]
  src/main/java/io/github/xfoundries/demo/expenseapproval/adapter/in/web/claim/ExpenseClaimController.java → src/main/java/io/github/xfoundries/demo/expenseapproval/application/claim/command/port/in/ApproveExpenseClaimByManagerUseCase.java
- `ExpenseClaimController` --references--> `CreateExpenseClaimUseCase`  [EXTRACTED]
  src/main/java/io/github/xfoundries/demo/expenseapproval/adapter/in/web/claim/ExpenseClaimController.java → src/main/java/io/github/xfoundries/demo/expenseapproval/application/claim/command/port/in/CreateExpenseClaimUseCase.java
- `ExpenseClaimController` --references--> `RejectExpenseClaimUseCase`  [EXTRACTED]
  src/main/java/io/github/xfoundries/demo/expenseapproval/adapter/in/web/claim/ExpenseClaimController.java → src/main/java/io/github/xfoundries/demo/expenseapproval/application/claim/command/port/in/RejectExpenseClaimUseCase.java

## Import Cycles
- None detected.

## Communities (18 total, 1 thin omitted)

### Community 0 - "Claim Command Support"
Cohesion: 0.06
Nodes (37): AggregateRepository, Bean, CreateExpenseClaimCommandHandler, ApplicationTransactional, Clock, CommandHandler, Override, ExpenseClaimCommandSupport (+29 more)

### Community 1 - "Final Approval Workflow"
Cohesion: 0.06
Nodes (37): BaseDomainEvent, Duration, ExpenseClaimApprovedV1, LockOptions, ExpenseClaimApprovedTranslator, EventEnvelope, ApprovalSnapshot, ApprovalStage (+29 more)

### Community 2 - "Claim Web Adapter"
Cohesion: 0.08
Nodes (41): DeleteMapping, GetMapping, PostMapping, PutMapping, RequestMapping, RestController, ExpenseClaimController, PrimaryAdapter (+33 more)

### Community 3 - "Claim Query Service"
Cohesion: 0.09
Nodes (33): ApplicationService, ExpenseClaimQueryService, ExpenseClaimViewPort, Override, ExpenseClaimQueryUseCase, PrimaryPort, ActionView, ClaimDetail (+25 more)

### Community 4 - "Claim Primary Ports"
Cohesion: 0.06
Nodes (36): ApplicationContext, AutoConfigureMockMvc, DataSource, DirtiesContext, DynamicPropertyRegistry, DynamicPropertySource, EntityScan, Flyway (+28 more)

### Community 5 - "Expense Claim Aggregate"
Cohesion: 0.10
Nodes (21): BaseAggregateRoot, Collection, DomainRuleViolationException, ClaimAction, Instant, Optional, String, ClaimActionType (+13 more)

### Community 6 - "Payment Message Flow"
Cohesion: 0.08
Nodes (36): InboxMessageStore, KafkaListener, PaymentStatusProjection, ReimbursementPaymentFailedV1, Component, ObjectMapper, PrimaryAdapter, String (+28 more)

### Community 7 - "Expense Item Commands"
Cohesion: 0.07
Nodes (30): Entity, AddExpenseItemCommand, BigDecimal, Command, LocalDate, String, AddExpenseItemCommandHandler, ApplicationTransactional (+22 more)

### Community 8 - "Domain Values And Identities"
Cohesion: 0.09
Nodes (24): Comparable, Identifier, BigDecimal, Override, String, Money, MonthlyExpenseLimitPolicy, FinalApprovalCoordinatorTest (+16 more)

### Community 9 - "Command Handler Tests"
Cohesion: 0.13
Nodes (11): ExpenseClaimCommandHandlersTest, BeforeEach, Clock, ExtendWith, Instant, String, Test, ExpenseClaimTest (+3 more)

### Community 10 - "Access Error Handling"
Cohesion: 0.14
Nodes (20): ApplicationException, ExceptionHandler, HttpMethod, HttpStatus, JsonNode, Object, ProblemDetail, RestControllerAdvice (+12 more)

### Community 11 - "Remove Item Use Case"
Cohesion: 0.18
Nodes (11): PrimaryPort, RemoveExpenseItemUseCase, Command, RemoveExpenseItemCommand, CommandHandlerStructureTest, HandlerCase, Class, MethodSource (+3 more)

### Community 12 - "Reject Claim Use Case"
Cohesion: 0.20
Nodes (9): ApplicationTransactional, CommandHandler, Override, RejectExpenseClaimCommandHandler, PrimaryPort, RejectExpenseClaimUseCase, Command, String (+1 more)

### Community 13 - "Command Contract Tests"
Cohesion: 0.27
Nodes (9): ClaimCommandUseCaseStructureTest, Class, MethodSource, Optional, ParameterizedTest, Stream, String, Test (+1 more)

### Community 14 - "Hexagonal Architecture Tests"
Cohesion: 0.70
Nodes (4): AnalyzeClasses, ArchRule, ArchTests, HexagonalArchitectureTest

### Community 15 - "OpenAPI Configuration"
Cohesion: 0.83
Nodes (3): OpenAPIDefinition, Configuration, OpenApiConfiguration

## Knowledge Gaps
- **1 isolated node(s):** `expense-approval-service`
  These have ≤1 connection - possible missing edges or undocumented components.
- **1 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `ApprovalActor` connect `Claim Query Service` to `Claim Command Support`, `Final Approval Workflow`, `Claim Web Adapter`, `Claim Primary Ports`, `Expense Claim Aggregate`, `Expense Item Commands`, `Domain Values And Identities`, `Command Handler Tests`, `Remove Item Use Case`, `Reject Claim Use Case`?**
  _High betweenness centrality (0.105) - this node is a cross-community bridge._
- **Why does `ExpenseClaim` connect `Expense Claim Aggregate` to `Claim Command Support`, `Final Approval Workflow`, `Claim Query Service`, `Expense Item Commands`, `Domain Values And Identities`, `Command Handler Tests`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **Why does `ExpenseClaimId` connect `Final Approval Workflow` to `Claim Command Support`, `Claim Web Adapter`, `Claim Query Service`, `Claim Primary Ports`, `Expense Claim Aggregate`, `Expense Item Commands`, `Domain Values And Identities`, `Remove Item Use Case`, `Reject Claim Use Case`?**
  _High betweenness centrality (0.092) - this node is a cross-community bridge._
- **Are the 5 inferred relationships involving `ApprovalActor` (e.g. with `.createsAndSavesDraftOwnedByEmployee()` and `.employeeCannotViewAnotherClaimantsDetail()`) actually correct?**
  _`ApprovalActor` has 5 INFERRED edges - model-reasoned connections that need verification._
- **What connects `expense-approval-service` to the rest of the system?**
  _1 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Claim Command Support` be split into smaller, more focused modules?**
  _Cohesion score 0.05997778600518327 - nodes in this community are weakly interconnected._
- **Should `Final Approval Workflow` be split into smaller, more focused modules?**
  _Cohesion score 0.061815336463223784 - nodes in this community are weakly interconnected._