# Price Range Search: BST vs Hash Table

Data Structures term project. We answer: "How many products cost between X and Y?"

## Files
- `structures.py`: our own BST (with subtree sizes) and hash table (separate chaining, resizing). No Python dict or library trees are used.
- `benchmark.py`: runs the measurements and writes `results.csv`.
- `ecommerce_sales_34500.csv`: the dataset (34,500 orders, we use the `price` column).

## How to run
Python 3.8 or newer. No extra packages.

    python3 benchmark.py ecommerce_sales_34500.csv

It takes about one minute. It prints one line per input size and writes `results.csv`.

## What it does
- Input sizes: 1,000 / 5,000 / 10,000 / 20,000 / 34,500 records (the first n rows).
- Prices are stored as integer cents. Both structures store price -> count.
- Per size: 200 random range queries and 2,000 random lookups. Each measurement is repeated 5 times. We report the median.
- Before timing, every range query is checked against a brute-force count. The program stops if any answer is wrong.
- Fixed random seed (42), so the queries are the same every run. Times will differ a little between computers.
