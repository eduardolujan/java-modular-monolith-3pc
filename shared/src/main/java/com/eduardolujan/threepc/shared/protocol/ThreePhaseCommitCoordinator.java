package com.eduardolujan.threepc.shared.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Coordinates CanCommit, PreCommit and DoCommit. This model deliberately exposes the protocol's
 * synchronous-network assumption; it is not an XA/JTA transaction manager.
 */
public final class ThreePhaseCommitCoordinator {
  public ProtocolResult commit(List<? extends ThreePhaseParticipant> participants) {
    String transactionId = UUID.randomUUID().toString();
    List<String> events = new ArrayList<>();
    events.add("BEGIN " + transactionId);
    try {
      for (ThreePhaseParticipant participant : participants) {
        boolean vote = participant.canCommit(transactionId);
        events.add("CAN_COMMIT " + participant.name() + "=" + (vote ? "YES" : "NO"));
        if (!vote) return abort(transactionId, participants, events, "vote NO");
      }
      for (ThreePhaseParticipant participant : participants) {
        participant.preCommit(transactionId);
        events.add("PRE_COMMIT " + participant.name() + "=ACK");
      }
    } catch (RuntimeException failure) {
      events.add("PROTOCOL_ERROR " + failure.getMessage());
      return abort(
          transactionId, participants, events, "participant error before pre-commit completed");
    }
    try {
      for (ThreePhaseParticipant participant : participants) {
        participant.doCommit(transactionId);
        events.add("DO_COMMIT " + participant.name() + "=ACK");
      }
      return new ProtocolResult(
          transactionId, ProtocolResult.Outcome.COMMITTED, List.copyOf(events));
    } catch (RuntimeException failure) {
      events.add("IN_DOUBT " + failure.getMessage());
      return new ProtocolResult(
          transactionId, ProtocolResult.Outcome.IN_DOUBT, List.copyOf(events));
    }
  }

  private ProtocolResult abort(
      String transactionId,
      List<? extends ThreePhaseParticipant> participants,
      List<String> events,
      String reason) {
    for (ThreePhaseParticipant participant : participants) {
      if (participant.stateOf(transactionId) != ParticipantState.COMMITTED) {
        participant.abort(transactionId);
        events.add("ABORT " + participant.name() + "=ACK");
      }
    }
    events.add("OUTCOME ABORTED: " + reason);
    return new ProtocolResult(transactionId, ProtocolResult.Outcome.ABORTED, List.copyOf(events));
  }
}
