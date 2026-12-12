# Smart Expense Tracker — AI-Powered Financial Management with RAG

A full-stack personal finance management platform with an AI assistant powered by Google Gemini and a complete Retrieval-Augmented Generation (RAG) pipeline.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3, Spring Security, Spring AI |
| Frontend | React 18, Vite, TypeScript, Tailwind CSS, Recharts |
| Primary DB | MySQL 8 |
| Vector DB | PostgreSQL 15 + PGVector |
| AI / LLM | Google Gemini 1.5 Flash (API Key) |
| Embeddings | text-embedding-004 via Gemini API |
| Auth | JWT + BCrypt |

---

## Project Structure

```
smart-expense-tracker/
├── backend/                  # Spring Boot application
│   └── src/main/java/com/smartexpense/
│       ├── controller/       # REST endpoints
│       ├── service/          # Business logic
│       ├── repository/       # JPA repositories
│       ├── entity/           # JPA entities
│       ├── dto/              # Request / Response DTOs
│       ├── config/           # Security, AI, VectorStore config
│       ├── security/         # JWT filter, UserDetailsService
│       ├── exception/        # Global exception handler
│       ├── rag/              # RAG pipeline (ingestion + retrieval)
│       ├── agent/            # AI Agent (Spring AI tools, prompt, confirmation)
│       └── analytics/        # Dashboard calculations
├── frontend/                 # React + Vite application
│   └── src/
│       ├── pages/            # All page components
│       ├── components/       # Reusable UI components
│       ├── services/         # Axios API calls
│       ├── store/            # Auth + Theme context
│       └── types/            # TypeScript interfaces
├── .env.example              # Environment variable template
└── .gitignore
```

---

## Prerequisites

- Java 21
- Node.js 18+
- MySQL 8
- PostgreSQL 15 with PGVector extension
- Google Gemini API key — https://aistudio.google.com/app/apikey

---

## Database Setup

### MySQL
```sql
CREATE DATABASE smart_expense_db;
```

### PostgreSQL + PGVector
```sql
CREATE DATABASE smart_expense_vectors;
\c smart_expense_vectors
CREATE EXTENSION IF NOT EXISTS vector;
```

---

## Backend Setup

1. Copy environment file:
```bash
cp .env.example .env
```

2. Fill in your `.env`:
```
MYSQL_USERNAME=root
MYSQL_PASSWORD=your_password
PGVECTOR_USERNAME=postgres
PGVECTOR_PASSWORD=your_password
GEMINI_API_KEY=your-gemini-api-key
JWT_SECRET=your-256-bit-secret
```

3. Run the backend:
```bash
cd backend
mvn spring-boot:run
```

Backend starts on `http://localhost:8080`

---

## Frontend Setup

```bash
cd frontend
npm install
npm run dev
```

Frontend starts on `http://localhost:5173`

---

## API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/auth/register | Register user |
| POST | /api/auth/login | Login |
| GET | /api/income | Get all income |
| POST | /api/income | Add income |
| PUT | /api/income/{id} | Update income |
| DELETE | /api/income/{id} | Delete income |
| GET | /api/expenses | Get all expenses |
| POST | /api/expenses | Add expense |
| PUT | /api/expenses/{id} | Update expense |
| DELETE | /api/expenses/{id} | Delete expense |
| GET | /api/budgets | Get budgets |
| POST | /api/budgets | Create budget |
| GET | /api/dashboard/summary | Dashboard summary |
| GET | /api/dashboard/trends | Monthly trends |
| GET | /api/dashboard/categories | Category breakdown |
| POST | /api/documents/upload | Upload document |
| GET | /api/documents | List documents |
| DELETE | /api/documents/{id} | Delete document |
| POST | /api/ai/chat | AI RAG chat |
| GET | /api/ai/history | Chat history |
| POST | /api/agent/chat | AI Personal Finance Agent chat (tool calling + RAG) |
| POST | /api/agent/confirm | Confirm or cancel staged agent write action |
| GET | /api/agent/history | Agent conversation history |
| GET | /api/reports/export/csv | Export CSV |
| GET | /api/reports/export/pdf | Export PDF |

---

## RAG Pipeline

```
Document Upload
    ↓ Text Extraction (PDF / DOCX / TXT / CSV)
    ↓ Text Chunking (512 tokens, 64 overlap)
    ↓ Embedding Generation (text-embedding-004)
    ↓ Vector Storage (PGVector) with userId metadata

User Question
    ↓ Question Embedding
    ↓ Similarity Search (cosine, threshold 0.7, top 5)
    ↓ User-scoped retrieval (filtered by userId)
    ↓ Financial context from MySQL (live DB queries)
    ↓ Combined prompt → Gemini 1.5 Flash
    ↓ Grounded answer with source citations
```

If no relevant context is found, the assistant responds: **"Information not found."**

---

## Features

- JWT-secured REST API
- Income & expense management with categories
- Monthly budget tracking with utilization alerts
- Interactive dashboard with Recharts visualizations
- Document upload (PDF, DOCX, TXT, CSV) with RAG ingestion
- AI financial assistant grounded in your actual data
- CSV and PDF report export
- Light / Dark mode
- Full cross-user data isolation

---

## Running Tests

```bash
cd backend
mvn test
```

---

## Security Notes

- Never commit `.env` — it is in `.gitignore`
- Rotate your Gemini API key if ever exposed
- All endpoints except `/api/auth/**` require a valid JWT
- Every query is scoped to the authenticated user's ID
