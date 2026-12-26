package dev.legacycore.bootstrap;

import java.util.NoSuchElementException;

/** Primitive, bounded FIFO for one client visibility search (at most 4096 cells). */
public final class ChunkFloodQueue {
    private int[] cells = new int[32];
    private int head, size;
    private ChunkFloodQueue() {}

    public static ChunkFloodQueue create() { return new ChunkFloodQueue(); }
    public boolean isEmpty() { return size == 0; }

    public boolean add(int value) {
        if (size == cells.length) {
            if (size == 4096) throw new IllegalStateException("Visibility queue exceeded chunk volume");
            int[] larger = new int[cells.length * 2];
            int first = Math.min(size, cells.length - head);
            System.arraycopy(cells, head, larger, 0, first);
            System.arraycopy(cells, 0, larger, first, size - first);
            cells = larger;
            head = 0;
        }
        cells[(head + size) & (cells.length - 1)] = value;
        size++;
        return true;
    }

    public int poll() {
        if (size == 0) throw new NoSuchElementException();
        int value = cells[head];
        head = (head + 1) & (cells.length - 1);
        size--;
        return value;
    }
}
