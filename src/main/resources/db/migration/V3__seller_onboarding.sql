-- V3 seller onboarding and approval schema

CREATE TABLE seller_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    store_name VARCHAR(150) NOT NULL,
    store_slug VARCHAR(160) NOT NULL UNIQUE,
    business_name VARCHAR(200) NOT NULL,
    gst_number VARCHAR(30) NULL,
    pan_number VARCHAR(20) NULL,
    description TEXT NULL,
    support_email VARCHAR(255) NULL,
    support_phone VARCHAR(20) NULL,
    status VARCHAR(30) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    rejection_reason VARCHAR(500) NULL,
    approved_at TIMESTAMPTZ NULL,
    suspended_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_seller_profiles_status ON seller_profiles (status);

CREATE TABLE seller_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_profile_id UUID NOT NULL REFERENCES seller_profiles(id) ON DELETE CASCADE,
    document_type VARCHAR(50) NOT NULL,
    document_number VARCHAR(100) NULL,
    file_url VARCHAR(500) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_seller_documents_profile_id ON seller_documents (seller_profile_id);

CREATE TABLE seller_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_profile_id UUID NOT NULL REFERENCES seller_profiles(id) ON DELETE CASCADE,
    from_status VARCHAR(30) NULL CHECK (from_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    to_status VARCHAR(30) NOT NULL CHECK (to_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    reason VARCHAR(500) NULL,
    changed_by UUID NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_seller_status_history_profile_id ON seller_status_history (seller_profile_id);
