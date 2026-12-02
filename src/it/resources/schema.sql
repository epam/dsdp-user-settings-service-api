CREATE extension IF NOT EXISTS "uuid-ossp";

CREATE TYPE channel_enum AS ENUM ('EMAIL', 'DIIA');

CREATE TABLE settings
(
    id uuid NOT NULL default uuid_generate_v4(),
    keycloak_id uuid NOT NULL,
    CONSTRAINT settings__settings_id__pk PRIMARY KEY (id),
    CONSTRAINT settings__keycloak_id__uk UNIQUE (keycloak_id)
);

CREATE TABLE notification_channel
(
    id uuid NOT NULL default uuid_generate_v4(),
    settings_id uuid NOT NULL,
    channel channel_enum NOT NULL,
    address text,
    deactivation_reason text,
    is_activated boolean NOT NULL DEFAULT false,
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    CONSTRAINT notification_channel__id__pk PRIMARY KEY (id),
    CONSTRAINT notification_channel__address__uk UNIQUE (address),
    CONSTRAINT notification_channel__settings_channel__uk UNIQUE (settings_id, channel),
    CONSTRAINT notification_channel__settings_fk FOREIGN KEY (settings_id)
        REFERENCES settings (id)
);