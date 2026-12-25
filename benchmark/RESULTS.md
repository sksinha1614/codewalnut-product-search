# Speed test results

Measured on 26 December 2026 with [benchmark.mjs](benchmark.mjs), on one laptop.

- **Laptop:** AMD Ryzen 7 8840HS, 24 GB RAM (20 GB usable), Windows 11
- **Versions:** Java 21.0.12.1, MongoDB 7.0.50 in Docker 29.8.0, Node 24.14.1
- **Commit:** `1324130`
- **Data:** 50,007 products, 45,006 of them active
- **How:** the API was started with `mvn spring-boot:run`. Each search ran 5 times to warm up, then 60 times one after
  another. The time includes reading the JSON reply. The script also checked every total and row count.

p50 means half of the requests were this fast or faster. p95 means the same for 95% of them.

| Run | Search | Total | Rows | p50 (ms) | p95 (ms) | Max (ms) |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | item | 45000 | 20 | 14.7 | 17.4 | 19.1 |
| 1 | item + TOOLS | 15000 | 20 | 8.7 | 10.5 | 10.9 |
| 1 | all, first page | 45006 | 100 | 15.6 | 17.9 | 18.5 |
| 1 | all, page 450 | 45006 | 6 | 27.5 | 32.3 | 36.7 |
| 1 | all, page 1000 | 45006 | 0 | 13.7 | 16.6 | 18.8 |
| 2 | item | 45000 | 20 | 17.3 | 33.2 | 39.2 |
| 2 | item + TOOLS | 15000 | 20 | 10.4 | 12.8 | 14.1 |
| 2 | all, first page | 45006 | 100 | 17.1 | 21.2 | 25.2 |
| 2 | all, page 450 | 45006 | 6 | 27.6 | 32.8 | 42.2 |
| 2 | all, page 1000 | 45006 | 0 | 14.1 | 16.7 | 17.7 |
| 3 | item | 45000 | 20 | 15.3 | 18.6 | 19.4 |
| 3 | item + TOOLS | 15000 | 20 | 9.5 | 11.8 | 16.9 |
| 3 | all, first page | 45006 | 100 | 16.6 | 19.9 | 22.7 |
| 3 | all, page 450 | 45006 | 6 | 26.8 | 33.3 | 44.7 |
| 3 | all, page 1000 | 45006 | 0 | 14.4 | 17.7 | 18.9 |

## What this shows

- Every p95 is below the spec's goal of 200 ms. The highest is 33.3 ms.
- **Page 450 is the slowest**, because MongoDB walks past 45,000 results to reach the last 6.
- **Page 1000 is faster than page 450** only because it is past the last result. The API sees that from the total and
  skips the second query, so this time is mostly counting.

MongoDB's `explain()` shows how much each page query reads:

| Search | Index entries read | Products read | Rows |
| --- | --- | --- | --- |
| item | 20 | 20 | 20 |
| item + TOOLS | 20 | 20 | 20 |
| all, first page | 100 | 100 | 100 |
| all, page 450 | 45,006 | 6 | 6 |
| all, page 1000, if it were not skipped | 45,006 | 0 | 0 |

These numbers are for the page query only. Every search also counts all its matches.
