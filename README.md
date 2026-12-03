# Intelligent Agentic Wealth Management Platform (`qa-inference-service` & `qa-inference-frontend`)

Full-stack Spring Boot 3.5 + Spring AI + MongoDB + React 19 platform extending the **Intent Engine for Wealth Management** with deterministic business services, controlled multi-step agentic tool calling, document RAG with citations, user-isolated conversational memory, AI financial insights, and downloadable PDF reports.

---

## Architecture Overview

```text
React 19 UI (qa-inference-frontend :5173)
 ├── AI Chat (POST /api/v1/chat)
 ├── Wealth Agent & Sessions (/api/v1/agent/query, /api/v1/conversations)
 ├── Financial Dashboard & AI Insights (/api/v1/insights/analyze, /api/v1/portfolio/*)
 ├── Docs & PDF Reports (/api/v1/documents/*, /api/v1/rag/ask, /api/v1/reports/*)
 └── NL Pipeline & 10 Variations (/api/v1/portfolio/pipeline, /variations)
         │  (Vite Proxy -> http://localhost:8080, X-User-Id / X-User-Role)
         ▼
Spring Boot Backend (:8080)
 ├── RateLimitFilter (per-caller sliding window -> HTTP 429)
 ├── PromptSanitizer (injection detection + JSON extraction)
 ├── Intent Engine: TextNormalization -> IntentClassification -> Entity/Filter Extraction
 │     -> ConfidenceEngine -> RuleEngine -> ExecutionPlanner -> PermissionValidator
 ├── AgentOrchestrationService + WealthToolRegistry (whitelisted tool calls)
 ├── Deterministic Services: PortfolioService, MutualFundService, TransactionService,
 │     FinancialInsightsService, ReportGenerationService (Apache PDFBox)
 ├── RAG Services: DocumentIngestionService (PDF/TXT/MD), EmbeddingService, RagService
 ├── ConversationalMemoryService (user-isolated follow-up resolution)
 ├── LlmService / AIChatServiceImpl (Groq via Spring AI ChatClient, timeout + 429 backoff)
 └── MongoDB (wealth_management): users, holdings, mutual_funds, transactions,
       portfolio_snapshots, conversations, knowledge_documents, knowledge_chunks,
       reports, audit_logs
```

---

## Implemented Modules & API Endpoints

| Domain | Endpoints | Key Classes |
|---|---|---|
| **Chat Inference** | `POST /api/v1/chat` | `ChatController`, `AIChatServiceImpl` |
| **Intent Engine** | `POST /api/v1/portfolio/pipeline`, `POST /api/v1/portfolio/execute`, `GET /api/v1/portfolio/variations`, `GET /api/v1/portfolio/mutual-funds`, `GET /api/v1/portfolio/transactions` | `PortfolioPipelineController`, `TextNormalizationService`, `IntentClassificationService`, `EntityExtractionService`, `FilterExtractionService`, `ConfidenceEngine`, `RuleEngine`, `ExecutionPlanner`, `PermissionValidator`, `PortfolioService`, `MutualFundService`, `TransactionService` |
| **Agentic Planner** | `POST /api/v1/agent/query`, `GET /api/v1/agent/tools` | `AgentController`, `AgentOrchestrationService`, `WealthToolRegistry` |
| **RAG Knowledge** | `POST /api/v1/documents/upload`, `POST /api/v1/documents`, `GET /api/v1/documents`, `POST /api/v1/rag/ask` | `RagController`, `DocumentIngestionService`, `EmbeddingService`, `RagService` |
| **Memory** | `GET /api/v1/conversations`, `GET /api/v1/conversations/{sessionId}`, `DELETE /api/v1/conversations/{sessionId}` | `ConversationController`, `ConversationalMemoryService` |
| **Insights & PDF** | `POST /api/v1/insights/analyze`, `GET /api/v1/insights`, `POST /api/v1/reports/generate`, `GET /api/v1/reports`, `GET /api/v1/reports/{reportId}/pdf` | `InsightsController`, `FinancialInsightsService`, `ReportController`, `ReportGenerationService` |
| **Security & Docs** | `GET /api/v1/security/context`, `GET /api/v1/security/audit-logs`, `/swagger-ui.html`, `/actuator/health` | `SecurityController`, `RateLimitFilter`, `GlobalExceptionHandler` |

---

## Environment Variables

Configure via `.env` (never commit real API keys or DB credentials):

| Variable | Default | Purpose |
|---|---|---|
| `GROQ_API_KEY` | *(required for live LLM)* | API key for Groq OpenAI-compatible inference |
| `GROQ_MODEL_NAME` | `qwen/qwen3.8-27b` | Hosted LLM model ID |
| `GROQ_TEMPERATURE` | `0.3` | Sampling temperature |
| `GROQ_MAX_TOKENS` | `2048` | Max completion tokens |
| `AI_TIMEOUT_SECONDS` | `30` | Hard timeout around LLM calls |
| `AI_MAX_RATE_LIMIT_RETRIES` | `2` | Exponential backoff retries on `429` |
| `AI_ENABLE_LLM_FALLBACK` | `true` | LLM disambiguation on low-confidence queries |
| `MEMORY_MAX_TURNS` | `10` | Max conversation turns retained per session |
| `API_RATE_LIMIT_PER_MINUTE` | `60` | Per-caller request quota for `/api/v1/**` |
| `MONGODB_URI` | `mongodb://localhost:27017/wealth_management` | MongoDB / Atlas connection string |
| `MONGODB_DATABASE` | `wealth_management` | Target MongoDB database name |
| `SERVER_PORT` | `8080` | Backend HTTP port |

---

## MongoDB Collections (`wealth_management`)

- `users` — user profiles, RBAC roles (`ROLE_USER`, `ROLE_ADVISOR`, `ROLE_ADMIN`), accessible owners.
- `holdings` — equity, fixed income, ETF, and cash positions.
- `mutual_funds` — fund codes, categories, NAV, expense ratios, 1Y/3Y returns, invested/current values.
- `transactions` — chronological `BUY`/`SELL`/`SIP` records.
- `portfolio_snapshots` — yearly portfolio valuation snapshots for YoY comparison.
- `conversations` — user-isolated session histories and resolved turn metadata.
- `knowledge_documents` & `knowledge_chunks` — uploaded/seeded financial documents, access roles, and 256-dim vector embeddings.
- `reports` — generated report metadata and metrics snapshots.
- `audit_logs` — permission validation decisions and wealth query traces.

*(Non-destructive seeding runs on startup via `WealthDataSeeder` when collections are empty, and services fall back gracefully if MongoDB is unreachable.)*

---

## Setup & Execution

### 1. Run Backend
```zsh
cd /Users/yadnesh/Desktop/Gen-AI
set -a && source .env && set +a
mvn spring-boot:run
```
Swagger UI: http://localhost:8080/swagger-ui.html

### 2. Run Frontend
```zsh
cd /Users/yadnesh/Desktop/Gen-AI/qa-inference-frontend
npm install
npm run dev
```
App URL: http://localhost:5173

### 3. Run Automated Tests
```zsh
# Backend (JUnit 5 + Mockito + MockMvc)
cd /Users/yadnesh/Desktop/Gen-AI && mvn test

# Frontend (oxlint + Vitest + TypeScript/Vite build)
cd /Users/yadnesh/Desktop/Gen-AI/qa-inference-frontend && npm run lint && npm test -- --run && npm run build
```
