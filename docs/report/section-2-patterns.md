# Report Section 2.1 — design patterns used

Only patterns that are actually load-bearing are listed. Each row names classes
that exist in this repository, so the marker can check them.

| Pattern | Classes involved | Why it is appropriate here |
|---|---|---|
| DAO | `MenuDao` / `DerbyMenuDao`, `OrderDao` / `DerbyOrderDao` | All SQL lives in one layer. `MenuService` and `OrderService` depend on the interfaces only, so the screens never see JDBC, and the tests can run the same services over in-memory DAOs (`fake/InMemoryMenuDao`, `fake/InMemoryOrderDao`). |
| Singleton | `Database` | Embedded Derby runs one engine per JVM and locks the database directory. The class therefore owns exactly one connection for the process, opens the schema once, and shuts the engine down when the window closes. A second `Database.open` is rejected by a test (`DatabaseTest.secondOpenIsRejectedWhileTheFirstIsStillOpen`), which is what makes it a real singleton rather than a shared field. |
| Observer | `OrderEvents`, `OrderListener`, subscribed by `KitchenPanel` and `HistoryPanel` | The kitchen board has to show an order as soon as the waiter submits it. A timer would either poll the database while nothing changes or show the order late. `OrderService` publishes one notification after a successful write, the panels reload on the event thread, and rejected operations publish nothing (`OrderEventsTest`). |
| Façade | `RestaurantService` | The composition root builds the database and both DAOs; the screens talk to one object. The facade also keeps the assembly in one place instead of spreading `new Derby*Dao(...)` through the UI. |
| Ports (client-specific interfaces) | `MenuCatalog`, `MenuAdministration`, `WaiterOperations`, `KitchenOperations`, `OrderQueries`, `OrderHistory`, `OrderEvents` | Each screen receives only the operations it needs: the kitchen can mark orders ready but cannot edit a bill, and the history screen is read-only. `SolidDesignTest` checks that the kitchen runs with only its own port. |
| Layered MVC | `MainFrame` and the panels (view), `MenuService` / `OrderService` (rules), DAOs (data) | The view holds no business rule: status-to-action mapping is isolated in `OrderActions` and `KitchenActions`, both unit-tested, so a button can never offer an action the service would reject. |

## Patterns that were considered and rejected

Worth saying in Section 2.2, because it shows the decision was made rather than
copied:

- **Factory for the DAOs**: not added. There are exactly two implementations per
  DAO (JDBC and in-memory for tests) and the choice is made once, in `App` and in
  the test setup. A factory would add a class without removing a decision.
- **Mediator between the panels**: not added. The Observer already covers the only
  cross-screen interaction (waiter submits → kitchen refreshes); a mediator would
  add indirection with four screens.
- **Singleton on the services**: rejected. Services hold no shared state, so a
  singleton would only make the tests share state.

## Note for Section 2.2

Section 2.2 is Student-Authored. Use the facts above, but write in your own words
what GenAI proposed for the architecture, what was wrong with it, and what you
changed. A useful example is the singleton above: a version that holds one static
connection without a test for the second `open` call is a shared field, not a
singleton — and `DatabaseTest` is what turns it into a real one.
