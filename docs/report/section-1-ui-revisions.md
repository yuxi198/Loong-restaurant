# Report Section 1.1 — revision record of AI-generated UI

The template asks for at least two cases where the interface proposed by GenAI did
not match what you expected, and what you changed. These three are real and can be
checked in the code and the history.

| # | What GenAI proposed | What you expected instead | What you changed it to | Evidence |
|---|---|---|---|---|
| 1 | A menu window with a fixed pixel size (`setSize(860, 520)`) and fixed column widths. On a 150% scaled display the `Available` column and the `Refresh` button were cut off; the window had to be resized before it was usable. | Every column and every button visible as soon as the window opens, on any display. | Size the window from its content (`pack()`), apply a minimum size, cap it to the screen, and let the table resize all columns to the viewport. | `MenuPanel.setColumnWidths`, `MainFrame` constructor; commit `093e77f` (window) and `d3eded8` (main frame) |
| 2 | An order screen where the table-selection listener recomputed the current order on every selection change. After checkout the code re-selected the table row, the listener fired, found no *active* order and cleared the detail pane — the bill that had just been paid disappeared and the table showed "free". | After payment the staff still sees the completed bill until they choose another table. | Added a `syncing` guard so a programmatic row selection does not override the order being displayed. | `OrderPanel.selectTableRow`, field `syncing`; commit `7c9ee90` |
| 3 | The availability button derived its label from whether a row was selected, so with nothing selected it read "Mark available" while being disabled — a label describing an action the user could not take. | The label should always describe what the button does to a dish, and the button should be disabled until a dish is selected. | Label derived from the dish state (`Mark sold out` / `Mark available`) and the button disabled without a selection. | `MenuPanel.updateButtons`; commit `093e77f` |
| 4 | After every edit the menu screen reloaded the whole list and lost the selected row, so changing several prices meant finding the same dish again each time. | The row stays selected after a refresh, so several edits in a row are quick. | Remember the selected dish ID before reloading and restore the selection afterwards. | `MenuPanel.showMenu`, `selectDish`; commit `093e77f` |

## How to reproduce case 2 in the application

1. `java -jar target/loong-restaurant-2.0.0.jar --gui`
2. Ordering → pick a free table → Start order → add a dish → Submit → (Kitchen) Start preparing → Mark ready → (Ordering) Mark served → Checkout.
3. With the old version the detail pane went blank and the table turned "Free"; with the fix the paid order stays on screen until another table is clicked.

## Note for Section 1.2

Section 1.2 must be student-authored. Answer it in your own words, one short
paragraph per case, covering: why the AI version was not good enough for a real
user or for the business rules, and how you noticed it. The table above gives the
facts; the judgement has to be yours.
