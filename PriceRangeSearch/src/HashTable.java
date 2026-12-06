/**
 * Separate-chaining Hash Table storing (price -> count) pairs.
 * Supports O(1) average-case exact price lookup, while rangeCount(low, high)
 * must scan all stored keys in O(n) time because keys are unordered.
 */
public class HashTable {

    private static final class Entry {
        final double price;
        int count;
        Entry next;

        Entry(double price, int count, Entry next) {
            this.price = price;
            this.count = count;
            this.next = next;
        }
    }

    private static final int DEFAULT_INITIAL_CAPACITY = 16;
    private static final double LOAD_FACTOR = 0.75;

    private Entry[] buckets;
    private int distinctPrices;
    private int totalRecords;
    private int resizeThreshold;

    public HashTable() {
        this(DEFAULT_INITIAL_CAPACITY);
    }

    public HashTable(int initialCapacity) {
        int cap = 1;
        while (cap < initialCapacity) {
            cap <<= 1;
        }
        this.buckets = new Entry[cap];
        this.resizeThreshold = (int) (cap * LOAD_FACTOR);
    }

    private static int bucketIndex(double price, int capacity) {
        // Normalize -0.0 to +0.0 for consistent hashing
        double normalized = (price == 0.0) ? 0.0 : price;
        int h = Double.hashCode(normalized);
        h ^= (h >>> 16);
        return h & (capacity - 1);
    }

    /**
     * Inserts one record with the given price into the hash table.
     */
    public void insert(double price) {
        totalRecords++;
        int idx = bucketIndex(price, buckets.length);
        for (Entry e = buckets[idx]; e != null; e = e.next) {
            if (Double.compare(e.price, price) == 0) {
                e.count++;
                return;
            }
        }

        buckets[idx] = new Entry(price, 1, buckets[idx]);
        distinctPrices++;
        if (distinctPrices > resizeThreshold) {
            rehash();
        }
    }

    private void rehash() {
        int newCapacity = buckets.length << 1;
        Entry[] newBuckets = new Entry[newCapacity];

        for (Entry head : buckets) {
            Entry curr = head;
            while (curr != null) {
                Entry next = curr.next;
                int idx = bucketIndex(curr.price, newCapacity);
                curr.next = newBuckets[idx];
                newBuckets[idx] = curr;
                curr = next;
            }
        }

        buckets = newBuckets;
        resizeThreshold = (int) (newCapacity * LOAD_FACTOR);
    }

    /**
     * Returns the number of records with the exact given price in O(1) average time.
     */
    public int lookup(double price) {
        int idx = bucketIndex(price, buckets.length);
        for (Entry e = buckets[idx]; e != null; e = e.next) {
            if (Double.compare(e.price, price) == 0) {
                return e.count;
            }
        }
        return 0;
    }

    /**
     * Returns the number of records whose price satisfies low <= price <= high.
     * Because the hash table is unordered, every key in every bucket must be checked.
     */
    public int rangeCount(double low, double high) {
        if (low > high) {
            return 0;
        }
        int total = 0;
        for (Entry head : buckets) {
            for (Entry e = head; e != null; e = e.next) {
                if (e.price >= low && e.price <= high) {
                    total += e.count;
                }
            }
        }
        return total;
    }

    public int getDistinctPriceCount() {
        return distinctPrices;
    }

    public int getTotalRecordCount() {
        return totalRecords;
    }

    public int getCapacity() {
        return buckets.length;
    }
}
