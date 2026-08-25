package com.eduardolujan.threepc.payments.infrastructure;

import com.eduardolujan.threepc.shared.protocol.ParticipantState;
import com.eduardolujan.threepc.shared.protocol.ThreePhaseParticipant;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Durable payments participant backed by an independent PostgreSQL database. */
public final class PostgresPaymentParticipant implements ThreePhaseParticipant {
  private final String url;
  private final String user;
  private final String password;
  private final ThreadLocal<PendingPayment> pending = new ThreadLocal<>();

  public PostgresPaymentParticipant(String url, String user, String password) {
    this.url = url;
    this.user = user;
    this.password = password;
    initializeSchema();
  }

  public void stage(String paymentId, String amount, String failure) {
    pending.set(
        new PendingPayment(paymentId, new BigDecimal(amount), failure == null ? "" : failure));
  }

  @Override
  public String name() {
    return "payments";
  }

  @Override
  public boolean canCommit(String transactionId) {
    PendingPayment payment = pending.get();
    if (payment == null || "CAN_COMMIT".equals(payment.failure())) return false;
    inTransaction(
        connection -> {
          execute(
              connection,
              "INSERT INTO protocol_transactions(transaction_id, state) VALUES (?, 'WAITING')",
              transactionId);
          execute(
              connection,
              "INSERT INTO payments(id, amount, status, transaction_id) VALUES (?, ?, 'WAITING', ?)",
              payment.id(),
              payment.amount(),
              transactionId);
        });
    return true;
  }

  @Override
  public void preCommit(String transactionId) {
    if (hasFailure("PRE_COMMIT")) throw new IllegalStateException("payments rejected PRE_COMMIT");
    transition(transactionId, "PRE_COMMITTED");
  }

  @Override
  public void doCommit(String transactionId) {
    if (hasFailure("DO_COMMIT"))
      throw new IllegalStateException("payments lost DO_COMMIT acknowledgement");
    transition(transactionId, "COMMITTED");
    pending.remove();
  }

  @Override
  public void abort(String transactionId) {
    if (stateOf(transactionId) != ParticipantState.INITIAL) transition(transactionId, "ABORTED");
    pending.remove();
  }

  @Override
  public ParticipantState stateOf(String transactionId) {
    try (Connection connection = connection();
        PreparedStatement statement =
            connection.prepareStatement(
                "SELECT state FROM protocol_transactions WHERE transaction_id = ?")) {
      statement.setString(1, transactionId);
      try (ResultSet result = statement.executeQuery()) {
        return result.next()
            ? ParticipantState.valueOf(result.getString(1))
            : ParticipantState.INITIAL;
      }
    } catch (SQLException failure) {
      throw databaseFailure(failure);
    }
  }

  private boolean hasFailure(String phase) {
    PendingPayment payment = pending.get();
    return payment != null && phase.equals(payment.failure());
  }

  private void transition(String transactionId, String state) {
    inTransaction(
        connection -> {
          execute(
              connection,
              "UPDATE protocol_transactions SET state = ?, updated_at = now() WHERE transaction_id = ?",
              state,
              transactionId);
          execute(
              connection,
              "UPDATE payments SET status = ? WHERE transaction_id = ?",
              state,
              transactionId);
        });
  }

  private void initializeSchema() {
    inTransaction(
        connection -> {
          execute(
              connection,
              "CREATE TABLE IF NOT EXISTS protocol_transactions (transaction_id varchar(64) PRIMARY KEY, state varchar(32) NOT NULL, updated_at timestamptz NOT NULL DEFAULT now())");
          execute(
              connection,
              "CREATE TABLE IF NOT EXISTS payments (id varchar(64) PRIMARY KEY, amount numeric(19,2) NOT NULL CHECK (amount > 0), status varchar(32) NOT NULL, transaction_id varchar(64) UNIQUE NOT NULL REFERENCES protocol_transactions(transaction_id))");
        });
  }

  private Connection connection() throws SQLException {
    return DriverManager.getConnection(url, user, password);
  }

  private void inTransaction(SqlWork work) {
    try (Connection connection = connection()) {
      connection.setAutoCommit(false);
      try {
        work.run(connection);
        connection.commit();
      } catch (SQLException failure) {
        connection.rollback();
        throw failure;
      }
    } catch (SQLException failure) {
      throw databaseFailure(failure);
    }
  }

  private static void execute(Connection connection, String sql, Object... values)
      throws SQLException {
    try (PreparedStatement statement = connection.prepareStatement(sql)) {
      for (int index = 0; index < values.length; index++) {
        statement.setObject(index + 1, values[index]);
      }
      statement.executeUpdate();
    }
  }

  private static IllegalStateException databaseFailure(SQLException failure) {
    return new IllegalStateException("payments database failure", failure);
  }

  @FunctionalInterface
  private interface SqlWork {
    void run(Connection connection) throws SQLException;
  }

  private record PendingPayment(String id, BigDecimal amount, String failure) {}
}
