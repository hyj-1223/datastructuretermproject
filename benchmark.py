"""Benchmark: range count on BST vs hash table, at several input sizes.
Usage: python3 benchmark.py ecommerce_sales_34500.csv"""
import csv, random, statistics, sys, time, tracemalloc
from structures import BST, HashTable

SIZES = [1000, 5000, 10000, 20000, 34500]
RUNS = 5            # repeats per measurement; we report the median
QUERIES = 200       # random range queries per run
LOOKUPS = 2000      # random point lookups per run
SEED = 42


def load_prices(path):
    with open(path, newline="") as f:
        return [round(float(r["price"]) * 100) for r in csv.DictReader(f)]


def timed(fn):
    t = time.perf_counter()
    fn()
    return time.perf_counter() - t


def median_time(fn):
    return statistics.median(timed(fn) for _ in range(RUNS))


def build(cls, prices):
    s = cls()
    for p in prices:
        s.insert(p)
    return s


def main(path):
    allp = load_prices(path)
    rng = random.Random(SEED)
    rows = []
    for n in SIZES:
        prices = allp[:n]
        # random queries: two random prices from the data, ordered
        ranges = []
        for _ in range(QUERIES):
            a, b = rng.choice(prices), rng.choice(prices)
            ranges.append((min(a, b), max(a, b)))
        keys = [rng.choice(prices) for _ in range(LOOKUPS)]

        res = {"n": n}
        structs = {}
        for name, cls in (("bst", BST), ("hash", HashTable)):
            res[f"{name}_build_s"] = median_time(lambda: build(cls, prices))
            tracemalloc.start()
            structs[name] = build(cls, prices)
            res[f"{name}_mem_mb"] = tracemalloc.get_traced_memory()[0] / 1e6
            tracemalloc.stop()

        # correctness: both must match a brute-force count on every query
        for lo, hi in ranges:
            truth = sum(1 for p in prices if lo <= p <= hi)
            assert structs["bst"].range_count(lo, hi) == truth
            assert structs["hash"].range_count(lo, hi) == truth
        for k in keys[:200]:
            truth = prices.count(k)
            assert structs["bst"].lookup(k) == truth == structs["hash"].lookup(k)

        for name in ("bst", "hash"):
            s = structs[name]
            t = median_time(lambda: [s.range_count(lo, hi) for lo, hi in ranges])
            res[f"{name}_range_us"] = t / QUERIES * 1e6
            t = median_time(lambda: [s.lookup(k) for k in keys])
            res[f"{name}_lookup_us"] = t / LOOKUPS * 1e6
        res["distinct_prices"] = structs["bst"].root.size and len(set(prices))
        res["bst_height"] = structs["bst"].height()
        res["range_speedup"] = res["hash_range_us"] / res["bst_range_us"]
        rows.append(res)
        print(n, {k: round(v, 3) if isinstance(v, float) else v for k, v in res.items()}, flush=True)

    with open("results.csv", "w", newline="") as f:
        w = csv.DictWriter(f, fieldnames=rows[0].keys())
        w.writeheader()
        w.writerows(rows)


if __name__ == "__main__":
    main(sys.argv[1])
