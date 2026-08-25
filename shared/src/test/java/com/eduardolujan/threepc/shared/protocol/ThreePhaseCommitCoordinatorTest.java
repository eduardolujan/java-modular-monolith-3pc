package com.eduardolujan.threepc.shared.protocol;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ThreePhaseCommitCoordinatorTest {
  @Test
  void commitsOnlyAfterEveryParticipantAcknowledgesPreCommit() {
    Participant orders = new Participant("orders", false, false);
    Participant payments = new Participant("payments", false, false);
    ProtocolResult result = new ThreePhaseCommitCoordinator().commit(List.of(orders, payments));
    assertEquals(ProtocolResult.Outcome.COMMITTED, result.outcome());
    assertTrue(
        result.events().stream().anyMatch(event -> event.startsWith("PRE_COMMIT payments=ACK")));
    assertEquals(ParticipantState.COMMITTED, orders.lastState());
    assertEquals(ParticipantState.COMMITTED, payments.lastState());
  }

  @Test
  void abortsEveryoneWhenOneParticipantVotesNo() {
    Participant orders = new Participant("orders", false, false);
    Participant payments = new Participant("payments", true, false);
    ProtocolResult result = new ThreePhaseCommitCoordinator().commit(List.of(orders, payments));
    assertEquals(ProtocolResult.Outcome.ABORTED, result.outcome());
    assertEquals(ParticipantState.ABORTED, orders.lastState());
    assertEquals(ParticipantState.ABORTED, payments.lastState());
  }

  @Test
  void abortsEveryoneWhenPreCommitFails() {
    Participant orders = new Participant("orders", false, false);
    Participant payments = new Participant("payments", false, true);

    ProtocolResult result = new ThreePhaseCommitCoordinator().commit(List.of(orders, payments));

    assertEquals(ProtocolResult.Outcome.ABORTED, result.outcome());
    assertEquals(ParticipantState.ABORTED, orders.lastState());
    assertEquals(ParticipantState.ABORTED, payments.lastState());
    assertTrue(result.events().contains("PROTOCOL_ERROR pre-commit failed"));
  }

  @Test
  void reportsInDoubtWhenCommitFailsAfterPreCommit() {
    Participant orders = new Participant("orders", false, false);
    Participant payments = new Participant("payments", false, false, true);

    ProtocolResult result = new ThreePhaseCommitCoordinator().commit(List.of(orders, payments));

    assertEquals(ProtocolResult.Outcome.IN_DOUBT, result.outcome());
    assertEquals(ParticipantState.COMMITTED, orders.lastState());
    assertEquals(ParticipantState.PRE_COMMITTED, payments.lastState());
    assertTrue(result.events().contains("IN_DOUBT commit failed"));
  }

  private static final class Participant implements ThreePhaseParticipant {
    private final String name;
    private final boolean voteNo;
    private final boolean failPreCommit;
    private final boolean failCommit;
    private final Map<String, ParticipantState> states = new HashMap<>();

    Participant(String name, boolean voteNo, boolean failPreCommit) {
      this(name, voteNo, failPreCommit, false);
    }

    Participant(String name, boolean voteNo, boolean failPreCommit, boolean failCommit) {
      this.name = name;
      this.voteNo = voteNo;
      this.failPreCommit = failPreCommit;
      this.failCommit = failCommit;
    }

    public String name() {
      return name;
    }

    public boolean canCommit(String id) {
      states.put(id, ParticipantState.WAITING);
      return !voteNo;
    }

    public void preCommit(String id) {
      if (failPreCommit) throw new IllegalStateException("pre-commit failed");
      states.put(id, ParticipantState.PRE_COMMITTED);
    }

    public void doCommit(String id) {
      if (failCommit) throw new IllegalStateException("commit failed");
      states.put(id, ParticipantState.COMMITTED);
    }

    public void abort(String id) {
      states.put(id, ParticipantState.ABORTED);
    }

    public ParticipantState stateOf(String id) {
      return states.getOrDefault(id, ParticipantState.INITIAL);
    }

    ParticipantState lastState() {
      return states.values().iterator().next();
    }
  }
}
