package com.studio.api.domain;

public enum RecordingType {
    SINGLE(3000), ALBUM(2500), JINGLE(4000), VOICEOVER(2000), MIXING(3500);
    private final int hourlyRate;

    RecordingType(int hourlyRate) { this.hourlyRate = hourlyRate; }

    public int price(Priority priority, int hours) {
        int base = hours * hourlyRate;
        return priority == Priority.HIGH ? base * 12 / 10 : base;
    }
}
