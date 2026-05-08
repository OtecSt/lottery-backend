package ru.mephi.lottery.domain;

import java.util.EnumSet;
import java.util.Set;

public enum DrawStatus {
    CREATED, ACTIVE, CLOSED, COMPLETED, CANCELLED;

    private static final Set<DrawStatus> SELLABLE = EnumSet.of(ACTIVE);
    private static final Set<DrawStatus> TERMINAL = EnumSet.of(COMPLETED, CANCELLED);

    public boolean isSellable()  { return SELLABLE.contains(this); }
    public boolean isTerminal()  { return TERMINAL.contains(this); }
}
