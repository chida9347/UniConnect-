package com.uniconnect.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Keep file operations consistent with the database transaction outcome. */
public final class StorageTransactions {
    private static final Logger log = LoggerFactory.getLogger(StorageTransactions.class);
    private StorageTransactions() {}

    public static void deleteOnRollback(StorageService storage, String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("An active transaction is required");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) deleteSafely(storage, key);
            }
        });
    }

    public static void deleteAfterCommit(StorageService storage, String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("An active transaction is required");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { deleteSafely(storage, key); }
        });
    }

    private static void deleteSafely(StorageService storage, String key) {
        try { storage.delete(key); }
        catch (RuntimeException exception) {
            log.warn("Storage cleanup failed; reconcile orphaned files", exception);
        }
    }
}
