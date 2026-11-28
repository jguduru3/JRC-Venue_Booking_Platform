-- Platform tables. `tenants` is the registry of venues (not tenant-scoped, no RLS).
CREATE TABLE tenants (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    slug            varchar(60)  NOT NULL UNIQUE,
    name            varchar(200) NOT NULL,
    legal_name      varchar(200),
    gstin           varchar(15),
    state_code      varchar(2)   NOT NULL DEFAULT '36',
    plan            varchar(20)  NOT NULL DEFAULT 'TRIAL',
    status          varchar(20)  NOT NULL DEFAULT 'ACTIVE',
    trial_ends_at   timestamptz,
    owner_email     varchar(200) NOT NULL,
    phone           varchar(20),
    address         text,
    webhook_secret  varchar(100) NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    updated_at      timestamptz  NOT NULL DEFAULT now(),
    version         bigint       NOT NULL DEFAULT 0
);

-- Per-tenant gap-free counters (invoice numbers, valet tokens, booking references).
CREATE TABLE tenant_counters (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    name        varchar(60) NOT NULL,
    value       bigint NOT NULL DEFAULT 0,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, name)
);

CREATE TABLE app_users (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants(id),
    external_uid  varchar(128),
    email         varchar(200) NOT NULL,
    name          varchar(200) NOT NULL,
    phone         varchar(20),
    role          varchar(30)  NOT NULL,
    active        boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    version       bigint       NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, email)
);

CREATE TABLE audit_events (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants(id),
    actor        varchar(200) NOT NULL,
    action       varchar(80)  NOT NULL,
    entity_type  varchar(60),
    entity_id    varchar(60),
    details      text,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    version      bigint       NOT NULL DEFAULT 0
);
CREATE INDEX idx_audit_tenant_time ON audit_events (tenant_id, created_at DESC);
