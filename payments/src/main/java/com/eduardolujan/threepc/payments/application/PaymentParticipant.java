package com.eduardolujan.threepc.payments.application;

import com.eduardolujan.threepc.shared.protocol.ParticipantState;
import com.eduardolujan.threepc.shared.protocol.ThreePhaseParticipant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Payments bounded context adapter. Failure modes are demonstration hooks only. */
public final class PaymentParticipant implements ThreePhaseParticipant {
  private final Map<String, ParticipantState> states = new ConcurrentHashMap<>();
  private final Map<String, String> committedPayments = new ConcurrentHashMap<>();
  private final ThreadLocal<String> pendingPayment = new ThreadLocal<>();
  private final ThreadLocal<String> failure = new ThreadLocal<>();

  public void stage(String paymentId, String amount, String requestedFailure) {
    pendingPayment.set(paymentId + ":" + amount);
    failure.set(requestedFailure == null ? "" : requestedFailure);
  }

  public String name() {
    return "payments";
  }

  public boolean canCommit(String id) {
    states.put(id, ParticipantState.WAITING);
    return pendingPayment.get() != null && !"CAN_COMMIT".equals(failure.get());
  }

  public void preCommit(String id) {
    if ("PRE_COMMIT".equals(failure.get()))
      throw new IllegalStateException("payments rejected PRE_COMMIT");
    states.put(id, ParticipantState.PRE_COMMITTED);
  }

  public void doCommit(String id) {
    if ("DO_COMMIT".equals(failure.get()))
      throw new IllegalStateException("payments lost DO_COMMIT acknowledgement");
    committedPayments.put(id, pendingPayment.get());
    states.put(id, ParticipantState.COMMITTED);
    clear();
  }

  public void abort(String id) {
    states.put(id, ParticipantState.ABORTED);
    clear();
  }

  public ParticipantState stateOf(String id) {
    return states.getOrDefault(id, ParticipantState.INITIAL);
  }

  public int committedCount() {
    return committedPayments.size();
  }

  private void clear() {
    pendingPayment.remove();
    failure.remove();
  }
}
