package com.studio.mobile.util;

import static org.junit.Assert.*;

import org.junit.Test;

public class StudioValuesTest {
  @Test
  public void passwordRequiresLettersAndDigits() {
    assertFalse(StudioValues.password("x".repeat(16)));
    assertTrue(StudioValues.password("x".repeat(11) + "7"));
  }

  @Test
  public void bookingLengthHasLimits() {
    assertEquals(12, StudioValues.hours("12"));
    assertThrows(IllegalArgumentException.class, () -> StudioValues.hours("13"));
  }

  @Test
  public void statusInRussian() {
    assertEquals("В работе", StudioValues.label("IN_PROGRESS"));
  }
}
