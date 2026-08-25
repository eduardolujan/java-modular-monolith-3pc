package com.eduardolujan.threepc.payments.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eduardolujan.threepc.shared.protocol.ParticipantState;
import org.junit.jupiter.api.Test;

class PaymentParticipantTest {
  @Test
  void commitsAStagedPaymentAfterAllPhases() {
    PaymentParticipant participant = new PaymentParticipant();
    participant.stage("payment-1", "125.50", null);

    assertTrue(participant.canCommit("tx-1"));
    participant.preCommit("tx-1");
    participant.doCommit("tx-1");

    assertEquals(ParticipantState.COMMITTED, participant.stateOf("tx-1"));
    assertEquals(1, participant.committedCount());
    assertFalse(participant.canCommit("tx-2"), "commit must clear the pending payment");
  }

  @Test
  void votesNoWhenCanCommitFailureWasRequested() {
    PaymentParticipant participant = new PaymentParticipant();
    participant.stage("payment-1", "125.50", "CAN_COMMIT");

    assertFalse(participant.canCommit("tx-1"));
    assertEquals(ParticipantState.WAITING, participant.stateOf("tx-1"));
  }

  @Test
  void failsDuringPreCommitWhenRequested() {
    PaymentParticipant participant = new PaymentParticipant();
    participant.stage("payment-1", "125.50", "PRE_COMMIT");
    assertTrue(participant.canCommit("tx-1"));

    IllegalStateException failure =
        assertThrows(IllegalStateException.class, () -> participant.preCommit("tx-1"));

    assertEquals("payments rejected PRE_COMMIT", failure.getMessage());
    assertEquals(ParticipantState.WAITING, participant.stateOf("tx-1"));
  }

  @Test
  void failsDuringCommitWithoutRecordingThePaymentWhenRequested() {
    PaymentParticipant participant = new PaymentParticipant();
    participant.stage("payment-1", "125.50", "DO_COMMIT");
    participant.canCommit("tx-1");
    participant.preCommit("tx-1");

    IllegalStateException failure =
        assertThrows(IllegalStateException.class, () -> participant.doCommit("tx-1"));

    assertEquals("payments lost DO_COMMIT acknowledgement", failure.getMessage());
    assertEquals(ParticipantState.PRE_COMMITTED, participant.stateOf("tx-1"));
    assertEquals(0, participant.committedCount());
  }

  @Test
  void abortClearsPaymentAndFailureConfiguration() {
    PaymentParticipant participant = new PaymentParticipant();
    participant.stage("payment-1", "125.50", "CAN_COMMIT");

    participant.abort("tx-1");

    assertEquals(ParticipantState.ABORTED, participant.stateOf("tx-1"));
    assertFalse(participant.canCommit("tx-2"));
  }
}
