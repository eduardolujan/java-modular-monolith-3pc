package com.eduardolujan.threepc.shared.protocol;

/** A resource manager participant in the educational 3PC protocol. */
public interface ThreePhaseParticipant {
  String name();

  boolean canCommit(String transactionId);

  void preCommit(String transactionId);

  void doCommit(String transactionId);

  void abort(String transactionId);

  ParticipantState stateOf(String transactionId);
}
