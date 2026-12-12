package com.smartexpense.agent;

import com.smartexpense.dto.Dtos.*;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory store for pending financial write actions awaiting explicit user confirmation.
 * Every action is bound to the authenticated user's email and expires after 15 minutes.
 */
@Component
public class PendingActionStore {

    private static final long TTL_MINUTES = 15;
    private final Map<String, PendingAction> store = new ConcurrentHashMap<>();

    public enum ActionType {
        ADD_EXPENSE,
        ADD_INCOME,
        UPDATE_EXPENSE,
        DELETE_EXPENSE
    }

    @Getter
    @Builder
    public static class PendingAction {
        private final String actionId;
        private final String userEmail;
        private final ActionType actionType;
        private final String summary;
        private final Map<String, Object> details;
        private final Long targetId;
        private final ExpenseRequest expenseRequest;
        private final IncomeRequest incomeRequest;
        private final Instant expiresAt;
    }

    public PendingAction stage(PendingAction.PendingActionBuilder builder) {
        purgeExpired();
        String actionId = UUID.randomUUID().toString();
        PendingAction action = builder
                .actionId(actionId)
                .expiresAt(Instant.now().plus(TTL_MINUTES, ChronoUnit.MINUTES))
                .build();
        store.put(actionId, action);
        return action;
    }

    public Optional<PendingAction> consume(String actionId, String userEmail) {
        purgeExpired();
        PendingAction action = store.get(actionId);
        if (action == null) {
            return Optional.empty();
        }
        if (!action.getUserEmail().equals(userEmail)) {
            return Optional.empty();
        }
        store.remove(actionId);
        return Optional.of(action);
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        store.entrySet().removeIf(entry -> entry.getValue().getExpiresAt().isBefore(now));
    }
}
