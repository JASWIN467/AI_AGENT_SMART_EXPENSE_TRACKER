package com.smartexpense.agent;

import com.smartexpense.dto.Dtos.PendingActionDto;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Thread-local context capturing RAG sources and staged write actions
 * produced during a single AgentService turn.
 */
public final class AgentToolContext {

    private static final ThreadLocal<ContextState> CONTEXT = new ThreadLocal<>();

    private AgentToolContext() {
    }

    public static void init() {
        CONTEXT.set(new ContextState());
    }

    public static void addSources(String sources) {
        ContextState state = CONTEXT.get();
        if (state != null && sources != null && !sources.isBlank()) {
            for (String s : sources.split(",")) {
                String trimmed = s.trim();
                if (!trimmed.isEmpty()) {
                    state.sources.add(trimmed);
                }
            }
        }
    }

    public static void setPendingAction(PendingActionDto action) {
        ContextState state = CONTEXT.get();
        if (state != null) {
            state.pendingAction = action;
        }
    }

    public static String getSources() {
        ContextState state = CONTEXT.get();
        return state == null ? "" : String.join(", ", state.sources);
    }

    public static PendingActionDto getPendingAction() {
        ContextState state = CONTEXT.get();
        return state == null ? null : state.pendingAction;
    }

    public static void clear() {
        CONTEXT.remove();
    }

    private static class ContextState {
        final Set<String> sources = new LinkedHashSet<>();
        PendingActionDto pendingAction;
    }
}
