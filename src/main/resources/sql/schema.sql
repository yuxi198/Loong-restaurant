-- Loong Restaurant schema for Apache Derby in embedded mode.
-- Executed once, on first launch, by SchemaInitializer.
-- Derby has no CREATE TABLE IF NOT EXISTS, so the initialiser checks the metadata first.

CREATE TABLE MENU_ITEM (
    ITEM_ID   INT           NOT NULL PRIMARY KEY,
    NAME      VARCHAR(80)   NOT NULL,
    CATEGORY  VARCHAR(40)   NOT NULL,
    PRICE     DECIMAL(10,2) NOT NULL,
    AVAILABLE BOOLEAN       NOT NULL
);

CREATE TABLE ORDERS (
    ORDER_ID     INT         NOT NULL PRIMARY KEY,
    TABLE_NO     INT         NOT NULL,
    STATUS       VARCHAR(16) NOT NULL,
    CREATED_AT   TIMESTAMP   NOT NULL,
    SUBMITTED_AT TIMESTAMP
);

-- DISH_NAME and UNIT_PRICE are stored per line on purpose: a bill must keep the price
-- that was agreed when the dish was ordered, even if the menu price changes later.

CREATE TABLE ORDER_LINE (
    ORDER_ID   INT           NOT NULL,
    LINE_NO    INT           NOT NULL,
    ITEM_ID    INT           NOT NULL,
    DISH_NAME  VARCHAR(80)   NOT NULL,
    UNIT_PRICE DECIMAL(10,2) NOT NULL,
    QUANTITY   INT           NOT NULL,
    NOTE       VARCHAR(200),
    PRIMARY KEY (ORDER_ID, LINE_NO),
    CONSTRAINT FK_LINE_ORDER FOREIGN KEY (ORDER_ID) REFERENCES ORDERS (ORDER_ID),
    CONSTRAINT FK_LINE_ITEM  FOREIGN KEY (ITEM_ID)  REFERENCES MENU_ITEM (ITEM_ID),
    CONSTRAINT CK_LINE_QUANTITY CHECK (QUANTITY BETWEEN 1 AND 99)
);

-- Waiters look up orders per table and per status, so index both columns together.
CREATE INDEX IDX_ORDERS_TABLE_STATUS ON ORDERS (TABLE_NO, STATUS);

CREATE SEQUENCE ORDER_SEQ AS INT START WITH 1 INCREMENT BY 1;
