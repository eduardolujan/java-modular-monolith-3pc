package com.eduardolujan.threepc.shared.protocol;

import java.util.List;

public record ProtocolResult(String transactionId, Outcome outcome, List<String> events) {
  public enum Outcome {
    COMMITTED,
    ABORTED,
    IN_DOUBT
  }
}
