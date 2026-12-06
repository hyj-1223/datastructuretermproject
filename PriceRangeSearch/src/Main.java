import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Entry point for the Price Range Search benchmark project.
 * Compares an Order-Statistic Binary Search Tree (BST) against a
 * Separate-Chaining Hash Table on e-commerce price data.
 */
public class Main {

    private static final String DATA_PATH = "data/ecommerce_sales_34500.csv";
    private static final String CSV_OUT_PATH = "results/benchmark_results.csv";
    private static final String RANGE_CHART_PATH = "results/range_query_chart.png";
    private static final String LOOKUP_CHART_PATH = "results/lookup_chart.png";

    public static void main(String[] args) {
        String dataPath = args.length > 0 ? args[0] : DATA_PATH;

        try {
            System.out.println("=========================================================================");
            System.out.println("  Price Range Search: Binary Search Tree (BST) vs. Hash Table Benchmark");
            System.out.println("=========================================================================");

            double[] allPrices = DataLoader.loadPrices(dataPath);
            printDatasetSummary(allPrices);

            System.out.println("\nRunning benchmarks (4 repetitions per size, reporting median)...");
            System.out.println("Verifying every range count and single lookup against brute-force...");
            Benchmark.Result[] results = Benchmark.runAll(allPrices);
            System.out.println("All brute-force verification checks PASSED!\n");

            printSummaryTable(results);

            Benchmark.writeCsv(results, CSV_OUT_PATH);
            System.out.println("\nSaved benchmark CSV: " + CSV_OUT_PATH);

            int[] sizes = new int[results.length];
            double[] bstRangeUs = new double[results.length];
            double[] hashRangeUs = new double[results.length];
            double[] bstLookupUs = new double[results.length];
            double[] hashLookupUs = new double[results.length];

            for (int i = 0; i < results.length; i++) {
                sizes[i] = results[i].size;
                bstRangeUs[i] = results[i].bstRangeUs;
                hashRangeUs[i] = results[i].hashRangeUs;
                bstLookupUs[i] = results[i].bstLookupUs;
                hashLookupUs[i] = results[i].hashLookupUs;
            }

            Benchmark.saveLineChart(
                "Range Query Performance: BST vs. Hash Table",
                "Median total time for " + Benchmark.NUM_RANGE_QUERIES
                    + " random range queries (4 repetitions, lower is better)",
                "Median Time (microseconds)",
                sizes,
                bstRangeUs,
                hashRangeUs,
                RANGE_CHART_PATH
            );
            System.out.println("Saved range query chart: " + RANGE_CHART_PATH);

            Benchmark.saveLineChart(
                "Single Price Lookup Performance: BST vs. Hash Table",
                "Median total time for " + Benchmark.NUM_LOOKUP_QUERIES
                    + " random price lookups (4 repetitions, lower is better)",
                "Median Time (microseconds)",
                sizes,
                bstLookupUs,
                hashLookupUs,
                LOOKUP_CHART_PATH
            );
            System.out.println("Saved lookup chart: " + LOOKUP_CHART_PATH);

        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printDatasetSummary(double[] prices) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        Set<Double> distinct = new HashSet<>(prices.length);
        for (double p : prices) {
            if (p < min) min = p;
            if (p > max) max = p;
            distinct.add(p);
        }
        System.out.printf(
            Locale.US,
            "Dataset loaded: %,d records | %,d distinct prices | range: %.2f to %.2f%n",
            prices.length,
            distinct.size(),
            min,
            max
        );
    }

    private static void printSummaryTable(Benchmark.Result[] results) {
        System.out.println(
            "----------------------------------------------------------------------------------------------------------------"
        );
        System.out.printf(
            Locale.US,
            "%-7s | %-8s | %-11s | %-11s | %-11s | %-12s | %-11s | %-11s | %-9s | %-9s%n",
            "Size",
            "Distinct",
            "BST Build",
            "Hash Build",
            "BST Range",
            "Hash Range",
            "BST Lookup",
            "Hash Lookup",
            "BST Mem",
            "Hash Mem"
        );
        System.out.printf(
            Locale.US,
            "%-7s | %-8s | %-11s | %-11s | %-11s | %-12s | %-11s | %-11s | %-9s | %-9s%n",
            "",
            "Prices",
            "(ms)",
            "(ms)",
            "(200, us)",
            "(200, us)",
            "(2000, us)",
            "(2000, us)",
            "(KB)",
            "(KB)"
        );
        System.out.println(
            "----------------------------------------------------------------------------------------------------------------"
        );
        for (Benchmark.Result r : results) {
            System.out.printf(
                Locale.US,
                "%-7d | %-8d | %-11.3f | %-11.3f | %-11.2f | %-12.2f | %-11.2f | %-11.2f | %-9.1f | %-9.1f%n",
                r.size,
                r.distinctPrices,
                r.bstBuildMs,
                r.hashBuildMs,
                r.bstRangeUs,
                r.hashRangeUs,
                r.bstLookupUs,
                r.hashLookupUs,
                r.bstMemoryKb,
                r.hashMemoryKb
            );
        }
        System.out.println(
            "----------------------------------------------------------------------------------------------------------------"
        );
        System.out.println("\nSpeedup Summary:");
        for (Benchmark.Result r : results) {
            System.out.printf(
                Locale.US,
                "  n = %-6d -> Range Query: BST is %6.1fx faster | Single Lookup: Hash Table is %4.2fx faster%n",
                r.size,
                r.rangeSpeedup(),
                r.lookupSpeedup()
            );
        }
    }
}
