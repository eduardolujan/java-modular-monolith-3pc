package com.eduardolujan.threepc.orders.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eduardolujan.threepc.shared.protocol.ParticipantState;
import org.junit.jupiter.api.Test;

class OrderParticipantTest {
  @Test
  void startsInInitialStateAndCannotCommitWithoutAStagedOrder() {
    OrderParticipant participant = new OrderParticipant();

    assertEquals(ParticipantState.INITIAL, participant.stateOf("tx-1"));
    assertFalse(participant.canCommit("tx-1"));
    assertEquals(ParticipantState.WAITING, participant.stateOf("tx-1"));
  }

  @Test
  void progressesThroughAllPhasesAndCommitsTheStagedOrder() {
    OrderParticipant participant = new OrderParticipant();
    participant.stage("order-1", "customer-1");

    assertTrue(participant.canCommit("tx-1"));
    participant.preCommit("tx-1");
    assertEquals(ParticipantState.PRE_COMMITTED, participant.stateOf("tx-1"));

    participant.doCommit("tx-1");
    assertEquals(ParticipantState.COMMITTED, participant.stateOf("tx-1"));
    assertEquals(1, participant.committedCount());
    assertFalse(participant.canCommit("tx-2"), "commit must clear the pending order");
  }

  @Test
  void abortClearsTheStagedOrderWithoutCommittingIt() {
    OrderParticipant participant = new OrderParticipant();
    participant.stage("order-1", "customer-1");

    participant.abort("tx-1");

    assertEquals(ParticipantState.ABORTED, participant.stateOf("tx-1"));
    assertEquals(0, participant.committedCount());
    assertFalse(participant.canCommit("tx-2"), "abort must clear the pending order");
  }
}
