import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Benchmarks BST vs. HashTable on range count, single price lookup,
 * build time, and heap memory across multiple input sizes.
 * Every query result is verified against a brute-force linear scan.
 */
public class Benchmark {

    public static final int[] INPUT_SIZES = {2500, 5000, 10000, 20000};
    public static final int NUM_RANGE_QUERIES = 200;
    public static final int NUM_LOOKUP_QUERIES = 2000;
    public static final int REPETITIONS = 4;
    private static final int MEMORY_COPIES = 10;
    private static final long RANDOM_SEED = 42L;

    // Prevents JIT dead-code elimination during timed loops
    private static volatile long blackhole = 0L;

    public static final class Result {
        public final int size;
        public final int distinctPrices;
        public final int bstHeight;
        public final double bstBuildMs;
        public final double hashBuildMs;
        public final double bstRangeUs;
        public final double hashRangeUs;
        public final double bstLookupUs;
        public final double hashLookupUs;
        public final double bstMemoryKb;
        public final double hashMemoryKb;

        public Result(
            int size,
            int distinctPrices,
            int bstHeight,
            double bstBuildMs,
            double hashBuildMs,
            double bstRangeUs,
            double hashRangeUs,
            double bstLookupUs,
            double hashLookupUs,
            double bstMemoryKb,
            double hashMemoryKb
        ) {
            this.size = size;
            this.distinctPrices = distinctPrices;
            this.bstHeight = bstHeight;
            this.bstBuildMs = bstBuildMs;
            this.hashBuildMs = hashBuildMs;
            this.bstRangeUs = bstRangeUs;
            this.hashRangeUs = hashRangeUs;
            this.bstLookupUs = bstLookupUs;
            this.hashLookupUs = hashLookupUs;
            this.bstMemoryKb = bstMemoryKb;
            this.hashMemoryKb = hashMemoryKb;
        }

        public double rangeSpeedup() {
            return bstRangeUs > 0 ? hashRangeUs / bstRangeUs : 0.0;
        }

        public double lookupSpeedup() {
            return hashLookupUs > 0 ? bstLookupUs / hashLookupUs : 0.0;
        }
    }

    /**
     * Runs the full benchmark suite for all configured input sizes.
     */
    public static Result[] runAll(double[] allPrices) {
        Result[] results = new Result[INPUT_SIZES.length];

        // Global JVM warm-up before timed measurements
        warmUpJvm(allPrices);

        for (int i = 0; i < INPUT_SIZES.length; i++) {
            int n = INPUT_SIZES[i];
            double[] subset = DataLoader.slice(allPrices, n);
            results[i] = runForSize(subset, RANDOM_SEED + i);
        }
        return results;
    }

    private static void warmUpJvm(double[] allPrices) {
        double[] warmSubset = DataLoader.slice(allPrices, 5000);
        Random rng = new Random(12345L);
        double[] lows = new double[NUM_RANGE_QUERIES];
        double[] highs = new double[NUM_RANGE_QUERIES];
        generateRanges(warmSubset, lows, highs, rng);
        double[] lookups = generateLookups(warmSubset, NUM_LOOKUP_QUERIES, rng);

        for (int w = 0; w < 5; w++) {
            BST bst = buildBst(warmSubset);
            HashTable ht = buildHashTable(warmSubset);
            long sum = 0;
            for (int q = 0; q < NUM_RANGE_QUERIES; q++) {
                sum += bst.rangeCount(lows[q], highs[q]);
                sum += ht.rangeCount(lows[q], highs[q]);
            }
            for (double p : lookups) {
                sum += bst.lookup(p);
                sum += ht.lookup(p);
            }
            blackhole ^= sum;
        }
    }

    private static Result runForSize(double[] subset, long seed) {
        int n = subset.length;
        Random rng = new Random(seed);

        double[] rangeLows = new double[NUM_RANGE_QUERIES];
        double[] rangeHighs = new double[NUM_RANGE_QUERIES];
        generateRanges(subset, rangeLows, rangeHighs, rng);

        double[] lookupKeys = generateLookups(subset, NUM_LOOKUP_QUERIES, rng);

        // Build once and verify EVERY query answer against brute-force linear scan
        BST verifyBst = buildBst(subset);
        HashTable verifyHt = buildHashTable(subset);
        verifyCorrectness(subset, verifyBst, verifyHt, rangeLows, rangeHighs, lookupKeys);

        int distinctPrices = verifyBst.getDistinctPriceCount();
        int bstHeight = verifyBst.getHeight();

        // 1. Build time (4 repetitions -> median, in ms)
        double[] bstBuildTrials = new double[REPETITIONS];
        double[] hashBuildTrials = new double[REPETITIONS];
        for (int r = 0; r < REPETITIONS; r++) {
            long t0 = System.nanoTime();
            BST bst = buildBst(subset);
            long t1 = System.nanoTime();
            bstBuildTrials[r] = (t1 - t0) / 1_000_000.0;
            blackhole ^= bst.getTotalRecordCount();

            long t2 = System.nanoTime();
            HashTable ht = buildHashTable(subset);
            long t3 = System.nanoTime();
            hashBuildTrials[r] = (t3 - t2) / 1_000_000.0;
            blackhole ^= ht.getTotalRecordCount();
        }

        // 2. Range count time for 200 random ranges (4 repetitions -> median, in us)
        double[] bstRangeTrials = new double[REPETITIONS];
        double[] hashRangeTrials = new double[REPETITIONS];
        for (int r = 0; r < REPETITIONS; r++) {
            long sumBst = 0;
            long t0 = System.nanoTime();
            for (int q = 0; q < NUM_RANGE_QUERIES; q++) {
                sumBst += verifyBst.rangeCount(rangeLows[q], rangeHighs[q]);
            }
            long t1 = System.nanoTime();
            bstRangeTrials[r] = (t1 - t0) / 1_000.0;
            blackhole ^= sumBst;

            long sumHt = 0;
            long t2 = System.nanoTime();
            for (int q = 0; q < NUM_RANGE_QUERIES; q++) {
                sumHt += verifyHt.rangeCount(rangeLows[q], rangeHighs[q]);
            }
            long t3 = System.nanoTime();
            hashRangeTrials[r] = (t3 - t2) / 1_000.0;
            blackhole ^= sumHt;
        }

        // 3. Single price lookup time for 2000 random lookups (4 repetitions -> median, in us)
        double[] bstLookupTrials = new double[REPETITIONS];
        double[] hashLookupTrials = new double[REPETITIONS];
        for (int r = 0; r < REPETITIONS; r++) {
            long sumBst = 0;
            long t0 = System.nanoTime();
            for (int q = 0; q < NUM_LOOKUP_QUERIES; q++) {
                sumBst += verifyBst.lookup(lookupKeys[q]);
            }
            long t1 = System.nanoTime();
            bstLookupTrials[r] = (t1 - t0) / 1_000.0;
            blackhole ^= sumBst;

            long sumHt = 0;
            long t2 = System.nanoTime();
            for (int q = 0; q < NUM_LOOKUP_QUERIES; q++) {
                sumHt += verifyHt.lookup(lookupKeys[q]);
            }
            long t3 = System.nanoTime();
            hashLookupTrials[r] = (t3 - t2) / 1_000.0;
            blackhole ^= sumHt;
        }

        // 4. Heap memory usage (4 repetitions -> median, in KB)
        double[] bstMemTrials = new double[REPETITIONS];
        double[] hashMemTrials = new double[REPETITIONS];
        for (int r = 0; r < REPETITIONS; r++) {
            bstMemTrials[r] = measureBstMemoryKb(subset);
            hashMemTrials[r] = measureHashTableMemoryKb(subset);
        }

        return new Result(
            n,
            distinctPrices,
            bstHeight,
            median(bstBuildTrials),
            median(hashBuildTrials),
            median(bstRangeTrials),
            median(hashRangeTrials),
            median(bstLookupTrials),
            median(hashLookupTrials),
            median(bstMemTrials),
            median(hashMemTrials)
        );
    }

    private static BST buildBst(double[] prices) {
        BST bst = new BST();
        for (double p : prices) {
            bst.insert(p);
        }
        return bst;
    }

    private static HashTable buildHashTable(double[] prices) {
        HashTable ht = new HashTable();
        for (double p : prices) {
            ht.insert(p);
        }
        return ht;
    }

    private static void generateRanges(
        double[] subset,
        double[] lows,
        double[] highs,
        Random rng
    ) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double p : subset) {
            if (p < min) min = p;
            if (p > max) max = p;
        }
        for (int i = 0; i < lows.length; i++) {
            double a = min + rng.nextDouble() * (max - min);
            double b = min + rng.nextDouble() * (max - min);
            // Round to 2 decimal places like dataset prices
            a = Math.round(a * 100.0) / 100.0;
            b = Math.round(b * 100.0) / 100.0;
            lows[i] = Math.min(a, b);
            highs[i] = Math.max(a, b);
        }
    }

    private static double[] generateLookups(double[] subset, int count, Random rng) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double p : subset) {
            if (p < min) min = p;
            if (p > max) max = p;
        }
        double[] keys = new double[count];
        for (int i = 0; i < count; i++) {
            if (i % 5 == 0) {
                // 20% random prices in [min, max] (mix of hits and misses)
                double val = min + rng.nextDouble() * (max - min);
                keys[i] = Math.round(val * 100.0) / 100.0;
            } else {
                // 80% sampled from existing records
                keys[i] = subset[rng.nextInt(subset.length)];
            }
        }
        return keys;
    }

    private static void verifyCorrectness(
        double[] subset,
        BST bst,
        HashTable ht,
        double[] rangeLows,
        double[] rangeHighs,
        double[] lookupKeys
    ) {
        if (bst.getDistinctPriceCount() != ht.getDistinctPriceCount()) {
            throw new AssertionError(
                "Distinct price mismatch: BST=" + bst.getDistinctPriceCount()
                    + ", HashTable=" + ht.getDistinctPriceCount()
            );
        }

        for (int i = 0; i < rangeLows.length; i++) {
            int expected = bruteForceRangeCount(subset, rangeLows[i], rangeHighs[i]);
            int bstAns = bst.rangeCount(rangeLows[i], rangeHighs[i]);
            int htAns = ht.rangeCount(rangeLows[i], rangeHighs[i]);
            if (bstAns != expected || htAns != expected) {
                throw new AssertionError(
                    String.format(
                        "Range query mismatch on [%.2f, %.2f]: expected=%d, BST=%d, HashTable=%d",
                        rangeLows[i], rangeHighs[i], expected, bstAns, htAns
                    )
                );
            }
        }

        for (double key : lookupKeys) {
            int expected = bruteForceLookup(subset, key);
            int bstAns = bst.lookup(key);
            int htAns = ht.lookup(key);
            if (bstAns != expected || htAns != expected) {
                throw new AssertionError(
                    String.format(
                        "Lookup mismatch on %.2f: expected=%d, BST=%d, HashTable=%d",
                        key, expected, bstAns, htAns
                    )
                );
            }
        }
    }

    public static int bruteForceRangeCount(double[] prices, double low, double high) {
        int count = 0;
        for (double p : prices) {
            if (p >= low && p <= high) {
                count++;
            }
        }
        return count;
    }

    public static int bruteForceLookup(double[] prices, double target) {
        int count = 0;
        for (double p : prices) {
            if (Double.compare(p, target) == 0) {
                count++;
            }
        }
        return count;
    }

    private static double measureBstMemoryKb(double[] subset) {
        long before = settledUsedMemoryBytes();
        BST[] copies = new BST[MEMORY_COPIES];
        for (int i = 0; i < MEMORY_COPIES; i++) {
            copies[i] = buildBst(subset);
        }
        long after = settledUsedMemoryBytes();
        // Keep reference alive until after measurement
        blackhole ^= copies[MEMORY_COPIES - 1].getDistinctPriceCount();
        long delta = Math.max(0L, after - before);
        return (delta / (double) MEMORY_COPIES) / 1024.0;
    }

    private static double measureHashTableMemoryKb(double[] subset) {
        long before = settledUsedMemoryBytes();
        HashTable[] copies = new HashTable[MEMORY_COPIES];
        for (int i = 0; i < MEMORY_COPIES; i++) {
            copies[i] = buildHashTable(subset);
        }
        long after = settledUsedMemoryBytes();
        // Keep reference alive until after measurement
        blackhole ^= copies[MEMORY_COPIES - 1].getDistinctPriceCount();
        long delta = Math.max(0L, after - before);
        return (delta / (double) MEMORY_COPIES) / 1024.0;
    }

    private static long settledUsedMemoryBytes() {
        Runtime rt = Runtime.getRuntime();
        for (int i = 0; i < 3; i++) {
            System.gc();
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        return rt.totalMemory() - rt.freeMemory();
    }

    public static double median(double[] values) {
        double[] copy = Arrays.copyOf(values, values.length);
        Arrays.sort(copy);
        int mid = copy.length / 2;
        if (copy.length % 2 == 0) {
            return (copy[mid - 1] + copy[mid]) / 2.0;
        }
        return copy[mid];
    }

    /**
     * Writes benchmark results to CSV.
     */
    public static void writeCsv(Result[] results, String csvPath) throws IOException {
        File outFile = new File(csvPath);
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (PrintWriter pw = new PrintWriter(new FileWriter(outFile))) {
            pw.println(
                "size,distinct_prices,bst_height,"
                    + "bst_build_ms,hash_build_ms,"
                    + "bst_range_200_us,hash_range_200_us,range_speedup_bst_over_hash,"
                    + "bst_lookup_2000_us,hash_lookup_2000_us,lookup_speedup_hash_over_bst,"
                    + "bst_memory_kb,hash_memory_kb"
            );
            for (Result r : results) {
                pw.printf(
                    Locale.US,
                    "%d,%d,%d,%.3f,%.3f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%.1f,%.1f%n",
                    r.size,
                    r.distinctPrices,
                    r.bstHeight,
                    r.bstBuildMs,
                    r.hashBuildMs,
                    r.bstRangeUs,
                    r.hashRangeUs,
                    r.rangeSpeedup(),
                    r.bstLookupUs,
                    r.hashLookupUs,
                    r.lookupSpeedup(),
                    r.bstMemoryKb,
                    r.hashMemoryKb
                );
            }
        }
    }

    /**
     * Generates a clean, high-resolution comparison line chart as a PNG file.
     */
    public static void saveLineChart(
        String title,
        String subtitle,
        String yAxisLabel,
        int[] xValues,
        double[] bstValues,
        double[] hashValues,
        String outputPath
    ) throws IOException {
        System.setProperty("java.awt.headless", "true");

        int width = 1200;
        int height = 740;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // Background
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);

        int padLeft = 120;
        int padRight = 70;
        int padTop = 125;
        int padBottom = 105;
        int plotW = width - padLeft - padRight;
        int plotH = height - padTop - padBottom;

        // Title and subtitle
        g.setColor(new Color(24, 34, 48));
        g.setFont(new Font("SansSerif", Font.BOLD, 28));
        FontMetrics titleFm = g.getFontMetrics();
        g.drawString(title, (width - titleFm.stringWidth(title)) / 2, 52);

        g.setColor(new Color(100, 116, 139));
        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        FontMetrics subFm = g.getFontMetrics();
        g.drawString(subtitle, (width - subFm.stringWidth(subtitle)) / 2, 82);

        // Compute Y scale
        double maxVal = 0.0;
        for (double v : bstValues) maxVal = Math.max(maxVal, v);
        for (double v : hashValues) maxVal = Math.max(maxVal, v);
        double yMax = niceCeiling(maxVal * 1.15);
        if (yMax <= 0) yMax = 1.0;

        // Subtle plot background
        g.setColor(new Color(248, 250, 252));
        g.fillRect(padLeft, padTop, plotW, plotH);

        // Horizontal gridlines & Y ticks
        int yTicks = 5;
        g.setFont(new Font("SansSerif", Font.PLAIN, 15));
        FontMetrics tickFm = g.getFontMetrics();
        for (int i = 0; i <= yTicks; i++) {
            double frac = i / (double) yTicks;
            double val = yMax * frac;
            int y = padTop + plotH - (int) Math.round(frac * plotH);

            g.setColor(i == 0 ? new Color(148, 163, 184) : new Color(226, 232, 240));
            g.setStroke(new BasicStroke(i == 0 ? 1.8f : 1.0f));
            g.drawLine(padLeft, y, padLeft + plotW, y);

            String label = formatTick(val);
            g.setColor(new Color(71, 85, 105));
            g.drawString(label, padLeft - tickFm.stringWidth(label) - 14, y + 5);
        }

        // X ticks & vertical gridlines (evenly spaced categorical positions for clarity)
        int nPts = xValues.length;
        int[] xCoords = new int[nPts];
        int xMargin = 70;
        for (int i = 0; i < nPts; i++) {
            double frac = (nPts == 1) ? 0.5 : i / (double) (nPts - 1);
            xCoords[i] = padLeft + xMargin + (int) Math.round(frac * (plotW - 2 * xMargin));

            g.setColor(new Color(226, 232, 240));
            g.setStroke(new BasicStroke(1.0f));
            g.drawLine(xCoords[i], padTop, xCoords[i], padTop + plotH);

            String xLabel = String.format(Locale.US, "%,d", xValues[i]);
            g.setColor(new Color(71, 85, 105));
            g.drawString(xLabel, xCoords[i] - tickFm.stringWidth(xLabel) / 2, padTop + plotH + 28);
        }

        // Plot border (left & bottom axes)
        g.setColor(new Color(148, 163, 184));
        g.setStroke(new BasicStroke(1.8f));
        g.drawLine(padLeft, padTop, padLeft, padTop + plotH);
        g.drawLine(padLeft, padTop + plotH, padLeft + plotW, padTop + plotH);

        // Axis labels
        g.setColor(new Color(30, 41, 59));
        g.setFont(new Font("SansSerif", Font.BOLD, 17));
        FontMetrics axisFm = g.getFontMetrics();
        String xAxisLabel = "Input Size (Number of Records)";
        g.drawString(xAxisLabel, padLeft + (plotW - axisFm.stringWidth(xAxisLabel)) / 2, height - 30);

        // Rotated Y-axis label
        Graphics2D gRot = (Graphics2D) g.create();
        gRot.rotate(-Math.PI / 2.0);
        gRot.setFont(new Font("SansSerif", Font.BOLD, 17));
        gRot.setColor(new Color(30, 41, 59));
        gRot.drawString(yAxisLabel, -(padTop + plotH / 2 + axisFm.stringWidth(yAxisLabel) / 2), 36);
        gRot.dispose();

        // Colors
        Color bstColor = new Color(37, 99, 235);    // Blue
        Color hashColor = new Color(234, 88, 12);   // Orange

        // Draw series
        drawSeries(g, xCoords, bstValues, yMax, padTop, plotH, bstColor, true);
        drawSeries(g, xCoords, hashValues, yMax, padTop, plotH, hashColor, false);

        // Legend box (top-left inside plot)
        int legX = padLeft + 24;
        int legY = padTop + 18;
        int legW = 272;
        int legH = 74;
        g.setColor(new Color(255, 255, 255, 235));
        g.fillRoundRect(legX, legY, legW, legH, 10, 10);
        g.setColor(new Color(203, 213, 225));
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(legX, legY, legW, legH, 10, 10);

        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        // BST legend entry
        g.setColor(bstColor);
        g.setStroke(new BasicStroke(3.2f));
        g.drawLine(legX + 16, legY + 24, legX + 48, legY + 24);
        g.fillOval(legX + 27, legY + 19, 10, 10);
        g.setColor(new Color(30, 41, 59));
        g.drawString("Binary Search Tree (BST)", legX + 58, legY + 30);

        // Hash Table legend entry
        g.setColor(hashColor);
        g.setStroke(new BasicStroke(3.2f));
        g.drawLine(legX + 16, legY + 52, legX + 48, legY + 52);
        g.fillRect(legX + 27, legY + 47, 10, 10);
        g.setColor(new Color(30, 41, 59));
        g.drawString("Hash Table", legX + 58, legY + 58);

        g.dispose();

        File outFile = new File(outputPath);
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        ImageIO.write(img, "png", outFile);
    }

    private static void drawSeries(
        Graphics2D g,
        int[] xCoords,
        double[] values,
        double yMax,
        int padTop,
        int plotH,
        Color color,
        boolean isCircle
    ) {
        int n = xCoords.length;
        int[] yCoords = new int[n];
        for (int i = 0; i < n; i++) {
            yCoords[i] = padTop + plotH - (int) Math.round((values[i] / yMax) * plotH);
        }

        // Line segments
        g.setColor(color);
        g.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n - 1; i++) {
            g.drawLine(xCoords[i], yCoords[i], xCoords[i + 1], yCoords[i + 1]);
        }

        // Markers + value labels
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < n; i++) {
            int cx = xCoords[i];
            int cy = yCoords[i];

            g.setColor(Color.WHITE);
            if (isCircle) {
                g.fillOval(cx - 7, cy - 7, 14, 14);
                g.setColor(color);
                g.fillOval(cx - 5, cy - 5, 10, 10);
            } else {
                g.fillRect(cx - 7, cy - 7, 14, 14);
                g.setColor(color);
                g.fillRect(cx - 5, cy - 5, 10, 10);
            }

            String valLabel = formatValueLabel(values[i]);
            int labelW = fm.stringWidth(valLabel);
            int labelY = cy - 14;
            if (labelY < padTop + 18) {
                labelY = cy + 24;
            }
            g.setColor(color.darker());
            g.drawString(valLabel, cx - labelW / 2, labelY);
        }
    }

    private static double niceCeiling(double value) {
        if (value <= 0) return 1.0;
        double exp = Math.floor(Math.log10(value));
        double base = Math.pow(10, exp);
        double frac = value / base;
        double niceFrac;
        if (frac <= 1.0) niceFrac = 1.0;
        else if (frac <= 2.0) niceFrac = 2.0;
        else if (frac <= 2.5) niceFrac = 2.5;
        else if (frac <= 5.0) niceFrac = 5.0;
        else niceFrac = 10.0;
        return niceFrac * base;
    }

    private static String formatTick(double val) {
        if (val == 0.0) {
            return "0";
        } else if (val >= 1000) {
            return String.format(Locale.US, "%,.0f", val);
        } else if (val >= 10) {
            return String.format(Locale.US, "%.0f", val);
        }
        return String.format(Locale.US, "%.1f", val);
    }

    private static String formatValueLabel(double val) {
        if (val >= 1000) {
            return String.format(Locale.US, "%,.0f", val);
        } else if (val >= 100) {
            return String.format(Locale.US, "%.1f", val);
        }
        return String.format(Locale.US, "%.2f", val);
    }
}
