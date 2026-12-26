# Code guide

This guide follows one search from the page to the database and back. After that, it explains what each file does.

To run the project, see the [README](../README.md).

## One search, step by step

You type `Alpha` and choose `TOOLS`.

```mermaid
sequenceDiagram
    participant Page as React page
    participant Controller
    participant Service
    participant Repository
    participant MongoDB
    Page->>Controller: GET /api/products/search?q=Alpha&category=TOOLS
    Note over Controller: Check and clean the values
    Controller->>Service: ValidSearch
    Service->>Repository: Count the matches
    Repository->>MongoDB: count
    MongoDB-->>Service: 3
    Service->>Repository: Get one page
    Repository->>MongoDB: find, sort, skip, limit
    MongoDB-->>Service: 3 products
    Service-->>Page: Products, page, size and totals
```

1. **The page waits.** It sends the request 300 ms after your last key, so fast typing doesn't send one per letter.
   Changing the category sends it at once.
2. **The controller receives it.** Spring puts the values from the URL into a `SearchRequest`. Anything missing gets its
   default: page 0 and size 20.
3. **The values are checked.** `ValidSearch.from` trims and lowercases the text, so `Alpha` becomes `alpha`. If a value is
   wrong, the search stops here and the API returns a 400 error.
4. **The service counts all the matches.** If the page is past the last result, it skips the next step.
5. **The repository gets one page.** MongoDB filters, sorts and returns only the products for this page.
6. **The reply goes back.** Each product is turned into a `ProductResponse`, which leaves out the private fields.
7. **The page shows the results.** If you have already started a newer search, this reply is ignored.

## Backend files

All of these are in `backend/src/main/java/com/example/productsearch/`.

| File                                 | What it does                                                            |
| ------------------------------------ | ----------------------------------------------------------------------- |
| `ProductSearchApplication`           | Starts the API                                                          |
| `controller/ProductSearchController` | Has the one address, `/api/products/search`                             |
| `service/ProductSearchService`       | Gets the total and the products, then builds the reply                  |
| `repository/ProductSearchRepository` | Builds and runs the MongoDB queries                                     |
| `model/Product`                      | One product as saved in MongoDB, and the two indexes                    |
| `model/Category`                     | The three categories                                                    |
| `model/ValidSearch`                  | Checks and cleans the values, and holds the limits                      |
| `dto/SearchRequest`                  | The values from the URL, with defaults for missing ones                 |
| `dto/SearchResponse`                 | The full reply: products, page, size and totals                         |
| `dto/ProductResponse`                | One product in the reply                                                |
| `exception/InvalidSearchException`   | Thrown when a value is wrong                                            |
| `exception/ApiExceptionHandler`      | Turns a wrong value into a 400 error, and a database failure into a 503 |
| `seed/ProductSeeder`                 | Adds the 50,007 products when the API starts for the first time         |

Two more files set things up: `backend/pom.xml` lists the libraries, and `backend/src/main/resources/application.yaml` has
the database address.

## Frontend files

These are in `frontend/src/`.

| File                  | What it does                                                    |
| --------------------- | --------------------------------------------------------------- |
| `main.tsx`            | Starts the page and loads Bootstrap                             |
| `App.tsx`             | The search box, the category list and the error message         |
| `SearchResults.tsx`   | The results table and the Previous and Next buttons             |
| `useProductSearch.ts` | Sends the request when the search changes, and ignores old ones |
| `api.ts`              | Calls the API and turns failures into clear messages            |

While you develop, Vite sends every `/api` request to the backend on port 8080. This is set in `frontend/vite.config.ts`.

## Parts worth a closer look

### "Starts with" search

In `ProductSearchRepository`. MongoDB keeps the names in order, like a dictionary, so all names that start with `alpha` are
next to each other. The search starts at `alpha` and stops before `alphb`.

`nextPrefix` works out where to stop by moving the last character one step forward:

| Search text | Start at | Stop before |
| ----------- | -------- | ----------- |
| `alpha`     | `alpha`  | `alphb`     |
| `a+b`       | `a+b`    | `a+c`       |

If the last character is already the highest one there is, it is dropped and the one before it moves instead.

### Two names for each product

In `Product`. `name` is what people see, such as `Alpha Drill`. `nameKey` is the same name in lowercase, and it is used for
searching and sorting. This is why capital letters don't matter.

### Two indexes

In `Product`. One index is for searching all categories, and the other is for a single category. The fields we filter by
come first and the fields we sort by come last, so MongoDB can read the results already in order.

### Missing and blank values

In `SearchRequest`. `page` and `size` are kept as text until they are checked. As numbers, a blank `page=` would look the
same as a missing one. A missing value gets the default, and a blank one is an error.

### Old replies

In `useProductSearch.ts`. A new search cancels the one before it. Each result also remembers which search it belongs to, so
the page knows whether it is still waiting for the current one.

## Tests

| File                                        | What it checks                                                  | Needs              |
| ------------------------------------------- | --------------------------------------------------------------- | ------------------ |
| `backend/src/test/.../ValidSearchTest`      | Trimming, limits and wrong values                               | Nothing            |
| `backend/src/test/.../ProductSearchApiTest` | The whole API: results, order, paging, errors and index use     | Docker             |
| `frontend/src/App.test.tsx`                 | Waiting, paging, old replies, errors and Retry, with a fake API | Nothing            |
| `frontend/e2e/search.spec.ts`               | The real page in Chrome, with the real API                      | Chrome and MongoDB |

## Where to change things

| To change                | Go to                                                                        |
| ------------------------ | ---------------------------------------------------------------------------- |
| The largest page or size | `ValidSearch`; for the page, also `MAX_PAGE` in `api.ts`                     |
| The default page or size | `SearchRequest`; the page always sends its own size, `PAGE_SIZE` in `api.ts` |
| The 300 ms wait          | `DEBOUNCE_MS` in `App.tsx`                                                   |
| The categories           | `Category`, `CATEGORIES` in `api.ts` and the error message in `ValidSearch`  |
| The sample products      | `ProductSeeder`, then remove the old data with `docker compose down -v`      |
| The database address     | The `MONGODB_URI` environment variable                                       |
