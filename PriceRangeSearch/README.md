# Price Range Search: BST vs. Hash Table

**Data Structures Term Project**  
**Members:** B11427011 黃佑竣 / B11427017 林明辰 / B11427019 郭奇翰

## Overview

This project compares an **Order-Statistic Binary Search Tree (BST)** against a **Separate-Chaining Hash Table** on e-commerce product price data. Both structures store `(price -> count)` pairs, where `count` is the number of order records sharing that exact price.

- **Where BST wins (`rangeCount`):** Because the BST maintains prices in sorted order and augments each node with its `subtreeCount`, a range count query (`low <= price <= high`) requires only two root-to-leaf walks (`countLessOrEqual(high) - countLessThan(low)`), taking $O(h) \approx O(\log n)$ time on average.
- **Where Hash Table wins (`lookup`):** Because the hash table maps prices directly to buckets, single exact-price lookups take $O(1)$ average time, whereas the BST traverses $O(\log n)$ levels. However, because hash tables have no key ordering, answering a range query requires scanning every stored key in $O(n)$ time.

## Dataset

- **Source:** [isabellajimenez/ecommerce-sales-data](https://huggingface.co/datasets/isabellajimenez/ecommerce-sales-data) (`data/ecommerce_sales_34500.csv`)
- **Records:** 34,500 order records (17 columns; we use the `price` column)
- **Price distribution:** 17,274 distinct prices, ranging from `1.01` to `2,930.47` (no missing values)

## Project Structure

```text
PriceRangeSearch/
├── data/
│   └── ecommerce_sales_34500.csv
├── src/
│   ├── Main.java          # Entry point: runs benchmarks, prints summary, exports CSV & PNG charts
│   ├── BST.java           # Augmented Binary Search Tree with subtree counts for O(h) range queries
│   ├── HashTable.java     # Separate-chaining Hash Table with dynamic rehashing (load factor 0.75)
│   ├── DataLoader.java    # CSV reader for the price column
│   └── Benchmark.java     # Benchmark runner, brute-force verifier, CSV writer, and PNG chart generator
├── results/
│   ├── benchmark_results.csv
│   ├── range_query_chart.png
│   └── lookup_chart.png
└── README.md
```

## How to Build and Run

Requires JDK 11+ (tested on OpenJDK 21). From the `PriceRangeSearch/` directory:

```powershell
mkdir -Force bin
javac -d bin src\*.java
java -cp bin Main
```

Running `Main` automatically:
1. Loads `data/ecommerce_sales_34500.csv` and verifies dataset statistics.
2. Runs benchmarks at input sizes `2500`, `5000`, `10000`, and `20000`.
3. Verifies **every** range count (200 random ranges per size) and **every** single-price lookup (2,000 queries per size) against a brute-force linear scan.
4. Repeats each measurement **4 times** and reports the **median**.
5. Exports `results/benchmark_results.csv`, `results/range_query_chart.png`, and `results/lookup_chart.png`.

## Benchmark Results (Median of 4 Repetitions)

| Input Size | Distinct Prices | BST Height | BST Build (ms) | Hash Build (ms) | BST Range (200 queries, µs) | Hash Range (200 queries, µs) | Range Speedup (BST vs Hash) | BST Lookup (2,000 queries, µs) | Hash Lookup (2,000 queries, µs) | Lookup Speedup (Hash vs BST) | BST Memory (KB) | Hash Memory (KB) |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 2,500 | 2,283 | 23 | 0.234 | 0.249 | 52.70 | 2,049.90 | **38.9x** | 251.95 | 128.75 | **1.96x** | 89.2 | 87.4 |
| 5,000 | 4,256 | 26 | 0.427 | 0.216 | 57.50 | 5,524.25 | **96.1x** | 251.05 | 90.90 | **2.76x** | 166.3 | 165.1 |
| 10,000 | 7,465 | 29 | 1.277 | 0.632 | 52.90 | 10,523.60 | **198.9x** | 242.80 | 86.40 | **2.81x** | 295.3 | 297.3 |
| 20,000 | 12,258 | 31 | 2.365 | 1.685 | 64.20 | 15,750.00 | **245.3x** | 313.00 | 129.05 | **2.43x** | 483.4 | 447.1 |

## Charts

### Range Query Performance
![Range Query Performance](results/range_query_chart.png)

### Single Price Lookup Performance
![Single Price Lookup Performance](results/lookup_chart.png)

## Key Findings

1. **Range Queries:** BST outperforms the Hash Table by a huge margin (**38.9x** at `n = 2,500` up to **245.3x** at `n = 20,000`), and the gap grows steadily with input size as Hash Table scales linearly ($O(n)$) while BST stays nearly flat ($O(\log n)$).
2. **Single Price Lookup:** Hash Table consistently beats BST by **~2.0x–2.8x** across all tested sizes due to $O(1)$ average-case hashing versus $O(\log n)$ tree traversal.
3. **Build Time & Memory:** Both structures build in under 2.5 ms even at `n = 20,000` (Hash Table is slightly faster to build). Heap memory footprints are very close (~87–485 KB), with the Hash Table using slightly less memory at `n = 20,000` (~447 KB vs. ~483 KB).
4. **Correctness:** 100% of range count and single-price lookup answers matched the brute-force reference implementation across all input sizes.
