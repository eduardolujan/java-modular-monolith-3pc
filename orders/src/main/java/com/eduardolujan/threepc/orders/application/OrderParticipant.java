package com.eduardolujan.threepc.orders.application;

import com.eduardolujan.threepc.shared.protocol.ParticipantState;
import com.eduardolujan.threepc.shared.protocol.ThreePhaseParticipant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Orders bounded context adapter used by the 3PC coordinator. */
public final class OrderParticipant implements ThreePhaseParticipant {
  private final Map<String, ParticipantState> states = new ConcurrentHashMap<>();
  private final Map<String, String> committedOrders = new ConcurrentHashMap<>();
  private final ThreadLocal<String> pendingOrder = new ThreadLocal<>();

  public void stage(String orderId, String customerId) {
    pendingOrder.set(orderId + ":" + customerId);
  }

  public String name() {
    return "orders";
  }

  public boolean canCommit(String id) {
    states.put(id, ParticipantState.WAITING);
    return pendingOrder.get() != null;
  }

  public void preCommit(String id) {
    states.put(id, ParticipantState.PRE_COMMITTED);
  }

  public void doCommit(String id) {
    committedOrders.put(id, pendingOrder.get());
    states.put(id, ParticipantState.COMMITTED);
    pendingOrder.remove();
  }

  public void abort(String id) {
    states.put(id, ParticipantState.ABORTED);
    pendingOrder.remove();
  }

  public ParticipantState stateOf(String id) {
    return states.getOrDefault(id, ParticipantState.INITIAL);
  }

  public int committedCount() {
    return committedOrders.size();
  }
}
