# Material for the Assignment 2 report

This folder holds facts you can paste into the report template. It is **not** the
report itself: the template asks for a Word or PDF document, and two of its
sections must be written in your own words.

## What is here

| File | Use it for |
|---|---|
| `section-1-ui-revisions.md` | Report Section 1.1 — the AI-UI revision table (three cases with evidence) |
| `section-2-patterns.md` | Report Section 2.1 — design patterns, classes and why they fit |
| `commit-log.md` | Report Section 3 — the commit list, ready to paste |

## What you must write yourself

- **Section 1.2** — why you made the UI changes. The template marks it as
  Student-Authored; no AI-generated or AI-polished text.
- **Section 2.2** — how GenAI was used for the design patterns and what went
  wrong. Also Student-Authored.
- **Appendix A** — the AI usage log. Record prompts that you actually used,
  including where the output was rejected. Do not invent entries: the template
  says undocumented AI usage loses marks.

## Screenshots

Section 1.1 says before/after screenshots are optional. If you add them, capture
them yourself from the running application (`java -jar target/loong-restaurant-2.0.0.jar --gui`)
with Win+Shift+S, and put them directly under the table. The table works without
them because every row names a class, a method and a commit.

## Appendix C checklist

| Requirement | Status | Evidence |
|---|---|---|
| Same topic as Project 1 | ✅ | Restaurant ordering and kitchen workflow, continued from Assignment 1 |
| Standard Maven project, Derby **embedded** | ✅ | `pom.xml` (`org.apache.derby:derby`), `Database.DEFAULT_URL = jdbc:derby:data/loongdb;create=true` |
| Compiles and runs with no manual configuration | ✅ | `mvn clean package` then `java -jar target/loong-restaurant-2.0.0.jar --gui`; schema and sample menu are created on first launch |
| `.git` folder included in the ZIP | ⚠️ do it at packaging time | the repository has 32+ commits from two authors |
| At least five meaningful JUnit 4 tests, database and business logic | ✅ | 69 tests: `MenuDaoTest` (9), `OrderDaoTest` (9), `RestaurantTest` (28), plus `DatabaseTest`, `OrderActionsTest`, `KitchenActionsTest`, `OrderEventsTest`, `SolidDesignTest` |
| Sections 1.2 and 2.2 written in your own words | ⚠️ your task | see above |
| AI Usage Log and contribution report completed | ⚠️ your task | `docs/rounds/R2.md` … `R8.md` record what each member did and why |
| Video ≤ 10 minutes, four required items, every member speaks | ⚠️ your task | see the four items in the template: GenAI usage, functionality, code structure, one AI defect with commit and test |
| One ZIP named `P09_<studentID>[_<studentID>].zip` | ⚠️ at submission | include the project folder with `.git`, the report and the video |

## A defect worth showing in the video

Any of the three cases in `section-1-ui-revisions.md` works, because each one has
a commit and a test or a reproduce step. The clearest is the second one (the
selection listener wiping the paid order after checkout): it is visible in the
application within a few clicks and the fix is five lines in `OrderPanel`.
