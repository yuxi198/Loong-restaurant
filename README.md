# Welcome to Loong Restaurant

Assignment 1 Java CUI for Restaurant Ordering & Kitchen Workflow.

## Build and run

Prerequisites: JDK 17 or newer and Maven 3.9 or newer. Maven downloads build and test dependencies on the first build. There are no application runtime dependencies, accounts, database servers, configuration files or credentials to prepare.

From this directory:

```text
mvn clean package
java -jar target/loong-restaurant-1.0.2.jar
```

A Maven Wrapper is included, so a local Maven install is optional: use
`.\mvnw.cmd clean package` on Windows or `./mvnw clean package` elsewhere. The
wrapper downloads Maven 3.9.9 into `~/.m2/wrapper` on first use.

The package also includes a verified executable:

```text
java -jar dist/loong-restaurant-1.0.2.jar
```

On Windows, `run.cmd` uses JAVA_HOME if set, otherwise `java` on PATH. Run it from a terminal so error messages remain visible. To rebuild and test, use `mvn clean package`; to test alone, use `mvn test`.

## Operation

1. Main menu 1: view menu; add dishes, update prices, set availability.
2. Main menu 2: create an order, add/edit/remove draft items, submit, serve and check out.
3. Main menu 3: inspect the kitchen queue, start preparation and mark an order ready.
4. Main menu 4: view all orders, including paid order history.

Creating an order first displays free tables. Occupied or invalid table numbers can be corrected immediately; when all tables are occupied the action returns to the waiter workspace. Kitchen actions list only eligible order IDs: PENDING for starting preparation, PREPARING for marking ready. Adding a dish uses a numbered category list: 1 Main, 2 Side, 3 Drink, plus any other categories already present in saved data. Invalid category choices retain the entered dish name. These selection prompts support 0 or b to cancel.

The system has no login. These workspaces represent staff responsibilities and are not security boundaries. Operations stay in the current workspace, whose name is displayed above its menu. At a workspace menu, enter `0` or `b` to return to the main menu. During an action, `b` cancels that action and returns to the current workspace; `q` exits from any prompt. These reserved commands cannot be used alone as a dish name or note. Invalid input does not apply the attempted operation. Table, category and kitchen order selection retry at the same prompt; other failures return to the current workspace menu. Previously completed changes are preserved.

Workflow: `DRAFT -> PENDING -> PREPARING -> READY -> SERVED -> PAID`. Only drafts can be edited. Submission requires at least one line. One unfinished order per table; paid tables may be reused. Quantity is 1-99 per line; tables are 1-20. Price must be positive with at most two decimal places, at most CNY 100000.00. Maximum 100 item lines/order, 1000 menu dishes and 10000 retained orders.

All prices are CNY, tax-inclusive for this simulation; no separate tax, discount, refund or split-payment calculation. Payment confirmation records a staff action; the program does not process bank payments. Prices are captured when a line is added. Subsequent price changes affect newly added lines only. Editing a quantity retains that line's price.

## Persistence

First run creates six sample dishes and `data/restaurant.properties`, relative to the current working directory. All successful changes save automatically. Restart restores the menu, orders, status and next ID.

```text
java -jar dist/loong-restaurant-1.0.2.jar --data demo/restaurant.properties
```

Use a fresh path for a clean demo. To keep real data, copy the data file before a demo. Corrupt or unsupported data causes startup to stop without resetting it; restore a backup or choose a new path. A failed save leaves the in-memory state unchanged. Temporary-file replacement is atomic when the filesystem supports it; the fallback replacement is not guaranteed crash-atomic. No OS-level durability/fsync guarantee is claimed.

Run only one process per data file. Multi-user access and concurrency control are outside Assignment 1. There is no draft cancellation, item-level cooking status, GUI, database, customer login or network service. The original broad cancellation idea is not included in the current FR-1 to FR-8 scope.

## Structure and verification

`App` registers `Workspace` implementations and injects client ports. `ConsoleUi` handles navigation; `MenuWorkspace`, `WaiterWorkspace` and `KitchenWorkspace` handle their own interactions. `ConsoleSession` reads input and `RestaurantView` formats values. The waiter receives a read-only `MenuCatalog`; the kitchen receives only `KitchenOperations`.

`MenuService` and `OrderService` use one shared `StateStore`. `RepositoryStateStore` saves via `RestaurantRepository` before publishing changes. `RestaurantService` is a delegation-only compatibility facade and service assembly. `AbstractFileRepository` supplies file algorithms; its concrete subclass supplies the Properties codec. Immutable records retain domain validation and item price snapshots. New workspaces implement `Workspace` and are registered in `App.createUi`, without editing the router. Workflow rules are intentionally explicit, not a generic plugin system.

Version 1.0.2 follows the supplied SOLID lecture. See `../SOLID检查与改进说明.md` and class diagrams 03, 04 and 05 for the assessment, design tradeoffs and evidence. Existing `loong-1` files remain compatible.

JUnit 4 tests cover the full workflow, invalid inputs and transitions, exact monetary totals, snapshots, persistence, corrupt data, save failure and the CUI journey. See `../verification/` for the actual results. Tested with OpenJDK 21.0.9 and Maven 3.9.9, compiling to Java 17 bytecode. Compatibility with a separate JDK 17 runtime was not independently executed.

The 1.0.2 clean build passed 38 tests: 27 existing regressions, 6 repository contract cases and 5 design checks. Executable checks also covered restart, corrupt data protection and loading a 1.0.1 data copy.
