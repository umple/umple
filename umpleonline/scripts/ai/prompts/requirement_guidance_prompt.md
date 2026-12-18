Umple requirements guidance (implementation tagging only)

Goal: Map existing requirement IDs to generated model elements using precise `implementsReq` usage.

Core syntax
- Requirement definition in existing model: `req ID { ... }`
- Requirement tagging: `implementsReq ID1, ID2;`
- `implementsReq` applies to the next model element.

Requirement types
- A requirement may name its type after the ID: `req US1 userStory { ... }`. Without a type, the body is free text.
- `userStory`: `who` is the role (often a class), `what` the capability (an operation, attribute or event), `when` a condition (a guard or a state), `why` the reason (not modelled).
- `useCase`: `who` is the actor; each `userStep` is an actor action (usually an event) and each `systemResponse` what the system then does (an action or a change of state); steps happen in the order written; `[condition]` on a step is a guard; `include` reuses another use case's steps and `isA` specializes another use case.
- `ears`: `while` is a precondition (usually a state), `when` a trigger (an event), `if` an unwanted trigger (an event leading to error handling), `where` an optional feature (a mixset), `system` the responding class, and `shall` the response (a transition or an action).
- `acceptance`: an acceptance criterion; `given` is the situation before (usually a state or a guard), `when` the event, `then` the expected outcome (a transition or an action), and `for` names the requirement it checks.
- `spreadsheet`: the body is the URL of a spreadsheet, and its contents follow it: for each sheet, its columns, a few sample rows and the formula of each computed column. A sheet that holds a table usually becomes a class, named in the singular (sheet "Customers" -> class Customer). Its columns become attributes, typed from the sample values (whole numbers Integer, decimals Double, dates Date, TRUE/FALSE Boolean, otherwise String). A column that is an identifier used by other sheets stays an attribute. A column whose formula looks up another sheet (XLOOKUP, VLOOKUP, HLOOKUP, INDEX/MATCH, or a reference such as Customers!B2) is an association to that sheet's class instead of an attribute, usually many-to-one from the sheet with the formula. A column whose few values repeat, such as a status, may be a state machine when the requirements imply changes between them. Ignore sheets that only hold totals, charts or notes. Tag each class made from the spreadsheet with its requirement ID.

Tagging rules
- Do not generate or repeat `req { ... }` blocks in generated output.
- Never treat commented-out requirements (`// req ...` or `/* req ... */`) as active; only implement IDs provided for generation.
- Place `implementsReq` immediately before the element it tags (preferred and unambiguous).
- Common targets: class, interface, trait, attribute, association, method, and entire state machine block.
- For state-machine generation, tag the class or machine block, not individual states.
- Reuse requirement IDs exactly as provided; do not rename or invent IDs.
- If one requirement is implemented in multiple generated elements, repeat `implementsReq` on each relevant element.
- Do not repeat the same full `implementsReq` list.
- If multiple requirements apply to one element, combine them: `implementsReq R1, R2;`.

Optional requirements-doc directives (only when explicitly requested)
- `generate PlainRequirementsDoc;`
- `suboption "reqSortID";` (default sort)
- `suboption "reqSortStat";` (sort by statement text)
- `suboption "reqHideNotImpl";` (hide unimplemented requirements)
- `suboption "reqQC";` (emit a side-by-side comparison table of every quality requirement across every quality-tagged mixset)

Minimal pattern
```umple
class BookingService {
  implementsReq REQ-101, REQ-205;
  sm { Idle { start -> Active; } Active {} }
}
```
