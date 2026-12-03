# Loong Restaurant — Project 2

A Java desktop application for restaurant ordering and kitchen workflow, backed by
Apache Derby in embedded mode. It extends the Assignment 1 console application
with a Swing interface, a database, design patterns and an automated test suite.

## Prerequisites

- JDK 17 or newer (built and tested with Temurin 21 and 25; the bytecode target is 17).
- Maven 3.9 or newer is optional — the Maven Wrapper is included.

Nothing else is required: no database server, no accounts, no configuration file.

## Build and run

```text
mvn clean package            # or: .\mvnw.cmd clean package   (Windows)
                             #     ./mvnw clean package       (macOS/Linux)

java -jar target/loong-restaurant-2.0.0.jar --gui   # Swing interface
java -jar target/loong-restaurant-2.0.0.jar         # console interface
```

`run.cmd` on Windows builds the jar when it is missing and starts the Swing
interface; extra arguments are passed through (`run.cmd --help`).

The first `mvn`/`mvnw` run downloads build and test dependencies, and the wrapper
downloads Maven 3.9.9 into `~/.m2/wrapper`.

## What the application does

| Workspace | Actions |
|---|---|
| Menu | list dishes, add a dish, change a price, mark a dish sold out / available, delete a dish that no order uses |
| Ordering | pick a table, add / edit / remove order lines, submit to the kitchen, mark served, check out |
| Kitchen | queue ordered by submission time, start preparing, mark ready |
| History | paid orders filtered by table and date window, with the total |

Workflow: `DRAFT -> PENDING -> PREPARING -> READY -> SERVED -> PAID`.
Only drafts can be edited. One unfinished order per table; a paid table is free
again. Quantity is 1–99 per line, tables are 1–20, prices are CNY with at most
two decimals. A line keeps the name and price that were agreed when it was added,
so later menu changes never rewrite an existing bill.

## Data and reset

- The menu and the orders live in `data/loongdb`, an embedded Derby directory
  created automatically on first launch.
- The first launch seeds six sample dishes; later launches keep whatever is stored.
- **Reset:** close the application, delete `data/loongdb`, start again. The next
  launch recreates the schema and the sample menu.
- `data/derby.log` is the engine log; `data/loongdb/db.lck` only exists while a
  process has the database open. Closing the window shuts the engine down and
  releases the lock.
- Run **one** process per database: embedded Derby does not allow two JVMs to
  open the same directory.
- `data/` is ignored by git, so a clean checkout contains no database.

## Architecture

```text
ui.swing        MainFrame, MenuPanel, OrderPanel, KitchenPanel, HistoryPanel
   |            Swing only: layout, event handling, error dialogs
service         MenuService, OrderService, RestaurantService, ports
   |            business rules, workflow, transactions, observer notifications
persistence     MenuDao / DerbyMenuDao, OrderDao / DerbyOrderDao, Database
   |            SQL, schema, connection and engine lifecycle
                Apache Derby embedded (data/loongdb)
```

| Pattern | Classes | Why it is used here |
|---|---|---|
| DAO | `MenuDao`, `OrderDao` with their `Derby*` implementations | all SQL lives in one layer; services and screens never see JDBC |
| Singleton | `Database` | embedded Derby allows one engine per process, so one shared connection is a real constraint, not decoration |
| Observer | `OrderEvents`, `OrderListener`, subscribed by `KitchenPanel` and `HistoryPanel` | the kitchen board refreshes when an order is stored, instead of polling the database on a timer |
| Facade / ports | `RestaurantService`, `MenuCatalog`, `WaiterOperations`, `KitchenOperations`, `OrderHistory` | each screen receives only the operations it needs, so the kitchen cannot edit a bill |
| MVC-style layering | `MainFrame` + panels / services / DAOs | the view holds no business rules; status-to-action mapping is isolated in `OrderActions` and `KitchenActions` |

Storage failures surface as `IOException` for writes and `UncheckedIOException`
for reads; the screens catch both and show the message instead of a stack trace.

## Tests

```text
mvn test
```

69 JUnit 4 tests, all passing:

| Test class | Tests | Focus |
|---|---|---|
| `RestaurantTest` | 28 | business rules and the console journey |
| `MenuDaoTest` | 9 | menu SQL against a real embedded database |
| `OrderDaoTest` | 9 | order aggregate SQL, transactions, foreign keys, history query |
| `DatabaseTest` | 5 | schema creation, restart, lock release, single instance |
| `OrderActionsTest` | 5 | actions offered for each order status |
| `KitchenActionsTest` | 4 | actions offered for each kitchen status |
| `OrderEventsTest` | 4 | observer notifications |
| `SolidDesignTest` | 5 | port isolation and failure behaviour |

## Project layout

```text
src/main/java/edu/cjlu/loong/
  App.java                  composition root: builds the database, DAOs and services
  model/                    immutable domain records (MenuItem, Order, OrderItem, ...)
  persistence/              Database, schema initialiser and the JDBC DAOs
  service/                  business rules, ports, observer notifications
  ui/                       console workspace (Assignment 1) and ui/swing (this project)
src/main/resources/sql/     schema.sql, executed once on first launch
docs/                       development notes, team plan, per-round handover records
```

The console interface is still available and shares the same services and
database; the Swing interface is the assessed one.

## Documentation

- `docs/development.md` — build, branch and commit conventions.
- `docs/team-plan.md` — how the work was split between the two members.
- `docs/rounds/R2.md` … `R8.md` — per-round handover notes.
- `docs/report/` — material prepared for the Assignment 2 report (UI revision
  records, design-pattern table, commit list, submission checklist).
