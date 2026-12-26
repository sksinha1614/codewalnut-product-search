# Product Search: technical documentation

A Spring Boot API, a MongoDB database and a React page for searching 50,007 products by name and category.

This page is also available as a [PDF](Product-Search-Manual.pdf).

**Contents**

- [1. Overview](#1-overview)
- [2. Getting started](#2-getting-started)
- [3. Architecture](#3-architecture)
- [4. API reference](#4-api-reference)
- [5. Backend](#5-backend)
- [6. Frontend](#6-frontend)
- [7. Testing](#7-testing)
- [8. Performance](#8-performance)
- [9. Decisions and limits](#9-decisions-and-limits)
- [10. Troubleshooting](#10-troubleshooting)

## 1. Overview

Product Search finds products by the start of their name. It can also show one category at a time.

### Features

- Search by the start of a name, and filter by category
- Exact totals, with Previous and Next buttons
- Results in the same order every time
- One request after you stop typing, and late replies are ignored
- Clear messages for wrong input and server errors

![Search results for alpha in TOOLS](images/search.png)

_Figure 1. Searching for "alpha" in the TOOLS category._

### Built with

| Part     | Tools                                     | Tested with                 |
| -------- | ----------------------------------------- | --------------------------- |
| Backend  | Java 21, Spring Boot 4                    | JUnit, Testcontainers       |
| Database | MongoDB 7 in Docker                       | A real MongoDB in the tests |
| Frontend | React 19, TypeScript, Bootstrap 5, Vite 8 | Vitest, Playwright          |

### Scope

The project follows the search requirements of the [SearchHub spec](https://github.com/CW-Codewalnut/codewalnut-catalog-greenfield/blob/main/docs/SPEC.md). Login, admin features and deployment are left out, as the exercise asked.

## 2. Getting started

Three commands start the database, the API and the page. Run them all from the project folder.

### Requirements

| Tool          | Version            | Used for                                 |
| ------------- | ------------------ | ---------------------------------------- |
| Java          | 21 or newer        | The API                                  |
| Maven         | 3.9 or newer       | Building and starting the API            |
| Node          | 24 or newer        | The page and the speed test              |
| Docker        | Any recent version | MongoDB, so you don't need to install it |
| Google Chrome | Any recent version | Only the browser tests                   |

Ports 27018 (MongoDB), 8080 (API) and 5173 (page) must be free.

### Run the project

#### 1. Start MongoDB

```sh
docker compose up -d --wait
```

#### 2. Start the API

```sh
mvn -f backend/pom.xml spring-boot:run
```

The first start adds the products, which takes a few seconds. The API is ready when you see `Started ProductSearchApplication`.

#### 3. Start the page, in a second terminal

```sh
npm --prefix frontend ci
npm --prefix frontend run dev
```

#### 4. Check that it works

Open [http://localhost:5173](http://localhost:5173). You should see "45,006 products found". Type `alpha`, and you should see 4 products.

**Important:** The API has no login, so run it only on your own machine.

### Stop the project

Press `Ctrl + C` in both terminals, then stop MongoDB:

```sh
docker compose stop
```

To delete the database and its data as well, run `docker compose down -v`.

### Configuration

Set the `MONGODB_URI` environment variable to use another database. The default is:

```text
mongodb://localhost:27018/catalog?serverSelectionTimeoutMS=3000
```

The last part makes the API give up after 3 seconds if MongoDB is down. MongoDB's own default is 30 seconds, so keep this part if you change the address.

### All commands

| To do this                  | Run this                                 |
| --------------------------- | ---------------------------------------- |
| Start MongoDB               | `docker compose up -d --wait`            |
| Start the API               | `mvn -f backend/pom.xml spring-boot:run` |
| Install the page's packages | `npm --prefix frontend ci`               |
| Start the page              | `npm --prefix frontend run dev`          |
| Run the backend tests       | `mvn -f backend/pom.xml test`            |
| Run the page tests          | `npm --prefix frontend test`             |
| Run the browser tests       | `npm --prefix frontend run test:browser` |
| Run the speed test          | `node benchmark/benchmark.mjs`           |
| Stop MongoDB                | `docker compose stop`                    |
| Delete the database         | `docker compose down -v`                 |

## 3. Architecture

A request passes through the page, the API and the database. Each part has one job.

```mermaid
flowchart LR
    Page["React page<br/>port 5173"] --> Controller["Controller<br/>checks input"]
    subgraph API["Spring Boot API, port 8080"]
        Controller --> Service["Service<br/>builds the reply"] --> Repository["Repository<br/>runs queries"]
    end
    Repository --> MongoDB[("MongoDB<br/>port 27018")]
```

_Figure 2. The path of a request. The reply goes back the same way._

MongoDB does the filtering, sorting, counting and paging. The API never loads the whole catalog.

### One search, step by step

You type `Alpha` and choose `TOOLS`.

1. **The page waits** 300 ms after the last key, so fast typing doesn't send a request for every letter.
2. **The controller receives the request.** Anything missing gets its default: page 0 and size 20.
3. **The values are checked and cleaned.** `Alpha` becomes `alpha`. A wrong value stops here with a 400 error.
4. **MongoDB counts all the matches.** If the page is past the last result, the next step is skipped.
5. **MongoDB returns one page** of products, already filtered and sorted.
6. **The reply goes back** without the private fields.
7. **The page shows the results.** If a newer search has already started, this reply is ignored.

### Folders

| Folder             | What is in it                        |
| ------------------ | ------------------------------------ |
| `backend/src/main` | The search API                       |
| `backend/src/test` | The backend tests                    |
| `frontend/src`     | The React page and its tests         |
| `frontend/e2e`     | The browser tests                    |
| `benchmark`        | The speed test and its results       |
| `docs`             | The documentation                    |
| `compose.yaml`     | A file that starts MongoDB in Docker |

## 4. API reference

The API has one address. It needs no login, and it never returns hidden products.

```http
GET http://localhost:8080/api/products/search
```

### Parameters

All of them are optional.

| Name       | Default        | Allowed values                                         |
| ---------- | -------------- | ------------------------------------------------------ |
| `q`        | Any name       | The start of the product name, up to 80 characters     |
| `category` | All categories | `TOOLS`, `OFFICE` or `ELECTRONICS`, in capital letters |
| `page`     | 0              | A whole number from 0 to 1000. 0 is the first page     |
| `size`     | 20             | A whole number from 1 to 100                           |

- Capital letters and outer spaces in `q` don't matter.
- A blank `q` or `category` means "any". A blank `page` or `size` is an error.
- Results are sorted by name, then by ID.

**Note:** In a URL, a plain `+` means a space. To search for A+B, write `q=A%2BB`.

### Example

```http
GET /api/products/search?q=alpha&category=TOOLS&page=0&size=2
```

```json
{
  "items": [
    {
      "id": "FIX-001",
      "name": "Alpha Drill",
      "category": "TOOLS",
      "priceCents": 10000
    },
    {
      "id": "FIX-002",
      "name": "Alpha Drill",
      "category": "TOOLS",
      "priceCents": 12000
    }
  ],
  "page": 0,
  "size": 2,
  "total": 3,
  "totalPages": 2
}
```

| Field          | Meaning                                                                         |
| -------------- | ------------------------------------------------------------------------------- |
| `items`        | The products on this page. Empty if nothing matches or the page is past the end |
| `priceCents`   | The price in US cents, so 10000 is $100.00                                      |
| `page`, `size` | The page and size you asked for                                                 |
| `total`        | How many products match, on all the pages together                              |
| `totalPages`   | How many pages there are. 0 if nothing matches                                  |

### Errors

```json
{
  "title": "Bad Request",
  "status": 400,
  "detail": "page must be a whole number from 0 to 1000"
}
```

| Status | When                                            | Message in `detail`                           |
| ------ | ----------------------------------------------- | --------------------------------------------- |
| 400    | `page` is blank, wrong or out of range          | page must be a whole number from 0 to 1000    |
| 400    | `size` is blank, wrong or out of range          | size must be a whole number from 1 to 100     |
| 400    | `q` is too long                                 | q must be at most 80 characters               |
| 400    | `category` is unknown or not in capital letters | category must be TOOLS, OFFICE or ELECTRONICS |
| 503    | The database can't be reached                   | Search is temporarily unavailable             |

## 5. Backend

The backend is a small Spring Boot API. Each class has one job, in a folder named after it.

### Classes

| Folder     | Class                               | What it does                                                            |
| ---------- | ----------------------------------- | ----------------------------------------------------------------------- |
| controller | `ProductSearchController`           | Receives requests to `/api/products/search`                             |
| service    | `ProductSearchService`              | Gets the total and the products, then builds the reply                  |
| repository | `ProductSearchRepository`           | Builds and runs the MongoDB queries                                     |
| model      | `Product`                           | One product as saved in MongoDB, and the two indexes                    |
| model      | `Category`                          | The three categories                                                    |
| model      | `ValidSearch`                       | Checks and cleans the values, and holds the limits                      |
| dto        | `SearchRequest`                     | The values from the URL, with defaults for missing ones                 |
| dto        | `SearchResponse`, `ProductResponse` | The reply, and one product inside it                                    |
| exception  | `InvalidSearchException`            | Thrown when a value is wrong                                            |
| exception  | `ApiExceptionHandler`               | Turns a wrong value into a 400 error, and a database failure into a 503 |
| seed       | `ProductSeeder`                     | Adds the sample products on the first start                             |

### Checking the input

`SearchRequest` keeps the values exactly as typed and fills in the missing ones. `ValidSearch.from` then checks them. The service and the repository only ever see a valid search.

`page` and `size` stay as text until they are checked. As numbers, a blank `page=` would look the same as a missing one.

### Searching by the start of a name

MongoDB keeps the names in order, like a dictionary, so all names that start with `alpha` are next to each other. The search starts at `alpha` and stops before `alphb`. The method `nextPrefix` finds where to stop, by moving the last character one step forward.

| Search text | Start at | Stop before |
| ----------- | -------- | ----------- |
| `alpha`     | `alpha`  | `alphb`     |
| `a+b`       | `a+b`    | `a+c`       |

If the last character is already the highest one there is, it is dropped and the one before it moves instead.

This is the code:

```java
private static String nextPrefix(String prefix) {
    if (prefix.isEmpty()) {
        return null; // nothing comes after this prefix
    }
    int last = prefix.codePointBefore(prefix.length());
    String rest = prefix.substring(0, prefix.length() - Character.charCount(last));

    if (last == Character.MAX_CODE_POINT) {
        return nextPrefix(rest); // can't move forward, so try the character before it
    }
    int next = last + 1;
    if (next == Character.MIN_SURROGATE) {
        next = Character.MAX_SURROGATE + 1; // skip numbers that are not real characters
    }
    return rest + Character.toString(next);
}
```

### Database

Products are saved in the `products` collection. One product looks like this:

```json
{
  "_id": "FIX-001",
  "name": "Alpha Drill",
  "nameKey": "alpha drill",
  "category": "TOOLS",
  "priceCents": 10000,
  "active": true
}
```

| Field        | Used for                                |
| ------------ | --------------------------------------- |
| `_id`        | The product's ID, and the second sort   |
| `name`       | Showing the name                        |
| `nameKey`    | Searching and sorting, in small letters |
| `category`   | Filtering                               |
| `priceCents` | Showing the price                       |
| `active`     | Hiding products. "false" means hidden   |

#### Indexes

| Used when searching | Fields, in order                       |
| ------------------- | -------------------------------------- |
| All categories      | `active`, `nameKey`, `_id`             |
| One category        | `active`, `category`, `nameKey`, `_id` |

The fields that must match exactly come first, and the sort fields come last. MongoDB can then read the results already in order.

### Sample data

There are 50,007 products: 7 from the spec, such as Alpha Drill, and 50,000 generated in a loop. Nothing is random, so the tests can check exact results.

| Field    | Rule for generated products               | Item 1     |
| -------- | ----------------------------------------- | ---------- |
| ID       | `ITEM-` and the number                    | ITEM-00001 |
| Name     | "Item" and the number                     | Item 00001 |
| Category | Takes turns between the three categories  | OFFICE     |
| Price    | A small formula, from $1.00 to about $500 | $1.37      |
| Hidden   | Every 10th product                        | No         |

A search can find 45,006 products, because the other 5,001 are hidden. The spec gives no prices for five of its products, so those were chosen for this project.

## 6. Frontend

The frontend is one React page, written in TypeScript and styled with Bootstrap.

### Files

| File in `frontend/src` | What it does                                                       |
| ---------------------- | ------------------------------------------------------------------ |
| `main.tsx`             | Starts the page and loads Bootstrap                                |
| `App.tsx`              | The search box, the category list and the error message            |
| `SearchResults.tsx`    | The results table and the Previous and Next buttons                |
| `useProductSearch.ts`  | Sends the request when the search changes, and ignores old replies |
| `api.ts`               | Calls the API and turns failures into clear messages               |

### How the page behaves

| When you                     | The page                                                                 |
| ---------------------------- | ------------------------------------------------------------------------ |
| Type a name                  | Waits 300 ms after the last key, then searches                           |
| Press Enter                  | Searches at once                                                         |
| Change the name or category  | Goes back to the first page                                              |
| Click Previous or Next       | Loads that page. The old results stay on screen, faded, until it arrives |
| Search for something unknown | Shows "No products found"                                                |
| Search while the API is down | Shows an error with a Retry button                                       |

![The error message with a Retry button](images/error.png)

_Figure 3. If the search fails, the page says so and offers Retry._

### Ignoring old replies

If you type fast, an older search can finish after a newer one. Showing its results would be wrong, so a new search cancels the one before it. If an old reply arrives anyway, it is ignored.

### Connecting to the API

The page calls addresses that start with `/api`. During development, Vite passes them on to port 8080. This is set in `frontend/vite.config.ts`.

## 7. Testing

There are 49 tests in four groups, from small checks to the whole app in a real browser.

| Group        | Tests | What it uses                                     |
| ------------ | ----- | ------------------------------------------------ |
| Input checks | 18    | Only the checking code                           |
| API          | 21    | The API with a real MongoDB and all the products |
| React page   | 8     | The page in a simulated browser, with a fake API |
| Browser      | 2     | Chrome, the page, the API and MongoDB            |

### Run the tests

```sh
# Input checks and API. Needs Docker
mvn -f backend/pom.xml test

# React page
npm --prefix frontend test

# Browser. Needs Chrome, and MongoDB must be running
docker compose up -d --wait
npm --prefix frontend run test:browser
```

The API tests start their own temporary MongoDB, so they never touch your data. The browser tests start the API and the page if they are not already running.

### What the tests check

#### Input checks

Trimming, small letters, the limits, unknown categories, and values that are not plain numbers, such as a blank, `abc` or `0x10`.

#### API

Defaults, filters, order, paging and errors. Hidden products and private fields stay out, and `A+B` and `.*` are plain text. One test checks that MongoDB uses an index.

#### React page

Loading, no results, errors with Retry, one request after typing stops, old replies, paging and keyboard focus.

#### Browser

1. **Filters and paging.** Go to page 2, choose TOOLS, go to page 2 again and search "alpha". The page resets each time, and the right products appear in order.
2. **Late reply and error.** An older search finishes after a newer one, and the newer results stay. Then a search fails with a 503, and Retry brings the results back. Only the 503 reply is fake.

### Requirements and their tests

The spec lists what a finished project must show. These are the search items, with the test that proves each one. A1, A2 and A10 are about login and admin, so they don't apply.

| Spec | What must happen                                                                                                                  | Proved by           |
| ---- | --------------------------------------------------------------------------------------------------------------------------------- | ------------------- |
| A3   | " ALPHA " in TOOLS finds FIX-001, FIX-002 and FIX-003 in order, and never the hidden FIX-004                                      | API                 |
| A4   | `A+B` finds only FIX-005, and `.*` finds nothing                                                                                  | API                 |
| A5   | "alpha" in OFFICE finds FIX-007, and an unknown category gives a 400                                                              | API, Input checks   |
| A6   | Paging returns the right products and totals, also past the last page                                                             | API                 |
| A7   | Wrong values give a 400. No matches gives a total of 0                                                                            | API, Input checks   |
| A8   | MongoDB does the work, using an index, on all 50,007 products                                                                     | API                 |
| A9   | Search, paging and no results work on the page. Typing is debounced, the latest search wins, and a new filter goes back to page 1 | React page, Browser |

## 8. Performance

In every run, 95% of the requests took 34 ms or less. The spec's goal is 200 ms.

| Search       | Page / size |  Total | Rows |  p50 (ms) |  p95 (ms) | Slowest (ms) |
| ------------ | ----------: | -----: | ---: | --------: | --------: | -----------: |
| item         |      0 / 20 | 45,000 |   20 | 14.7–17.3 | 17.4–33.2 |         39.2 |
| item + TOOLS |      0 / 20 | 15,000 |   20 |  8.7–10.4 | 10.5–12.8 |         16.9 |
| All products |     0 / 100 | 45,006 |  100 | 15.6–17.1 | 17.9–21.2 |         25.2 |
| All products |   450 / 100 | 45,006 |    6 | 26.8–27.6 | 32.3–33.3 |         44.7 |
| All products |  1000 / 100 | 45,006 |    0 | 13.7–14.4 | 16.6–17.7 |         18.9 |

p50 means half of the requests were this fast or faster. p95 means the same for 95% of them. Both columns show the lowest and highest of three runs.

### What this shows

- **Page 450 is the slowest.** MongoDB walks past 45,000 results to reach the last 6.
- **Page 1000 is quick only because it is past the last result.** The API sees that from the total and skips the second query.

### How much MongoDB reads

| Page query               | Index entries read | Products read | Rows |
| ------------------------ | -----------------: | ------------: | ---: |
| item                     |                 20 |            20 |   20 |
| item + TOOLS             |                 20 |            20 |   20 |
| All products, first page |                100 |           100 |  100 |
| All products, page 450   |             45,006 |             6 |    6 |

These numbers come from running MongoDB's `explain()` by hand. They leave out the count that every search also does.

### How it was measured

Each search ran 5 times to warm up, then 60 times one after another, including reading the JSON. This was done three times. The script also checks every total and row count.

| Item         | Details                                      |
| ------------ | -------------------------------------------- |
| **Laptop**   | AMD Ryzen 7 8840HS, 24 GB RAM, Windows 11    |
| **Versions** | Java 21.0.12.1, MongoDB 7.0.50, Node 24.14.1 |
| **Commit**   | `1324130`                                    |

To run it yourself, start the API and run `node benchmark/benchmark.mjs`. Every run is listed in [benchmark/RESULTS.md](../benchmark/RESULTS.md).

## 9. Decisions and limits

The spec set most of the behavior. These are the choices that had a real alternative.

| Decision                        | Other option                 | Why                                                                                                       |
| ------------------------------- | ---------------------------- | --------------------------------------------------------------------------------------------------------- |
| A range for "starts with"       | A regex such as `^alpha`     | Characters like `+` and `.*` stay plain text. The spec also says not to build a regex from raw user input |
| Page numbers                    | Cursor paging                | The spec asks for page numbers, and deep pages are still fast enough for this catalog                     |
| A total for every search        | An estimate, or no total     | The spec asks for an exact total. It costs one count per search                                           |
| `page` and `size` read as text  | Reading them as numbers      | As numbers, a blank value looks the same as a missing one                                                 |
| A saved lowercase name          | Ignoring case in every query | One simple index then works for both searching and sorting                                                |
| A real MongoDB in the API tests | A fake repository            | A fake one can't catch a wrong filter, order or index                                                     |

### Limits

- The API stops at page 1000. With 20 products per page, a search for everything has 2,251 pages, so the page turns off Next there and suggests narrowing the search.
- Every search counts all the matches, which takes longer as the catalog grows.
- Later pages are slower, because MongoDB walks past all the earlier results.

### If the catalog grows much larger

Cursor paging would help. The page sends the name and ID of the last product it showed, and MongoDB continues from there. Deep pages then cost about the same as the first one, but you can only move to the next page, not jump to page 50.

### Use of AI

Claude Code was used to write the code, the tests and this document. The README lists the changes that were asked for and the checks that were run.

## 10. Troubleshooting

Most problems come from MongoDB not running. Start it first, then try again.

```sh
docker compose up -d --wait
```

| What you see                                          | Cause and fix                                                                                                            |
| ----------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| "Search is temporarily unavailable"                   | The API can't reach MongoDB. Start MongoDB, then click Retry.                                                            |
| The API stops soon after starting                     | It needs MongoDB at the start. Start MongoDB, then start the API again.                                                  |
| The page opens, but every search fails                | The API may not be running. Start it with `mvn -f backend/pom.xml spring-boot:run`.                                      |
| "Port 8080 was already in use"                        | Often another copy of the API is running. Stop it with `Ctrl + C` in its terminal.                                       |
| "Process from config.webServer was not able to start" | In the browser tests, this usually means the API is running but MongoDB is not. Start MongoDB, then run the tests again. |
| The backend tests can't find Docker                   | The API tests start a temporary MongoDB. Start Docker Desktop, wait until it is ready, and try again.                    |
| `q=A+B` in a URL finds nothing                        | A plain `+` means a space in a URL. Write `q=A%2BB`. The search page does this for you.                                  |

### Start again with fresh data

**Important:** This deletes the database. The API adds the products again the next time it starts.

```sh
docker compose down -v
docker compose up -d --wait
```
