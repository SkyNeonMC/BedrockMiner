package com.bedrockminer.logic;

/** Sequence numbers belong to one client level and reset with it. */
public interface BlockUpdates {
    int bedrockminer$currentSequence();

    int bedrockminer$confirmedSequence();
}
