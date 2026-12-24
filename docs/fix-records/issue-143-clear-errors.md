# Fix record: issue #143, the error part of option B

Working notes for the change that replaces the raw HTTP 500s of issue #143 with errors that name what
was rejected. Not a decision record: the choice between option A (case-insensitive identifiers) and
option B in full is still open. This record covers the error part only.

## C1: a request column name that is not in the storage table reaches the database

**Rule.** A column name a request supplies (a filter column, a selected or response column name, an
order column, a distinct-values column, or an update-map key) is checked against the storage table's
real columns before the query that uses it is sent; a name that is not a column of the table fails the
request with an error that names the rejected column and lists the table's columns, not a database
grammar error.

**Findings.** The reported case: `POST /api/tdm/rest/occupy-records` with `"name-column": "status"` for
a column created as `"Status"` fails with HTTP 500, `TDM-2005`, `TdmDbExecuteQueryException: bad SQL
grammar`. The cousins found in the same class (all in `TestDataTableRepositoryImpl`, verified by
reading): the same wrong-case column fails `POST /api/tdm/table` (paged read, filters), `get-records`
(`getTestDataMultiple`), `update-records` (`updateRows`: filter columns and update-map keys),
`add-info-to-row` (`addInfoToRow`: filter columns and update-map keys), the order column of a paged
read, `column/distinct/values` (`getColumnDistinctValues` and `getColumnDistinctValuesCount`),
`link/preview` (`getFirstRecordFromDataStorageTable`), and
`getTestData(tableName, columnNames, filters)`.

**Change.** `TestDataTableRepositoryImpl` gains `validateColumnNames(tableName, columnNames)`, built on
the existing private `getTableColumns(tableName)` (information_schema query). It throws the new
`TdmSearchColumnException(columnName, tableName, tableColumns)` (message names the rejected column and
lists the table's columns) and, when the storage table has no columns at all,
`TdmSearchTableException(tableName)`. The validation is called from the eight entry points above;
requests that name no columns run with no extra query. Shape: `removes_cause` (one owner, applied at
every entry that feeds the property).

**Layer.** One owner: `TestDataTableRepositoryImpl` builds every query that puts a request column name
into SQL and already owns the column lookup (`getTableColumns`). A type-level fix does not apply:
`TestDataTableFilter` columns are free-form strings resolved per table.

**Cousins.** Searched the callers of all eight entry points: every one is request-driven
(`AtpActionRepositoryImpl`, `TestDataServiceImpl`, the controllers); none passes server-derived column
names that could fail the new check except through data drift, where the new error names the problem.
`getColumnDistinctValuesCount` is called by `ColumnServiceImpl` with columns read from the table.
Outside the entry points, the other places that put a column name into SQL were read and are not
members: the import and `saveTestData` flows extend the schema through `alterMissingColumns` by
design, `updateByQuery` and `evaluateQuery` carry user SQL rather than column fields, and
`getTablesBySystemIdAndExistingColumn` binds its column name as a value, not an identifier. Beside
the two-argument constructor, `ColumnServiceImpl` still throws the one-argument
`TdmSearchColumnException` ("Column with name: X was not found.") for an order column it resolves
itself; the two message shapes are different contracts and are not the same check.

**Axes.** Path (the eight entry points). Column name: exact match (control), wrong case (the reported
class), a name not in the table at all, a system column (`SELECTED`, `CREATED_WHEN` — real columns,
control), no column named at all (no validation, no extra query).

**Tests.** Per path: the wrong-case case (red on the base commit: it throws `TdmDbExecuteQueryException`,
after the fix `TdmSearchColumnException` whose message names the rejected column and contains a real
column of the table) and the exact-case control (green on the base and after). `updateLastUsage` keeps
its existing success test as the control for C2.

**Boundary.** A filter on a real column with exact case, and on a system column, still passes; a
request with no filters, no order, and no named columns makes no extra information_schema query. A
column name that contains a double quote is rejected with the injection-check error (`TDM-4008`)
before the existence check runs: a malformed name is refused at the boundary, not reported as a
column the table lacks. The check is exact-match: whether a wrong-case name should resolve to the
real column is the open half of option B and is not decided here.

**Check.** None beyond the per-path tests: the members are call sites of one owner, and a source-level
check that rejects a query build without a preceding validation call would need a second implementation
of the same knowledge for more than it finds.

**Deferred.** The case-insensitive resolution of option B (decision open). The per-request
`ResponseMessage` shape on the `/api/tdm/rest` endpoints: the endpoints answer other user errors with
`ResponseMessage` entries; here the failure surfaces as `TDM-0012` with the same information. Wrapping
it per request row is a follow-up if wanted. Caching the column list per table: a request that names
columns now runs one information_schema lookup per call, and `occupy-records` runs one read per row
request, so a batch of N adds N lookups; the lookup is a small parameterized catalog query, acceptable
as-is, and a cache keyed by table name is the follow-up if it ever shows. The information_schema
lookup matches `TABLE_NAME` case-insensitively with no schema qualifier, and the change extends its
reach from the import maintenance flows (`alterMissingColumns`, `recreateTable`) to every read: a
same-named table in another schema would feed the wrong column set to the validation. The lookup is
pre-existing; the reach is new.

## C2: a table name the catalog does not have dereferences a null entry

**Rule.** When a request addresses a test data table by a name the catalog has no entry for, the
request fails with the table-not-found error that names the table; no code dereferences the absent
catalog entry.

**Findings.** `POST /api/tdm/table` with a stale or invented `TDM_<hash>` name fails with a raw NPE in
`updateLastUsage` (line 974), reached through `TestDataServiceImpl.getTestData` before anything checks
the catalog. The same call guards the excel and csv export endpoints.

**Change.** `updateLastUsage` checks `catalogRepository.findByTableName(tableName)` for null and throws
`TdmSearchTableException(tableName)` (`TDM-0017`, "Table [TDM_...] wasn't found."). Shape:
`removes_cause`. Every caller that reaches the dereference today already fails with a 500; the change
only names the failure.

**Layer.** One owner: `updateLastUsage` performs the lookup; every affected path goes through it.

**Cousins.** Read all callers of `updateLastUsage` (about 30): the insert, import, occupy, release,
update, refresh, cleanup, and export flows. In every one, the catalog entry is resolved (or just
created) before the call, so a null there means a stale name, and `TDM-0017` is the honest answer.

**Boundary.** A table the catalog does have keeps updating last usage (existing success test). A
catalog entry without a `lastUsage` value still takes the write branch, as before.

## Results

The final test file (15 tests: 13 cases, 2 exact-case controls) was run red on the base and green on
the fix.

- **Red on the base commit** (a temporary worktree at `ee9e581` with only the new test file added,
  `mvn -pl qubership-atp-tdm-backend test -Dtest=TestDataTableUnknownColumnTest`): 13 of 15 tests
  failed with the reported symptom — `TdmDbExecuteQueryException` or `BadSqlGrammarException`
  (`Column "status" not found`, `Column "partner" not found`, and the like) where
  `TdmSearchColumnException` was expected, and the NullPointerException from
  `CatalogRepository.findByTableName` where `TdmSearchTableException` was expected. The two passing
  tests are the exact-case controls.
- **Green after the fix.** The first fix version had a check-ordering regression that the full suite
  caught: five `TestDataTableSqlInjectionTest` tests expect the injection check (`TDM-4008`) to run
  before the existence check, and the first version ran them in the opposite order. After the
  ordering fix (the injection check runs first inside `validateColumnNames`), a full-project
  `mvn test` run is green: 370 tests, 0 failures, 9 skipped (the 9 `@Disabled` methods of
  `TestDataServiceTest`, skipped on the base as well).
- **Package check** (`agent-packages/tdm-test-data-assistant`): `tests/selftest.py` against a running
  TDM3 — 99 of 99 checks passed. Two skill files were updated (`tdm-reserve-test-data`, `tdm-find`),
  version bumped 2.0.1 → 2.0.2; no scripts changed.
- **Documentation**: `docs/troubleshooting.md` gained the two error rows; `docs/api.md` and
  `docs/openapi.json` describe the unchanged error shape and need no change.
