CREATE TABLE IF NOT EXISTS app_users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    first_name VARCHAR(80) NOT NULL,
    last_name VARCHAR(80) NOT NULL,
    department VARCHAR(100),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id BIGINT NOT NULL,
    role_name VARCHAR(32) NOT NULL,
    PRIMARY KEY (user_id, role_name),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS reimbursements (
    id BIGSERIAL PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    purpose TEXT NOT NULL,
    trip_start_date DATE NOT NULL,
    trip_end_date DATE NOT NULL,
    currency CHAR(3) NOT NULL,
    total_amount NUMERIC(12, 2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    submitted_at TIMESTAMPTZ,
    manager_id BIGINT,
    finance_admin_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_reimbursements_employee FOREIGN KEY (employee_id) REFERENCES app_users(id),
    CONSTRAINT fk_reimbursements_manager FOREIGN KEY (manager_id) REFERENCES app_users(id),
    CONSTRAINT fk_reimbursements_finance_admin FOREIGN KEY (finance_admin_id) REFERENCES app_users(id),
    CONSTRAINT chk_reimbursements_status CHECK (
        status IN (
            'DRAFT',
            'SUBMITTED',
            'MANAGER_APPROVED',
            'MANAGER_REJECTED',
            'FINANCE_VALIDATED',
            'FINANCE_REJECTED',
            'PAID'
        )
    )
);

CREATE TABLE IF NOT EXISTS receipts (
    id BIGSERIAL PRIMARY KEY,
    reimbursement_id BIGINT NOT NULL,
    original_filename VARCHAR(260) NOT NULL,
    storage_path VARCHAR(400) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    sha256_hash CHAR(64) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    vendor VARCHAR(160),
    receipt_date DATE,
    total_amount NUMERIC(12, 2),
    currency CHAR(3),
    expense_category VARCHAR(80),
    extracted_text TEXT,
    uploaded_by BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_receipts_reimbursement FOREIGN KEY (reimbursement_id) REFERENCES reimbursements(id) ON DELETE CASCADE,
    CONSTRAINT fk_receipts_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES app_users(id),
    CONSTRAINT uq_receipts_sha256 UNIQUE (sha256_hash)
);

CREATE TABLE IF NOT EXISTS approval_actions (
    id BIGSERIAL PRIMARY KEY,
    reimbursement_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    approval_level VARCHAR(16) NOT NULL,
    decision_type VARCHAR(16) NOT NULL,
    comments TEXT,
    decided_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_approval_actions_reimbursement FOREIGN KEY (reimbursement_id) REFERENCES reimbursements(id) ON DELETE CASCADE,
    CONSTRAINT fk_approval_actions_reviewer FOREIGN KEY (reviewer_id) REFERENCES app_users(id),
    CONSTRAINT chk_approval_actions_level CHECK (approval_level IN ('MANAGER', 'FINANCE')),
    CONSTRAINT chk_approval_actions_decision CHECK (decision_type IN ('APPROVED', 'REJECTED'))
);

CREATE TABLE IF NOT EXISTS policy_documents (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(180) NOT NULL,
    version VARCHAR(40) NOT NULL,
    document_text TEXT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_policy_documents_created_by FOREIGN KEY (created_by) REFERENCES app_users(id)
);

CREATE TABLE IF NOT EXISTS embedding_records (
    id BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(32) NOT NULL,
    entity_id BIGINT NOT NULL,
    content_text TEXT NOT NULL,
    model_name VARCHAR(80) NOT NULL,
    embedding VECTOR(768) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_embedding_records_entity_type CHECK (entity_type IN ('RECEIPT', 'REIMBURSEMENT', 'POLICY_DOCUMENT'))
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_id BIGINT,
    action VARCHAR(100) NOT NULL,
    target_type VARCHAR(60) NOT NULL,
    target_id BIGINT,
    details TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_id) REFERENCES app_users(id)
);

CREATE INDEX IF NOT EXISTS idx_reimbursements_employee_id ON reimbursements (employee_id);
CREATE INDEX IF NOT EXISTS idx_reimbursements_status ON reimbursements (status);
CREATE INDEX IF NOT EXISTS idx_reimbursements_manager_status ON reimbursements (manager_id, status);
CREATE INDEX IF NOT EXISTS idx_reimbursements_finance_status ON reimbursements (finance_admin_id, status);
CREATE INDEX IF NOT EXISTS idx_receipts_reimbursement_id ON receipts (reimbursement_id);
CREATE INDEX IF NOT EXISTS idx_approval_actions_reimbursement_id ON approval_actions (reimbursement_id);
CREATE INDEX IF NOT EXISTS idx_policy_documents_active ON policy_documents (active);
CREATE INDEX IF NOT EXISTS idx_embedding_records_entity ON embedding_records (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_target ON audit_logs (target_type, target_id);

CREATE INDEX IF NOT EXISTS idx_embedding_records_embedding_cosine
ON embedding_records USING ivfflat (embedding vector_cosine_ops)
WITH (lists = 100);
