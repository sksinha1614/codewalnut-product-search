# Product search

A small app to search a catalog of 50,007 products by name and category. It has a Spring Boot API, a React page and a
MongoDB database.

It follows the search requirements of the
[SearchHub spec](https://github.com/CW-Codewalnut/codewalnut-catalog-greenfield/blob/main/docs/SPEC.md). Login, admin
features and deployment are left out, as the exercise asked. The API has no login, so run it only on your own machine.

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

## The API

`GET /api/products/search?q=alpha&category=TOOLS&page=0&size=2`

| Parameter  | Default        | Allowed values                                         |
| ---------- | -------------- | ------------------------------------------------------ |
| `q`        | any name       | Start of the product name, up to 80 characters         |
| `category` | all categories | `TOOLS`, `OFFICE` or `ELECTRONICS`, in capital letters |
| `page`     | 0              | 0 to 1000 (0 is the first page)                        |
| `size`     | 20             | 1 to 100                                               |

- Capital letters and outer spaces in `q` don't matter.
- A wrong value returns 400 with the reason. If the database is down, the API returns 503.
- When typing a URL by hand, write `+` as `%2B`, because a plain `+` means a space.

## How it works

`Controller → Service → Repository → MongoDB`

- **Checking input:** `ValidSearch` checks and cleans every value before the search runs.
- **Searching:** MongoDB does the filtering, sorting, paging and counting. The API never loads the whole catalog.
- **"Starts with" search:** it looks for names in a range, starting at the typed text. There is no regex, so `.*` is just
  text and doesn't match everything.
- **Indexes:** there are two, one for all categories and one for a single category. A test checks that MongoDB uses them.
- **Fast typing:** the page waits 300 ms after the last key before searching, and ignores replies to older searches.

## Choices and limits

- The spec doesn't give prices for five of its seven products, or details for the 50,000 generated ones, so I chose
  them. Every 10th generated product is hidden, which leaves 45,006 that can be found.
- With 20 products per page, a search for everything has 2,251 pages, but the API stops at page 1000. There, the page
  turns off Next and suggests narrowing the search.
- Every search counts all the matches to show an exact total, and later pages take a little longer. That's fine for this
  size, but a much larger catalog would need a different way of paging.

## How I used AI

I used Claude Code to write the code, the tests and this README. I went through the backend with it and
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
- stopping MongoDB while the API was running. It returned 503 and recovered when MongoDB came back;
- timing 60 searches of each kind on one Windows laptop. For a search with no filters, 95% took 21 ms or less. The spec's
  goal is 200 ms.

There are no automated browser tests. The Chrome check was a separate script that isn't in this repository.
