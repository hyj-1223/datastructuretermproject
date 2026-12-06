/**
 * Order-statistic Binary Search Tree storing (price -> count) pairs.
 * Each node maintains its subtreeCount (total records in its subtree) so that
 * rangeCount(low, high) is answered in two root-to-leaf walks: O(h).
 */
public class BST {

    private static final class Node {
        double price;
        int count;
        int subtreeCount;
        Node left;
        Node right;

        Node(double price) {
            this.price = price;
            this.count = 1;
            this.subtreeCount = 1;
        }
    }

    private Node root;
    private int distinctPrices;
    private int totalRecords;

    /**
     * Inserts one record with the given price into the BST.
     */
    public void insert(double price) {
        totalRecords++;
        if (root == null) {
            root = new Node(price);
            distinctPrices = 1;
            return;
        }

        Node curr = root;
        while (true) {
            curr.subtreeCount++;
            int cmp = Double.compare(price, curr.price);
            if (cmp == 0) {
                curr.count++;
                return;
            } else if (cmp < 0) {
                if (curr.left == null) {
                    curr.left = new Node(price);
                    distinctPrices++;
                    return;
                }
                curr = curr.left;
            } else {
                if (curr.right == null) {
                    curr.right = new Node(price);
                    distinctPrices++;
                    return;
                }
                curr = curr.right;
            }
        }
    }

    /**
     * Returns the number of records with the exact given price.
     */
    public int lookup(double price) {
        Node curr = root;
        while (curr != null) {
            int cmp = Double.compare(price, curr.price);
            if (cmp == 0) {
                return curr.count;
            } else if (cmp < 0) {
                curr = curr.left;
            } else {
                curr = curr.right;
            }
        }
        return 0;
    }

    /**
     * Returns the number of records whose price satisfies low <= price <= high.
     * Uses two walks down the tree: countLessOrEqual(high) - countLessThan(low).
     */
    public int rangeCount(double low, double high) {
        if (low > high || root == null) {
            return 0;
        }
        return countLessOrEqual(high) - countLessThan(low);
    }

    private int countLessOrEqual(double target) {
        int total = 0;
        Node curr = root;
        while (curr != null) {
            if (Double.compare(target, curr.price) < 0) {
                curr = curr.left;
            } else {
                total += subtreeCount(curr.left) + curr.count;
                curr = curr.right;
            }
        }
        return total;
    }

    private int countLessThan(double target) {
        int total = 0;
        Node curr = root;
        while (curr != null) {
            if (Double.compare(target, curr.price) <= 0) {
                curr = curr.left;
            } else {
                total += subtreeCount(curr.left) + curr.count;
                curr = curr.right;
            }
        }
        return total;
    }

    private static int subtreeCount(Node node) {
        return node == null ? 0 : node.subtreeCount;
    }

    public int getDistinctPriceCount() {
        return distinctPrices;
    }

    public int getTotalRecordCount() {
        return totalRecords;
    }

    public int getHeight() {
        return height(root);
    }

    private int height(Node node) {
        if (node == null) {
            return 0;
        }
        return 1 + Math.max(height(node.left), height(node.right));
    }
}
