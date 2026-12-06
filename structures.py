"""Two structures for the price range search.
Both store price -> count (how many records have this price). Prices are kept in cents (int)."""


class BSTNode:
    __slots__ = ("key", "count", "size", "left", "right")

    def __init__(self, key):
        self.key = key
        self.count = 1      # records with exactly this price
        self.size = 1       # records in this whole subtree
        self.left = None
        self.right = None


class BST:
    """Plain binary search tree (not balanced). Each node stores its subtree size,
    so a range count needs only two rank calls: O(h)."""

    def __init__(self):
        self.root = None
        self.n = 0

    def insert(self, key):
        self.n += 1
        if self.root is None:
            self.root = BSTNode(key)
            return
        node = self.root
        while True:
            node.size += 1
            if key == node.key:
                node.count += 1
                return
            if key < node.key:
                if node.left is None:
                    node.left = BSTNode(key)
                    return
                node = node.left
            else:
                if node.right is None:
                    node.right = BSTNode(key)
                    return
                node = node.right

    def lookup(self, key):
        node = self.root
        while node is not None:
            if key == node.key:
                return node.count
            node = node.left if key < node.key else node.right
        return 0

    def _rank_le(self, key):
        """Number of records with price <= key."""
        total, node = 0, self.root
        while node is not None:
            if key < node.key:
                node = node.left
            else:
                total += node.count + (node.left.size if node.left else 0)
                node = node.right
        return total

    def range_count(self, lo, hi):
        if lo > hi:
            return 0
        return self._rank_le(hi) - self._rank_le(lo - 1)   # integer cents

    def height(self):
        best, stack = 0, [(self.root, 1)] if self.root else []
        while stack:
            node, d = stack.pop()
            best = max(best, d)
            if node.left:
                stack.append((node.left, d + 1))
            if node.right:
                stack.append((node.right, d + 1))
        return best


class HashTable:
    """Hash table with separate chaining and resizing. Own implementation (no dict).
    It has no order, so a range count has to look at every key."""

    def __init__(self, m=16):
        self.m = m
        self.buckets = [None] * m   # each bucket: list of [key, count]
        self.keys = 0
        self.n = 0

    def _h(self, key):
        return (key * 2654435761 & 0x7FFFFFFF) % self.m

    def insert(self, key):
        self.n += 1
        i = self._h(key)
        chain = self.buckets[i]
        if chain is None:
            self.buckets[i] = [[key, 1]]
        else:
            for entry in chain:
                if entry[0] == key:
                    entry[1] += 1
                    return
            chain.append([key, 1])
        self.keys += 1
        if self.keys > 2 * self.m:
            self._resize(self.m * 2)

    def _resize(self, new_m):
        old = self.buckets
        self.m, self.buckets = new_m, [None] * new_m
        for chain in old:
            if chain:
                for key, cnt in chain:
                    i = self._h(key)
                    if self.buckets[i] is None:
                        self.buckets[i] = [[key, cnt]]
                    else:
                        self.buckets[i].append([key, cnt])

    def lookup(self, key):
        chain = self.buckets[self._h(key)]
        if chain:
            for k, c in chain:
                if k == key:
                    return c
        return 0

    def range_count(self, lo, hi):
        total = 0
        for chain in self.buckets:      # must visit every bucket and every key
            if chain:
                for k, c in chain:
                    if lo <= k <= hi:
                        total += c
        return total
