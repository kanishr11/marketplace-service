-- V10 seller fulfilment, shipping & tracking, and in-app notifications

ALTER TABLE orders DROP CONSTRAINT IF EXISTS orders_status_check;
ALTER TABLE orders
    ADD CONSTRAINT orders_status_check CHECK (
        status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PARTIALLY_SHIPPED', 'SHIPPED', 'DELIVERED', 'CANCELLED')
    );

ALTER TABLE seller_orders DROP CONSTRAINT IF EXISTS seller_orders_status_check;
ALTER TABLE seller_orders
    ADD CONSTRAINT seller_orders_status_check CHECK (
        status IN ('PENDING', 'CONFIRMED', 'ACCEPTED', 'PACKED', 'SHIPPED', 'DELIVERED', 'CANCELLED')
    );

ALTER TABLE order_status_history DROP CONSTRAINT IF EXISTS order_status_history_from_status_check;
ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_from_status_check CHECK (
        from_status IS NULL OR from_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PARTIALLY_SHIPPED', 'SHIPPED', 'DELIVERED', 'CANCELLED')
    );

ALTER TABLE order_status_history DROP CONSTRAINT IF EXISTS order_status_history_to_status_check;
ALTER TABLE order_status_history
    ADD CONSTRAINT order_status_history_to_status_check CHECK (
        to_status IN ('PENDING_PAYMENT', 'CONFIRMED', 'PARTIALLY_SHIPPED', 'SHIPPED', 'DELIVERED', 'CANCELLED')
    );

ALTER TABLE order_items
    ADD COLUMN refund_pending BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE shipments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    seller_order_id UUID NOT NULL REFERENCES seller_orders(id) ON DELETE CASCADE,
    carrier VARCHAR(100) NOT NULL,
    tracking_number VARCHAR(120) NOT NULL,
    status VARCHAR(30) NOT NULL CHECK (status IN ('SHIPPED', 'DELIVERED')),
    shipped_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_shipments_seller_order_id ON shipments (seller_order_id);
CREATE INDEX ix_shipments_tracking_number ON shipments (tracking_number);

CREATE TABLE shipment_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id UUID NOT NULL REFERENCES shipments(id) ON DELETE CASCADE,
    order_item_id UUID NOT NULL REFERENCES order_items(id) ON DELETE RESTRICT,
    quantity INTEGER NOT NULL CHECK (quantity >= 1),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_shipment_items_shipment_id ON shipment_items (shipment_id);
CREATE INDEX ix_shipment_items_order_item_id ON shipment_items (order_item_id);

CREATE TABLE shipment_tracking_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id UUID NOT NULL REFERENCES shipments(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL,
    note VARCHAR(500) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_shipment_tracking_events_shipment_created ON shipment_tracking_events (shipment_id, created_at DESC);

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    body VARCHAR(1000) NOT NULL,
    type VARCHAR(60) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_notifications_user_read_created ON notifications (user_id, is_read, created_at DESC);
