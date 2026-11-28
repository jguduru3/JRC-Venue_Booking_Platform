CREATE TABLE halls (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id),
    name           varchar(120) NOT NULL,
    capacity       integer NOT NULL,
    base_rent      numeric(14,2) NOT NULL,
    section_codes  varchar(60),
    sort_order     integer NOT NULL DEFAULT 0,
    active         boolean NOT NULL DEFAULT true,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_halls_tenant ON halls (tenant_id);

CREATE TABLE date_blocks (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    hall_id     uuid NOT NULL REFERENCES halls(id),
    block_date  date NOT NULL,
    slot        varchar(20) NOT NULL,
    reason      text,
    created_by  varchar(200) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_blocks_tenant_date ON date_blocks (tenant_id, block_date);

CREATE TABLE enquiries (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id),
    customer_name  varchar(200) NOT NULL,
    phone          varchar(20)  NOT NULL,
    email          varchar(200),
    event_type     varchar(40)  NOT NULL,
    event_date     date,
    guests         integer,
    source         varchar(30)  NOT NULL,
    stage          varchar(20)  NOT NULL,
    owner          varchar(200),
    follow_up_on   date,
    hall_id        uuid REFERENCES halls(id),
    corporate      boolean NOT NULL DEFAULT false,
    company_name   varchar(200),
    gstin          varchar(15),
    notes          text,
    lost_reason    text,
    booking_id     uuid,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_enq_tenant_stage ON enquiries (tenant_id, stage);
CREATE INDEX idx_enq_tenant_followup ON enquiries (tenant_id, follow_up_on);

CREATE TABLE enquiry_logs (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    enquiry_id  uuid NOT NULL REFERENCES enquiries(id),
    note        text NOT NULL,
    by_user     varchar(200) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_enqlog_enquiry ON enquiry_logs (enquiry_id);

CREATE TABLE bookings (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id           uuid NOT NULL REFERENCES tenants(id),
    reference           varchar(30)  NOT NULL,
    enquiry_id          uuid REFERENCES enquiries(id),
    customer_name       varchar(200) NOT NULL,
    customer_phone      varchar(20)  NOT NULL,
    customer_email      varchar(200),
    event_type          varchar(40)  NOT NULL,
    hall_id             uuid NOT NULL REFERENCES halls(id),
    section_code        varchar(10),
    slot                varchar(20)  NOT NULL,
    start_date          date NOT NULL,
    days                integer NOT NULL DEFAULT 1,
    setup_days          integer NOT NULL DEFAULT 0,
    teardown_days       integer NOT NULL DEFAULT 0,
    guests              integer NOT NULL,
    package_type        varchar(20)  NOT NULL,
    line_items          jsonb NOT NULL DEFAULT '[]'::jsonb,
    hall_rent           numeric(14,2) NOT NULL,
    services_amount     numeric(14,2) NOT NULL,
    discount            numeric(14,2) NOT NULL,
    taxable_amount      numeric(14,2) NOT NULL,
    gst_amount          numeric(14,2) NOT NULL,
    total               numeric(14,2) NOT NULL,
    status              varchar(20)  NOT NULL,
    corporate           boolean NOT NULL DEFAULT false,
    company_name        varchar(200),
    gstin               varchar(15),
    cancelled_at        timestamptz,
    cancellation_reason text,
    refund_amount       numeric(14,2),
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    version             bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, reference)
);
CREATE INDEX idx_bookings_tenant_date ON bookings (tenant_id, start_date);

CREATE TABLE instalments (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    booking_id  uuid NOT NULL REFERENCES bookings(id),
    seq         integer NOT NULL,
    label       varchar(60) NOT NULL,
    due_date    date NOT NULL,
    amount      numeric(14,2) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_inst_booking ON instalments (booking_id);

CREATE TABLE payments (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants(id),
    booking_id   uuid REFERENCES bookings(id),
    stall_id     uuid,
    amount       numeric(14,2) NOT NULL,
    mode         varchar(20) NOT NULL,
    reference    varchar(100),
    paid_on      date NOT NULL,
    received_by  varchar(200) NOT NULL,
    receipt_no   varchar(40) NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_pay_tenant_date ON payments (tenant_id, paid_on);
CREATE INDEX idx_pay_booking ON payments (booking_id);

CREATE TABLE invoices (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         uuid NOT NULL REFERENCES tenants(id),
    number            varchar(40) NOT NULL,
    booking_id        uuid REFERENCES bookings(id),
    stall_id          uuid,
    buyer_name        varchar(200) NOT NULL,
    buyer_gstin       varchar(15),
    buyer_state_code  varchar(2) NOT NULL,
    line_items        jsonb NOT NULL DEFAULT '[]'::jsonb,
    taxable           numeric(14,2) NOT NULL,
    cgst              numeric(14,2) NOT NULL,
    sgst              numeric(14,2) NOT NULL,
    igst              numeric(14,2) NOT NULL,
    total             numeric(14,2) NOT NULL,
    issued_on         date NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    version           bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, number)
);

CREATE TABLE quotations (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants(id),
    number       varchar(40) NOT NULL,
    enquiry_id   uuid NOT NULL REFERENCES enquiries(id),
    line_items   jsonb NOT NULL DEFAULT '[]'::jsonb,
    taxable      numeric(14,2) NOT NULL,
    gst          numeric(14,2) NOT NULL,
    total        numeric(14,2) NOT NULL,
    valid_until  date NOT NULL,
    status       varchar(20) NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, number)
);

CREATE TABLE security_deposits (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants(id),
    booking_id       uuid NOT NULL REFERENCES bookings(id),
    amount           numeric(14,2) NOT NULL,
    status           varchar(20) NOT NULL,
    deductions       numeric(14,2) NOT NULL DEFAULT 0,
    refunded_amount  numeric(14,2),
    notes            text,
    settled_on       date,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    version          bigint NOT NULL DEFAULT 0
);

CREATE TABLE utility_readings (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id     uuid NOT NULL REFERENCES tenants(id),
    booking_id    uuid NOT NULL REFERENCES bookings(id),
    opening_kwh   numeric(12,2) NOT NULL,
    closing_kwh   numeric(12,2) NOT NULL,
    rate_per_kwh  numeric(8,2)  NOT NULL,
    amount        numeric(14,2) NOT NULL,
    recorded_on   date NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    version       bigint NOT NULL DEFAULT 0
);
