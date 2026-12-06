import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads price records from the e-commerce sales CSV dataset.
 */
public class DataLoader {

    /**
     * Reads all values from the "price" column of the given CSV file.
     *
     * @param csvPath path to the CSV file
     * @return array of parsed prices in file order
     * @throws IOException if the file cannot be read or the price column is missing
     */
    public static double[] loadPrices(String csvPath) throws IOException {
        List<Double> prices = new ArrayList<>(35000);

        try (BufferedReader reader = new BufferedReader(new FileReader(csvPath))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new IOException("CSV file is empty: " + csvPath);
            }

            String[] headers = headerLine.split(",");
            int priceColIndex = -1;
            for (int i = 0; i < headers.length; i++) {
                if ("price".equalsIgnoreCase(headers[i].trim())) {
                    priceColIndex = i;
                    break;
                }
            }
            if (priceColIndex == -1) {
                throw new IOException("Column 'price' not found in CSV header.");
            }

            String line;
            int lineNum = 1;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                String[] cols = line.split(",");
                if (cols.length <= priceColIndex) {
                    throw new IOException("Malformed CSV row at line " + lineNum);
                }
                prices.add(Double.parseDouble(cols[priceColIndex].trim()));
            }
        }

        double[] result = new double[prices.size()];
        for (int i = 0; i < prices.size(); i++) {
            result[i] = prices.get(i);
        }
        return result;
    }

    /**
     * Returns a prefix slice of the first n prices.
     */
    public static double[] slice(double[] allPrices, int n) {
        if (n > allPrices.length) {
            throw new IllegalArgumentException(
                "Requested size " + n + " exceeds dataset size " + allPrices.length
            );
        }
        double[] subset = new double[n];
        System.arraycopy(allPrices, 0, subset, 0, n);
        return subset;
    }
}
