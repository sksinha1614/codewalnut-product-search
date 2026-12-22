# Product search

A Spring Boot API and React page for searching a catalog of 50,007 products by name prefix and category.
It covers only the search requirements of the
[SearchHub spec](https://github.com/CW-Codewalnut/codewalnut-catalog-greenfield/blob/main/docs/SPEC.md).
Login, admin features and deployment are left out, so the API is open and should only be run locally.

## Run it

You need Java 21+, Maven 3.9+, Node 24+ and Docker. Ports 27018, 8080 and 5173 must be free.

```sh
docker compose up -d --wait      # MongoDB

cd backend                       # API on http://localhost:8080
mvn spring-boot:run

cd frontend                      # in a second terminal: page on http://localhost:5173
npm ci
npm run dev
```

The first start seeds the catalog, which takes a few seconds. `docker compose down -v` removes it.

## Test it

```sh
cd backend && mvn test           # needs Docker; starts its own MongoDB
cd frontend && npm test
```

## API

`GET /api/products/search?q=alpha&category=TOOLS&page=0&size=2`

| Parameter  | Default | Rule                                                                      |
| ---------- | ------- | ------------------------------------------------------------------------- |
| `q`        | empty   | Name prefix, trimmed and case-insensitive, up to 80 characters            |
| `category` | empty   | `TOOLS`, `OFFICE` or `ELECTRONICS` (case-sensitive); empty means all      |
| `page`     | 0       | 0 to 1000                                                                 |
| `size`     | 20      | 1 to 100                                                                  |

Invalid input returns 400 with the reason in `detail`. If MongoDB is unreachable, the API returns 503.
In a URL, write `+` as `%2B`, because a plain `+` means a space.

## Design notes

- **Layers.** The controller handles HTTP, the service builds the response, and the repository queries MongoDB.
- **Literal prefix search.** `q=a+b` becomes a range from `a+b` to `a+b` plus the highest Unicode character. There is no
  regex, so special characters need no escaping, and MongoDB reads only the matching part of the index.
- **Indexes.** There is one for searches with a category and one for searches without. Each covers the filter and the
  sort order (`nameKey`, then `_id`). A test checks the query plan: a broad search reads 20 index keys for 20 results.
- **Latest search wins.** The page waits 300 ms after typing, cancels the previous request, and ignores any response
  that does not belong to the current search.
- **Page limit.** The API stops at page 1000, but an unfiltered search has 2,251 pages of 20. At the limit, the page
  disables Next and suggests narrowing the search.
- **Trade-off.** The exact total means counting every match on each request, and deep pages skip over earlier rows. Both
  are fine at this size. A much larger catalog would suit cursor paging and an approximate total.

The spec does not define prices for most fixtures or the content of the generated rows, so those are my choice. Every
tenth generated item is inactive, which leaves 45,006 searchable products.

## AI use and verification

I used Claude Code (Claude Opus 5.6) to write the code, tests and this README. The result was checked by:

- running the backend tests against a real MongoDB with the full catalog, and the frontend tests;
- removing the stale-response check on purpose, which made two frontend tests fail as they should;
- using the running page in Chrome: typing, filtering, paging by keyboard, errors and a phone-sized screen. This exposed
  a bug where the paging buttons lost keyboard focus. It is fixed and has a test;
- stopping MongoDB while the API ran, to see the 503 and the recovery;
- timing 60 sequential requests per query on one Windows laptop, after 20 warm-up requests. An unfiltered search had a
  p95 of 25 ms, against the spec's 200 ms goal.

There are no automated browser tests; the Chrome check was a one-off script that is not in this repository.
