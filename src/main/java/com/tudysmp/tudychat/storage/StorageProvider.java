package com.tudysmp.tudychat.storage;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface StorageProvider {

    CompletableFuture<Void> init();

    CompletableFuture<Map<UUID, Boolean>> loadAll();

    CompletableFuture<Void> saveMentionState(UUID uuid, boolean enabled);

    void shutdown();
}
