package com.eduardolujan.threepc.bootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

class ThreePcApplicationTest {
  @Test
  void extractsStringValuesFromRequestJson() throws Exception {
    String json = "{\"customerId\": \"customer-42\", \"amount\": \"125.50\"}";

    assertEquals("customer-42", valueOf(json, "customerId"));
    assertEquals("125.50", valueOf(json, "amount"));
  }

  @Test
  void returnsEmptyValueWhenKeyIsAbsent() throws Exception {
    assertEquals("", valueOf("{\"amount\": \"10.00\"}", "customerId"));
  }

  private static String valueOf(String json, String key) throws Exception {
    Method method =
        ThreePcApplication.class.getDeclaredMethod("valueOf", String.class, String.class);
    method.setAccessible(true);
    return (String) method.invoke(null, json, key);
  }
}
