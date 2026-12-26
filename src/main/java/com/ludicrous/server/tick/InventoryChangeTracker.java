package com.ludicrous.server.tick;

/**
 * Duck interface on {@code BlockEntity} providing a monotonic mutation counter incremented
 * whenever {@code setChanged()} or inventory slot writes occur, enabling 100% vanilla-parity
 * idle hopper state caching.
 */
public interface InventoryChangeTracker {
    long ludicrous$getChangeVersion();

    void ludicrous$markInventoryChanged();
}
