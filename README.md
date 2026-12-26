# Product search

A small app to search a catalog of 50,007 products by name and category. It has a Spring Boot API, a React page and a
MongoDB database.

It follows the search requirements of the
[SearchHub spec](https://github.com/CW-Codewalnut/codewalnut-catalog-greenfield/blob/main/docs/SPEC.md). Login, admin
features and deployment are left out, as the exercise asked. The API has no login, so run it only on your own machine.

**Contents:** [Tools](#tools) · [How to run](#how-to-run) · [Tests](#how-to-run-the-tests) ·
[Speed test](#how-to-test-the-speed) · [API](#the-api) · [Folders](#folders) · [How it works](#how-it-works) ·
[Data](#the-data) · [Limits](#choices-and-limits) · [AI use](#how-i-used-ai)

**Full documentation:** read the manual [on GitHub](docs/Product-Search-Manual.md) or as a
[PDF](docs/Product-Search-Manual.pdf). It explains the design, every file, the tests and how to fix common problems.

## Tools

| Part     | Built with                                | Tested with             |
| -------- | ----------------------------------------- | ----------------------- |
| Backend  | Java 21, Spring Boot 4                    | JUnit, Testcontainers   |
| Database | MongoDB 7 in Docker                       | A real MongoDB in tests |
| Frontend | React 19, TypeScript, Bootstrap 5, Vite 8 | Vitest, Playwright      |

## How to run

You need Java 21 or newer, Maven 3.9+, Node 24+ and Docker. Ports 27018, 8080 and 5173 must be free.

**1. Start MongoDB**, from the project folder:

```sh
docker compose up -d --wait
```

**2. Start the API**, in the same terminal:

```sh
cd backend
mvn spring-boot:run
```

The first start adds the products, which takes a few seconds.

**3. Start the page**, in a second terminal from the project folder:

```sh
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173 and try `alpha`, `A+B` or `.*`.

To remove the database and its data, run `docker compose down -v`.

## How to run the tests

Run each from the project folder. The backend tests need Docker, because they start their own temporary MongoDB.

```sh
mvn -f backend/pom.xml test
npm --prefix frontend test       # after npm ci
```

Two more tests use the real page in Google Chrome, with the real API and database. Start MongoDB first (step 1 above).
The API and the page start by themselves if they are not already running.

```sh
npm --prefix frontend run test:browser
```

## How to test the speed

With the API running, run this from the project folder:

```sh
node benchmark/benchmark.mjs
```

It checks every reply and prints the times. My results are in [benchmark/RESULTS.md](benchmark/RESULTS.md).

## The API

`GET /api/products/search?q=alpha&category=TOOLS&page=0&size=2`

| Parameter  | Default        | Allowed values                                         |
| ---------- | -------------- | ------------------------------------------------------ |
| `q`        | any name       | Start of the product name, up to 80 characters         |
| `category` | all categories | `TOOLS`, `OFFICE` or `ELECTRONICS`, in capital letters |
| `page`     | 0              | 0 to 1000 (0 is the first page)                        |
| `size`     | 20             | 1 to 100                                               |

The reply:

```json
{
  "items": [
    { "id": "FIX-001", "name": "Alpha Drill", "category": "TOOLS", "priceCents": 10000 },
    { "id": "FIX-002", "name": "Alpha Drill", "category": "TOOLS", "priceCents": 12000 }
  ],
  "page": 0,
  "size": 2,
  "total": 3,
  "totalPages": 2
}
```

`total` counts all the matches, not just the ones on this page. Prices are in cents, so `10000` is $100.00.

- Capital letters and outer spaces in `q` don't matter.
- Leave out `page` or `size` to get the default. A blank one, like `page=`, is an error.
- A wrong value returns 400 with the reason. If the database is down, the API returns 503.
- When typing a URL by hand, write `+` as `%2B`, because a plain `+` means a space.

## Folders

```text
backend/              The search API
  src/main/java/com/example/productsearch/
    controller/       Receives the request
    service/          Puts the reply together
    repository/       Runs the MongoDB queries
    model/            Product, Category and the checked search
    dto/              The shape of the request and the reply
    exception/        Turns errors into clear replies
    seed/             Adds the sample products
  src/test/           Backend tests
frontend/
  src/                The React page and its tests
  e2e/                Browser tests
benchmark/            Speed test and its results
docs/                 The manual
compose.yaml          Starts MongoDB
```

## How it works

```mermaid
flowchart LR
    Page[React page] --> Controller --> Service --> Repository --> MongoDB[(MongoDB)]
```

- **Checking input:** `ValidSearch` checks and cleans every value before the search runs.
- **Searching:** MongoDB does the filtering, sorting, paging and counting. The API never loads the whole catalog.
- **"Starts with" search:** it looks for names in a range. For `alpha`, the range starts at `alpha` and stops before
  `alphb`. There is no regex, so `.*` is just text and doesn't match everything.
- **Indexes:** there are two, one for all categories and one for a single category. A test checks that MongoDB uses them.
- **Fast typing:** the page waits 300 ms after the last key before searching, and ignores replies to older searches.

## The data

`ProductSeeder` adds 50,007 products to MongoDB when the API starts for the first time. Nothing is downloaded or imported.

- **7 products come from the spec**, such as `Alpha Drill` and `A+B Adapter`. The spec doesn't give prices for five of
  them, so I chose those.
- **50,000 products are generated in a loop.** The spec doesn't describe them in detail, so I used simple rules based on
  the item number:

| Field    | Rule                                                  | Item 1       |
| -------- | ----------------------------------------------------- | ------------ |
| ID       | `ITEM-` and the number                                | `ITEM-00001` |
| Name     | `Item` and the number                                 | `Item 00001` |
| Category | Takes turns between the three categories              | `OFFICE`     |
| Price    | A small formula, from $1.00 to about $500             | $1.37        |
| Hidden   | Every 10th product, to test that hidden ones stay out | No           |

Nothing is random, so everyone gets the same data and the tests can check exact results. With the hidden products left
out, a search can find 45,006 of them.

## Choices and limits

- With 20 products per page, a search for everything has 2,251 pages, but the API stops at page 1000. There, the page
  turns off Next and suggests narrowing the search.
- Every search counts all the matches to show an exact total. This takes longer as the catalog grows.
- Later pages are slower, because MongoDB has to walk past all the earlier results. A much larger catalog could use
  **cursor paging**: the page sends the name and ID of the last product it showed, and MongoDB continues from there. Every
  page is then equally fast, but you can only go to the next page, not jump straight to page 50.
- If a page is past the last result, the API skips the second query and returns an empty list.

## How I used AI

I used Claude Code to write the code, the tests, this README and the manual. I went through the backend with it and
asked for these changes:

- keep a separate folder for each part of the backend (`controller`, `service`, `repository`, `model`, `dto` and so on),
  as company projects usually do;
- use the simplest code that works;
- collect the search values in one request object with `@ModelAttribute`, instead of separate parameters;
- use clearer class names, and one method instead of two for checking the input;
- keep only the tests that the spec asks for.

These checks were run with Claude Code:

- all the tests, with a real MongoDB and all 50,007 products for the backend;
- removing the code that ignores older replies, to make sure the tests notice. Two of them failed, as they should;
- using the page in Chrome, including by keyboard and at phone size. This found a bug where the paging buttons lost
  keyboard focus, which is now fixed and tested;
- running the two automated browser tests three times each;
- stopping MongoDB while the API was running. It returned 503 and recovered when MongoDB came back;
- timing five kinds of search on one Windows laptop, three times each. In every run, 95% of the requests took 34 ms or
  less. The spec's goal is 200 ms.
