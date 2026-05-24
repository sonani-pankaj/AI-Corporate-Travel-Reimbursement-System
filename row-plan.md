

Ask me questions brfore you finileze and implements phase by phase 
You are an expert enterprise software architect. Make AI driven development to make change ro add feature. manage .github folder for memory so at esay to save token and project specification. 
Generate a complete, production‑ready **Corporate Travel Reimbursement System** using the following stack:

### **Tech Stack Requirements**
- **Java 25**
- **Spring Boot 3.x**
- **Gradle (Kotlin DSL)**
- **Spring AI**
- **Ollama (local LLM inference)**
- **PostgreSQL with pgvector extension**
- **Spring Data JPA**
- **Spring Security (JWT-based)**
- **Spring MVC + Thymeleaf UI**
- **Docker + Docker Compose**
- **REST API + Service Layer + Repository Layer**
- **Flyway for DB migrations**
- **Testcontainers for integration tests**

---

# **System Description**
Build a full corporate travel reimbursement system with:

### **1. User Roles**
- **Employee**
- **Manager**
- **Finance Admin**
- **System Admin**

### **2. Core Features**
#### **Employee**
- Submit travel reimbursement requests  
- Upload receipts (PDF/JPG/PNG)  or take photo from mobile
- View request status  
- Edit drafts  

#### **Manager**
- Review employee submissions  
- Approve / Reject with comments  
- AI‑generated summary of receipts and travel details  

#### **Finance Admin**
- Validate approved requests  
- AI‑powered fraud detection  
- AI‑generated expense categorization  
- Export reports  

---

# **AI Requirements (Spring AI + Ollama + pgvector)**
### **AI Microservices**
Create an internal AI service with:

### **1. Document Understanding**
- Extract entities from receipts (amount, vendor, date, category)
- Summarize travel purpose
- Validate policy compliance

### **2. Fraud Detection**
- Compare receipts to historical embeddings stored in pgvector
- Flag anomalies using similarity search

### **3. Natural Language Summaries**
- Generate manager‑friendly summaries:
  - “This reimbursement includes 3 receipts totaling $842.50. No policy violations detected.”

### **4. Prompt Templates**
Include:
- `receipt_extraction_prompt.txt`
- `summary_prompt.txt`
- `fraud_detection_prompt.txt`

### **5. Vector DB Integration**
- Store embeddings for:
  - Receipts
  - Past reimbursements
  - Company travel policy documents

Use:
- `pgvector`  
- `Spring Data JDBC` or `JPA` with custom vector column mapping  

---

# **Architecture Requirements**
Generate a clean, modular structure:

```
/src/main/java/net/aigrama/travel/reimburse
    /config
    /controllers
    /services
    /repositories
    /entities
    /dto
    /ai
        /prompts
        /services
    /security
    /utils
/resources
    /templates (Thymeleaf)
    /static
    /db/migration (Flyway)
    /ai/prompts
```

---

# **UI Requirements (Thymeleaf)**
Create pages for:
- Login / Register
- Employee Dashboard
- Submit Reimbursement
- Upload Receipts
- Manager Review Screen
- Finance Admin Dashboard
- AI Summary Panel

Use TailwindCSS or Bootstrap.

---

# **Docker Requirements**
Generate:
- `Dockerfile` for Spring Boot app  
- `docker-compose.yml` with:
  - PostgreSQL + pgvector  
  - Ollama (with model pulled, e.g., `llama3` or `qwen2.5`)  
  - App container  

---

# **Deliverables**
Generate the following:

### **1. Full project scaffold**
- Gradle build file  
- Spring Boot application  
- Entities, DTOs, Controllers, Services, Repositories  
- AI service integration  
- Vector DB integration  
- Security config  
- Thymeleaf templates  

### **2. Example API endpoints**
- `POST /api/reimbursements`
- `GET /api/reimbursements/{id}`
- `POST /api/reimbursements/{id}/approve`
- `POST /api/ai/extract`
- `POST /api/ai/summarize`
- `POST /api/ai/fraud-check`

### **3. Sample prompts**
Provide realistic prompt templates for:
- Receipt extraction  
- Travel summary  
- Fraud detection  

### **4. Sample embeddings code**
Show how to:
- Generate embeddings via Spring AI  
- Store them in pgvector  
- Query similarity  

### **5. README.md**
Include:
- Architecture diagram (ASCII)  
- Setup instructions  
- How to run Ollama  
- How to run Docker Compose  
- How to test AI endpoints  

