# TradeFlow — Smart B2B Procurement & Vendor Management Platform

### Building a production-oriented, AI-powered procurement platform using Java, Spring Boot, Flutter, and Spring AI.

<p align="center">
  <strong>Learn by Building. Engineer by Solving. Improve by Iterating.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Project-In%20Development-orange?style=for-the-badge" alt="Project Status: In Development"/>
  <img src="https://img.shields.io/badge/Java-Backend-blue?style=for-the-badge&logo=openjdk" alt="Java Backend"/>
  <img src="https://img.shields.io/badge/Spring%20Boot-Backend-6DB33F?style=for-the-badge&logo=springboot" alt="Spring Boot"/>
  <img src="https://img.shields.io/badge/Flutter-Frontend-02569B?style=for-the-badge&logo=flutter" alt="Flutter"/>
  <img src="https://img.shields.io/badge/Spring%20AI-AI%20Integration-6DB33F?style=for-the-badge&logo=spring" alt="Spring AI"/>
</p>

---

## About the Project

**TradeFlow** is a full-stack B2B procurement and vendor management platform designed to simplify purchasing operations between buyers and suppliers.

Small businesses often manage procurement through spreadsheets, phone calls, messaging applications, and disconnected systems. This makes it difficult to compare supplier quotations, monitor inventory, coordinate orders, and maintain visibility into purchasing operations.

TradeFlow aims to bring these workflows into a single platform while exploring how AI can assist with supplier discovery, quotation analysis, document understanding, and procurement insights.

This project is being developed as a practical engineering journey to strengthen my understanding of full-stack development, backend architecture, database engineering, AI integration, testing, cloud infrastructure, and production deployment.

Rather than focusing only on basic CRUD operations, the goal is to implement real business workflows and understand the engineering decisions behind them.

> **Current focus:** Spring Boot backend workflows, multi-organization inventory, Spring AI Copilot, Docker/CI, and the Flutter web/mobile frontend scaffold are implemented and tested.

---

## Vision

Build a maintainable, secure, and extensible procurement platform that helps businesses make better purchasing decisions through structured workflows, reliable data, and AI-assisted insights.

### Core objectives

* Simplify procurement requests and supplier quotations.
* Enable transparent quotation comparison.
* Manage purchase orders and order fulfillment.
* Improve inventory visibility and replenishment planning.
* Protect business data through authentication and authorization.
* Introduce AI features that provide useful, context-aware assistance.
* Apply production-oriented software engineering practices throughout development.

---

## The Problem I Want to Solve

Traditional procurement workflows can involve several disconnected activities:

* Buyers contact multiple suppliers to obtain quotations.
* Suppliers send offers in different formats.
* Buyers manually compare prices, delivery times, and commercial terms.
* Purchase orders are tracked using spreadsheets or messaging applications.
* Inventory shortages may not be identified early enough.
* Historical supplier performance is difficult to evaluate.

TradeFlow aims to organize these activities into a connected workflow.

### Example business scenario

A retailer needs 500 units of a product within seven days.

Using TradeFlow, the retailer should eventually be able to:

1. Create a request for quotation (RFQ).
2. Invite eligible suppliers to submit offers.
3. Compare quotations by price, delivery estimates, and other relevant terms.
4. Select an offer and create a purchase order.
5. Monitor order fulfillment and shipment.
6. Review procurement history and supplier performance.
7. Use AI-assisted analysis to understand the available options.

The objective is not simply to display information, but to implement the business rules and data consistency required to support these operations reliably.

---

## Technology Stack

The following technologies represent the planned stack. Their implementation status will be updated as development progresses.

| Area                   | Technology                        | Status      | Purpose                                              |
| ---------------------- | --------------------------------- | ----------- | ---------------------------------------------------- |
| Programming language   | Java 17                           | Implemented | Backend business logic                               |
| Backend framework      | Spring Boot 4.1.1                 | Implemented | REST APIs and application architecture               |
| AI integration         | Spring AI 2.0.0                   | Implemented | Structured quotation analysis & tool-calling Copilot |
| Frontend               | Flutter                           | In progress | Responsive web & mobile client (`frontend/`)         |
| Database               | MySQL 8                           | Implemented | Persistent business data                             |
| Schema migrations      | Flyway (`V1`–`V10`)               | Implemented | Versioned database schema evolution                  |
| ORM                    | Spring Data JPA / Hibernate       | Implemented | Database access and entity relationships             |
| Security               | Spring Security (Stateless JWT)   | Implemented | Authentication and membership-based authorization    |
| API documentation      | OpenAPI / Swagger (`springdoc`)   | Implemented | API exploration and documentation                    |
| Backend testing        | JUnit 5 / Mockito                 | Implemented | Unit and service-layer testing                       |
| Integration testing    | Spring Boot Test / Testcontainers | Implemented | Testing application, WebMvc, and MySQL integration   |
| Containerization       | Docker / Docker Compose           | Implemented | Reproducible local services and backend packaging    |
| CI/CD                  | GitHub Actions                    | Implemented | Automated testing and Docker build verification      |
| Cloud platform         | AWS                               | Planned     | Application hosting and operational infrastructure   |
| Infrastructure as Code | Terraform                         | Planned     | Reproducible infrastructure provisioning             |
| Observability          | Spring Boot Actuator              | Implemented | Health checks (`/actuator/health`) and info metrics  |
| Version control        | Git / GitHub                      | Implemented | Source control and collaboration                     |

**Implementation principle:** Technologies will be introduced when they solve a real requirement. The project will start with a modular monolith rather than introducing microservices prematurely.

---

## Planned Application Architecture

The initial architecture will separate the user interface, backend business logic, and persistent data.

```text
                    BUYERS / SUPPLIERS
                            |
                            v
                    FLUTTER APPLICATION
                      Web / Mobile
                            |
                         REST API
                            |
                            v
                    SPRING BOOT BACKEND
                            |
             +--------------+--------------+
             |              |              |
             v              v              v
         Security       Business        Spring AI
                        Services           |
             |              |              v
             |              |         LLM / RAG
             |              |
             +--------------+
                            |
                            v
                         MYSQL
                            |
                            v
                 PROCUREMENT DATA
```

The AI integration is intended to operate through controlled application services. It will not have unrestricted access to the database or business operations.

As the project evolves, the architecture and documentation will be updated to reflect the actual implementation.

---

## Core Features and Development Roadmap

### 1. Business Identity and Access Management

**Goal:** Establish secure access for different organizations and users.

Planned functionality:

* User registration and login.
* Organization profiles.
* Organization membership.
* Role-based access control.
* Secure password storage.
* JWT-based authentication.
* Refresh-token lifecycle management.
* Organization-level data isolation.
* Validation and consistent API error responses.

**Engineering concepts:**

Authentication versus authorization, Spring Security, DTO validation, exception handling, access-control testing, and secure API design.

**Status:** Implemented (except refresh-token lifecycle, which remains planned).

Implemented functionality:

* User registration and login (`/api/v1/auth/register`, `/api/v1/auth/login`) with BCrypt password hashing and HS256 JWT authentication.
* Multi-organization onboarding (`/api/v1/organizations/onboard`) and `GET /api/v1/organizations/my`.
* Organization capabilities (`BUYER`, `SUPPLIER`) with capability management and audit history.
* Organization memberships (`/api/v1/memberships/*`) with `OWNER` / `ADMIN` / `MEMBER` roles, invitations, activation/suspension, and per-member capability assignments.
* Organization-level data isolation enforced via `MembershipAuthorizationService`.
* Standardized DTO validation and `GlobalExceptionHandler` (`ApiError`) responses.
* *Planned:* Refresh-token lifecycle management.

### 2. Supplier and Product Management

**Goal:** Create the foundation for supplier discovery and product procurement.

Planned functionality:

* Supplier profiles.
* Product catalogs.
* Product search and filtering.
* Product availability.
* Supplier verification workflow.
* Pagination and sorting.
* Product and supplier status management.

**Engineering concepts:**

Relational database design, entity relationships, indexing, query optimization, pagination, and business-layer validation.

**Status:** Implemented (supplier verification workflow remains planned).

Implemented functionality:

* Supplier profile management (`/api/v1/suppliers`) and buyer-supplier relationship workflows (`/api/v1/relationships`, request/approve/reject).
* Product catalog (`/api/v1/products`) with pagination, sorting, and dynamic filtering (keyword, price range, minimum quantity).
* *Planned:* Supplier verification workflow.

### 3. Request for Quotation (RFQ)

**Goal:** Allow buyers to request offers from suppliers.

Planned functionality:

* Create procurement requests.
* Add multiple products to an RFQ.
* Define required quantities and delivery expectations.
* Manage RFQ deadlines.
* Submit supplier quotations.
* Track quotation status.
* Validate quotation prices and quantities.

**Engineering concepts:**

State transitions, request validation, transaction boundaries, domain modeling, and REST API design.

**Status:** Implemented (single-product RFQs; multi-item RFQs remain planned).

Implemented functionality:

* Create and inspect buyer procurement requests (`/api/v1/procurement-requests`).
* Submit, review, accept, and reject supplier quotations (`/api/v1/quotations`) with automatic transition to `QUOTATIONS_RECEIVED` and active buyer-supplier relationship checks.

### 4. Quotation Comparison

**Goal:** Help buyers evaluate competing supplier offers.

Planned functionality:

* Compare unit prices.
* Compare requested and available quantities.
* Review delivery estimates.
* Review shipping charges and commercial terms.
* Identify missing information.
* Accept an eligible quotation.

**Engineering concepts:**

Business-rule implementation, deterministic calculations, data validation, structured API responses, and automated testing.

**Status:** Implemented.

Implemented functionality:

* Deterministic quotation comparison (`/api/v1/quotations/procurement-request/{id}/compare`) comparing unit prices, estimated totals, requested vs. offered quantities, delivery dates, target-price variance, and highlighting lowest-price and fastest-delivery offers.
* Accept or reject eligible quotations with state-transition validation.

### 5. Purchase Order Management

**Goal:** Convert an accepted quotation into a managed purchasing workflow.

Planned functionality:

* Create purchase orders from accepted quotations.
* Track order status.
* Manage order items.
* Prevent invalid state transitions.
* Record shipment and delivery updates.
* Maintain an audit history.
* Prevent duplicate order creation.

**Engineering concepts:**

Database transactions, idempotency, concurrency control, audit logging, and consistency between related entities.

**Status:** Implemented.

Implemented functionality:

* Idempotent purchase order creation from accepted quotations (`/api/v1/orders/quotation/{quotationId}` with unique constraint on `quotation_id`).
* State-transition enforcement (`CREATED` -> `CONFIRMED` -> `SHIPPED` -> `DELIVERED` / `CANCELLED`).
* Organization-scoped listings (`/api/v1/orders/my`, `/api/v1/payments/my`, `/api/v1/shipments/my`).
* Payment processing (`/api/v1/payments`), partial/full refund lifecycle (`/api/v1/refunds`), and shipment tracking progression (`/api/v1/shipments`).

### 6. Inventory and Replenishment

**Goal:** Improve inventory visibility and reduce avoidable stock shortages.

Planned functionality:

* Track available stock.
* Record inventory movements.
* Configure reorder thresholds.
* Identify low-stock products.
* Generate replenishment suggestions.
* Analyze historical inventory and procurement data.

**Engineering concepts:**

Concurrent updates, transactional data changes, database constraints, scheduled tasks, aggregation queries, and inventory consistency.

**Status:** Implemented (automated replenishment suggestions remain planned).

Implemented functionality:

* Organization-owned inventory (`/api/v1/organization-inventory/*`) tracking `on_hand_quantity`, `reserved_quantity`, and weighted `average_unit_cost`.
* Stock-in, stock-out, and adjustment operations with pessimistic locking and immutable `organization_inventory_transactions` audit trail.
* Automatic supplier stock reservation (`RESERVED`), cancellation release (`RELEASED`), dispatch deduction (`SHIPPED`), and buyer Goods Receipt (`GRN_ACCEPTED`) on order delivery.
* Paginated low-stock alerts, inventory summary, valuation, movement analytics, and scheduled daily inventory snapshots with execution audit tracking (`V9`).
* *Planned:* Automated replenishment suggestions.

### 7. AI-Powered TradeFlow Copilot

**Goal:** Introduce AI capabilities that assist users with procurement decisions.

The AI features will be implemented incrementally using Spring AI.

#### A. AI quotation analyzer

Generate readable summaries of supplier quotations.

Potential capabilities:

* Summarize quotation details.
* Identify missing commercial information.
* Highlight differences between offers.
* Explain trade-offs between price and delivery time.
* Return structured output for the application interface.

#### B. Natural-language procurement assistant

Allow users to ask questions such as:

* Which suppliers can meet my quantity and delivery requirements?
* What are the major differences between these quotations?
* Which commercial terms should I review before accepting an offer?

The assistant will use controlled application tools to retrieve authorized business data.

#### C. Retrieval-Augmented Generation (RAG)

Explore document-based question answering using supplier documents, product specifications, warranty policies, and other authorized procurement information.

Planned learning areas:

* Document ingestion and text extraction.
* Text chunking.
* Embeddings.
* Vector search.
* Metadata filtering.
* Context retrieval.
* Source-grounded responses.
* Retrieval and answer evaluation.

#### D. AI-assisted procurement insights

Explore natural-language explanations of verified inventory and procurement analytics.

**Engineering principles:**

* Business calculations remain in deterministic application logic.
* Model output is treated as untrusted input and validated.
* Retrieval respects organization-level access permissions.
* AI-generated recommendations are distinguishable from verified facts.
* Consequential operations require explicit authorization and appropriate user confirmation.
* Model failures, latency, and usage costs will be considered during implementation.

**Status:** In progress (Quotation Analyzer & Tool-Calling Copilot implemented; RAG remains planned).

Implemented functionality:

* AI Quotation Analyzer (`POST /api/v1/ai/quotations/procurement-request/{id}/analyze`) combining deterministic `QuotationComparisonResponse` facts with structured `QuotationAnalysisAiDraft` insights, hallucinated-ID sanitization, and advisory disclaimers.
* Organization-scoped Procurement Copilot (`POST /api/v1/ai/copilot/ask`) using read-only `@Tool` methods bound to `ToolContext` (`authenticatedEmail`, `organizationId`).
* Graceful `503 SERVICE_UNAVAILABLE` handling when `SPRING_AI_MODEL_CHAT=none` or `AI_API_KEY` is unset.
* *Planned:* Document ingestion & Retrieval-Augmented Generation (RAG).

### 8. Testing and Quality Engineering

**Goal:** Verify business rules, security boundaries, and application behavior.

Planned work:

* Unit tests for business logic.
* Repository and integration tests.
* API validation tests.
* Authentication and authorization tests.
* Database constraint tests.
* Flutter widget and integration tests.
* Tests for duplicate requests and concurrent operations.
* AI evaluation for relevant retrieval and response-quality scenarios.

**Engineering concepts:**

Test isolation, mocking, integration testing, regression prevention, test data management, and reliability.

**Status:** Implemented (Flutter & AI evaluation tests remain planned).

Implemented work:

* 443 automated backend tests across unit tests (`*ServiceTest`), `@WebMvcTest` controller security/validation tests, and MySQL 8 `@Testcontainers` integration tests (Flyway migrations, transactional rollback, concurrency locking, and aggregation queries).
* Flutter unit and widget tests (`flutter test` and `flutter analyze` in `frontend/`).
* *Planned:* Spring AI retrieval/response evaluation and end-to-end UI integration tests.

### 9. Docker and Deployment

**Goal:** Make the application reproducible and deployable.

Planned work:

* Dockerize the backend.
* Configure local services with Docker Compose.
* Externalize environment-specific configuration.
* Manage secrets securely.
* Configure health checks.
* Automate builds and tests.
* Deploy the frontend and backend.
* Introduce Terraform-managed infrastructure.
* Add application logging and monitoring.

Potential AWS services will be selected according to the actual deployment requirements and budget.

**Engineering concepts:**

Containerization, environment configuration, networking, CI/CD, infrastructure as code, observability, and deployment troubleshooting.

**Status:** In progress (local Docker & CI implemented; AWS & Terraform remain planned).

Implemented work:

* Multi-stage backend `Dockerfile` and `docker-compose.yml` (`mysql:8.0.36` + `tradeflow-api`).
* Externalized configuration via `.env.example` and `/actuator/health` container health checks.
* GitHub Actions CI workflow (`.github/workflows/backend-ci.yml`) running `./mvnw clean test -B` and `docker build`.
* *Planned:* AWS deployment, Terraform infrastructure, and production monitoring/alerting.

---

## Engineering Challenges I Intend to Solve

The purpose of this project is to develop the ability to reason about real application behavior, not merely implement screens and endpoints.

| Challenge                          | Intended approach                                                     |
| ---------------------------------- | --------------------------------------------------------------------- |
| Prevent duplicate purchase orders  | Idempotency, database constraints, and transaction design             |
| Prevent inventory overselling      | Transactional updates and appropriate concurrency control             |
| Protect organization data          | Resource-level authorization and tenant-aware queries                 |
| Handle invalid business operations | Explicit validation and state-transition rules                        |
| Improve slow database queries      | Indexing, query analysis, and pagination                              |
| Handle external AI failures        | Timeouts, controlled retries, and clear error responses               |
| Improve AI response quality        | Structured output, validation, evaluation, and retrieval improvements |
| Protect confidential documents     | Authorization-aware document retrieval                                |
| Investigate application failures   | Structured logging, health checks, and metrics                        |
| Deploy consistently                | Docker, automated pipelines, and Terraform                            |

These are intended engineering goals. Their completion will be documented as the relevant features are implemented and tested.

---

## Learning Objectives

Through this project, I intend to strengthen my practical understanding of:

* Java and object-oriented programming.
* Spring Boot application architecture.
* REST API design and documentation.
* Spring Security and access-control design.
* SQL, relational modeling, and transaction management.
* Flutter application architecture and API integration.
* Automated testing and debugging.
* Spring AI, tool calling, embeddings, and RAG.
* Docker and containerized application development.
* AWS deployment and infrastructure management.
* Terraform and CI/CD automation.
* Application monitoring, reliability, and security.

My approach is to learn concepts while applying them to concrete business requirements, documenting the decisions, and testing the results.

---

## Development Methodology

Development will proceed in small, independently testable increments.

For each feature, I aim to:

1. Define the business requirement.
2. Identify the required entities and API contracts.
3. Implement the backend business logic.
4. Integrate the database.
5. Apply authentication and authorization requirements.
6. Connect the Flutter interface.
7. Write relevant automated tests.
8. Document the implementation.
9. Review potential failure cases.
10. Commit the completed work to GitHub.

The priority is to understand the implementation rather than copy code without understanding its behavior.

---

## Project Status

**Overall status: In development**

This repository represents an ongoing engineering and learning project. Features will be marked complete only after the corresponding implementation and relevant verification are finished.

| Milestone                                | Status      |
| ---------------------------------------- | ----------- |
| Project vision and requirements          | Completed   |
| Initial architecture and database design | Completed   |
| Spring Boot foundation                   | Completed   |
| Authentication and authorization         | Completed   |
| Multi-organization memberships           | Completed   |
| Supplier and product management          | Completed   |
| RFQ and quotation comparison workflows   | Completed   |
| Purchase orders, payments, and shipments | Completed   |
| Organization-owned inventory & snapshots | Completed   |
| Backend automated testing (443 tests)    | Completed   |
| Docker and GitHub Actions CI             | Completed   |
| Spring AI integration (Copilot & Analyzer) | In progress |
| Flutter integration                      | In progress |
| AWS deployment and Terraform             | Planned     |
| Production-readiness improvements        | In progress |

Update this table as the repository evolves so visitors can distinguish completed work from future plans.

---

## Current Development Focus

This section will be updated regularly to show what I am working on now.

**Current focus:** Full-stack foundation complete across Spring Boot, MySQL/Flyway, Spring AI Copilot, Docker/CI, and the Flutter client (`frontend/`).

**Completed highlights:**

* Defined versioned MySQL schema with Flyway (`V1`–`V10`) and Hibernate validation.
* Implemented multi-organization onboarding, capability audit, and membership RBAC (`MembershipAuthorizationService`).
* Built end-to-end RFQ -> quotation comparison -> purchase order -> payment/refund -> shipment -> organization inventory & GRN workflows.
* Added Spring AI 2.0.0 Quotation Analyzer & read-only Tool-Calling Copilot (`com.tradeflow.api.ai`).
* Scaffolded responsive Flutter app (`frontend/`) with auth, org onboarding, org switcher, inventory, products, RFQs + AI analysis, orders, and AI Copilot.
* Added 443 backend tests + 5 Flutter unit/widget tests, multi-stage `Dockerfile`, `docker-compose.yml`, and GitHub Actions CI.

**Next milestones:**

* Expand Flutter screens for membership management, supplier/relationship management, payments, refunds, and shipments.
* Add Spring AI RAG over supplier documents and product specs.
* Provision cloud deployment via Terraform on AWS.

> Progress should be reflected through actual commits, working code, API tests, and updated documentation.

---

## Repository Structure

The repository is expected to evolve toward a structure similar to the following:

```text
TradeFlow/
├── .github/
│   └── workflows/
│       └── backend-ci.yml         # Maven test suite & Docker build CI
├── backend/
│   └── tradeflow-api/
│       ├── src/
│       │   ├── main/
│       │   │   ├── java/com/tradeflow/api/
│       │   │   │   ├── config/        # Security, JWT, OpenAPI, Password config
│       │   │   │   ├── inventory/     # Org-owned inventory, snapshots, legacy inventory
│       │   │   │   ├── membership/    # Org memberships & member capabilities
│       │   │   │   ├── order/         # Purchase orders
│       │   │   │   ├── organization/  # Orgs, capabilities & audit
│       │   │   │   ├── payment/       # Payments & refunds
│       │   │   │   ├── procurement/   # Procurement requests (RFQs)
│       │   │   │   ├── product/       # Product catalog & filtering
│       │   │   │   ├── quotation/     # Quotations & comparison
│       │   │   │   ├── relationship/  # Buyer-supplier relationships
│       │   │   │   ├── security/      # MembershipAuthorizationService
│       │   │   │   ├── shipment/      # Shipments & tracking status
│       │   │   │   ├── supplier/      # Supplier profiles
│       │   │   │   └── user/          # Auth & users
│       │   │   └── resources/
│       │   │       ├── application.properties
│       │   │       └── db/migration/  # Flyway V1..V10 SQL migrations
│       │   └── test/                  # Unit, WebMvc, and Testcontainers tests
│       ├── Dockerfile
│       ├── .dockerignore
│       ├── mvnw / mvnw.cmd
│       └── pom.xml
├── frontend/
│   ├── lib/
│   │   ├── config/                # API base URL config
│   │   ├── models/                # Typed DTO models
│   │   ├── screens/               # Login, Onboarding, Dashboard shell
│   │   ├── services/              # ApiClient & TradeFlowApiService
│   │   └── state/                 # SessionController
│   ├── test/                      # Unit & widget tests
│   └── pubspec.yaml
├── .env.example
├── docker-compose.yml
├── .gitignore
└── README.md
```

---

## Running the Project

### Prerequisites

* **Docker & Docker Compose** (recommended for running MySQL + API together, and required for Testcontainers integration tests)
* **Java 17+** (if running or testing the backend directly with the Maven Wrapper)
* **Flutter SDK** (for running or testing the `frontend/` web/mobile client)

### 1. Run with Docker Compose (Recommended)

1. Create a local `.env` file from `.env.example`:

   ```bash
   cp .env.example .env
   ```

2. Update `DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`, and `JWT_SECRET` in `.env` (generate a Base64-encoded 256-bit JWT secret with `openssl rand -base64 32`).

3. Start MySQL 8 and the Spring Boot API:

   ```bash
   docker compose up --build
   ```

4. Verify the running services:
   * **Health check:** `http://localhost:8080/actuator/health`
   * **Swagger UI:** `http://localhost:8080/swagger-ui.html`
   * **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

### 2. Run Locally Without Docker for the API

Ensure a MySQL 8 instance is running on `localhost:3306` with a `tradeflow_db` database, set `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`, and start the backend:

```bash
cd backend/tradeflow-api
./mvnw spring-boot:run   # or .\mvnw.cmd spring-boot:run on Windows
```

Flyway applies migrations `V1`–`V10` automatically on startup.

### 3. Run the Flutter Frontend

With the backend running on `http://localhost:8080`:

```bash
cd frontend
flutter pub get
flutter run -d chrome
```

To point at a different backend URL, pass `--dart-define=API_BASE_URL=http://your-host:8080`.

### 4. Run Automated Tests

Backend unit, `@WebMvcTest`, and MySQL `@Testcontainers` integration tests (requires Docker):

```bash
cd backend/tradeflow-api
./mvnw clean test        # or .\mvnw.cmd clean test on Windows
```

Frontend static analysis and unit/widget tests:

```bash
cd frontend
flutter analyze
flutter test
```

Sensitive configuration values, API keys, database passwords, and cloud credentials must not be committed to the repository.

---

## Design Principles

The following principles will guide implementation:

* **Business logic first:** Solve a defined business problem before adding complexity.
* **Security by design:** Validate requests and enforce authorization at the application boundary.
* **Data consistency:** Use suitable database constraints and transactions.
* **Testability:** Make important business rules independently testable.
* **AI with guardrails:** Treat model output as untrusted and verify consequential operations.
* **Incremental architecture:** Introduce complexity only when the requirements justify it.
* **Reproducibility:** Document development environments and automate repeatable tasks.
* **Transparency:** Document trade-offs, limitations, and implementation status honestly.

---

## About the Developer

I am Ashish Gaikwad, a Computer Engineering graduate focused on strengthening my skills in full-stack software development and AI-enabled application engineering.

My current learning direction includes:

* Java and Spring Boot backend development.
* Flutter frontend development.
* SQL and relational database design.
* Spring AI and practical LLM integration.
* Docker, AWS, and Terraform.
* Software testing, system design, and production engineering practices.

TradeFlow is my effort to connect these skills through one evolving, business-oriented application.

I aim to understand not only how to build a feature, but also why its architecture is appropriate, how it can fail, how it should be tested, and how it can be operated reliably.

### Connect with me

* LinkedIn: https://linkedin.com/in/ashish9561/
* GitHub: https://github.com/Ashish956175

---

## Project Disclaimer

TradeFlow is an independently developed learning and portfolio project.

The roadmap describes intended functionality, not a claim that all listed features are already implemented or deployed. Implementation status, technical decisions, and limitations will be updated as development progresses.

The project is intended to demonstrate practical software engineering, thoughtful AI integration, and continuous learning through implementation.

---

<p align="center">
  <strong>Building TradeFlow one reliable feature at a time.</strong>
</p>
