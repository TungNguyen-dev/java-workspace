# spring-file-import

Upload and import of CSV, Excel (`.xlsx`) and JSON files with Spring MVC, Thymeleaf, Bean Validation, JPA and Flyway on SQLite: synchronous import, per-row errors, import history and upsert of products by `sku`.

## Run

No Docker or other infrastructure is needed.

```bash
mvn install -DskipTests
mvn -pl modules/spring/spring-projects/spring-file-import spring-boot:run
```

Open <http://localhost:8096>. The database is `target/spring-file-import.db` in this module; set `FILE_IMPORT_DB` to another path to change it.

## Try it

From the repository root:

```bash
curl -F "file=@modules/spring/spring-projects/spring-file-import/samples/products.csv" localhost:8096/api/imports
curl -F "file=@modules/spring/spring-projects/spring-file-import/samples/products.json" localhost:8096/api/imports
curl 'localhost:8096/api/imports?page=0&size=10'
curl localhost:8096/api/imports/<id>
curl localhost:8096/api/imports/<id>/errors
curl localhost:8096/api/products
```

Pages: `/` (upload), `/imports`, `/imports/{id}`, `/products`.

## File format

Columns `sku`, `name`, `price`, `quantity`; names are case-insensitive and extra columns are ignored. The format is chosen by the file extension.

| Format | Shape |
| --- | --- |
| CSV | UTF-8 with a header line, with or without a BOM |
| XLSX | First sheet, header in the first row |
| JSON | One array of objects |

| Column | Rule |
| --- | --- |
| `sku` | 1-64 letters, digits, `.`, `_` or `-`; unique within the file |
| `name` | 1-200 characters |
| `price` | 0 or more, at most 10 integer and 2 decimal digits |
| `quantity` | Whole number, 0 or more |

## Errors and limits

- An invalid row is skipped and reported; the other rows are imported (`COMPLETED_WITH_ERRORS`).
- A file-level error stores a `FAILED` job and no products. REST answers with a problem detail: 400 (empty, missing columns, unreadable, too many rows) or 415 (unknown extension).
- A file over 5 MB is rejected with 413 and no job is stored.
- At most 10000 data rows per file (`file-import.max-rows`) and 1000 stored row errors per import.
- Valid rows are saved in batches of 100, one transaction each. If the database fails midway, earlier batches stay and the job is `FAILED`.

## Notes

- Row numbers in CSV errors count records, so blank lines shift them. In XLSX they are sheet row numbers, in JSON the position in the array.
- An XLSX sheet whose last used row is beyond the row limit is rejected, even if those rows are only formatted.
- The XLSX zip-bomb limits set through POI apply to the whole JVM.
