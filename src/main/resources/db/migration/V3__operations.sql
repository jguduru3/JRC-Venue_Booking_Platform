CREATE TABLE vendors (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    category    varchar(40)  NOT NULL,
    name        varchar(200) NOT NULL,
    phone       varchar(20),
    rating      numeric(2,1),
    in_house    boolean NOT NULL DEFAULT false,
    listed      boolean NOT NULL DEFAULT true,
    active      boolean NOT NULL DEFAULT true,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);

CREATE TABLE vendor_tasks (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    booking_id  uuid NOT NULL REFERENCES bookings(id),
    vendor_id   uuid REFERENCES vendors(id),
    task        text NOT NULL,
    due_date    date NOT NULL,
    status      varchar(20) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_vtask_booking ON vendor_tasks (booking_id);

CREATE TABLE issues (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants(id),
    area         varchar(60) NOT NULL,
    description  text NOT NULL,
    location     varchar(200),
    priority     varchar(10) NOT NULL,
    status       varchar(20) NOT NULL,
    assignee     varchar(200),
    photo_key    varchar(300),
    source       varchar(20) NOT NULL,
    reported_by  varchar(200) NOT NULL,
    booking_id   uuid REFERENCES bookings(id),
    resolved_at  timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint NOT NULL DEFAULT 0
);
CREATE INDEX idx_issues_tenant_status ON issues (tenant_id, status);

CREATE TABLE expos (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    uuid NOT NULL REFERENCES tenants(id),
    name         varchar(200) NOT NULL,
    hall_id      uuid NOT NULL REFERENCES halls(id),
    start_date   date NOT NULL,
    days         integer NOT NULL,
    venue_run    boolean NOT NULL DEFAULT true,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    version      bigint NOT NULL DEFAULT 0
);

CREATE TABLE stalls (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants(id),
    expo_id          uuid NOT NULL REFERENCES expos(id),
    code             varchar(10) NOT NULL,
    size_sqft        integer NOT NULL,
    price            numeric(14,2) NOT NULL,
    status           varchar(20) NOT NULL,
    exhibitor_name   varchar(200),
    exhibitor_phone  varchar(20),
    exhibitor_gstin  varchar(15),
    power_kw         numeric(6,2),
    furniture        text,
    held_until       date,
    invoice_id       uuid REFERENCES invoices(id),
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    version          bigint NOT NULL DEFAULT 0,
    UNIQUE (expo_id, code)
);

CREATE TABLE delegates (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id),
    booking_id     uuid NOT NULL REFERENCES bookings(id),
    name           varchar(200) NOT NULL,
    email          varchar(200),
    phone          varchar(20),
    company        varchar(200),
    delegate_type  varchar(30) NOT NULL,
    pass_code      varchar(20) NOT NULL,
    checked_in_at  timestamptz,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, pass_code)
);
CREATE INDEX idx_delegates_booking ON delegates (booking_id);

CREATE TABLE dishes (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id      uuid NOT NULL REFERENCES tenants(id),
    course         varchar(30) NOT NULL,
    name           varchar(200) NOT NULL,
    veg            boolean NOT NULL DEFAULT true,
    extra_price    numeric(10,2) NOT NULL DEFAULT 0,
    portion_grams  integer NOT NULL DEFAULT 100,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    version        bigint NOT NULL DEFAULT 0
);

CREATE TABLE menus (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id              uuid NOT NULL REFERENCES tenants(id),
    booking_id             uuid NOT NULL REFERENCES bookings(id),
    headcount              integer NOT NULL,
    jain_count             integer NOT NULL DEFAULT 0,
    no_onion_garlic_count  integer NOT NULL DEFAULT 0,
    diabetic_count         integer NOT NULL DEFAULT 0,
    price_per_plate        numeric(10,2) NOT NULL,
    status                 varchar(20) NOT NULL,
    tasting_on             date,
    headcount_deadline     date,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now(),
    version                bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, booking_id)
);

CREATE TABLE menu_items (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid NOT NULL REFERENCES tenants(id),
    menu_id     uuid NOT NULL REFERENCES menus(id),
    dish_id     uuid NOT NULL REFERENCES dishes(id),
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    version     bigint NOT NULL DEFAULT 0,
    UNIQUE (menu_id, dish_id)
);

CREATE TABLE valet_tickets (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        uuid NOT NULL REFERENCES tenants(id),
    token            varchar(20) NOT NULL,
    car_description  varchar(200) NOT NULL,
    plate            varchar(20) NOT NULL,
    zone             varchar(20),
    status           varchar(20) NOT NULL,
    driver_name      varchar(100),
    gate             varchar(60),
    booking_id       uuid REFERENCES bookings(id),
    checked_in_at    timestamptz NOT NULL,
    requested_at     timestamptz,
    delivered_at     timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    version          bigint NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, token)
);
CREATE INDEX idx_valet_tenant_status ON valet_tickets (tenant_id, status);
